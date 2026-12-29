package com.kenya.dialectlauncher

import android.app.Activity
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.net.Uri
import android.widget.Toast
import com.android.billingclient.api.AcknowledgePurchaseParams
import com.android.billingclient.api.BillingClient
import com.android.billingclient.api.BillingClient.BillingResponseCode
import com.android.billingclient.api.BillingClientStateListener
import com.android.billingclient.api.BillingFlowParams
import com.android.billingclient.api.BillingResult
import com.android.billingclient.api.PendingPurchasesParams
import com.android.billingclient.api.ProductDetails
import com.android.billingclient.api.Purchase
import com.android.billingclient.api.QueryProductDetailsParams
import com.android.billingclient.api.QueryPurchasesParams
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

object BillingManager {
    const val SUBSCRIPTION_PRODUCT_ID = "yearly_dialect_access"
    private const val TRIAL_DURATION_MS = 7L * 24L * 60L * 60L * 1000L

    private val _isSubscribed = MutableStateFlow(false)
    val isSubscribed: StateFlow<Boolean> = _isSubscribed

    private var billingClient: BillingClient? = null
    private var cachedProductDetails: ProductDetails? = null

    fun isDebugBuild(context: Context): Boolean {
        return runCatching {
            (context.applicationInfo.flags and ApplicationInfo.FLAG_DEBUGGABLE) != 0
        }.getOrDefault(false)
    }
    fun init(context: Context) {
        runCatching {
            val appContext = context.applicationContext ?: return
            if (billingClient != null) {
                refreshPurchases()
                return
            }
            val pendingParams = PendingPurchasesParams.newBuilder()
                .enableOneTimeProducts()
                .enablePrepaidPlans()
                .build()

            val client = BillingClient.newBuilder(appContext)
                .setListener { billingResult, purchases ->
                    if (billingResult.responseCode == BillingResponseCode.OK && purchases != null) {
                        handlePurchases(purchases)
                    }
                }
                .enablePendingPurchases(pendingParams)
                .build()
            billingClient = client

            client.startConnection(object : BillingClientStateListener {
                override fun onBillingSetupFinished(result: BillingResult) {
                    if (result.responseCode == BillingResponseCode.OK) {
                        querySubscriptionProduct()
                        refreshPurchases()
                    }
                }
                override fun onBillingServiceDisconnected() {}
            })
        }
    }

    private fun querySubscriptionProduct() {
        runCatching {
            val client = billingClient ?: return
            val productList = listOf(
                QueryProductDetailsParams.Product.newBuilder()
                    .setProductId(SUBSCRIPTION_PRODUCT_ID)
                    .setProductType(BillingClient.ProductType.SUBS)
                    .build()
            )
            val params = QueryProductDetailsParams.newBuilder()
                .setProductList(productList)
                .build()
            client.queryProductDetailsAsync(params) { result, detailsList ->
                if (result.responseCode == BillingResponseCode.OK) {
                    cachedProductDetails = detailsList.productDetailsList.firstOrNull()
                }
            }
        }
    }
    fun refreshPurchases() {
        runCatching {
            val client = billingClient ?: return
            val params = QueryPurchasesParams.newBuilder()
                .setProductType(BillingClient.ProductType.SUBS)
                .build()
            client.queryPurchasesAsync(params) { result, purchases ->
                if (result.responseCode == BillingResponseCode.OK) {
                    handlePurchases(purchases)
                }
            }
        }
    }

    private fun handlePurchases(purchases: List<Purchase>) {
        runCatching {
            val active = purchases.any {
                it.products.contains(SUBSCRIPTION_PRODUCT_ID) &&
                    it.purchaseState == Purchase.PurchaseState.PURCHASED
            }
            _isSubscribed.value = active

            val client = billingClient ?: return
            purchases.filter {
                it.purchaseState == Purchase.PurchaseState.PURCHASED && !it.isAcknowledged
            }.forEach { purchase ->
                val ackParams = AcknowledgePurchaseParams.newBuilder()
                    .setPurchaseToken(purchase.purchaseToken)
                    .build()
                client.acknowledgePurchase(ackParams) {}
            }
        }
    }

    fun launchYearlySubscription(activity: Activity) {
        val client = billingClient
        val details = cachedProductDetails
        val offerToken = details?.subscriptionOfferDetails?.firstOrNull()?.offerToken

        if (client != null && details != null && offerToken != null) {
            val productParams = BillingFlowParams.ProductDetailsParams.newBuilder()
                .setProductDetails(details)
                .setOfferToken(offerToken)
                .build()
            val flowParams = BillingFlowParams.newBuilder()
                .setProductDetailsParamsList(listOf(productParams))
                .build()
            client.launchBillingFlow(activity, flowParams)
        } else {
            Toast.makeText(
                activity,
                "Opening Google Play Store to activate KSh 250/year subscription...",
                Toast.LENGTH_LONG
            ).show()
            openPlayStoreListing(activity)
        }
    }

    fun openPlayStoreListing(context: Context) {
        val pkg = context.packageName
        val marketIntent = Intent(Intent.ACTION_VIEW, Uri.parse("market://details?id=$pkg"))
        if (runCatching { context.startActivity(marketIntent) }.isFailure) {
            val webUrl = "https://" + "play." + "google.com" + "/store/apps/details?id=$pkg"
            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(webUrl))) }
        }
    }

    fun remainingTrialMillis(context: Context): Long {
        if (isDebugBuild(context)) return TRIAL_DURATION_MS
        return runCatching {
            val prefs = context.getSharedPreferences("dialect_launcher_prefs", Context.MODE_PRIVATE)
            val savedStart = prefs.getLong("trial_start_ms", 0L)
            val pkgInstall = runCatching {
                context.packageManager.getPackageInfo(context.packageName, 0).firstInstallTime
            }.getOrDefault(System.currentTimeMillis())

            val effectiveStart = when {
                savedStart == 0L -> {
                    prefs.edit().putLong("trial_start_ms", pkgInstall).apply()
                    pkgInstall
                }
                pkgInstall < savedStart -> pkgInstall
                else -> savedStart
            }
            val elapsed = (System.currentTimeMillis() - effectiveStart).coerceAtLeast(0L)
            (TRIAL_DURATION_MS - elapsed).coerceAtLeast(0L)
        }.getOrDefault(TRIAL_DURATION_MS)
    }

    fun isTrialExpired(context: Context): Boolean {
        if (isDebugBuild(context)) return false
        return !_isSubscribed.value && remainingTrialMillis(context) <= 0L
    }
}

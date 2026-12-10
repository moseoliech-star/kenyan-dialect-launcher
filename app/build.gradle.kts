name: Build Android APK

on:
  push:
    branches: [ main ]
  workflow_dispatch:

jobs:
  build:
    runs-on: ubuntu-latest
    steps:
      - name: Checkout code
        uses: actions/checkout@v4

      - name: Fix Android XML Namespaces Automatically
        run: |
          python3 -c '
          url = "http://" + "schemas." + "android" + ".com/apk/" + "res/android"
          for path in ["app/src/main/AndroidManifest.xml", "app/src/main/res/xml/method.xml"]:
              with open(path, "r") as f:
                  lines = f.readlines()
              if "manifest" in lines[1]:
                  lines[1] = f"<manifest xmlns:android=\"{url}\">\n"
              elif "input-method" in lines[1]:
                  lines[1] = f"<input-method xmlns:android=\"{url}\"\n"
              with open(path, "w") as f:
                  f.writelines(lines)
          '

      - name: Set up JDK 17
        uses: actions/setup-java@v4
        with:
          java-version: '17'
          distribution: 'temurin'

      - name: Setup Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.7'

      - name: Build Debug APK
        run: gradle assembleDebug

      - name: Upload APK for Phone Testing
        uses: actions/upload-artifact@v4
        with:
          name: HomeDialect-APK
          path: app/build/outputs/apk/debug/app-debug.apk

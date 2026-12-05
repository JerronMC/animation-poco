# Animation Poco

Zoom open/close animation for Xiaomi Poco phones that do not have it yet. No root. Uses Shizuku.

## Build the APK with GitHub
1. Create a new GitHub repository.
2. Upload every file in this folder to the repository root (drag and drop in the browser).
3. In the repository click Add file > Create new file. Name it `.github/workflows/build.yml`
   (typing the slashes creates the folders), paste the contents of `build.yml`, and commit.
4. Open the Actions tab > Build APK > wait for the green check > download `Animation-Poco-APK`.
   (Or run it manually with "Run workflow".)
5. Unzip, install `Animation-Poco.apk` on the Poco phone.

## Use
Install Shizuku and start it (Wireless debugging method, no PC needed on Android 11+). Open the app, allow Shizuku, turn on "Enable Zoom Animation". Tune Open and Close, tap Preview.
No Shizuku? Use "Open Accessibility settings" and turn on Animation Poco by hand.

## How it works
- Shizuku is only used to switch the accessibility service on and to turn the stock window animation off (unless Parallel Animation is on). Nothing in /system is touched, so there is no bootloop risk. Switching off restores everything.
- The service only listens for window changes and draws a short overlay, so battery use is tiny.

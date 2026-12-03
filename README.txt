SS Browser for Android - Android Studio project

1. Install Android Studio (free): https://developer.android.com/studio
2. File > Open > choose this SSBrowserAndroid folder. Wait for "Gradle sync" to finish (first time downloads ~1 GB).
3. On your phone: Settings > About phone > tap Build number 7 times > Developer options > turn on USB debugging.
   Plug the phone in by USB and tap Allow. (Or use the built-in emulator: Device Manager > Create device.)
4. Press the green Run button. The app installs and opens on the phone.

To get an APK to send to other people:
   Build > Build Bundle(s) / APK(s) > Build APK(s)   ->   app/build/outputs/apk/debug/app-debug.apk
   Friends must allow "install unknown apps" to install it.

Google Play needs: Build > Generate Signed Bundle, plus a Play Console account (one-time US$25).

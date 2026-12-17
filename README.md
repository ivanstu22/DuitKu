# DuitKu

DuitKu is a personal Android finance tracker that turns supported Indonesian bank and wallet notifications into a local SQLite ledger. It can pair matching BCA mobile and myBCA alerts so a single transfer counts once.

## Privacy and limitations

Notification access is optional and sensitive. Enable it only on a trusted device. The app has no Internet permission. Treat local records and exports as private. Alerts can arrive late, change format or go missing. Check totals against your statements.

## Build and test on Windows

Use PowerShell 7.4+ and the following local layout for the current build script.

- Clone to D:\DuitKu and create an output directory there.
- Place JDK 17 in tools\jdk17.0.21_1, Android API 35 android.jar in tools\android-35 and Android build tools 35 in tools\android-15.
- Run `pwsh -File .\android\build.ps1` from the repository root.

The script runs the Java regression suite, builds the APK for Android 8.0 or later and checks signing and alignment. It creates a local test key and password in the user home directory on first use. Keep both files private.

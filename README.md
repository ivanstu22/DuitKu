# DuitKu

**An Android expense tracker for Indonesian bank and e-wallet notifications.** DuitKu turns payment alerts into a daily ledger on your phone. You can review uncertain matches, separate transactions and track remaining credit limits alongside cash balances.

[Project walkthrough](https://ivanalvian.pages.dev/projects/duitku/) · [Matching logic](android/src/Entry.java) · [Run tests](#run-the-ledger-tests) · [Contribute](CONTRIBUTING.md)

## A day in DuitKu

<p align="center">
  <a href="docs/screenshots/overview.png"><img src="docs/screenshots/overview.png" width="39%" alt="Light theme showing bank and wallet balances, remaining BCA and UOB credit limits and the daily summary"></a>
  &nbsp;&nbsp;
  <a href="docs/screenshots/history.png"><img src="docs/screenshots/history.png" width="39%" alt="Dark theme showing five example transactions grouped by day with income and expenses"></a>
</p>

The demo uses fictional transactions. Tap either screenshot to see it at full size.

## How matching works

Imagine paying Rp75,000 through DANA with a UOB credit card. DANA confirms the payment and UOB sends a card alert. DuitKu checks the amount, timing and transaction type before counting the purchase.

- **One clear match.** A confirmed DANA card payment and a single eligible BCA or UOB record within 60 seconds appear as one card expense. The purchase reduces the estimated available credit without deducting cash from the wallet.
- **More than one candidate.** The DANA receipt stays in *Perlu dicek* and is excluded from totals until resolved. An independent bank charge can still count.
- **Wrong match.** Open the transaction and choose *Pisahkan*. DuitKu keeps the records apart until you choose to combine them again.
- **Grab payments.** Pair a card using its last four digits in settings. Supported final charge alerts count as purchases. Temporary holds are ignored.

DuitKu also recognizes selected notifications from BCA mobile, myBCA, GoPay, OVO, ShopeePay and Flip. Coverage depends on the notification text. Missing alerts, delayed messages and coincidental matches can affect totals. Reconcile the ledger with your statements.

## Privacy and controls

Android notification access is optional and can expose sensitive messages. Grant it only on a trusted device. You can revoke access in Android settings. Gmail preview matching is off by default and can be enabled separately for BCA and UOB. When enabled, it checks new Gmail notification previews across accounts on the device.

The app stores records in a local SQLite database. The [manifest](android/AndroidManifest.xml) disables Android backup and requests no Internet permission. Use *Hapus semua riwayat* to clear transaction history. Keep real notifications, account details and database files out of public issues and pull requests.

## Run the ledger tests

With JDK 17 on your PATH, run these commands from the repository root on Windows, macOS or Linux. No Android SDK, signing key or device is required.

```sh
javac @android/tests.args
java -cp output/tests id.duitku.lab.Test
```

In PowerShell, quote the argument as `javac '@android/tests.args'`. The compiler creates `output/tests`. The suite checks fictional alerts, matching, totals and date boundaries. A failed check exits with an error.

Found a missed or duplicate payment? See [how to reproduce it safely](CONTRIBUTING.md) with invented messages. Reports in Bahasa Indonesia are welcome.


## Build the Android APK on Windows

The current build script creates a locally signed test APK for Android 8.0 and later. It uses PowerShell 7.4+ and the following directory layout.

| Dependency | Location |
| --- | --- |
| Repository | `D:\DuitKu` |
| JDK 17 | `tools\jdk17.0.21_1` |
| Android API 35 platform | `tools\android-35\android.jar` |
| Android SDK Build Tools 35 | `tools\android-15` |

From the repository root, run

```powershell
New-Item -ItemType Directory -Force output | Out-Null
pwsh -File .\android\build.ps1
```

The script runs the Java regression suite, builds the APK under `output\`, then verifies its signature and alignment. On first use it creates a local test key and password in your home directory. Keep both private and use separate signing credentials for distribution.

## Explore the code

| Step | Implementation |
| --- | --- |
| Receive supported Android notifications | [Reader.java](android/src/Reader.java) |
| Extract amounts and transaction types | [Parser.java](android/src/Parser.java) |
| Match card alerts and transfer receipts | [Card.java](android/src/Card.java) and [Flip.java](android/src/Flip.java) |
| Calculate history and account balances | [Entry.java](android/src/Entry.java) |
| Persist records and user corrections | [Book.java](android/src/Book.java) |

## License

DuitKu is available under the [MIT License](LICENSE). Copyright (c) 2026 Ivan Alvian.

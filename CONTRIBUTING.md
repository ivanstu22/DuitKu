# Contributing to DuitKu

Start with the [JDK-only tests](README.md#run-the-ledger-tests). You can work on parsing and matching without a phone, a bank account or notification access.

## Reproduce a notification safely

Write a fictional example from scratch. Keep the relevant words, spacing and amount format. Replace names and amounts. Leave out account and card numbers, sender addresses, transaction IDs, credentials and verification codes. Never attach real screenshots, notification exports, logs or databases. Test failures can print the input in public CI logs.

For example, these three DANA messages describe different outcomes.

| Fictional input | Expected parser result |
| --- | --- |
| Pembayaran berhasil Rp12.345 | One expense of Rp12.345 |
| Selesaikan pembayaran Rp12.345 | Ignore the reminder |
| Pembayaran berhasil Rp12.345 saldo Rp67.890 | Leave the amount unresolved |

For a duplicate, include both sources and the delay between alerts. Explain how many entries should remain and which balance should change. For example, a confirmed wallet receipt and a matching card charge should reduce available credit once and leave the wallet balance unchanged.

## Make a small change

1. Add a failing example to [Test.java](android/Test.java). See `danaExamples()` for package-specific checks. Use `Parser.index` to select the source.
2. Run the suite and confirm the new check fails for the reason you expect.
3. Change [Parser.java](android/src/Parser.java) for text recognition or [Entry.java](android/src/Entry.java) for ledger matching. Include a similar message that must be ignored. For matching changes, check a near miss and the resulting totals.
4. Run the full suite again. If you changed Android behavior, describe your device or emulator checks separately. The Java suite does not exercise notification permissions, SQLite or the UI.
5. Open a focused pull request with the previous behavior, expected result and checks performed. Review the diff for private data, signing files and generated artifacts.

Reports in English or Bahasa Indonesia are welcome.

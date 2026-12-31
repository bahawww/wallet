<div align="center">

<a href="https://github.com/bahawww/wallet/releases/latest"><img src="docs/images/hero.png" width="100%" alt="Wallet 3.0. Your money, on your phone. No account, no ads, no tracking."></a>

<br>

[![Release](https://img.shields.io/github/v/release/bahawww/wallet?label=release&color=111111)](https://github.com/bahawww/wallet/releases/latest) [![Android 9+](https://img.shields.io/badge/Android-9%2B-111111)](#install) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-111111)](LICENSE)

# A money tracker you will enjoy opening

Your accounts are cards in a wallet. Your budgets are envelopes. Your savings fill a jar.

### [Download Wallet for Android](https://github.com/bahawww/wallet/releases/latest)

Free and open source. About 11 MB. Android 9 or newer.

</div>

<br>

## See it, don't calculate it

<table>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/images/home.png" width="260" alt="Home, with account cards in a leather wallet"><br><br><b>One wallet.</b> Every account and what you have left, on one screen.<br><br></td>
    <td width="50%" align="center" valign="top"><img src="docs/images/insight.png" width="260" alt="Spending by category as stacks of coins"><br><br><b>Where it went.</b> The taller the stack, the more you spent.<br><br></td>
  </tr>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/images/subscriptions.png" width="260" alt="Subscriptions on a calendar"><br><br><b>What is next.</b> Bills and subscriptions on the day they are due.<br><br></td>
    <td width="50%" align="center" valign="top"><img src="docs/images/budgets.png" width="260" alt="Budgets as envelopes with money"><br><br><b>What is left.</b> An envelope for each budget. You see when one is over.<br><br></td>
  </tr>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/images/goals.png" width="260" alt="Savings goals as jars with coins"><br><br><b>Goals.</b> Put money in the jar and watch it fill.<br><br></td>
    <td width="50%" align="center" valign="top"><img src="docs/images/debts.png" width="260" alt="Debts as tickets"><br><br><b>Debts.</b> Who owes you, whom you owe, and each payment.<br><br></td>
  </tr>
  <tr>
    <td width="50%" align="center" valign="top"><img src="docs/images/trends.png" width="260" alt="Spending per day on a chart"><br><br><b>Trends.</b> Hold the chart and slide to read any day.<br><br></td>
    <td width="50%" align="center" valign="top"><img src="docs/images/accounts.png" width="260" alt="Accounts as a stack of cards"><br><br><b>Accounts.</b> Banks, e-wallets and cash, in any currency.<br><br></td>
  </tr>
</table>

## Private by design

- **No account.** Open the app and start.
- **No ads and no tracking.**
- **Your data stays on your phone.** Wallet goes online only to download exchange rates.
- **App lock** with a PIN and your fingerprint.
- **Hide your amounts** when someone is looking.

<img src="docs/images/dark.png" width="100%" alt="Wallet in pure black dark mode">

## Everything else you need

| | |
|---|---|
| **Fast entry** | Keypad with a calculator, templates, and home screen widgets |
| **Organize** | Categories, tags, notes, search and filters |
| **Transfers** | Between accounts and currencies, with admin fees |
| **Reminders** | For bills that are due and budgets that run out |
| **Reports** | A receipt of your month, exported as PDF or CSV |
| **Backup** | One ZIP file, by hand or automatically every day or week |
| **Import** | CSV files from other money apps |
| **Tablets** | Two panes side by side on wide screens |
| **Languages** | English and Indonesian |

## Install

1. On your phone, open the [latest release](https://github.com/bahawww/wallet/releases/latest) and download the `.apk` file.
2. Open the file. If Android asks, allow your browser to install apps.

**Updating?** Install the new APK over the old one. Your data stays in place.

**Coming from Ivy Wallet?** Wallet installs as a separate app. Export a ZIP backup in Ivy Wallet, then choose **Restore backup** on the first screen of Wallet.

If you like Wallet, a star helps other people find it. Found a problem? [Tell me about it](https://github.com/bahawww/wallet/issues/new/choose).

## Build it yourself

You need JDK 21 and the Android SDK.

```bash
git clone https://github.com/bahawww/wallet.git
cd wallet
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

Wallet is written in Kotlin with Jetpack Compose, Room, Hilt and Ktor, and draws its interface with its own design kit. The [developer guidelines](docs/Guidelines.md) explain the architecture. Pull requests are welcome, start with [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Wallet is free software under the [GNU GPL v3.0](LICENSE). It is based on [Ivy Wallet](https://github.com/Ivy-Apps/ivy-wallet) by Ivy Apps and its contributors, and is not affiliated with them. Fonts and icons have their own licenses in [docs/licenses](docs/licenses).

The pictures on this page are design previews with sample data in Indonesian. Bank and service names and logos belong to their owners, who are not affiliated with Wallet.

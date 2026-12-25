<div align="center">

<img src="docs/images/logo.svg" width="96" alt="Wallet logo">

# Wallet

A private, offline-first money tracker for Android.

[![Release](https://img.shields.io/github/v/release/bahawww/wallet?label=release&color=004FCF)](https://github.com/bahawww/wallet/releases/latest) [![Android 9+](https://img.shields.io/badge/Android-9%2B-004FCF)](#install) [![License: GPL-3.0](https://img.shields.io/badge/license-GPL--3.0-004FCF)](LICENSE)

**[Download the latest APK](https://github.com/bahawww/wallet/releases/latest)**

</div>

<p align="center">
  <img src="docs/images/home.png" width="24%" alt="Home screen with total balance, income and expenses">
  <img src="docs/images/accounts.png" width="24%" alt="Accounts screen">
  <img src="docs/images/expenses.png" width="24%" alt="Expenses by category">
  <img src="docs/images/home-dark.png" width="24%" alt="Home screen in dark mode">
</p>

Wallet shows how much you have, where it went and what is still due. You enter transactions yourself. There is no account to create, no ads and no tracking, and your data stays on your phone.

## Features

- **Accounts in any currency**, with one total in your main currency
- **Income, expenses and transfers**, with admin fees, organized with categories and tags
- **Templates** that record a frequent entry with one tap, in the app or from a widget
- **Planned payments** for rent, subscriptions and salary
- **Budgets** per month or per week, for all spending or for the categories you choose. What is left can carry over to the next period
- **Reminders** for bills due today or tomorrow, and alerts when a budget is almost used up or exceeded
- **Savings goals** linked to an account, with what to put aside each month
- **Loans**, both lent and borrowed, with a record of each payment
- **Reports and charts**, with filters, CSV export and a comparison with the month before
- **Trends** of your income, expenses and total balance, month by month
- **Home screen widgets** for your balance and for quick entry
- **App lock** with your fingerprint, face or screen lock
- **Backup and restore** as a ZIP file, and CSV import from other money apps
- **Automatic backup**, daily or weekly, to a folder you choose
- **Light, dark and pure black themes**
- **English and Indonesian**, plus 15 partly translated languages

Wallet goes online only to download exchange rates.

## Install

1. Open the [latest release](https://github.com/bahawww/wallet/releases/latest) on your phone and download the `.apk` file.
2. Open the file. If Android asks, allow your browser to install apps.

To update, install the newer APK over the old one. Your data stays in place.

**Moving from Ivy Wallet?** Wallet installs as a separate app. Export a ZIP backup in Ivy Wallet, then import it in Wallet from **More > Import data**.

## Build

You need JDK 21 and the Android SDK.

```bash
git clone https://github.com/bahawww/wallet.git
cd wallet
./gradlew assembleDebug
```

The APK is written to `app/build/outputs/apk/debug/`.

Wallet is written in Kotlin with Jetpack Compose, Material 3 Expressive, Room, Hilt and Ktor. The [developer guidelines](docs/Guidelines.md) explain the architecture.

## Contributing

Bug reports and pull requests are welcome. Start with [CONTRIBUTING.md](CONTRIBUTING.md).

## License

Wallet is free software under the [GNU GPL v3.0](LICENSE). It is based on [Ivy Wallet](https://github.com/Ivy-Apps/ivy-wallet) by Ivy Apps and its contributors, and is not affiliated with them. The Google Sans Flex font is licensed under the [SIL Open Font License](docs/licenses/GoogleSansFlex-OFL.txt). The icons are [Phosphor Icons](https://phosphoricons.com), licensed under the [MIT License](docs/licenses/Phosphor-Icons-MIT.txt).

# Contributing to Wallet

Bug reports, ideas and pull requests are welcome.

## Report a bug or request a feature

Search the [existing issues](https://github.com/bahawww/wallet/issues) first. If nothing matches, [open a new one](https://github.com/bahawww/wallet/issues/new/choose) and fill in the template.

## Send a pull request

1. For anything larger than a small fix, open an issue first so we can agree on the approach.
2. Fork the repository and create a branch from `main`.
3. Read the [developer guidelines](docs/Guidelines.md). If you change the UI, use the colors, type and components of `com.ivy.ui.kit`. Screens do not use Material components.
4. Keep the change focused. One pull request solves one problem.
5. Run the checks:

   ```bash
   ./gradlew assembleDebug testDebugUnitTest detekt
   ```

6. Test the change on a device or an emulator.
7. Open a pull request to `main` and fill in the template. Add before and after screenshots for UI changes.

If a check fails on your pull request, see [CI troubleshooting](docs/CI-Troubleshooting.md).

## License

By contributing, you agree that your work is released under the [GPL-3.0 license](LICENSE).

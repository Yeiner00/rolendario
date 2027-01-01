<p align="center"><a href="README.md">Español</a> · <strong>English</strong></p>

<p align="center">
  <img src="docs/images/rolendario-icon.svg" alt="Rolendario icon" width="112" height="112">
</p>

<h1 align="center">Rolendario</h1>

<p align="center">
  <strong>Your shifts at a glance.</strong><br>
  See your workdays and days off on Android. Pick a rotation like two days, two nights and four days off, or build your own.
</p>

<p align="center">
  <a href="https://github.com/Yeiner00/rolendario/actions/workflows/android.yml"><img src="https://github.com/Yeiner00/rolendario/actions/workflows/android.yml/badge.svg?branch=main" alt="Build status"></a>
  <img src="https://img.shields.io/badge/Android-7.0%2B-3DDC84?logo=android&logoColor=white" alt="Android 7.0 or later">
  <img src="https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7F52FF?logo=kotlin&logoColor=white" alt="Kotlin and Jetpack Compose">
  <a href="LICENSE"><img src="https://img.shields.io/badge/license-MIT-blue" alt="MIT license"></a>
</p>

<p align="center">
  <a href="https://play.google.com/store/apps/details?id=io.github.yeiner00.rolendario"><img src="https://play.google.com/intl/en_us/badges/static/images/badges/en_badge_web_generic.png" width="196" alt="Get it on Google Play"></a>
</p>

<p align="center">
  <a href="https://yeiner00.github.io/rolendario/en/">Website</a> ·
  <a href="#getting-started">Getting started</a> ·
  <a href="CHANGELOG.md">Changelog</a> ·
  <a href="https://yeiner00.github.io/rolendario/privacy.html">Privacy</a> ·
  <a href="https://github.com/Yeiner00/rolendario/issues/new/choose">Report an issue</a>
</p>

Works offline. No account or ads. Available in English and Spanish.

<p align="center">
  <img src="play-store/promocionales/en-US/screenshot-1-month-and-day.png" width="32%" alt="Month and selected day">
  <img src="play-store/promocionales/en-US/screenshot-3-rotation.png" width="32%" alt="Shift rotation">
  <img src="play-store/promocionales/en-US/screenshot-6-logbook.png" width="32%" alt="Logbook">
</p>

## What's new in [2.2](https://github.com/Yeiner00/rolendario/releases/tag/v2.2)

Swipe the day card to change dates, set hours for each shift and choose from 31 icons and 10 colors for your marks. The logbook shows a monthly view and the next seven days.

## Features

- **Rotations.** View shifts by week or month. Set the name, color and hours for each shift. Start a new rotation on a specific date to keep your previous schedule.
- **Notes and marks.** Add overtime, training or on-call duty without changing your rotation. Set multiple reminders, move an entry to another date or repeat a note annually.
- **Logbook.** Search your entries by month and filter by type.
- **Holidays and paydays.** Choose from 20 countries, including the United States. Set weekly, biweekly, twice-monthly or monthly paydays. You can move paydays to the previous business day. Costa Rican government pay dates are also available.
- **Accessibility.** Choose from three light and three dark themes. Rolendario supports TalkBack.

## Getting started

1. Open **More options** and select your rotation.
2. Pick a preset or add blocks of shifts and days off.
3. Select today's position in the cycle. If your schedule has changed, choose a start date to preserve earlier shifts.
4. Check the preview and save. Select a day and tap **+** to add a note or mark.

Reminders may arrive late if Android restricts exact alarms. Entry details are hidden on the lock screen.

> [!IMPORTANT]
> **Upgrading from the 1.1 APK?** Google Play installs a separate app. Keep the old app and its data until you have copied and verified your rotation and notes in the new app.

## Privacy

Rolendario stores your data locally and does not request Internet access. Android may back up or transfer your data depending on your settings. See the [privacy policy](https://yeiner00.github.io/rolendario/privacy.html).

## Development

Built with Kotlin, Jetpack Compose and Room. Use JDK 21 and Android SDK 37.1.

```sh
./gradlew :app:assembleDebug :app:testDebugUnitTest :app:lintDebug
```

On Windows, use `.\gradlew.bat` instead of `./gradlew`. See the [technical guide](docs/development.md).

## Contributing

For vulnerabilities, use the [private security reporting channel](SECURITY.md#reporting-a-vulnerability).

[Report a bug or suggest a feature](https://github.com/Yeiner00/rolendario/issues/new/choose). Please use fictional examples and remove personal information from screenshots. Read the [contribution guide](CONTRIBUTING.md) before opening a pull request.

## Sources and license

Rolendario is independent and does not represent any government. Costa Rican government pay dates come from the National Treasury. Holidays come from [python-holidays](https://github.com/vacanza/holidays). Check official sources to confirm dates.

The code is available under the [MIT license](LICENSE). [Material Symbols](docs/material-symbols.md) have a separate license.

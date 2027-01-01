# Rolendario developer guide

[Back to README](../README.en.md) · [Español](desarrollo.md)

Rolendario is an offline Android app built with Kotlin, Jetpack Compose and Room. You can build and run it without an account, a backend or API keys.

## Build

Open the project in Android Studio and sync Gradle. Install Android SDK 37.1 and use JetBrains JDK 21 for the Gradle daemon. Source compatibility is Java 17. The minimum device version is Android 7.0 (API 24). See [the version catalog](../gradle/libs.versions.toml) for plugins and libraries.

Run these commands in PowerShell at the repository root. On Linux or macOS, use `./gradlew` in place of `.\gradlew.bat`.

```powershell
$env:JAVA_HOME = "C:\Program Files\Android\Android Studio\jbr"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
.\gradlew.bat :app:assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/app-debug.apk`.

For a local R8-optimized build, connect a test device with USB debugging enabled and run the following commands.

```powershell
.\gradlew.bat :app:assemblePerformance
adb install -r app/build/outputs/apk/performance/app-performance.apk
```

The `performance` variant uses your local debug signing key. An update signed with the same key retains app data. Production builds use `KEYSTORE_PATH`, `STORE_PASSWORD` and `KEY_PASSWORD` with the `upload` alias. Keep signing keys and passwords outside the repository.

## Verify changes

```powershell
.\scripts\Validate-Project.ps1 -Offline -IncludePerformance
```

The script runs the full suite, checks compilation and lint, and builds the debug APK and both performance APKs. Reports go to `.build-outputs/`. The script leaves the device untouched. Omit `-Offline` if your dependency cache is incomplete.

To run individual checks, use the corresponding Gradle tasks.

```powershell
.\gradlew.bat :app:testDebugUnitTest
.\gradlew.bat :app:compileDebugKotlin
.\gradlew.bat :app:lintDebug
```

The [Android workflow](../.github/workflows/android.yml) builds the app and runs unit tests and lint on pushes and pull requests. Download the `informes` artifact from the workflow run to inspect the reports.

Tests cover persistence, database schemas, shifts, notes, reminders and UI regressions. When changing a Room entity, increment the database version, export the schema and test a migration that preserves existing data.

## Publish a GitHub release

1. Update `versionName` and `versionCode` in `app/build.gradle.kts`. Add a section such as `## 2.3` at the top of [CHANGELOG.md](../CHANGELOG.md). Use third-level headings for Spanish and English notes.
2. Preview the notes with `python scripts/release_notes.py v2.3`. Replace 2.3 with the actual version throughout. Commit and push your changes to `main`.
3. At the intended release commit, create the tag with `git tag -a v2.3 -m "Rolendario 2.3"` and push just that tag with `git push origin v2.3`.

For stable tags matching `vX.Y` or `vX.Y.Z`, Android CI publishes the notes after the build, tests and lint pass. A version mismatch or a missing, empty or duplicate entry stops publication. Existing releases are preserved. Signed binaries and Google Play distribution are handled separately.

## Add a year of Costa Rican government pay dates

In [PayDayConfig.kt](../app/src/main/java/io/github/yeiner00/rolendario/utils/PayDayConfig.kt), copy the last `payYear(...)` block and update the year. Enter the Treasury's published dates using `quincenas(MES, primera, segunda)` for each month and `pay(...)` for the school salary and annual bonus. `PayDayConfigTest` checks for missing half-month payments, duplicate dates and dates outside the year.

## Refresh public holidays

Regenerate [HolidayTables.kt](../app/src/main/java/io/github/yeiner00/rolendario/utils/HolidayTables.kt) alongside pay dates each year to include new or rescheduled holidays. The generator uses [python-holidays](https://github.com/vacanza/holidays) under the MIT license.

```powershell
python -m venv .venv-holidays
.venv-holidays\Scripts\python -m pip install -r scripts/holidays-requirements.txt
.venv-holidays\Scripts\python scripts/generate_holidays.py
```

To upgrade the library, edit `scripts/holidays-requirements.txt`. Review the generated diff before publishing. `HolidaysTest` compares Costa Rican dates with the app's previous calculation. The generator copies the library license to `assets/licenses/holidays.txt`.

## Measure calendar gestures on a device

Replace `<adb-serial>` with the device identifier from `adb devices`.

```powershell
.\gradlew.bat :app:assemblePerformance :app:assemblePerformanceAndroidTest -PdeviceTestBuildType=performance
adb install -r app/build/outputs/apk/performance/app-performance.apk
adb install -r app/build/outputs/apk/androidTest/performance/app-performance-androidTest.apk
.\scripts\Measure-CalendarGestures.ps1 -Serial <adb-serial>
```

Keep the phone unlocked and avoid touching it during measurement. A successful run ends with `Verified gestures completed` and `INSTRUMENTATION_CODE: -1`. Use `scripts/Validate-CalendarTrace.ps1` and the SQL queries in `scripts/` to analyze FrameTimeline on API 31 and later. Compare equivalent device runs before claiming an FPS improvement.

Keep traces, logs, APKs, assistant reports and signing keys out of version control. After stopping Gradle you can regenerate local outputs in `.build-outputs/`, `.gradle/`, `.kotlin/`, `build/` and `app/build/`.

## Project structure and assets

| Path | Contents |
| --- | --- |
| `app/src/main/` | Application code, resources, permissions and symbol license |
| `app/src/test/` | Unit tests and Robolectric UI tests |
| `app/src/sharedTest/`, `app/src/androidTestPerformance/` | Gesture measurement |
| `app/schemas/` | Exported Room schemas by version |
| `gradle/`, `gradlew`, `gradlew.bat` | Build versions and Gradle wrapper |
| `scripts/` | Validation, measurement, release notes and icon maintenance |
| `docs/` | GitHub Pages site published from `main` |

Keep `docs/index.html` and `docs/en/index.html` in sync when editing the website. They share resources under `docs/web/`.

The app bundles [local interface icons](material-symbols.md). With Node and `sharp` installed, run `node scripts/regenerate-launcher-icons.cjs --check` to verify the ten WebP launcher icons against their VectorDrawable sources. Omit `--check` to regenerate them. Set `ROLENDARIO_SHARP_MODULE` to point to an existing installation of `sharp`.

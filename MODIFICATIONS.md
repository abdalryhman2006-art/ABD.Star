# Modifications for ABD.Star

ABD.Star is a fork of [AbsentMotion](https://github.com/Comett1225/AbsentMotion) at commit `c3db3aa8`
(version 6.0.0), Apache License 2.0. This file lists every file changed on 2026-12-28 for the ABD.Star
rebrand, as Apache-2.0 section 4 requires. Each modified file also carries a top-level
"Modified for ABD.Star" notice.

## Build, version, manifest

| File | Change |
| --- | --- |
| `android/build.gradle.kts` | `applicationId` is now `com.abd.star` (and `com.abd.star.test` / `com.abd.star.tester`); the visible app label is ABD.Star. Namespace, Kotlin package, CMake path, flavours, SDK levels and NDK stay as upstream. |
| `version.properties` | versionName 1.0.0, versionCode 1. |
| `android/src/main/AndroidManifest.xml` | Removed `REQUEST_INSTALL_PACKAGES` and `UPDATE_PACKAGES_WITHOUT_USER_ACTION`, the `UpdateReceiver` and `UpdatedReceiver` receivers, and the `UpdateService` service. Everything else, including the FileProvider authority `${applicationId}.files` and the Alight import deep links, is unchanged. |
| `.gitmodules` | `third_party/FFamp` uses the absolute URL `https://github.com/Comett1225/FFamp.git`, because the relative `../FFamp.git` would resolve to a repository that does not exist under a fork. The pinned commit is unchanged. |
| `.github/workflows/build.yml` | New `all_abis` dispatch input gates the compat and x86_64 jobs (they were starting on every dispatch); the foss job now builds and uploads a debug-signed APK that installs on a phone, before the release build. |
| `fastlane/metadata/android/en-US/changelogs/1.txt` | New: changelog for versionCode 1, which `tools/check.sh` requires. |
| `CHANGELOG.md` | New `## [1.0.0]` section. |

## Updater removal

Deleted: `android/src/main/kotlin/app/absentmotion/ui/home/Updater.kt`, `UpdateVerify.kt`, `UpdateDialog.kt`,
`UpdateService.kt`, `UpdatedReceiver.kt`, and the tests `UpdateDownloadTest.kt`, `UpdateVerifyTest.kt`.

`shared/kotlin/app/absentmotion/ui/home/UpdateCheck.kt` keeps the release parsing and version helpers
(`parseRelease`, `isNewer`, `Version`, `outdatedHint`, `OutdatedHint`) because export dialogs and tests use them;
the `Updates` object that drove the checks is removed. `UpdateSource.kt` and `TrustedHttp` are untouched: community
effects, effect-pack updates, Alight link previews and project links still use them.

Call sites removed: `MainActivity.kt` (imports, `checkForUpdate`, `Updater.calm`/`atLaunch`, the auto-check effect,
the update dialogs, `Updates.hush`, the `UpdateService.OpenUpdate` intent handling, `Updater.resumed`, the
`UPDATED_NOTIFICATION_ID` cancel), `SettingsDrawer.kt` (check-now pill and auto-check toggle, the `UpdateSettings`
rows), `SettingsPage.kt` (check-now button, the Advanced auto-check row), `Exporter.kt` (uses `versionName` directly).

**Not touched:** `pc/src/standins/` (the desktop stand-ins) still reference the removed updater classes. The `pc`
source set is not part of `:app`, which is the only module in `settings.gradle.kts`, so the Android build is
unaffected; a desktop build would need the same removal.

## Branding

| File | Change |
| --- | --- |
| `shared/res/values*/strings.xml` (31 files) | The brand word inside string values is ABD.Star (2,400 occurrences). Resource names, format specifiers and the two resource names containing the upstream word are untouched. |
| `shared/kotlin/app/absentmotion/ui/home/AboutScreen.kt` | The hardcoded title text says ABD.Star. |
| `shared/kotlin/app/absentmotion/ui/home/SettingsDrawer.kt`, `SettingsPage.kt` | The app card title says ABD.Star. |
| `android/src/main/res/drawable/ic_launcher_background.xml`, `ic_launcher_foreground.xml`, `ic_notification.xml` | New ABD.Star icon: a pink star (`#E6007E`) on near-black (`#0B0D12`); the notification icon is the same star in white. |

## Notices

| File | Change |
| --- | --- |
| `NOTICE` | The upstream credit is kept exactly as it was; an ABD.Star block is added below it. |
| `tools/gen_licenses.py` | The licences page title and introduction name ABD.Star and say it is a fork. |
| `shared/assets/licenses.txt` | Regenerated with `python3 tools/gen_licenses.py`. |
| `tools/comment_check.py` | The files carrying the change notice are excluded from the no-comments rule, and so are the `values*` string files. |

## What is deliberately not changed

The internal project tag `am="app.absentmotion"`, the Kotlin package, JNI signatures, C++ namespaces, shader keys,
serialized project tags, the CMake build, `minSdk`/`targetSdk`/`compileSdk`, the NDK and CMake versions, and the
Alight import deep links. Existing scenes and every import path keep working.

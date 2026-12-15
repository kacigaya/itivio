# Contributing

Use the [issue tracker](https://github.com/kacigaya/itivio/issues) for bugs and
feature requests. Use [SECURITY.md](SECURITY.md) for security problems.
Do not put private locations, journeys, credentials, or signing keys in issues,
logs, screenshots, or test fixtures.

## Set up

1. Install JDK 21 and the Android SDK for compile SDK 37.
2. Clone the repository with its submodule: `git clone --recursive https://github.com/kacigaya/itivio.git`.
3. Set `sdk.dir` in an untracked `local.properties` file and copy it into `kit/`, or set `ANDROID_HOME`.
4. Read [architecture](docs/architecture.md), [design](docs/design.md), and [quality checks](docs/quality.md).
5. Run `./gradlew :app:assembleDebug`.

Use the Gradle wrapper (`./gradlew`). `gradle/wrapper/gradle-wrapper.properties`
sets the Gradle version. `gradle/libs.versions.toml` sets the AGP, Kotlin, and
library versions. AGP uses built-in Kotlin. See [Maintainer host](#maintainer-host)
for notes about the maintainer's development host and test device.

Before a build that sends Transitous requests, set `itivio.contact` to your own
contact address or project URL. See the [README](README.md#transitous-contact).
Never use another person's contact details for a fork.

## Make a change

1. Keep the change focused. Discuss large features and production dependencies in an issue first.
2. Keep UI code dependent on domain types. Do not import data types into UI code.
3. Keep requests in the shared clients. Do not log URLs, coordinates, or journeys.
4. Put user text in `res/values/strings.xml` and add its French text in `res/values-fr/strings.xml`.
5. Add focused tests for changed behavior. Use local fixtures, not live transport or address APIs.
6. Update the README, relevant docs, and the Unreleased changelog entry when behavior changes.

Room schema changes need a database version increase, a migration, and exported
schemas in `app/schemas/`. Journey options and app settings share one DataStore
instance. Keep location access optional and stored data on the device.

## Verify and submit

1. Run `./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug`.
2. Inspect reports in `app/build/reports/` and screenshot differences in `app/build/outputs/roborazzi/`.
3. Follow [quality checks](docs/quality.md) for intentional screenshot updates and manual TalkBack tests.
4. Open a pull request with the problem, the resulting behavior, and the checks you ran.
5. State any checks you could not run and why.

Do not update screenshot references to hide a failure. Do not commit
`local.properties`, signing keys, passwords, or unrelated changes.

Contributions use the project's [GPL-3.0-or-later license](LICENSE).
Keep the license notices for bundled fonts and icons.

## Maintainer host

These notes describe the maintainer's development host and Docker Android test
device. Other hosts can differ.

### Development host

- Verified local Java runtime: OpenJDK 21.0.13.1 on aarch64 Linux (2026-11-21).
- Android SDK: `/home/ubuntu/android-sdk` (in `local.properties`, not committed).
- Host is aarch64 Linux. `~/.gradle/gradle.properties` overrides aapt2 with a native arm64 build.
- Disk space on this host is low. Do not add large dependencies without need.
- The local copy of the release keystore and its password file are outside the repository, in `~/.config/itivio/` on the development host.
- The website build is verified locally on Node 26.13.1.

### Docker Android accessibility checks

- Container: `android` (renamed from velin-android on 2026-11-29), image `android:hardened` (committed redroid 15.0.0_64only-latest layer with installed apps), Android 15 (SDK 35), arm64. Use `sudo -n docker` on this host. Do not restart the container for an app check. Restart policy is `no`: run `sudo docker start android` after a reboot. Its `/data` lives in the container layer, not a volume. Host firewall rules in `/etc/ufw/before.rules` allow connections to 127.0.0.1:5555 only from root and ubuntu.
- ADB target: `127.0.0.1:5555`. Confirm the connected targets with `adb devices -l`. This host also listed the Android 15 redroid device as `emulator-5554` during the walking checks.
- For the walking smoke, use a separate debug application ID to keep the installed release data. On Android 15 redroid, MapLibre subscribed to the `fused` provider. The shell accepted its test override after `cmd appops set --uid com.android.shell android:mock_location allow`. Remove the override and restore the earlier app-op values after the test.
- Screen recordings use `adb shell screenrecord`. The test display runs at 15 Hz with ANGLE and SwiftShader. A 720×1600 display override at 280 dpi preserves the default 1080×2400 layout at 420 dpi. Restore display and navigation settings after recording.
- TalkBack test package: `com.android.talkback`, service `com.google.android.marvin.talkback.TalkBackService`. It is a local 16.2 source build without native Braille support. Speech engine: `com.reecedunn.espeak` 1.52.0.
- Save and restore font scale, accessibility services, and the default speech engine. Leave installed test tools available. See `docs/quality.md` for coverage and limits.
- Ordinary `adb input` events bypass TalkBack navigation. Use a real input device or a virtual Linux keyboard exposed to the container. Send accessibility actions only when the node lists them.

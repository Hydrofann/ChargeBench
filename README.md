<img width="1644" height="3840" alt="Screenshot_20261226-151532" src="https://github.com/user-attachments/assets/21d37514-5d12-4503-b7f4-2d383866da7c" />
<img width="1644" height="3840" alt="Screenshot_20261226-151535" src="https://github.com/user-attachments/assets/d0034eaf-f7ab-4a5a-993f-38ee1c0a4043" />
<img width="1644" height="3840" alt="Screenshot_20261226-151537" src="https://github.com/user-attachments/assets/9655db42-a1a8-4cee-ba13-4e6fde0c07f4" />
# ChargeBench

An offline Android battery dashboard and session recorder. Built with Kotlin and Jetpack Compose for Android 8.0 (API 26) and later. The app uses Android's battery APIs, a Compose Canvas chart and app-private SQLite. It has no network permission, tracking, ads, cloud account, chart SDK or storage permission.

## Get a debug APK from GitHub

1. Push the **contents** of this directory to a GitHub repository. The repository root should contain `.github/workflows/build-apk.yml`, `gradlew`, `gradle/wrapper/gradle-wrapper.jar` and `app/`. Include the hidden `.github` directory.
2. In **Actions → Build ChargeBench APK**, open the run triggered by the push. The workflow also runs on pull requests and can be started with **Run workflow** on the default branch.
3. Once the tests and build pass, download **ChargeBench-debug** under **Artifacts**. Extract `app-debug.apk` and open it on the Android device. Android may ask you to allow your browser or file manager to install apps.

The hosted runner installs JDK 17, uses the Android SDK and runs the checked-in Gradle wrapper. No local Android Studio, SDK, signing key or repository secrets are needed. Building downloads tools and dependencies. The installed app works offline.

Debug builds are for testing. A clean CI runner can generate a different debug signing certificate on each run. If Android rejects an update because the signatures differ, **export sessions before uninstalling**. Uninstalling clears the app's database. Use a consistent private signing key for distribution.

## Run a benchmark

- **Dashboard** shows signed net battery power, battery level, status, source, voltage, current, temperature and charge counter. Choose **1m** or **5m** to change the chart window. Blank chart space indicates missing history, a pause or unavailable readings.
- Tap **Start session** while the app is visible. Android 13+ asks about notifications on the first run. Allow them to use **Stop & save** from the notification. If declined, recording still works and can be stopped in the app.
- For a drain test, unplug the device. Leave the display on for one interval, turn it off for another and then tap **Stop & save**. The screen does not need to stay on. A recording continues when the app is backgrounded. With no session active, polling stops when the app is no longer visible.
- **Sessions** lists saved runs. Tap a row to see its **Listing Card**, or tap **Compare**, pick two sessions and compare their durations, net power, temperature extremes and drain rates. **Listing Card** from the dashboard opens the latest saved run.
- **Export CSV** writes a saved session through the system document picker. Choose a local folder such as Downloads to keep the file on the device. Long exports run on a separate thread. To remove a recording, open its card and confirm **Delete session**. Already exported files are unaffected.

## How to read the numbers

| Quantity | Method |
| --- | --- |
| Current | Android's signed instantaneous battery current in µA divided by 1,000 for mA. Positive is inward and negative is outward. |
| Power | `voltage_mV × current_µA / 1,000,000,000` in watts. This is net battery power. Charger input and power used by the phone can differ. |
| Temperature | Android's tenths of a degree divided by 10. Min and max use available readings only. |
| Screen state | Interactive and non-interactive intervals from PowerManager and screen broadcasts. Ambient display generally counts as screen off. |
| Percentage drain | Sum of battery percentage-point decreases divided by hours with valid level data, separately for screen on and off. |
| Charge drain | Sum of decreases in remaining charge (µAh) divided by 1,000 and then by hours with valid charge data. If either counter reading is missing, the app integrates signed current over short intervals and marks the rate with ≈. |
| Average watts | Time-weighted trapezoidal mean of signed power using monotonic elapsed time. When no adjacent valid pair exists, the mean of available individual readings is used. |

Both drain rates require unplugged, non-charging readings at both ends of the interval. A charging-only session can have useful power and temperature data with no drain rates. Screen durations include time plugged in. A positive drain means loss, and a negative rate means the gauge reported a net gain. Small changes can reflect rounding or gauge recalibration.

A one-second timer reads the battery properties and latest sticky battery broadcast. Screen and plug changes add boundary readings. Android controls the underlying sensor refresh rate. Vendors can omit sensors, report reversed signs, or reuse stale readings. A dash indicates missing data. Short tests can report zero percentage drain until a whole battery percentage point changes. Power averaging and current integration skip gaps over five seconds. Counter and percentage differences can still span a gap when endpoints are available.

**Measurement overhead** — A foreground service with a partial CPU wake lock helps maintain screen-off sampling. This adds drain and can prevent ordinary deep sleep. Compare runs made with the same settings. Android power restrictions or process termination can interrupt sampling. The database checkpoints the initial sample and every ten additional samples, then flushes on stop. After a process loss, the last committed checkpoint appears as interrupted. No recording is automatically restarted.

## CSV format and storage

The UTF-8 file contains one row per measurement, with UTC timestamps, session-relative elapsed milliseconds, a screen flag, raw sensor data in the named units, plug type and status. Session ID, model, time, duration, signed average power, temperature extrema and both sets of screen statistics repeat on each row. This keeps a filtered CSV self-contained. The `on_estimated` and `off_estimated` flags identify current-derived estimates. Missing values are empty. Numbers use a decimal point regardless of phone locale.

SQLite checkpoints store samples and summaries together in one transaction. The live chart retains only a bounded five-minute history. The full session is read through a cursor at export. Android backup is disabled. An exported CSV includes the device model and timestamps, so check it before sharing.

## Optional command-line build

With JDK 17, Android platform 36 and SDK Build Tools 35.0.0 installed, set `ANDROID_HOME` to your SDK path. Run the following from the project root.

```sh
./gradlew :app:testDebugUnitTest :app:assembleDebug
```

On Windows use `.\gradlew.bat :app:testDebugUnitTest :app:assembleDebug`. The APK is created at `app/build/outputs/apk/debug/app-debug.apk`. Run `:app:lintDebug` for Android lint. The release build enables resource and code shrinking and requires signing before installation.

# CoverageTest

Example Android app demonstrating how to integrate and use the **GIGA Coverage** library (`GIGA-coverage-release.aar`). The library collects network coverage measurements (location, signal strength, cell info, speed tests) and sends them to a remote API.

The full library source code, documentation, and a working example app can be found at [Barcelona-Tech-Center-ITU/CoverageLibrary](https://github.com/Barcelona-Tech-Center-ITU/CoverageLibrary).

## Prerequisites

- Android Studio Ladybug or later
- Android SDK with `compileSdk 36` and `minSdk 24`
- A physical device with a SIM card (recommended — emulators lack cellular data)
- Device location services enabled

## Project Setup

### 1. Add the AAR

Place `GIGA-coverage-release.aar` inside the `app/libs/` directory.

### 2. Declare the dependency

In `app/build.gradle.kts`, add the AAR and its required transitive dependencies:

```kotlin
dependencies {
    implementation(files("libs/GIGA-coverage-release.aar"))

    // Required transitive dependencies
    implementation("com.squareup.okhttp3:okhttp:4.11.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    annotationProcessor("androidx.room:room-compiler:2.6.1")
    implementation("androidx.core:core-ktx:1.15.0")
}
```

### 3. Configure permissions

Add the following permissions to `AndroidManifest.xml`:

```xml
<uses-permission android:name="android.permission.ACCESS_FINE_LOCATION" />
<uses-permission android:name="android.permission.ACCESS_COARSE_LOCATION" />
<uses-permission android:name="android.permission.READ_PHONE_STATE" />
<uses-permission android:name="android.permission.INTERNET" />
<uses-permission android:name="android.permission.ACCESS_NETWORK_STATE" />
```

If the API endpoint uses plain HTTP (not HTTPS), also add `android:usesCleartextTraffic="true"` to the `<application>` tag:

```xml
<application
    android:usesCleartextTraffic="true"
    ... >
```

### 4. Request runtime permissions

`ACCESS_FINE_LOCATION` and `READ_PHONE_STATE` are dangerous permissions and must be requested at runtime (Android 6.0+):

```kotlin
private val permissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.READ_PHONE_STATE
)

private fun checkPermissions(): Boolean {
    return permissions.all {
        ContextCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
    }
}
```

## Library Usage

### Configure the library

Call `GigaCoverageConfig.configure` before creating a `GatherAndSendData` instance:

```kotlin
GigaCoverageConfig.configure {
    baseUrl = "http://your-api-endpoint.example.com"
    imageUrl = "https://example.com/test-image.jpg" // Optional — used for download speed test
}
```

| Parameter  | Required | Description                                      |
|------------|----------|--------------------------------------------------|
| `baseUrl`  | Yes      | API endpoint that receives coverage measurements  |
| `imageUrl` | No       | URL of an image used for download speed testing    |

### Create the data gatherer

```kotlin
val dataGatherer = GatherAndSendData(context)
```

### Run a measurement

`processAndSendData()` is a **suspend function** — call it from a coroutine on a background dispatcher:

```kotlin
CoroutineScope(Dispatchers.IO).launch {
    try {
        dataGatherer.processAndSendData()
        withContext(Dispatchers.Main) {
            Toast.makeText(context, "Measurement completed", Toast.LENGTH_SHORT).show()
        }
    } catch (e: Exception) {
        Log.e("Coverage", "Measurement failed", e)
    }
}
```

### Full activity example

See [`MainActivity.kt`](app/src/main/java/com/example/coveragetest/MainActivity.kt) for a complete working example that ties together configuration, permission handling, and measurement execution.

## Collected Data

The library gathers and sends the following fields to the API:

| Field                  | Type    | Description                          |
|------------------------|---------|--------------------------------------|
| `latitude`             | Float   | GPS latitude                         |
| `longitude`            | Float   | GPS longitude                        |
| `gps_accuracy`         | Float   | GPS accuracy in meters               |
| `signal_strength_dbm`  | Integer | Signal strength in dBm               |
| `signal_strength_asu`  | Integer | Signal strength in ASU               |
| `mobile_country_code`  | Integer | MCC of the current network           |
| `network_code`         | Integer | MNC of the current network           |
| `cell_id`              | Integer | Cell tower ID                        |
| `download_speed`       | Float   | Download speed measurement           |
| `upload_speed`         | Float   | Upload speed measurement             |
| `timestamp`            | String  | Timestamp of the measurement         |

## Troubleshooting

| Problem | Solution |
|---------|----------|
| `SecurityException: ... ACCESS_NETWORK_STATE` | Add `ACCESS_NETWORK_STATE` permission to the manifest |
| `CLEARTEXT communication not permitted` | Add `android:usesCleartextTraffic="true"` to `<application>` in the manifest |
| Fields sent as `null` to the API | Ensure location services are enabled on the device and permissions are granted at runtime |
| `SecurityException: ... ACCESS_FINE_LOCATION` / `READ_PHONE_STATE` | Request dangerous permissions at runtime before calling `processAndSendData()` |
| Measurement fails on emulator | Use a physical device — emulators lack real cellular/GPS hardware |

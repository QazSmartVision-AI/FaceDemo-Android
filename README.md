# FaceSDK Android samples

This repository contains the QuickStart (`:app`) and Face Demo (`:demo`) Android samples.
They use the prebuilt Basic and Pro FaceSDK libraries.

## Build

1. A local export already has both AARs in `libs/`. For a GitHub clone, download
   `qsvface-basic-release.aar` and `qsvface-pro-release.aar` from the matching
   GitHub Release and place them in `libs/` at the repository root.
2. Open the repository in Android Studio and configure Android SDK 34.
3. Select `basicDebug` or `proDebug` for either module. From a terminal:

   ```sh
   ./gradlew :app:assembleBasicDebug :app:assembleProDebug :demo:assembleBasicDebug :demo:assembleProDebug
   ```

The bundled Android native library supports `arm64-v8a` and `armeabi-v7a`.

## Runtime licenses

The samples include Android development licenses scoped to the listed application IDs.
They are valid through December 31, 2027 (UTC). To override a default or renew an
expired license, set the matching property in your local `~/.gradle/gradle.properties`
and rebuild the app.

| Application ID | Product | Gradle property |
| --- | --- | --- |
| `ai.qazsmartvision.quickstart` | `face` | `qsvQuickstartBasicLicense` |
| `ai.qazsmartvision.quickstart.pro` | `face-pro` | `qsvQuickstartProLicense` |
| `ai.qazsmartvision.facedemo` | `face` | `qsvDemoBasicLicense` |
| `ai.qazsmartvision.facedemo.pro` | `face-pro` | `qsvDemoProLicense` |

Example property: `qsvQuickstartBasicLicense=YOUR_ANDROID_LICENSE`.
Gradle embeds the supplied license into the APK. Use a scoped development license in sample APKs.

The SDK release includes `ncnn-LICENSE.txt` alongside the AARs.

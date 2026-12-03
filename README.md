<div align="center">

<img src="https://raw.githubusercontent.com/QazSmartVision-AI/FaceDemo-Android/3873f947be69381008c5ede9001c272928a2fc51/docs/qazsmartvision-logo.png" alt="QazSmartVision.ai" width="360">

# Face SDK — Android samples

**On-device face detection, passive liveness and face recognition for Android.**<br>
Face attribute analysis in **Face SDK Pro**. Everything runs on the device, with no network connection.

![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B%20(API%2023)-3DDC84?logo=android&logoColor=white)
![ABI](https://img.shields.io/badge/ABI-arm64--v8a%20%7C%20armeabi--v7a-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![On-device](https://img.shields.io/badge/runs-100%25%20on--device-success)

[Sample apps](#sample-apps) · [SDK editions](#sdk-editions) · [Build and run](#build-and-run) · [Using the SDK](#using-the-sdk-in-your-app) · [Licenses](#licenses)

</div>

## Sample apps

This repository contains the prebuilt SDK libraries (`libs/`) and two sample projects. Each
project builds a **Basic** and a **Pro** app.

- **Quickstart** (`app` module): the SDK calls step by step, with 1:1 verification and 1:N
  identification. Every screen lists each call and what it returned. **Start here to learn the API.**
- **Face Demo** (`demo` module): a product-style app. Enroll faces from the gallery or the
  camera, identify from a photo or the live camera, and browse or delete enrolled faces.
  **Use it to try the SDK the way an end user would.**

The Pro apps add face attributes: `analyzeAttributes` for each photo in the Quickstart, and
attributes on the enroll, identify and live camera screens in Face Demo.

| Application ID | Basic (`basic` variant) | Pro (`pro` variant) |
| --- | --- | --- |
| **Quickstart** | `ai.qazsmartvision.quickstart` | `ai.qazsmartvision.quickstart.pro` |
| **Face Demo** | `ai.qazsmartvision.facedemo` | `ai.qazsmartvision.facedemo.pro` |

## SDK editions

| | Face SDK (Basic) | Face SDK Pro |
| --- | :---: | :---: |
| Face detection with bounding boxes | ✓ | ✓ |
| Passive liveness (anti-spoofing) score | ✓ | ✓ |
| Face templates and 1:1 verification | ✓ | ✓ |
| Face attributes: head pose (yaw, pitch, roll), estimated age, gender, mask, eyewear, eye state, facial expression | — | ✓ |
| Library | `libs/qsvface-basic-release.aar` | `libs/qsvface-pro-release.aar` |

1:N identification is not a separate SDK call. Compare a template with each stored template
using `FaceTemplate.verify` and keep the best scores. Both sample projects show how.

## Requirements

- Android Studio with JDK 17 and Android SDK 34. The samples are written in Kotlin 2.2.
- An Android device or emulator image with an **ARM** CPU (`arm64-v8a` or `armeabi-v7a`),
  Android 6.0 (API 23) or later

> [!NOTE]
> The SDK has no x86 libraries, so standard x86_64 emulator images can't run it. Use a real
> device or an ARM emulator image.

## Build and run

1. Clone the repository and open it in Android Studio.
2. In **Build Variants**, pick `basicDebug` or `proDebug` for the `app` or `demo` module.
3. Run it on an ARM device.

From a terminal:

```sh
./gradlew :app:assembleBasicDebug :app:assembleProDebug :demo:assembleBasicDebug :demo:assembleProDebug
./gradlew :demo:installProDebug   # install Face Demo Pro on the connected device
```

## Using the SDK in your app

1. Copy the AAR for your edition into your project, for example `libs/`, and add it as a
   dependency. The AAR has no other dependencies, and its API works from Kotlin and Java.

   ```groovy
   android {
       defaultConfig {
           ndk { abiFilters 'arm64-v8a', 'armeabi-v7a' }
       }
   }
   dependencies {
       implementation files('libs/qsvface-pro-release.aar')
   }
   ```

2. Create one `QsvFace` and reuse it. `create()` checks the license and loads the models, which
   takes a few hundred milliseconds, so call it and the analysis methods off the main thread.

   ```kotlin
   val qsv = QsvFace.create(context, license)            // throws FaceException

   val faces = qsv.detect(bitmap)                        // largest face first
   val face = faces[0]

   val liveness = qsv.checkLiveness(bitmap, face)
   val live = liveness.score >= 0.76f                    // your threshold

   val template = qsv.extractTemplate(bitmap, face)
   val score = FaceTemplate.verify(template, enrolledTemplate)
   val samePerson = score >= 0.80f                       // your threshold

   // Face SDK Pro only
   val attributes = qsv.analyzeAttributes(bitmap, face)
   val yaw = attributes.yaw                              // degrees
   val age = attributes.ageYears.roundToInt()

   qsv.close()                                           // when you no longer need it
   ```

- **Images.** Pass an upright `Bitmap`: apply the EXIF rotation and the camera frame rotation
  first. The samples' `Images.kt` shows how.
- **Scores.** The SDK returns scores. Your app chooses the thresholds. The samples use 0.76 for
  liveness and 0.80 for a match (`Sdk.kt` in the Quickstart, `Config.kt` in Face Demo).
- **Storing templates.** Save them with `template.toByteArray()` and load them with
  `FaceTemplate.fromByteArray(bytes)`. Face Demo stores enrolled faces this way in `FaceStore.kt`.
- **Threads.** `QsvFace` is thread-safe. Calls run one at a time.

### Analyse face attributes (Pro only)

| Field or method | Meaning |
| --- | --- |
| `yaw`, `pitch`, `roll` | Head pose in degrees. `yaw` is positive when the face turns toward the image's right, `pitch` when looking up, `roll` when tilted counterclockwise in the image. |
| `ageYears` | Estimated age in years |
| `gender`, `femaleScore` | `FEMALE` or `MALE` at a 0.5 threshold, and the score behind it |
| `hasMask()`, `maskScore` | Face mask |
| `hasGlasses()`, `hasSunglasses()`, `glassesScore`, `sunglassesScore` | Eyewear of any kind; sunglasses |
| `isImageLeftEyeOpen`, `isImageRightEyeOpen` and closure scores | Eye state. Left and right refer to the input image, not the person. |
| `emotion`, `emotionScore(Emotion)` | Most likely expression: `ANGRY`, `DISGUSTED`, `SCARED`, `HAPPY`, `NEUTRAL`, `SAD` or `SURPRISED`, and the score for each |

## Licenses

The SDK needs a license to run. You pass it to `QsvFace.create(context, license)` as a string
that starts with `QSVL1.`. Each license is issued for your app's application ID and one SDK
edition, Face SDK or Face SDK Pro. The sample apps include development licenses, so they run
as soon as you build them.

> [!IMPORTANT]
> **Get a license for your app.** Contact us and include your app's application ID and the
> edition you need (Face SDK or Face SDK Pro).
>
> - Email: [info@qazsmartvision.com](mailto:info@qazsmartvision.com)
> - WhatsApp: [+1 (840) 213-0884](https://wa.me/18402130884)

The license is checked on the device, with no network call. If it can't be used, `create()`
throws a `FaceException` whose `code` says why:

| `FaceException.code` | Cause |
| --- | --- |
| `LICENSE_INVALID` | The string is missing or malformed, the license is for another platform, or it doesn't cover this SDK edition. |
| `LICENSE_APP_MISMATCH` | The license wasn't issued for this app's application ID. |
| `LICENSE_EXPIRED` | The license's expiry date has passed. |

### Licenses in the samples

The license reaches `QsvFace.create` in three steps. In the Quickstart:

1. `app/build.gradle` puts the license into a `BuildConfig` field. It uses the Gradle property
   if it's set, and the bundled development license if not:

   ```groovy
   productFlavors {
       basic {
           buildConfigField 'String', 'QSV_LICENSE', groovy.json.JsonOutput.toJson(
                   providers.gradleProperty('qsvQuickstartBasicLicense').orElse('QSVL1.…'))
       }
   }
   ```

2. Each flavor's `Edition` object exposes it:

   ```kotlin
   val LICENSE = BuildConfig.QSV_LICENSE
   ```

3. `Sdk.kt` passes it to the SDK, once, on a worker thread:

   ```kotlin
   instance ?: QsvFace.create(context.applicationContext, Edition.LICENSE).also { instance = it }
   ```

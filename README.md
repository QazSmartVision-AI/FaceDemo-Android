<div align="center">

<img src="https://github.com/user-attachments/assets/68c41b0f-2298-420b-b847-31165faaa502" alt="QazSmartVision.ai" width="480">


# Face SDK — Android samples

**Face detection, face sharpness, passive liveness and face recognition for Android.**<br>
**Face SDK Pro** adds face attribute analysis. Everything runs on the device, with no network connection.

![Android 6.0+](https://img.shields.io/badge/Android-6.0%2B%20(API%2023)-3DDC84?logo=android&logoColor=white)
![ABI](https://img.shields.io/badge/ABI-arm64--v8a%20%7C%20armeabi--v7a-blue)
![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?logo=kotlin&logoColor=white)
![On-device](https://img.shields.io/badge/runs-100%25%20on--device-success)

[SDK highlights](#sdk-highlights) · [Sample apps](#sample-apps) · [SDK editions](#sdk-editions) · [Build and run](#build-and-run) · [Using the SDK](#using-the-sdk-in-your-app) · [Licenses](#licenses)

</div>

## SDK highlights

- 🎯 **High accuracy.** Dedicated models for detection, landmarks, liveness and recognition.
  Passive liveness works from a single image, so users don't have to blink or turn their head,
  and it catches screen attacks, such as a face shown on an **iPhone screen**.
- ⚡ **Fast.** Models load once, in a few hundred milliseconds. After that, each call runs in
  real time on the phone, fast enough for the live camera.
- 📦 **Small footprint.** All of Face SDK's models together are less than **30 MB**. Face SDK Pro
  adds the face attribute models.
- 🔒 **Private and offline.** Images and face templates never leave the device. There's no
  server to run and no network connection to depend on.
- 🧩 **Easy to integrate.** One AAR with no other dependencies, a small API that you call from
  Kotlin or Java, and thread-safe calls.
- 📱 **Wide device support.** Android 6.0 (API 23) or later, on 64-bit and 32-bit ARM devices.

## Sample apps

This repository contains the prebuilt SDK libraries (`libs/`) and two sample projects. Each
project builds a **Basic** and a **Pro** app.

```text
FaceDemo-Android/
├── app/                              Quickstart sample (Kotlin)
├── demo/                             Face Demo sample (Kotlin)
└── libs/                             the prebuilt SDK
    ├── qsvface-basic-release.aar     Face SDK
    └── qsvface-pro-release.aar       Face SDK Pro
```

- **Quickstart** (`app` module): walks through the SDK calls for 1:1 verification and 1:N
  identification. Every screen lists each call and its result. **Start here to learn the API.**
- **Face Demo** (`demo` module): a product-style app. Enroll faces from the gallery or the
  camera, identify from a photo or the live camera, and browse or delete enrolled faces.
  **Use it to try the SDK the way an end user would.**

The Face Demo live camera has two modes. **Stop on match** (the default) stops as soon as a
live, enrolled person is recognized and shows the camera face next to the enrolled photo, with
the match score, liveness and sharpness. **Real-time** keeps identifying every frame. Each
frame is identified on its own, so a person is recognized from the first frame that matches.
Every screen shows the face's liveness and sharpness.

The Pro apps also show face attributes: for each photo in the Quickstart, and on the enroll,
identify and live camera screens in Face Demo.

| Application ID | Basic (`basic` variant) | Pro (`pro` variant) |
| --- | --- | --- |
| **Quickstart** | `ai.qazsmartvision.quickstart` | `ai.qazsmartvision.quickstart.pro` |
| **Face Demo** | `ai.qazsmartvision.facedemo` | `ai.qazsmartvision.facedemo.pro` |

## SDK editions

| | Face SDK (Basic) | Face SDK Pro |
| --- | :---: | :---: |
| Face detection with bounding boxes | ✓ | ✓ |
| Face sharpness score (OFIQ, 0–100) | ✓ | ✓ |
| Passive liveness (anti-spoofing) score | ✓ | ✓ |
| Face templates and 1:1 verification | ✓ | ✓ |
| Face attributes: head pose (yaw, pitch, roll), estimated age, gender, mask, glasses, eye state, facial expression | — | ✓ |
| Library | `libs/qsvface-basic-release.aar` | `libs/qsvface-pro-release.aar` |

There is no separate call for 1:N identification. Compare a template with each stored
template using `FaceTemplate.verify`, then keep the highest scores. Both sample projects show how.

## Requirements

- Android Studio with JDK 17 and Android SDK 34
- An Android 6.0 (API 23) or later device or emulator image with an **ARM** CPU
  (`arm64-v8a` or `armeabi-v7a`)

The samples are written in Kotlin 2.2.

> [!NOTE]
> The SDK has no x86 libraries, so it can't run on standard x86_64 emulator images. Use a
> real device or an ARM emulator image. If you need x86 or x86_64 libraries,
> [contact us](#licenses) and we can provide them.

## Build and run

1. Clone the repository and open it in Android Studio.
2. In **Build Variants**, pick `basicDebug` or `proDebug` for the `app` or `demo` module.
3. Run it on an ARM device or emulator.

From a terminal:

```sh
./gradlew :app:assembleBasicDebug :app:assembleProDebug :demo:assembleBasicDebug :demo:assembleProDebug
./gradlew :demo:installProDebug   # install Face Demo Pro on the connected device
```

## Using the SDK in your app

1. Copy the AAR for your edition into your project, for example `libs/`, and add it as a
   dependency. The AAR needs no other libraries, and you can call it from Kotlin or Java.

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

2. Create one `QsvFace` and reuse it. `create()` checks the license and loads the models. This
   takes a few hundred milliseconds, so call `create()` and the analysis methods off the main
   thread.

   ```kotlin
   val qsv = QsvFace.create(context, license)            // throws FaceException

   val faces = qsv.detect(bitmap)                        // largest face first
   val face = faces[0]
   val sharp = face.sharpness >= 30f                     // 0..100, your threshold

   val liveness = qsv.checkLiveness(bitmap, face)
   val live = liveness.score >= 0.5f                     // your threshold

   val template = qsv.extractTemplate(bitmap, face)
   val score = FaceTemplate.verify(template, enrolledTemplate)
   val samePerson = score >= 0.80f                       // your threshold

   // Face SDK Pro only
   val attributes = qsv.analyzeAttributes(bitmap, face)
   val yaw = attributes.yaw                              // degrees
   val age = attributes.ageYears.roundToInt()

   qsv.close()                                           // when you no longer need it
   ```

- **Images.** Pass an upright `Bitmap`. Apply the EXIF rotation or the camera frame rotation
  first. `Images.kt` in each sample shows how.
- **Scores.** The SDK returns scores, and your app chooses the thresholds. The samples use 0.5 for
  liveness and 0.80 for a match (`Sdk.kt` in the Quickstart, `Config.kt` in Face Demo).
- **Sharpness.** `Face.sharpness` is 0 to 100, higher is sharper. It measures blur only, not
  pose, lighting or occlusion. It depends on the image: a small face in a low-resolution camera
  frame scores lower than the same face in a full-resolution photo.
- **Storing templates.** Save them with `template.toByteArray()` and load them with
  `FaceTemplate.fromByteArray(bytes)`. Face Demo stores enrolled faces this way in `FaceStore.kt`.
- **Threads.** `QsvFace` is thread-safe. It runs one call at a time, so concurrent calls wait
  their turn.

### Face attributes (Pro only)

| Field or method | Meaning |
| --- | --- |
| `yaw`, `pitch`, `roll` | Head pose in degrees. `yaw` is positive when the face turns toward the image's right, `pitch` when looking up, `roll` when tilted counterclockwise in the image. |
| `ageYears` | Estimated age in years |
| `gender`, `femaleScore` | `FEMALE` or `MALE`, decided at a 0.5 threshold, and the score behind it |
| `hasMask()`, `maskScore` | Whether the person wears a face mask |
| `hasGlasses()`, `glassesScore` | Whether the person wears glasses |
| `isImageLeftEyeOpen`, `isImageRightEyeOpen` and closure scores | Eye state. Left and right refer to the input image, not the person. |
| `emotion`, `emotionScore(Emotion)` | Most likely expression: `ANGRY`, `DISGUSTED`, `SCARED`, `HAPPY`, `NEUTRAL`, `SAD` or `SURPRISED`, and the score for each |

## Licenses

The SDK needs a license to run. Pass it to `QsvFace.create(context, license)` as a string that
starts with `QSVL1.`. Each license covers one SDK edition (Face SDK or Face SDK Pro) and one or
more application IDs. The sample apps include development licenses, so they run as soon as you
build them, but those licenses don't unlock your own app.

### Get a license

**Free 30-day trial (self-service).** Sign up at [lic.qazsmartvision.com](https://lic.qazsmartvision.com/)
with your company name and work email. The sign-in code arrives by email. Then:

1. Choose **Face SDK** or **Face SDK Pro**, and **Android**.
2. Enter your application ID, for example `com.yourcompany.yourapp`. You can enter several IDs,
   one per line or separated by commas, or a prefix ending in `.*` to cover every ID under it.
3. Click **Generate trial license**. The key appears in a dialog. Copy it, and it stays under
   **License history**. Download the `.txt` file if you prefer.

Android application IDs use only letters, digits and underscores, and each part starts with a
letter. A hyphen such as `com.acme-co.app` is rejected on Android. Use the ID that is in your
project's `applicationId`.

**Perpetual license (paid).** For a license with no expiry date, or for longer terms, email
[info@qazsmartvision.com](mailto:info@qazsmartvision.com) with your company, the edition you need,
and your application ID. Our team issues the license after payment, and it appears in your
License history.

### Use the license in your app

Put the key in the Gradle property for the app and edition you're building, so it isn't committed
to source control. Add it to `~/.gradle/gradle.properties`, or pass it on the command line with `-P`:

| Sample | Face SDK property | Face SDK Pro property |
| --- | --- | --- |
| Face Demo | `qsvDemoBasicLicense` | `qsvDemoProLicense` |
| Quickstart | `qsvQuickstartBasicLicense` | `qsvQuickstartProLicense` |

```properties
qsvDemoBasicLicense=QSVL1.xxxxxxxx...
```

Trial licenses expire 30 days after issue (UTC). When one expires, the SDK throws
`LICENSE_EXPIRED`, so generate a new trial or buy a perpetual license.

The license is checked on the device, without a network call. If the check fails, `create()`
throws a `FaceException`, and its `code` tells you why:

| `FaceException.code` | Cause |
| --- | --- |
| `LICENSE_INVALID` | The license is missing or malformed, is for another platform, or doesn't cover this SDK edition. |
| `LICENSE_APP_MISMATCH` | The license doesn't cover this app's application ID. |
| `LICENSE_EXPIRED` | The license has expired. |

### Licenses in the samples

In the Quickstart, the license reaches `QsvFace.create` in three steps:

1. `app/build.gradle` stores the license in a `BuildConfig` field. It uses the Gradle property
   if one is set, and the bundled development license otherwise:

   ```groovy
   productFlavors {
       basic {
           buildConfigField 'String', 'QSV_LICENSE', groovy.json.JsonOutput.toJson(
                   providers.gradleProperty('qsvQuickstartBasicLicense').orElse('QSVL1.…'))
       }
   }
   ```

2. The `Edition` object in each flavor exposes it:

   ```kotlin
   val LICENSE = BuildConfig.QSV_LICENSE
   ```

3. `Sdk.kt` passes it to `QsvFace.create` the first time the SDK is needed, on a worker thread:

   ```kotlin
   instance ?: QsvFace.create(context.applicationContext, Edition.LICENSE).also { instance = it }
   ```

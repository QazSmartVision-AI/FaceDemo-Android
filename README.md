<img src="https://raw.githubusercontent.com/QazSmartVision-AI/FaceDemo-Android/3873f947be69381008c5ede9001c272928a2fc51/docs/qazsmartvision-logo.png" alt="QazSmartVision.ai" width="420">

# Face SDK — Android samples

Sample apps for the **QazSmartVision Face SDK** for Android: on-device face detection, passive
liveness detection and face recognition, plus face attribute analysis in **Face SDK Pro**.
Everything runs on the device. No network connection is used.

This repository contains the prebuilt SDK libraries (`libs/`) and two sample projects. Each
project builds a Basic and a Pro app:

| App | Module · variant | Application ID | What it shows |
| --- | --- | --- | --- |
| Face SDK Quickstart | `app` · `basic` | `ai.qazsmartvision.quickstart` | The SDK calls step by step: 1:1 verification and 1:N identification. Every screen lists each call and what it returned. |
| Face SDK Pro Quickstart | `app` · `pro` | `ai.qazsmartvision.quickstart.pro` | The same, plus `analyzeAttributes` for each photo. |
| Face Demo | `demo` · `basic` | `ai.qazsmartvision.facedemo` | A product-style app: enroll faces from the gallery or the camera, identify from a photo or the live camera, and browse or delete enrolled faces. |
| Face Demo Pro | `demo` · `pro` | `ai.qazsmartvision.facedemo.pro` | The same, plus face attributes on the enroll, identify and live camera screens. |

Start with the **Quickstart** to learn the API. Use **Face Demo** to try the SDK the way an
end user would.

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

- Android Studio with JDK 17 and Android SDK 34
- An Android device or emulator image with an **ARM** CPU (`arm64-v8a` or `armeabi-v7a`),
  Android 6.0 (API 23) or later. The SDK has no x86 libraries, so standard x86_64 emulator
  images can't run it.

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
   dependency. The AAR has no other dependencies.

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

   ```java
   QsvFace qsv = QsvFace.create(context, license);       // throws FaceException

   List<Face> faces = qsv.detect(bitmap);                // largest face first
   Face face = faces.get(0);

   LivenessResult liveness = qsv.checkLiveness(bitmap, face);
   boolean live = liveness.score >= 0.76f;               // your threshold

   FaceTemplate template = qsv.extractTemplate(bitmap, face);
   float score = FaceTemplate.verify(template, enrolledTemplate);
   boolean samePerson = score >= 0.80f;                  // your threshold

   // Face SDK Pro only
   FaceAttributes attributes = qsv.analyzeAttributes(bitmap, face);
   float yaw = attributes.yaw;                           // degrees
   int age = Math.round(attributes.ageYears);

   qsv.close();                                          // when you no longer need it
   ```

- **Images.** Pass an upright `Bitmap`: apply the EXIF rotation and the camera frame rotation
  first. The samples' `Images.java` shows how.
- **Scores.** The SDK returns scores. Your app chooses the thresholds. The samples use 0.76 for
  liveness and 0.80 for a match (`Sdk.java` in the Quickstart, `Config.java` in Face Demo).
- **Storing templates.** Save them with `template.toByteArray()` and load them with
  `FaceTemplate.fromByteArray(bytes)`. Face Demo stores enrolled faces this way in `FaceStore.java`.
- **Threads.** `QsvFace` is thread-safe. Calls run one at a time.

### Analyse face attributes (Pro only)

| Field or method | Meaning |
| --- | --- |
| `yaw`, `pitch`, `roll` | Head pose in degrees. `yaw` is positive when the face turns toward the image's right, `pitch` when looking up, `roll` when tilted counterclockwise in the image. |
| `ageYears` | Estimated age in years |
| `gender`, `femaleScore` | `FEMALE` or `MALE` at a 0.5 threshold, and the score behind it |
| `hasMask()`, `maskScore` | Face mask |
| `hasGlasses()`, `hasSunglasses()`, `glassesScore`, `sunglassesScore` | Eyewear of any kind; sunglasses |
| `isImageLeftEyeOpen()`, `isImageRightEyeOpen()` and closure scores | Eye state. Left and right refer to the input image, not the person. |
| `emotion`, `emotionScore(Emotion)` | Most likely expression: `ANGRY`, `DISGUSTED`, `SCARED`, `HAPPY`, `NEUTRAL`, `SAD` or `SURPRISED`, and the score for each |

## Licenses

`QsvFace.create(context, license)` needs a license string (`QSVL1.…`).

To get a license, please contact us:

- Email: [info@qazsmartvision.com](mailto:info@qazsmartvision.com)
- WhatsApp: [+1 (840) 213-0884](https://wa.me/18402130884)

`create()` checks the license on the device, with no network call. If the license can't be
used, `create()` throws a `FaceException` whose `code` says why:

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

2. Each flavor's `Edition.java` exposes it:

   ```java
   static final String LICENSE = BuildConfig.QSV_LICENSE;
   ```

3. `Sdk.java` passes it to the SDK, once, on a worker thread:

   ```java
   instance = QsvFace.create(context.getApplicationContext(), Edition.LICENSE);
   ```

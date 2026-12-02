<img src="https://raw.githubusercontent.com/QazSmartVision-AI/FaceDemo-Android/3873f947be69381008c5ede9001c272928a2fc51/docs/qazsmartvision-logo.png" alt="QazSmartVision.ai" width="420">

# FaceDemo for Android

These two Java samples use the prebuilt Basic and Pro editions of the QazSmartVision.ai Face SDK.

| Sample | What to try |
| --- | --- |
| [Quick Start(:app)](app/src/main/java/ai/qazsmartvision/quickstart) | Compare two photos (1:1 verification) or match a photo against enrolled people (1:N identification). |
| [Face Demo](demo/src/main/java/ai/qazsmartvision/facedemo) (`:demo`) | Enroll people, review the enrollment list and identify faces using the live camera. |

Start with [VerifyActivity.java](app/src/main/java/ai/qazsmartvision/quickstart/VerifyActivity.java) for a two-photo comparison. [IdentifyActivity.java](app/src/main/java/ai/qazsmartvision/quickstart/IdentifyActivity.java) shows how QuickStart uses pairwise comparisons to search an enrollment list.

## SDK editions

| Operation | Basic | Pro |
| --- | :---: | :---: |
| Detect faces and draw bounding boxes | ✓ | ✓ |
| Score liveness | ✓ | ✓ |
| Extract templates and verify two faces (1:1) | ✓ | ✓ |
| Search enrolled templates in the sample app (1:N) | ✓ | ✓ |
| Estimate face attributes | — | ✓ |

## Set up the project

```sh
git clone https://github.com/QazSmartVision-AI/FaceDemo-Android.git
cd FaceDemo-Android
```

Both SDK libraries are included in the repository. Keep them in `libs/` beside `settings.gradle`.

```text
FaceDemo-Android/
├── settings.gradle
└── libs/
    ├── qsvface-basic-release.aar
    └── qsvface-pro-release.aar
```

## Run in Android Studio

1. Open the repository root. In SDK Manager, install Android SDK Platform 34 and SDK Build Tools 35.0.0. Set the Gradle JDK to 17 and sync the project.
2. In **Build Variants**, select `basicDebug` or `proDebug` for the module you want to run. Each variant loads the corresponding AAR.
3. Select the `app` or `demo` run configuration and an ARM device running Android 6.0 or newer, then click **Run**. For live identification in Face Demo, grant camera access and enroll someone first.

## Build from the command line

Set `JAVA_HOME` to your JDK 17 installation. Set `ANDROID_HOME` to the Android SDK directory or specify `sdk.dir` in the root `local.properties` file.

From the repository root, run the line for the debug APK you want. In Windows PowerShell, replace `sh gradlew` with `.\gradlew.bat`.

```sh
sh gradlew :app:assembleBasicDebug
sh gradlew :app:assembleProDebug
sh gradlew :demo:assembleBasicDebug
sh gradlew :demo:assembleProDebug
```

Look under `app/build/outputs/apk/` or `demo/build/outputs/apk/` for the APK. If Gradle cannot find the SDK classes, check the AAR filename and its location in the root `libs/` directory.

## Add the SDK to your own app

Copy one AAR into your **app module's** `libs/` directory. For Pro, merge the following settings into the module's `build.gradle` (Groovy). For Basic, use `qsvface-basic-release.aar` instead.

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

The samples share a root-level `libs/` directory and select the AAR by flavor. See [app/build.gradle](app/build.gradle) for that setup. Shared Java code lives in `src/main/`, with edition-specific code in `src/basic/` and `src/pro/`.

## Use the Face SDK API in Java

Steps 1–4 prepare a photo for comparison. Step 5 is optional and requires Pro. Choose step 6 to compare two photos or step 7 to search an enrollment list.

The snippets use `android.graphics.Bitmap`, `java.util.List`, `java.util.Map` and classes from `ai.qazsmartvision.facesdk`. Run initialization and image analysis on a worker thread. Catch `FaceException` at the call site and use `error.code.name()` to report SDK failures separately from a negative match.

### 1. Initialize with an Android license

```java
String license = BuildConfig.QSV_LICENSE;
QsvFace sdk = QsvFace.create(context.getApplicationContext(), license);
```

Create the instance once and reuse it. The samples generate `BuildConfig.QSV_LICENSE` for the selected variant. In your own app, supply a license string scoped to your application ID and SDK edition. See [Runtime licenses](#runtime-licenses). In QuickStart, [`Sdk.get(context)`](app/src/main/java/ai/qazsmartvision/quickstart/Sdk.java) already initializes and caches the instance.

### 2. Detect faces

Pass a decoded, upright `Bitmap photo` to `detect`. Apply the photo’s EXIF orientation or the camera frame rotation first. See [Images.java](app/src/main/java/ai/qazsmartvision/quickstart/Images.java) for photo decoding. For a single-person comparison, ask for another photo if the result is empty or contains multiple faces.

```java
List<Face> faces = sdk.detect(photo);
if (faces.size() != 1) {
    throw new IllegalArgumentException("Choose a photo with exactly one face.");
}
Face face = faces.get(0);
```

Handle this input error in the UI. Use the same bitmap and detected face together in steps 3–5.

### 3. Check liveness

```java
LivenessResult liveness = sdk.checkLiveness(photo, face);
boolean passesLiveness = liveness.score >= 0.76f;
```

QuickStart reports liveness separately from similarity. If your workflow requires liveness, stop on a failed check before enrolling or matching the photo.

### 4. Extract a face template

```java
FaceTemplate template = sdk.extractTemplate(photo, face);
```

Repeat steps 2–4 for each photo. The resulting templates are the inputs to verification and identification. Treat them as sensitive biometric data.

To save and restore an enrolled template, convert it to bytes and back. [FaceStore.java](demo/src/main/java/ai/qazsmartvision/facedemo/FaceStore.java) shows how Face Demo associates stored templates with a person.

```java
byte[] bytes = template.toByteArray();
FaceTemplate restored = FaceTemplate.fromByteArray(bytes);
```

### 5. Analyze face attributes (Pro only)

```java
FaceAttributes attributes = sdk.analyzeAttributes(photo, face);
double yaw = attributes.yaw;
double pitch = attributes.pitch;
double roll = attributes.roll;
boolean wearingGlasses = attributes.hasGlasses() || attributes.hasSunglasses();
```

Keep the `FaceAttributes` import and this call in the `pro` source set. Attribute analysis needs only the photo and detected face. [Pro's Edition.java](app/src/pro/java/ai/qazsmartvision/quickstart/Edition.java) also reads estimated age, gender, mask, eye state and expression. Treat these outputs as estimates.

| Field or method | Interpretation |
| --- | --- |
| `yaw`, `pitch`, `roll` | Head pose in degrees. Positive yaw turns toward image-right, positive pitch points up and positive roll tilts counterclockwise. |
| `ageYears`, `gender` | Estimated age in years and predicted gender label |
| `hasMask()` | Mask detected |
| `hasGlasses()`, `hasSunglasses()` | Eyewear detected |
| `isImageLeftEyeOpen()`, `isImageRightEyeOpen()` | Eye state from the viewer's perspective |
| `emotion` | Predicted facial expression |

### 6. Verify two faces (1:1)

Given `FaceTemplate first` and `FaceTemplate second` from two photos, compare them directly.

```java
float similarity = FaceTemplate.verify(first, second);
boolean matches = similarity >= 0.80f;
```

**A similarity match can pass even if liveness fails.** QuickStart's thresholds of **0.80** for similarity and **0.76** for liveness are sample settings. Evaluate them for your use case.

<details>
<summary>Complete QuickStart example for two photos</summary>

The following example fits in QuickStart's `ai.qazsmartvision.quickstart` package. Call `PhotoComparison.compare(context, first, second)` on a worker thread with two decoded, upright Android bitmaps. Display the returned message on the UI thread.

```java
package ai.qazsmartvision.quickstart;

import android.content.Context;
import android.graphics.Bitmap;
import ai.qazsmartvision.facesdk.Face;
import ai.qazsmartvision.facesdk.FaceException;
import ai.qazsmartvision.facesdk.FaceTemplate;
import ai.qazsmartvision.facesdk.QsvFace;
import java.util.List;

final class PhotoComparison {
    static String compare(Context context, Bitmap first, Bitmap second) {
        try {
            QsvFace sdk = Sdk.get(context);
            List<Face> a = sdk.detect(first);
            List<Face> b = sdk.detect(second);
            if (a.size() != 1 || b.size() != 1) {
                return "Choose two photos with exactly one face each.";
            }

            boolean liveA = sdk.checkLiveness(first, a.get(0)).score >= Sdk.LIVENESS_THRESHOLD;
            boolean liveB = sdk.checkLiveness(second, b.get(0)).score >= Sdk.LIVENESS_THRESHOLD;
            FaceTemplate left = sdk.extractTemplate(first, a.get(0));
            FaceTemplate right = sdk.extractTemplate(second, b.get(0));
            float score = FaceTemplate.verify(left, right);

            String verdict = score >= Sdk.MATCH_THRESHOLD ? "Match" : "No match";
            return verdict + " (similarity " + score + ")"
                    + "\nLiveness passed for both photos: " + (liveA && liveB);
        } catch (FaceException error) {
            return "Face SDK error: " + error.code.name();
        }
    }
}
```

</details>

### 7. Identify a face among enrolled people (1:N)

The app implements 1:N search by calling `FaceTemplate.verify` for each enrolled template. This example uses an in-memory map with one template per person. Create the map once, then add an ID and the template from step 4 at enrollment.

```java
Map<String, FaceTemplate> enrolled = new java.util.LinkedHashMap<>();
enrolled.put("person-001", template);
```

For a new photo, repeat steps 2–4 to obtain a `FaceTemplate probe`. Call `identify(probe, enrolled, 0.80f)` to use QuickStart's match threshold.

```java
static String identify(FaceTemplate probe, Map<String, FaceTemplate> enrolled,
                       float threshold) {
    String bestId = null;
    float bestScore = Float.NEGATIVE_INFINITY;
    for (Map.Entry<String, FaceTemplate> entry : enrolled.entrySet()) {
        float score = FaceTemplate.verify(probe, entry.getValue());
        if (score >= threshold && score > bestScore) {
            bestScore = score;
            bestId = entry.getKey();
        }
    }
    return bestId;
}
```

The helper returns `null` when the list is empty or no score meets the threshold. Ties keep the first highest-scoring ID. See [IdentifyActivity.java](app/src/main/java/ai/qazsmartvision/quickstart/IdentifyActivity.java) for ranked results and [PhotoAnalysis.java](app/src/main/java/ai/qazsmartvision/quickstart/PhotoAnalysis.java) for the shared image processing steps.

## Runtime licenses

Both modules define default Android development licenses with a listed expiry date of December 31, 2027. A license must cover the product and application ID of the selected variant.

| Application ID | Product | Gradle property |
| --- | --- | --- |
| `ai.qazsmartvision.quickstart` | `face` | `qsvQuickstartBasicLicense` |
| `ai.qazsmartvision.quickstart.pro` | `face-pro` | `qsvQuickstartProLicense` |
| `ai.qazsmartvision.facedemo` | `face` | `qsvDemoBasicLicense` |
| `ai.qazsmartvision.facedemo.pro` | `face-pro` | `qsvDemoProLicense` |

To replace a license, add the matching property to your user-level `~/.gradle/gradle.properties` (`%USERPROFILE%\.gradle\gradle.properties` on Windows). For QuickStart Basic, use the following entry.

```properties
qsvQuickstartBasicLicense=YOUR_ANDROID_LICENSE
```

Rebuild and reinstall the app after changing the property. Gradle embeds the license in the APK. Use a scoped development license and keep local overrides out of version control.

# QazSmartVision.ai Face SDK for Android

These two Java samples use the prebuilt Basic and Pro editions of the QazSmartVision.ai Face SDK.

| Sample | What to try |
| --- | --- |
| [QuickStart](app/src/main/java/ai/qazsmartvision/quickstart) (`:app`) | Compare two photos (1:1 verification) or match a photo against enrolled people (1:N identification). |
| [Face Demo](demo/src/main/java/ai/qazsmartvision/facedemo) (`:demo`) | Enroll people, review the enrollment list and identify faces using the live camera. |

Start with [VerifyActivity.java](app/src/main/java/ai/qazsmartvision/quickstart/VerifyActivity.java) for a two-photo comparison. [IdentifyActivity.java](app/src/main/java/ai/qazsmartvision/quickstart/IdentifyActivity.java) shows how QuickStart uses pairwise comparisons to search an enrollment list.

## Requirements

- JDK 17 and Android SDK Platform 34 with SDK Build Tools 35.0.0. The project uses [Android Gradle Plugin 8.13.2](https://developer.android.com/build/releases/agp-8-13-0-release-notes) and the Gradle 8.13 wrapper.
- An Android 6.0 (API 23) or newer device with an `arm64-v8a` or `armeabi-v7a` ABI. The samples exclude x86 and x86_64.

Use photos of people who have agreed to take part in the demo.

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

1. Open the repository root. In SDK Manager, install the platform and build tools listed above. Set the Gradle JDK to 17 and sync the project.
2. In **Build Variants**, select `basicDebug` or `proDebug` for the module you want to run. Each variant loads the corresponding AAR.
3. Select the `app` or `demo` run configuration and a compatible device, then click **Run**. For live identification in Face Demo, grant camera access and enroll someone first.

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

## Use the Face SDK API in Java

Basic and Pro expose the same detection, liveness and template comparison calls through `ai.qazsmartvision.facesdk`. The examples below use the Android library directly.

### Initialize the SDK

On a worker thread, create one `QsvFace` instance and reuse it for subsequent photos. In the samples, Gradle supplies the selected variant's license through `BuildConfig.QSV_LICENSE`.

```java
QsvFace sdk = QsvFace.create(context.getApplicationContext(), BuildConfig.QSV_LICENSE);
```

In QuickStart, call [`Sdk.get(context)`](app/src/main/java/ai/qazsmartvision/quickstart/Sdk.java) to reuse the instance the app already manages. In your own app, pass a license for your application ID and SDK edition. See [Runtime licenses](#runtime-licenses).

### Compare two photos (1:1)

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

QuickStart uses **0.80** for similarity and **0.76** for liveness. These are sample settings. The example reports the two checks independently, so a match can appear even when a liveness check fails. If your workflow requires both, accept only when the similarity and both liveness scores meet your thresholds.

### Identify an enrolled person (1:N)

1. At enrollment, extract a template from a single-face photo and associate it with the person's ID.
2. Extract a template from the new photo. Call `FaceTemplate.verify(probe, enrolledTemplate)` for each enrolled person.
3. Return the ID with the highest score only if it meets the match threshold. An empty list or a best score below the threshold yields no match.

[QuickStart's identification example](app/src/main/java/ai/qazsmartvision/quickstart/IdentifyActivity.java) implements this search in the app. Treat stored templates as sensitive biometric data.

### Analyze face attributes (Pro only)

After detection, pass the bitmap and a face detected in that same bitmap to the Pro SDK.

```java
ai.qazsmartvision.facesdk.FaceAttributes attributes = sdk.analyzeAttributes(photo, face);
```

Keep this call in the `pro` source set so Basic builds compile. [Pro's Edition.java](app/src/pro/java/ai/qazsmartvision/quickstart/Edition.java) shows how to read head pose. [PhotoAnalysis.java](app/src/main/java/ai/qazsmartvision/quickstart/PhotoAnalysis.java) shows how both variants share the photo analysis steps.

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

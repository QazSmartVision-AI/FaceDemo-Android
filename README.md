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

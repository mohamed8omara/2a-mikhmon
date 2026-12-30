# بناء التطبيق

## اللي محتاجه

- JDK 17
- Android SDK مع platform 33 و build-tools 33.0.2
- Gradle 7.6.4 (أو استخدم الـwrapper لو ضفته)

## الخطوات

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/android-sdk
export GRADLE_USER_HOME=/path/to/gradle-home

gradle :app:assembleDebug        # يطلع APK في app/build/outputs/apk/debug/
gradle :app:testDebugUnitTest    # اختبارات + صور الشاشات
```

- `local.properties` فيه مسار الـSDK، وبيتولّد محليًا، مش بيتعمل commit.
- صور الشاشات بتتطلع من اختبارات Robolectric في `app/src/test/java/com/a2/mikhmon/ScreenshotTest.kt`، وبتتحفظ في `/tmp/shots`. مفيدة لمراجعة أي شاشة مكبّرة قبل التسليم.
- النسخة الحالية في `app/build.gradle` (`versionCode` / `versionName`). التحديث الداخلي بيقارن `versionCode` بأعلى tag في إصدارات GitHub، فكل نشرة لازم tag بصيغة `vX.Y.Z`.

## التوقيع

البناء الحالي بيتوقّع بمفتاح debug. أي نسخة توزيع جدية محتاجة keystore في `app/build.gradle` أو `~/.gradle/gradle.properties`:

```properties
RELEASE_STORE_FILE=/path/to/release.jks
RELEASE_STORE_PASSWORD=...
RELEASE_KEY_ALIAS=...
RELEASE_KEY_PASSWORD=...
```

من غير مفتاح release ثابت، التحديث الداخلي هيفشل في التثبيت فوق نسخة قديمة، لأن أندرويد بيرفض تحديث بتوقيع مختلف.

## إصدار نسخة جديدة

1. زوّد `versionCode` و`versionName`.
2. `gradle :app:assembleDebug`.
3. ارفع الـAPK على GitHub Release بtag `vX.Y.Z` (الريبو بيستخدم pre-release لكل نسخة، والتطبيق بيقرا `/releases` مش `/releases/latest` عشان كده).

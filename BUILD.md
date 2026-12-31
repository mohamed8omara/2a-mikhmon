# بناء التطبيق

## اللي محتاجه

- JDK 17
- Android SDK مع platform 33 و build-tools 33.0.2
- Gradle 7.6.4 (أو استخدم الـwrapper لو ضفته)

مثال تنزيل الأدوات على لينكس:

```bash
curl -L -o jdk17.tgz https://api.adoptium.net/v3/binary/latest/17/ga/linux/x64/jdk/hotspot/normal/eclipse
curl -L -o gradle.zip https://services.gradle.org/distributions/gradle-7.6.4-bin.zip
curl -L -o cmdline.zip https://dl.google.com/android/repository/commandlinetools-linux-11076708_latest.zip
# فك الضغط، وبعدين:
yes | sdkmanager --sdk_root=$ANDROID_HOME --licenses
sdkmanager --sdk_root=$ANDROID_HOME "platform-tools" "platforms;android-33" "build-tools;33.0.2"
```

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

المفتاح **مش في الريبو** (الريبو عام: أي حد ياخده يقدر يوقّع نسخة تثبت فوق نسخة المستخدم).
اللي في الريبو بس بصمة الشهادة: `keystore/fingerprint.txt`.

المفتاح محفوظ في خزنة Instinct في مدخلين:

- «2A Hotspot signing keystore (base64 JKS, 2026-12-31)» — الملف نفسه base64.
- «2A Hotspot keystore passphrase» — باسورد المخزن والمفتاح.

على أي ماكينة جديدة، قبل أول بناء:

```bash
export A2_KEYSTORE_FILE=/tmp/2a-debug.b64   # أو A2_KEYSTORE_B64="$(...)"
export A2_STORE_PASSWORD="..."              # من مدخل الـpassphrase
./keystore/restore.sh                       # يكتب keystore/2a-debug.jks + keystore/keystore.properties
```

`restore.sh` بيتحقق من بصمة الشهادة بعد ما يفك الملف، وبيوقف لو مختلفة.

بعد كده:

```bash
./build.sh          # بناء + فحص توقيع الـAPK + sha256
```

`build.sh` بيفشل لو الـAPK طلع متوقّع بمفتاح غير المفتاح المتوقع، فمستحيل تنشر نسخة
التحديث بتاعها مش هيثبت.

كل النسخ من 0.15.0 ورايح لازم تكون بنفس الشهادة:

```
SHA-256: 42:0F:A8:DA:87:AC:D4:96:5C:6C:33:39:6E:8A:7E:93:88:F5:74:DA:5E:69:75:6C:70:0C:F1:F5:71:C4:4C:EF
```

من غير كده أندرويد بيرفض التحديث (`INSTALL_FAILED_UPDATE_INCOMPATIBLE`)، والتحديث الداخلي في
التطبيق بيرفض الملف لأنه بيتأكد من التوقيع قبل التثبيت. المفتاح ده مفتاح تطوير/توزيع مباشر،
مش مفتاح متجر: قبل أي نشر على Google Play اعمل keystore خاص بيك واحفظه بره الريبو.

## إصدار نسخة جديدة

1. زوّد `versionCode` و`versionName` في `app/build.gradle`.
2. `./build.sh` (أو `gradle :app:assembleDebug` لو المفتاح مسترجع بالفعل).
3. ارفع الـAPK على GitHub Release بtag `vX.Y.Z` (الريبو بيستخدم pre-release لكل نسخة، والتطبيق بيقرا `/releases` مش `/releases/latest` عشان كده).
4. سجّل `sha256sum` للـAPK في وصف النشرة عشان أي حد يتأكد من الملف اللي نزّله.

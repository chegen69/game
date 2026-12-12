# راهنمای باز کردن و بیلد پروژه Native اندروید عاموزا

## ساختار پوشه
پروژه Native کاملاً مستقل از نسخه وب (که دست‌نخورده روی شاخه `main` حفظ شده) در پوشه `android-native/` قرار دارد.
هیچ‌گونه WebView، HTML، JavaScript یا React در این پروژه وجود ندارد.

## پیش‌نیازهای سیستم شما برای گرفتن خروجی APK
در محیط ابری فعلی ابزارهای `JDK`، `Gradle` و `Android SDK` نصب نبودند؛ بنابراین سورس‌کد و فایل‌های پروژه به‌طور کامل تولید شده‌اند و برای کامپایل APK مراحل زیر را در سیستم خود یا GitHub Actions انجام دهید:

1. باز کردن پوشه `android-native` در **Android Studio (Ladybug / Meerkat یا جدیدتر)** همراه با **JDK 17** و **Android SDK API 35**.
2. صبر برای Sync کامل Gradle (`gradle-8.9` و `AGP 8.7.3`).
3. برای اجرای تست‌های واحد Kotlin:
   ```bash
   ./gradlew testDebugUnitTest
   ```
4. برای گرفتن خروجی APK آزمایشی (Debug):
   ```bash
   ./gradlew assembleDebug
   ```
   مسیر خروجی: `app/build/outputs/apk/debug/app-debug.apk`
5. برای گرفتن خروجی انتشار (Release - خرید آزمایشی غیرفعال است):
   ```bash
   ./gradlew assembleRelease
   ```

## راهنمای اتصال SDK رسمی ادیوری (Adivery) در آینده
تمام منطق امنیتی، تایید تکمیل، محدودیت روزانه و ۲۵ سکه جایزه هم‌اکنون در فایل زیر پیاده‌سازی شده است:
`app/src/main/java/ir/aamoza/wordgame/data/repository/RewardedAdRepository.kt`

مراحل اتصال بعدی:
1. افزودن مخزن و کتابخانه رسمی ادیوری در `settings.gradle.kts` و `app/build.gradle.kts`.
2. مقداردهی اولیه `Adivery.configure(this, "YOUR_ADIVERY_APP_ID")` در `AamozaApplication.kt`.
3. پیاده‌سازی `AdiveryRewardedAdGateway : RewardedAdGateway` با فراخوانی `Adivery.prepareRewardedAd` و `Adivery.showAd` و برگرداندن `completed = isRewarded` از `onRewardedAdClosed(placementId, isRewarded)`.

## راهنمای اتصال پرداخت کافه‌بازار (Poolakey) یا مایکت
قرارداد در فایل زیر آماده است:
`app/src/main/java/ir/aamoza/wordgame/data/repository/PurchaseRepository.kt`
1. افزودن SDK رسمی Poolakey یا مایکت و پیاده‌سازی اینترفیس `StoreBillingProvider`.
2. اتصال `ReceiptVerifier` به سرور امن شما برای استعلام `purchaseToken` از API توسعه‌دهندگان بازار/مایکت.

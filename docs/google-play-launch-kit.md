# دليل ومحتوى نشر تطبيق «سَدْف» على Google Play — الإصدار 1.3.0 (جاهز للنسخ واللصق)

## 1. بيانات بطاقة المتجر (Store Listing)

### العربية (ar)
- **اسم التطبيق (<= 30 حرفاً):**
  `سَدْف - القرآن والتجويد والصلاة`
- **الوصف المختصر (<= 80 حرفاً):**
  `مصحف 604 صفحة، معلم تجويد 22 درساً، تسميع صوتي، تقويم هجري، أذان وقبلة دون إعلانات`
- **الوصف الكامل:**
  ```
  تطبيق «سَدْف» رفيقك الإسلامي اليومي المتكامل؛ مجاني بالكامل وخالٍ تماماً من الإعلانات.

  أبرز المزايا:
  • مصحف المدينة النبوية كاملاً (604 صفحة و6,236 آية بالرسم العثماني) مع تلوين أحكام التجويد، التفسير الميسر، وبحث شامل فوري في جميع آيات القرآن دون تشكيل أو إنترنت.
  • المُعلّم التفاعلي للتجويد: منهج علمي متكامل من 22 درساً في 7 أبواب شاملة (لغةً واصطلاحاً) + وضع التدريب الحر على أي آية، مع استماع لكبار القراء وتقييم صوتي فوري للتلاوة.
  • التسميع الصوتي الذكي (أسلوب ماهر): سمّع حفظك بصوتك فتظهر الكلمات الصحيحة بالأخضر وتُبرز الأخطاء بالأحمر مع إحصائيات دقة وإتقان.
  • التقويم الهجري وإمساكية رمضان: تقويم شهري يميّز الأيام البيض والاثنين والخميس والمواسم المباركة، إمساكية قابلة للمشاركة نصاً وبطاقة، محوّل هجري ⇄ ميلادي، ومعايرة رؤية الهلال (±2 يوم).
  • مواقيت الصلاة والأذان والقبلة ورادار المساجد: حساب فلكي دقيق مع GPS أو اختيار يدوي، 6 أصوات أذان، بوصلة قبلة تفاعلية، خريطة أقرب المساجد، وويدجت للشاشة الرئيسية.
  • حصن المسلم، أدعيتي الخاصة، المسبحة الذكية، خريطة العبادات الشهرية ومتعقب قضاء الصيام والصلوات، وحلقات الختمة الجماعية.
  • المكتبة الشرعية المسندة (12 قسماً علمياً)، المسارات التعليمية، المسابقة الإسلامية، حاسبة الزكاة والمواريث، ودليل تعليم الوضوء والصلاة خطوة بخطوة.
  • اختصارات رئيسية قابلة للتخصيص، نسخ احتياطي محلي (JSON v2) ومزامنة سحابية اختيارية آمنة.
  ```
- **ما الجديد في الإصدار 1.3.0:**
  `تحديث سَدْف 1.3.0: منهج التجويد التفاعلي الكامل (22 درساً في 7 أبواب لغةً واصطلاحاً)، التقويم الهجري وإمساكية رمضان القابلة للمشاركة، البحث في 6,236 آية، اختصارات رئيسية قابلة للتخصيص، شاشة إعداد أولى، دعم الأجهزة اللوحية، وخريطة العبادات ومتعقب القضاء.`

### English (en-US)
- **App Name:** `Sadaf - Quran, Tajweed & Prayer`
- **Short Description:** `Offline Medina Mushaf, 22-lesson Tajweed coach, Hijri calendar & prayer times`

---

## 2. منتجات الدعم الطوعي داخل التطبيق (In-App Products في Play Console)
من قائمة **Monetize → Products → In-app products → Create product** أنشئ المنتجات الأربعة التالية بنفس المعرّفات حرفياً (One-time consumable):

| Product ID | الاسم العربي | English Name | السعر المقترح |
|---|---|---|---|
| `sadaf_support_tier_1` | مساهمة نور لتطبيق سَدْف | Sadaf Voluntary Support (Small) | $1.99 |
| `sadaf_support_tier_2` | مساهمة بركة لتشغيل سَدْف | Sadaf Server & Audio Support | $4.99 |
| `sadaf_support_tier_3` | مساهمة أثر لتطوير سَدْف | Sadaf Generous Development Support | $9.99 |
| `sadaf_support_tier_4` | راعي صدقة سَدْف الجارية | Sadaf Sadaqah Jariyah Patron | $24.99 |

---

## 3. نموذج أمان البيانات (Data Safety) في Google Play Console
- **Does your app collect or share any of the required user data types?** → **Yes** (عند تفعيل المزامنة السحابية الاختيارية فقط؛ غير مشارَكة مع أطراف ثالثة ولا تُستخدم للإعلانات).
- **Is all of the user data collected by your app encrypted in transit?** → **Yes** (HTTPS / Firebase TLS).
- **Do you provide a way for users to request that their data is deleted?** → **Yes**
  - **Delete account URL:** `https://skandariraqi.github.io/app-fon/delete-account.html`
- **Privacy Policy URL:** `https://skandariraqi.github.io/app-fon/privacy-policy.html`
- **Data Types Collected (Optional / Not Shared / No Ads):**
  - **Personal info → Name & Email address:** Collected only if user opts into Google Sign-In (App functionality & Account management).
  - **Location → Approximate / Precise location:** Used locally for Prayer Times, Qibla, and Nearest Mosques; strictly optional (manual city selection supported); not stored on servers or shared.
  - **Audio → Voice or sound recordings:** Processed transiently only when the user taps the microphone in Tajweed Coach or Maher Voice Recitation; never stored permanently on servers.
  - **App activity / App info & performance:** Synced Khatmah progress, bookmarks, Tadabbur reflections, worship/Qada logs, and minimal session version diagnostics (`/app_telemetry`, signed-in users only — permanently erased upon account deletion).

---

## 4. إعداد التوقيع الآمن والنشر على GitHub و Google Play
1. روابط صفحاتك الرسمية:
   - الموقع التعريفي: `https://skandariraqi.github.io/app-fon/`
   - سياسة الخصوصية: `https://skandariraqi.github.io/app-fon/privacy-policy.html`
   - حذف الحساب: `https://skandariraqi.github.io/app-fon/delete-account.html`
2. **لأتمتة بناء Release APK موقّع وآمن على GitHub Actions** أضف في **Repository Settings → Secrets and variables → Actions**:
   - `RELEASE_KEYSTORE_BASE64`: محتوى ملف مفتاح التوقيع (`my-upload-key.jks`) مشفّراً بـ Base64.
   - `STORE_PASSWORD`: كلمة مرور مخزن المفاتيح.
   - `KEY_PASSWORD`: كلمة مرور المفتاح (`upload`).
   - `GOOGLE_SERVICES_JSON_BASE64`: محتوى ملف `app/google-services.json` مشفّراً بـ Base64.
3. من **Play Console → Setup → App signing** انسخ **SHA-1** و **SHA-256** وأضفهما في **Firebase Console → Project Settings → Your Android App (`com.aistudio.zadulmuslim.kwrypx`)**.
4. كل إصدار جديد على GitHub Actions يُنشر بوسم إصدار مستقل (`v1.3.x`) مما يحفظ عدّاد التحميلات التراكمي للأبد داخل لوحة الإدارة والموقع.

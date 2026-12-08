# دليل ومحتوى نشر تطبيق «سَدْف» على Google Play (جاهز للنسخ واللصق)

## 1. بيانات بطاقة المتجر (Store Listing)

### العربية (ar)
- **اسم التطبيق (<= 30 حرفاً):**
  `سَدْف - القرآن والأذكار والصلاة`
- **الوصف المختصر (<= 80 حرفاً):**
  `مصحف المدينة والتفسير الميسر، 80 قارئاً، تحفيظ، أذان وقبلة ومكتبة دون إعلانات`
- **الوصف الكامل:**
  ```
  تطبيق «سَدْف» رفيقك الإسلامي اليومي؛ مجاني بالكامل وخالٍ تماماً من الإعلانات.

  أبرز المزايا:
  • مصحف المدينة النبوية كاملاً (604 صفحة و6,236 آية بالرسم العثماني) مع التفسير الميسر يعمل دون إنترنت، وخطوط واضحة وألوان ورق مريحة للقراءة الليلية والنهارية.
  • استماع خاشع لأكثر من 80 قارئاً مع إمكانية تحميل السور والصفحات للاستخدام دون اتصال بالإنترنت.
  • استوديو التحفيظ والمراجعة المتباعدة: تسميع مخفي، تحديد أخطاء الحفظ، خطة يومية، وتكرار للآيات.
  • مواقيت الصلاة بدقة عالية (مع GPS أو اختيار يدوي للمدينة)، تنبيهات الأذان قبل الصلاة وعند الوقت، بوصلة القبلة، ورادار أقرب مسجد.
  • أذكار الصباح والمساء والنوم والصلاة، مسبحة إلكترونية بتسجيل يومي وأسبوعي، وحلقات الختمة الجماعية مع العائلة.
  • المكتبة الشرعية المسندة، المسارات التعليمية بشهادات إتمام، بنك المسابقات الإسلامية، حاسبة الزكاة والميراث، ودليل الحج والعمرة.
  • دفتر التدبر ومصمم البطاقات الدعوية عالية الدقة مع المزامنة السحابية الاختيارية والنسخ الاحتياطي المحلي (JSON).
  ```
- **ما الجديد في الإصدار 1.0.0:**
  `الإطلاق الأول لتطبيق سَدْف: مصحف المدينة الكامل والتفسير الميسر دون إنترنت، تلاوات 80 قارئاً، استوديو التحفيظ، مواقيت الصلاة والأذان والقبلة، الأذكار، والمكتبة الشرعية دون إعلانات.`

### English (en-US)
- **App Name:** `Sadaf - Quran, Adhkar & Prayer`
- **Short Description:** `Offline Medina Mushaf & Tafsir, 80 reciters, Hifz, prayer times & Adhkar ad-free`

---

## 2. منتجات الدعم الطوعي داخل التطبيق (In-App Products في Play Console)
من قائمة **Monetize → Products → In-app products → Create product** أنشئ المنتجات الأربعة التالية بنفس المعرّفات حرفياً (One-time consumable):

| Product ID | الاسم العربي | English Name | السعر المقترح |
|---|---|---|---|
| `sadaf_support_tier_1` | مساهمة ميسّرة لتطبيق سَدْف | Sadaf Voluntary Support (Small) | $1.99 |
| `sadaf_support_tier_2` | دعم تشغيل خوادم وتلاوات سَدْف | Sadaf Server & Audio Support | $4.99 |
| `sadaf_support_tier_3` | مساهمة كريمة في تطوير سَدْف | Sadaf Generous Development Support | $9.99 |
| `sadaf_support_tier_4` | وقف ومشاركة في صدقة سَدْف الجارية | Sadaf Sadaqah Jariyah Patron | $24.99 |

---

## 3. نموذج أمان البيانات (Data Safety) في Google Play Console
- **Does your app collect or share any of the required user data types?** → **Yes** (عند تفعيل المزامنة السحابية الاختيارية فقط).
- **Is all of the user data collected by your app encrypted in transit?** → **Yes** (HTTPS / Firebase TLS).
- **Do you provide a way for users to request that their data is deleted?** → **Yes**
  - **Delete account URL:** `https://skandariraqi.github.io/app-fon/delete-account.html`
- **Privacy Policy URL:** `https://skandariraqi.github.io/app-fon/privacy-policy.html`
- **Data Types Collected (Optional / Not Shared with third parties / No Ads):**
  - **Personal info → Name & Email address:** Collected only if user opts into Google Sign-In (App functionality & Account management).
  - **Location → Approximate / Precise location:** Used locally for Prayer Times, Qibla, and Nearest Mosques; optional (user can pick city manually); not shared or sold.
  - **App activity / User content:** Synced Khatmah progress, bookmarks, Tadabbur reflections, and feedback tickets (only when signed in).

---

## 4. خطوات تفعيل تسجيل الدخول والخصوصية خلال 5 دقائق
1. روابط صفحاتك أصبحت حية الآن ومفعلة على:
   - الموقع التعريفي: `https://skandariraqi.github.io/app-fon/`
   - سياسة الخصوصية: `https://skandariraqi.github.io/app-fon/privacy-policy.html`
   - حذف الحساب: `https://skandariraqi.github.io/app-fon/delete-account.html`
2. صدّر ملف **AAB** من قائمة الإعدادات في AI Studio وارفعه في **Google Play Console → Testing → Internal testing**.
3. من **Play Console → Setup → App signing** انسخ **SHA-1** و **SHA-256** وأضفهما في **Firebase Console → Project Settings → Your Android App (`com.aistudio.zadulmuslim.kwrypx`)**.
4. ثبّت التطبيق وسجّل الدخول بحسابك الإداري (`skandar.iraqi@gmail.com`) ثم افتح **الإعدادات ← لوحة الإدارة ← القنوات والنشر** وأدخل روابط قنواتك (تلجرام، واتساب، فيسبوك، إنستغرام) لتظهر فوراً لجميع المستخدمين.

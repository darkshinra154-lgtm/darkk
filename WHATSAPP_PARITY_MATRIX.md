# WHATSAPP_PARITY_MATRIX — Digital Chat (v4.0.0)

| الميزة | الحالة | طبقة التنفيذ | ملاحظات صريحة |
| --- | --- | --- | --- |
| الهوية البصرية **Electric Indigo Social** الموحّدة + `Readex Pro` & `IBM Plex` | `COMPLETE` | Android M3 (`app/` + `owner-admin-android/`) | خطوط `.ttf` مدمجة محلياً وتوحيد كامل للشاشات القديمة والجديدة |
| دعم RTL عربي وLTR متعدد اللغات | `COMPLETE` | Compose `LocalLayoutDirection` | يتحول إلى `NavigationRail` على الشاشات العريضة |
| تسجيل الدخول والتسجيل وتغيير كلمة المرور | `COMPLETE` | `authRoutes.js` | إلغاء الجلسات الأخرى + احترام `registrationEnabled` |
| التحقق بخطوتين (6-digit PIN) وسجل نشاط الأمان | `COMPLETE` | `v3FeatureRoutes.js` + `SecurityCenterScreen.kt` | تجزئة `scrypt` غير متزامنة + حذف `twoFactorPinHash` |
| تنسيق النصوص الغنية (`*bold*`, `_italic_`, `~strike~`, `` `mono` ``, `> quote`) | `COMPLETE` | `RichTextFormatter.kt` + `ChatDetailScreen.kt` | مختبر عبر `V3HelpersTest` |
| تنبيهات روابط الاحتيال المحلية | `COMPLETE` | `ScamAlertHelper.kt` + `ChatDetailScreen.kt` | فحص محلي صريح (بدون ادعاء مضاد فيروسات سحابي) |
| القوائم المخصصة للمحادثات (Chat Lists / Folders) | `COMPLETE` | `v3FeatureRoutes.js` + `CustomChatListsDialog.kt` | متاح من القائمة العلوية لتبويب المحادثات |
| الرسائل المميزة بنجمة (Starred Messages Browser) | `COMPLETE` | `v4FeatureRoutes.js` + `StarredMessagesScreen.kt` | شاشة مستقلة قابلة للفتح من القائمة العلوية والمحادثة |
| بطاقة ملف جهة الاتصال وتصدير نص المحادثة | `COMPLETE` | `v4FeatureRoutes.js` + `ContactProfileSheet.kt` | `@username`، نبذة، بطاقة متجر، وتصدير المحادثة |
| المحادثات المقيدة (منع التحويل وإشارات AI) | `COMPLETE` | `appRoutes.js` + `v3FeatureRoutes.js` | مفروض على الخادم وشارة ظاهرة في الرأس |
| حوكمة المجموعات (15 صلاحية + كتم/تحذير/نقل ملكية/الوضع البطيء/سجل التدقيق) | `COMPLETE` | `v3FeatureRoutes.js` + `v4FeatureRoutes.js` + `GroupGovernanceDialog.kt` | فرض الكتم (`403`) والوضع البطيء (`429`) على الخادم |
| المجتمعات والمجموعات الفرعية | `COMPLETE` | `v4FeatureRoutes.js` + `CommunitiesTab.kt` | `POST /api/communities/:id/subgroups` |
| القنوات: تثبيت المنشورات، استطلاعات وتصويت، تحليلات المشاهدات | `COMPLETE` | `v3FeatureRoutes.js` + `v4FeatureRoutes.js` + `ChannelPollDialog.kt` | مربوط داخل `UpdatesTab.kt` |
| الحالات: خصوصية الجمهور (`contacts_except` / `only`)، كتم، قائمة المشاهدين | `COMPLETE` | `v4FeatureRoutes.js` + `StatusAudienceDialog.kt` | مربوط داخل `UpdatesTab.kt` ومفلتر على الخادم |
| إدارة التخزين والوسائط (`storage/summary`) | `COMPLETE` | `v3FeatureRoutes.js` + `StorageManagerScreen.kt` | استهلاك تقديري لكل محادثة والمرفقات |
| حزمة الأعمال الكاملة v4 (ردود سريعة، تخصيص تصنيفات، بث موجه بالتصنيف، أوقات الغياب، محرك رد آلي حقيقي) | `COMPLETE` | `v3FeatureRoutes.js` + `v4FeatureRoutes.js` + `BusinessSuiteScreen.kt` | الرد الآلي يعمل فعلياً عبر `maybeTriggerBusinessAutoReply` |
| المتجر داخل المحادثة، سلة التسوق، الفاتورة وسجل حالات الطلب | `COMPLETE` | `v4FeatureRoutes.js` + `StorefrontCartDialog.kt` + `OrderInvoiceDialog.kt` | فاتورة صادقة بدون خصم بطاقة وهمي (`paymentMethod: "invoice_cod"`) |
| شريط الصيانة المباشر في تطبيق المستخدم | `COMPLETE` | `MainActivity.kt` + `/api/platform/status` | يعرض رسالة الصيانة المخصصة من تطبيق المالك |
| الإشارات التلقائية `@Meta AI` / `@Digital AI` / `@ai` | `COMPLETE` (حي: `BLOCKED` بدون `GEMINI_API_KEY`) | `aiRoutes.js` + `appRoutes.js` | يعمل في بداية أو وسط الرسالة مع سياق محصور |
| OTP عبر البريد الإلكتروني (Brevo) | `BLOCKED` (بانتظار `BREVO_API_KEY`) | `brevo.js` | جاهز برمجياً ويتطلب مفتاحاً خارجياً |
| مكالمات صوت/فيديو جماعية (LiveKit) | `PARTIAL` (`BLOCKED` بدون مفاتيح وأجهزة) | `livekit.js` + `LiveKitCallManager.kt` | التوقيع على الخادم فقط |
| تطبيق المالك المستقل v4 (إدارة RBAC للأدوار، أحداث الأمان، تحرير الصيانة/الإصدارات، توزيع أنواع الرسائل، التخزين/البث/القوائم) | `COMPLETE` | `owner-admin-android/` | بُني بنجاح بـ `assembleDebug` (37 مهمة) |
| التشفير E2EE الكامل (Signal Protocol) | `NOT IMPLEMENTED` | `SECURITY_NOTES.md` | `e2eeImplemented: false` |
| إشعارات FCM الفورية | `NOT IMPLEMENTED` | `SECURITY_NOTES.md` | `fcmPushEnabled: false` |
| مفاتيح المرور (Passkeys / WebAuthn) | `NOT IMPLEMENTED` | — | يتطلب تهيئة دومين RP وخدمات WebAuthn خارجية |

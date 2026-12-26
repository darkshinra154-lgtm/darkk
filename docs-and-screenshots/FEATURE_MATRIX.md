# FEATURE_MATRIX — Digital Chat (v2.2.0)

تصنيف الحالات بصراحة: `COMPLETE` | `PARTIAL` | `NOT IMPLEMENTED` | `BLOCKED`

| الميزة | الحالة | الطبقة | ملاحظات |
| --- | --- | --- | --- |
| المصادقة (بريد + كلمة مرور + OTP + إلغاء الجلسات) | `COMPLETE` (OTP live: `BLOCKED` بدون `BREVO_API_KEY`) | `server/` + `app/` | تغيير كلمة المرور يُنهي الجلسات الأخرى |
| المحادثات الخاصة والمجموعات والأرشيف والأعلام | `COMPLETE` | `server/` + `app/` | قفل المجموعات وحذفها محكوم بالصلاحيات |
| الإشارات للذكاء الاصطناعي في المجموعات (`@Meta AI`, `@Digital AI`, `@ai`) | `COMPLETE` (الاتصال الحي: `BLOCKED` بدون `GEMINI_API_KEY`) | `aiRoutes.js` + `appRoutes.js` + `ChatDetailScreen.kt` | مختبر آلياً عبر stub على مسار الخادم الكامل |
| التحكم في الذكاء الاصطناعي لكل مجموعة (`aiEnabled`) | `COMPLETE` | `Models.kt` + `GroupInfoScreen.kt` + `appRoutes.js` | مفعّل افتراضياً ويمكن إيقافه من مشرف المجموعة |
| الملصقات (`kind: "sticker"`) والتحقق من روابط الوسائط | `COMPLETE` | `MainActivity.kt` + `appRoutes.js` | يقبل `http:`/`https:` فقط |
| القنوات والحالات وتبديل التفاعلات لكل مستخدم | `COMPLETE` | `appRoutes.js` | يمنع تكرار العد لنفس المستخدم |
| المجتمعات وإدارتها من تطبيق المالك | `COMPLETE` | `appRoutes.js` + `CommunitiesAdminScreen.kt` | عرض/تعديل/حذف للمالك |
| تطبيق المالك المستقل (`owner-admin-android/`) | `COMPLETE` | مشروع Gradle منفصل | بُني بنجاح بـ `assembleDebug` |
| تحكم المالك في AI وإحصائيات 24 ساعة والنسخ الاحتياطي | `COMPLETE` | `OverviewScreen.kt` + `appRoutes.js` + `store.js` | إنشاء/عرض/استعادة النسخ الاحتياطية |
| إنهاء جلسات المستخدم من تطبيق المالك | `COMPLETE` | `UsersScreen.kt` + `appRoutes.js` | مُختبر آلياً في `test_server.js` |
| المكالمات الصوتية/المرئية الجماعية (LiveKit) | `PARTIAL` (`BLOCKED` بدون مفاتيح LiveKit وأجهزة فعلية) | `livekit.js` + `LiveKitCallManager.kt` | التوقيع على الخادم فقط |
| فيديو AI المباشر (MP4) | `PARTIAL` | `/api/ai/video-storyboard` | يولّد Storyboard نصي فقط |
| التشفير من طرف إلى طرف (E2EE / Signal Protocol) | `NOT IMPLEMENTED` | موثّق في `SECURITY_NOTES.md` | `e2eeImplemented: false` |
| إشعارات الدفع الفوري (FCM) | `NOT IMPLEMENTED` | مستبدل بـ SSE + `WorkManager` | `fcmPushEnabled: false` |

# API_DOCUMENTATION — Digital Chat Server (v4.0.0)

القاعدة الافتراضية: `PUBLIC_BASE_URL` أو محلياً `http://127.0.0.1:3000`.
المصادقة: `Authorization: Bearer <token>` لجميع المسارات المحمية. تمرير `?token=` مسموح **فقط** لمسار البث الحي `GET /api/events` (يُرفض بـ `401` على باقي المسارات).

## الصحة والمنصة والبث اللحظي
- `GET /api/health` — حالة الخادم (`version: "4.0.0"`, `v3FeaturesEnabled: true`, `v4FeaturesEnabled: true`, `aiMentionsEnabled: true`, `backupSupported: true`, `firebaseRemoved: true`, `e2eeImplemented: false`, `fcmPushEnabled: false`).
- `GET /api/platform/status` — عام: `maintenanceMode`, `maintenanceMessage`, `registrationEnabled`, `businessFeaturesEnabled`, `minAppVersion`, `latestAppVersion` (`"4.0.0"`).
- `GET /api/events` — تدفق SSE للتحديثات الفورية.
- `GET /api/sync/notifications?since=<timestamp>` — تغذية المزامنة الخلفية بدون FCM.

## المستخدمون والأمان والتخزين
- `GET /api/users/username-available?username=...` و `GET /api/users/by-username/:username`
- `GET /api/security/status`, `POST /api/security/2fa/enable|verify|disable`, `GET /api/security/logs`
- `GET /api/storage/summary`

## المحادثات والقوائم المخصصة وحوكمة المجموعات والمجتمعات (v3 + v4)
- `GET / POST /api/conversations`, `PATCH /api/conversations/:id/flags`, `PATCH /api/conversations/:id/settings`, `DELETE /api/conversations/:id`
- `GET / POST /api/conversations/:id/messages` — يفرض كتم العضو (`403`) والوضع البطيء (`429`) وقفل المشرفين، ويطلق ردود الأعمال الآلية (`maybeTriggerBusinessAutoReply`) في المحادثات الخاصة.
- `GET /api/messages/starred` — جميع الرسائل المميزة بنجمة عبر محادثات المستخدم.
- `GET /api/conversations/:id/export` — تصدير نص المحادثة (يستثني المحذوفة للجميع ورسائل المشاهدة لمرة واحدة).
- `GET / POST /api/chat-lists`, `PATCH / DELETE /api/chat-lists/:id`
- `PATCH /api/conversations/:id/restrict`
- `GET / PATCH /api/conversations/:id/permissions` (15 صلاحية), `POST /api/conversations/:id/share-history`
- `POST /api/conversations/:id/members/:uid/mute` (`minutes`, `0` لإلغاء الكتم)
- `POST /api/conversations/:id/members/:uid/warn` (`reason`)
- `POST /api/conversations/:id/transfer-owner` (`newOwnerUid`)
- `PATCH /api/conversations/:id/slow-mode` (`slowModeSeconds`)
- `GET /api/conversations/:id/moderation-logs`
- `POST /api/communities/:id/subgroups` (`title`, `description`)

## القنوات والحالات (v3 + v4)
- `POST /api/channels/:id/posts`, `PATCH /api/channels/:id/posts/:postId`, `POST .../react`, `POST .../view`, `GET /api/channels/:id/analytics`
- `PATCH /api/channels/:id/posts/:postId/pin` (`pinnedFlag`)
- `POST /api/channels/:id/polls` (`question`, `options`)
- `POST /api/channels/:id/posts/:postId/vote` (`optionIndex`)
- `GET /api/statuses` — يفلتر تلقائياً `excludedUids`, `allowedUids` (`only`), و`mutedStatusUids`.
- `POST /api/statuses/:id/view` — يسجّل المشاهدة مع `viewerTimestamps`.
- `GET /api/statuses/muted`, `POST /api/statuses/mute/:uid`
- `PATCH /api/statuses/:id/audience` (`privacy`, `audienceUids`)
- `GET /api/statuses/:id/viewers`

## حزمة الأعمال والمتجر والفواتير (v3 + v4)
- `GET / PUT /api/business/profile`
- `GET / POST / PATCH / DELETE /api/business/catalog`
- `GET / POST /api/business/orders`, `GET /api/business/orders/:id` (فاتورة كاملة مع `invoiceNumber`, `paymentMethod: "invoice_cod"`, `statusHistory`), `PATCH /api/business/orders/:id/status`
- `GET / PUT /api/business/auto-replies`
- `GET / POST / PATCH / DELETE /api/business/quick-replies`
- `GET / POST / DELETE /api/business/labels`, `PATCH /api/business/labels/:id` (تعيين المحادثات للتصنيف)
- `GET / POST /api/business/broadcasts` (يدعم الاستهداف بالتصنيفات)

## المصادقة والذكاء الاصطناعي والمكالمات
- `POST /api/auth/register`, `/api/auth/login`, `/api/auth/logout`, `/api/auth/otp/send`, `/api/auth/otp/verify`, `/api/auth/password`, `/api/auth/ban-appeal`
- `GET /api/ai/status`, `POST /api/ai/chat`, `/api/ai/voice-reply`, `/api/ai/summarize`, `/api/ai/image`, `/api/ai/video-storyboard`
- `GET / POST /api/call-links`, `DELETE /api/call-links/:code`, `GET /call/:code`, `GET /event/:id`, `POST /api/events/:id/guest-rsvp`, `GET / POST /api/stickers/packs`, `GET /invite/:type/:code`, `GET /join/:code`

## مسارات إدارة المالك (`OWNER_EMAIL` فقط)
- `GET /api/admin/overview`, `GET /api/admin/users`, `GET /api/admin/users/:id/details`, `POST /api/admin/users/:id/revoke-sessions`, `DELETE /api/admin/users/:id`
- `PATCH /api/admin/users/:uid/role` (`user` / `moderator` / `admin`)
- `GET /api/admin/security-summary`, `GET /api/admin/security-events`
- `GET / PATCH /api/admin/platform` (`maintenanceMode`, `maintenanceMessage`, `registrationEnabled`, `businessFeaturesEnabled`, `minAppVersion`, `latestAppVersion`)
- `GET /api/admin/businesses`, `PATCH /api/admin/businesses/:uid/verify`
- `GET /api/admin/analytics/extended`
- `GET / PATCH /api/admin/ai/config`, `GET /api/admin/ai/stats`
- `GET /api/admin/chats/:id/messages`, `PATCH /api/admin/groups/:id`, `GET /api/admin/communities`, `PATCH / DELETE /api/admin/communities/:id`
- `GET / POST /api/admin/backup`

"use strict";

const { cleanString, hashPassword, verifyPassword, newId } = require("./security");
const { isUserOwner, isUserAdmin } = require("./authRoutes");

const RESERVED_USERNAMES = new Set([
  "admin", "owner", "support", "system", "digitalchat", "darkchat",
  "assistant", "ai", "meta", "root", "help", "official", "security",
]);

const DEFAULT_GROUP_PERMISSIONS = {
  sendMessages: true,
  sendImages: true,
  sendVideos: true,
  sendDocs: true,
  sendLinks: true,
  sendStickers: true,
  sendPolls: true,
  createEvents: true,
  pinMessages: false,
  deleteOthers: false,
  editInfo: false,
  addMembers: false,
  removeMembers: false,
  shareHistory: false,
  startCalls: true,
};

const DEFAULT_PLATFORM_CONFIG = {
  maintenanceMode: false,
  maintenanceMessage: "يجري حالياً تحديث المنصة لتحسين الأداء. نعود قريباً.",
  minAppVersion: "1.0.0",
  latestAppVersion: "4.0.0",
  businessFeaturesEnabled: true,
  registrationEnabled: true,
};

function safeUrl(raw) {
  const s = String(raw || "").trim();
  if (!s) return "";
  try {
    const parsed = new URL(s);
    if (parsed.protocol === "http:" || parsed.protocol === "https:") return parsed.toString().slice(0, 600);
    return "";
  } catch {
    return "";
  }
}

async function logSecurityEvent(store, userId, eventType, detail = "") {
  try {
    await store.insert("securityLogs", {
      id: newId("sec"),
      userId: String(userId || ""),
      eventType: cleanString(eventType, 60, "event"),
      detail: cleanString(detail, 240, ""),
      createdAt: Date.now(),
    });
    const list = store.all("securityLogs");
    if (list.length > 2000) {
      list.splice(0, list.length - 2000);
    }
  } catch {
    // Non-fatal security audit failure
  }
}

function getPlatformConfig(store) {
  const saved = store.getConfig("platformConfig", null);
  return { ...DEFAULT_PLATFORM_CONFIG, ...(saved && typeof saved === "object" ? saved : {}) };
}

function normalizeUsername(raw) {
  return String(raw || "")
    .trim()
    .toLowerCase()
    .replace(/^@+/, "");
}

function isValidUsername(u) {
  return /^[a-z0-9._]{3,28}$/.test(u) && !u.includes("..");
}

async function handleV3FeatureRoutes({ store, req, res, pathname, readJson, sendJson, authCtx }) {
  // Public read-only platform status for app launch / maintenance screen
  if (pathname === "/api/platform/status" && req.method === "GET") {
    const cfg = getPlatformConfig(store);
    return sendJson(res, 200, {
      ok: true,
      version: "4.0.0",
      maintenanceMode: Boolean(cfg.maintenanceMode),
      maintenanceMessage: cfg.maintenanceMessage,
      minAppVersion: cfg.minAppVersion,
      latestAppVersion: cfg.latestAppVersion,
      businessFeaturesEnabled: cfg.businessFeaturesEnabled !== false,
      registrationEnabled: cfg.registrationEnabled !== false,
      e2eeImplemented: false,
      fcmPushEnabled: false,
    });
  }

  if (!authCtx) return false;

  const uid = authCtx.user.userId;
  const userIsAdmin = isUserAdmin(authCtx.user);
  const userIsOwner = isUserOwner(authCtx.user);

  // ---- Username availability & lookup ----
  if (pathname === "/api/users/username-available" && req.method === "GET") {
    const raw = req._url.searchParams.get("username") || req._url.searchParams.get("u") || "";
    const uname = normalizeUsername(raw);
    if (!isValidUsername(uname)) {
      return sendJson(res, 200, {
        ok: true,
        username: uname,
        available: false,
        reason: "يجب أن يتكون اسم المستخدم من 3 إلى 28 حرفاً (a-z, 0-9, ., _).",
      });
    }
    if (RESERVED_USERNAMES.has(uname)) {
      return sendJson(res, 200, {
        ok: true,
        username: uname,
        available: false,
        reason: "هذا الاسم محجوز للنظام.",
      });
    }
    const existing = store.all("users").find(
      (u) => normalizeUsername(u.username) === uname && u.userId !== uid
    );
    return sendJson(res, 200, {
      ok: true,
      username: uname,
      available: !existing,
      reason: existing ? "اسم المستخدم مستخدم بالفعل." : "",
    });
  }

  const byUnameMatch = pathname.match(/^\/api\/users\/by-username\/([^/]+)$/);
  if (byUnameMatch && req.method === "GET") {
    const uname = normalizeUsername(decodeURIComponent(byUnameMatch[1]));
    const found = store.all("publicProfiles").find((p) => normalizeUsername(p.username) === uname);
    if (!found) return sendJson(res, 404, { error: "لم يتم العثور على هذا المستخدم." });
    return sendJson(res, 200, { ok: true, item: found });
  }

  // ---- Two-Step Verification (2FA PIN) & Security Logs ----
  if (pathname === "/api/security/status" && req.method === "GET") {
    const u = store.findById("users", uid) || authCtx.user;
    const myLogs = store.filter("securityLogs", (l) => l.userId === uid);
    const last = myLogs.length ? myLogs[myLogs.length - 1] : null;
    return sendJson(res, 200, {
      ok: true,
      twoFactorEnabled: Boolean(u.twoFactorEnabled),
      hasRecoveryEmail: Boolean(u.twoFactorRecoveryEmail),
      recoveryEmailMasked: u.twoFactorRecoveryEmail
        ? String(u.twoFactorRecoveryEmail).replace(/(^.).*(@.*$)/, "$1***$2")
        : "",
      securityEventCount: myLogs.length,
      lastSecurityEvent: last,
    });
  }

  if (pathname === "/api/security/2fa/enable" && req.method === "POST") {
    const body = await readJson(req);
    const pin = String(body.pin || "").trim();
    const recoveryEmail = cleanString(body.recoveryEmail, 120, "").toLowerCase();
    if (!/^\d{6}$/.test(pin)) {
      return sendJson(res, 400, { error: "يجب أن يتكون رمز التحقق بخطوتين من 6 أرقام." });
    }
    const pinHash = await hashPassword(pin);
    await store.replace("users", uid, (prev) => ({
      ...prev,
      twoFactorEnabled: true,
      twoFactorPinHash: pinHash,
      twoFactorRecoveryEmail: recoveryEmail || prev.twoFactorRecoveryEmail || "",
      updatedAt: Date.now(),
    }));
    await logSecurityEvent(store, uid, "2fa:enabled", "تم تفعيل التحقق بخطوتين");
    return sendJson(res, 200, { ok: true, twoFactorEnabled: true });
  }

  if (pathname === "/api/security/2fa/verify" && req.method === "POST") {
    const body = await readJson(req);
    const pin = String(body.pin || "").trim();
    const u = store.findById("users", uid);
    if (!u || !u.twoFactorEnabled || !u.twoFactorPinHash) {
      return sendJson(res, 400, { error: "التحقق بخطوتين غير مفعّل لهذا الحساب." });
    }
    const ok = await verifyPassword(pin, u.twoFactorPinHash);
    if (!ok) {
      await logSecurityEvent(store, uid, "2fa:failed", "محاولة رمز تحقق غير صحيحة");
      return sendJson(res, 403, { error: "رمز التحقق بخطوتين غير صحيح." });
    }
    return sendJson(res, 200, { ok: true, verified: true });
  }

  if (pathname === "/api/security/2fa/disable" && req.method === "POST") {
    const body = await readJson(req);
    const pin = String(body.pin || "").trim();
    const u = store.findById("users", uid);
    if (!u || !u.twoFactorEnabled) return sendJson(res, 200, { ok: true, twoFactorEnabled: false });
    if (u.twoFactorPinHash && !(await verifyPassword(pin, u.twoFactorPinHash))) {
      return sendJson(res, 403, { error: "الرمز الحالي غير صحيح." });
    }
    await store.replace("users", uid, (prev) => ({
      ...prev,
      twoFactorEnabled: false,
      twoFactorPinHash: "",
      updatedAt: Date.now(),
    }));
    await logSecurityEvent(store, uid, "2fa:disabled", "تم تعطيل التحقق بخطوتين");
    return sendJson(res, 200, { ok: true, twoFactorEnabled: false });
  }

  if (pathname === "/api/security/logs" && req.method === "GET") {
    const items = [...store.filter("securityLogs", (l) => l.userId === uid)]
      .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))
      .slice(0, 80);
    return sendJson(res, 200, { ok: true, items });
  }

  // ---- Custom Chat Lists / Folders ----
  if (pathname === "/api/chat-lists" && req.method === "GET") {
    const items = store.filter("customChatLists", (l) => l.ownerUid === uid);
    return sendJson(res, 200, { ok: true, items });
  }

  if (pathname === "/api/chat-lists" && req.method === "POST") {
    const body = await readJson(req);
    const name = cleanString(body.name, 40, "");
    if (!name) return sendJson(res, 400, { error: "اسم القائمة مطلوب." });
    const convIds = Array.isArray(body.conversationIds)
      ? [...new Set(body.conversationIds.map((x) => String(x)).filter(Boolean))].slice(0, 200)
      : [];
    const item = {
      id: newId("lst"),
      ownerUid: uid,
      name,
      conversationIds: convIds,
      createdAt: Date.now(),
      updatedAt: Date.now(),
    };
    await store.insert("customChatLists", item);
    return sendJson(res, 201, { ok: true, item });
  }

  const listIdMatch = pathname.match(/^\/api\/chat-lists\/([^/]+)$/);
  if (listIdMatch && req.method === "PATCH") {
    const id = decodeURIComponent(listIdMatch[1]);
    const existing = store.findById("customChatLists", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "القائمة غير موجودة." });
    const body = await readJson(req);
    const updated = await store.replace("customChatLists", id, (prev) => ({
      ...prev,
      name: typeof body.name === "string" && body.name.trim() ? cleanString(body.name, 40, prev.name) : prev.name,
      conversationIds: Array.isArray(body.conversationIds)
        ? [...new Set(body.conversationIds.map((x) => String(x)).filter(Boolean))].slice(0, 200)
        : prev.conversationIds,
      updatedAt: Date.now(),
    }));
    return sendJson(res, 200, { ok: true, item: updated });
  }

  if (listIdMatch && req.method === "DELETE") {
    const id = decodeURIComponent(listIdMatch[1]);
    const existing = store.findById("customChatLists", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "القائمة غير موجودة." });
    await store.removeWhere("customChatLists", (l) => l.id === id);
    return sendJson(res, 200, { ok: true });
  }

  // ---- Restricted Chats ----
  const restrictMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/restrict$/);
  if (restrictMatch && req.method === "PATCH") {
    const convId = decodeURIComponent(restrictMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || !Array.isArray(conv.memberUids) || !conv.memberUids.includes(uid)) {
      return sendJson(res, 404, { error: "المحادثة غير موجودة." });
    }
    if (conv.conversationType === "group" && !(conv.adminUids || []).includes(uid) && !userIsAdmin) {
      return sendJson(res, 403, { error: "تغيير قيود المجموعة متاح للمشرفين فقط." });
    }
    const body = await readJson(req);
    const nextRestricted = typeof body.restrictedFlag === "boolean" ? body.restrictedFlag : !conv.restrictedFlag;
    const updated = await store.replace("conversations", convId, (prev) => ({
      ...prev,
      restrictedFlag: nextRestricted,
      updatedAt: Date.now(),
    }));
    await logSecurityEvent(store, uid, "chat:restricted_changed", `${convId}:${nextRestricted}`);
    store.notify("conversations", { targetUids: updated.memberUids || [] });
    return sendJson(res, 200, { ok: true, item: updated });
  }

  // ---- Granular Group Permissions ----
  const permsMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/permissions$/);
  if (permsMatch && req.method === "GET") {
    const convId = decodeURIComponent(permsMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || !(conv.memberUids || []).includes(uid)) {
      return sendJson(res, 404, { error: "المحادثة غير موجودة." });
    }
    return sendJson(res, 200, {
      ok: true,
      permissions: { ...DEFAULT_GROUP_PERMISSIONS, ...(conv.permissions || {}) },
    });
  }

  if (permsMatch && req.method === "PATCH") {
    const convId = decodeURIComponent(permsMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || conv.conversationType !== "group") {
      return sendJson(res, 404, { error: "المجموعة غير موجودة." });
    }
    if (!(conv.adminUids || []).includes(uid) && conv.creatorUid !== uid && !userIsAdmin) {
      return sendJson(res, 403, { error: "إدارة صلاحيات المجموعة متاحة للمشرفين فقط." });
    }
    const body = await readJson(req);
    const nextPerms = { ...DEFAULT_GROUP_PERMISSIONS, ...(conv.permissions || {}) };
    for (const key of Object.keys(DEFAULT_GROUP_PERMISSIONS)) {
      if (typeof body[key] === "boolean") nextPerms[key] = body[key];
    }
    const updated = await store.replace("conversations", convId, (prev) => ({
      ...prev,
      permissions: nextPerms,
      onlyAdminsPost: nextPerms.sendMessages === false,
      adminOnlyMessages: nextPerms.sendMessages === false,
      onlyAdminsCanSend: nextPerms.sendMessages === false,
      updatedAt: Date.now(),
    }));
    store.notify("conversations", { targetUids: updated.memberUids || [] });
    return sendJson(res, 200, { ok: true, permissions: nextPerms });
  }

  // ---- Share Recent History to New Group Member ----
  const shareHistMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/share-history$/);
  if (shareHistMatch && req.method === "POST") {
    const convId = decodeURIComponent(shareHistMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || conv.conversationType !== "group") {
      return sendJson(res, 404, { error: "المجموعة غير موجودة." });
    }
    if (!(conv.adminUids || []).includes(uid) && conv.creatorUid !== uid && !userIsAdmin) {
      return sendJson(res, 403, { error: "مشاركة سجل الرسائل متاحة للمشرفين فقط." });
    }
    const body = await readJson(req);
    const count = Math.max(1, Math.min(50, Number(body.count) || 20));
    const targetUid = cleanString(body.targetUid, 80, "");
    const recent = store
      .filter("messages", (m) => m.conversationId === convId && !m.deletedForAll)
      .sort((a, b) => (a.createdAt || 0) - (b.createdAt || 0))
      .slice(-count);
    const sysMsg = {
      id: newId("msg"),
      conversationId: convId,
      senderUid: uid,
      senderName: authCtx.user.displayName || "المشرف",
      body: `تمت مشاركة آخر ${recent.length} رسالة تاريخية مع الأعضاء الجدد.`,
      kind: "system",
      createdAt: Date.now(),
      updatedAt: Date.now(),
    };
    await store.insert("messages", sysMsg);
    await logSecurityEvent(store, uid, "group:history_shared", `${convId}:count=${recent.length}:target=${targetUid}`);
    store.notify("messages", { conversationId: convId, targetUids: conv.memberUids || [] });
    return sendJson(res, 200, { ok: true, sharedCount: recent.length, messages: recent });
  }

  // ---- Channel Post Edit, Per-User Views & Analytics ----
  const chPostEditMatch = pathname.match(/^\/api\/channels\/([^/]+)\/posts\/([^/]+)$/);
  if (chPostEditMatch && req.method === "PATCH") {
    const chId = decodeURIComponent(chPostEditMatch[1]);
    const postId = decodeURIComponent(chPostEditMatch[2]);
    const ch = store.findById("channels", chId);
    const post = store.findById("channelPosts", postId);
    if (!ch || !post || post.channelId !== chId) return sendJson(res, 404, { error: "المنشور غير موجود." });
    if (ch.ownerUid !== uid && !(ch.adminUids || []).includes(uid) && !userIsAdmin) {
      return sendJson(res, 403, { error: "تعديل المنشور متاح لمديري القناة فقط." });
    }
    const body = await readJson(req);
    const text = cleanString(body.body, 2000, post.body);
    const updated = await store.replace("channelPosts", postId, (prev) => ({
      ...prev,
      body: text,
      editedAt: Date.now(),
      updatedAt: Date.now(),
    }));
    store.notify("channelPosts", { channelId: chId });
    return sendJson(res, 200, { ok: true, item: updated });
  }

  const chPostViewMatch = pathname.match(/^\/api\/channels\/([^/]+)\/posts\/([^/]+)\/view$/);
  if (chPostViewMatch && req.method === "POST") {
    const chId = decodeURIComponent(chPostViewMatch[1]);
    const postId = decodeURIComponent(chPostViewMatch[2]);
    const post = store.findById("channelPosts", postId);
    if (!post || post.channelId !== chId) return sendJson(res, 404, { error: "المنشور غير موجود." });
    const updated = await store.replace("channelPosts", postId, (prev) => {
      const viewedBy = Array.isArray(prev.viewedBy) ? [...prev.viewedBy] : [];
      if (!viewedBy.includes(uid)) viewedBy.push(uid);
      return { ...prev, viewedBy, viewsCount: viewedBy.length };
    });
    return sendJson(res, 200, { ok: true, viewsCount: updated.viewsCount || 0 });
  }

  const chAnalyticsMatch = pathname.match(/^\/api\/channels\/([^/]+)\/analytics$/);
  if (chAnalyticsMatch && req.method === "GET") {
    const chId = decodeURIComponent(chAnalyticsMatch[1]);
    const ch = store.findById("channels", chId);
    if (!ch) return sendJson(res, 404, { error: "القناة غير موجودة." });
    if (ch.ownerUid !== uid && !(ch.adminUids || []).includes(uid) && !userIsAdmin) {
      return sendJson(res, 403, { error: "تحليلات القناة متاحة لمديريها فقط." });
    }
    const posts = store.filter("channelPosts", (p) => p.channelId === chId);
    const totalViews = posts.reduce((acc, p) => acc + (Number(p.viewsCount) || (p.viewedBy || []).length), 0);
    const totalReactions = posts.reduce((acc, p) => acc + (Number(p.reactionCount) || (p.reactedBy || []).length), 0);
    const topPosts = [...posts]
      .sort((a, b) => ((b.viewsCount || 0) + (b.reactionCount || 0) * 2) - ((a.viewsCount || 0) + (a.reactionCount || 0) * 2))
      .slice(0, 5)
      .map((p) => ({
        id: p.id,
        bodyPreview: String(p.body || "").slice(0, 80),
        viewsCount: p.viewsCount || (p.viewedBy || []).length,
        reactionCount: p.reactionCount || (p.reactedBy || []).length,
        createdAt: p.createdAt || 0,
      }));
    return sendJson(res, 200, {
      ok: true,
      followerCount: Array.isArray(ch.followerUids) ? ch.followerUids.length : (ch.followerCount || 0),
      postsCount: posts.length,
      totalViews,
      totalReactions,
      topPosts,
    });
  }

  // ---- Storage & Media Summary ----
  if (pathname === "/api/storage/summary" && req.method === "GET") {
    const myConvs = store.filter("conversations", (c) => (c.memberUids || []).includes(uid));
    const perChat = myConvs.map((c) => {
      const msgs = store.filter("messages", (m) => m.conversationId === c.id);
      const mediaCount = msgs.filter((m) => m.kind && m.kind !== "text" && m.kind !== "system").length;
      const estimatedBytes = msgs.reduce((sum, m) => sum + Buffer.byteLength(JSON.stringify(m), "utf8"), 0);
      return {
        conversationId: c.id,
        title: c.title || "محادثة",
        conversationType: c.conversationType || "direct",
        messageCount: msgs.length,
        mediaCount,
        estimatedBytes,
      };
    }).sort((a, b) => b.estimatedBytes - a.estimatedBytes);
    const myUploads = store.filter("media", (m) => m.ownerUid === uid);
    const uploadsBytes = myUploads.reduce((sum, m) => sum + (Number(m.sizeBytes) || 0), 0);
    return sendJson(res, 200, {
      ok: true,
      totalEstimatedBytes: perChat.reduce((s, x) => s + x.estimatedBytes, 0) + uploadsBytes,
      uploadsCount: myUploads.length,
      uploadsBytes,
      perChat,
    });
  }

  // ---- Complete Business Suite ----
  if (pathname === "/api/business/profile" && req.method === "GET") {
    const targetUid = req._url.searchParams.get("uid") || uid;
    const item = store.all("businessProfiles").find((b) => b.ownerUid === targetUid) || null;
    return sendJson(res, 200, { ok: true, item });
  }

  if (pathname === "/api/business/profile" && req.method === "PUT") {
    const body = await readJson(req);
    const existing = store.all("businessProfiles").find((b) => b.ownerUid === uid);
    const now = Date.now();
    const record = {
      id: existing ? existing.id : newId("biz"),
      ownerUid: uid,
      businessName: cleanString(body.businessName, 80, authCtx.user.displayName || "متجر"),
      description: cleanString(body.description, 400, ""),
      category: cleanString(body.category, 60, "عام"),
      address: cleanString(body.address, 200, ""),
      website: safeUrl(body.website),
      contactEmail: cleanString(body.contactEmail, 120, authCtx.user.email || ""),
      contactPhone: cleanString(body.contactPhone, 30, ""),
      businessHours: cleanString(body.businessHours, 160, "09:00 - 18:00"),
      verified: existing ? Boolean(existing.verified) : false,
      updatedAt: now,
      createdAt: existing ? existing.createdAt : now,
    };
    if (existing) {
      await store.replace("businessProfiles", existing.id, () => record);
    } else {
      await store.insert("businessProfiles", record);
    }
    return sendJson(res, 200, { ok: true, item: record });
  }

  if (pathname === "/api/business/catalog" && req.method === "GET") {
    const ownerFilter = req._url.searchParams.get("ownerUid");
    const items = ownerFilter
      ? store.filter("catalogItems", (i) => i.ownerUid === ownerFilter && i.available !== false)
      : store.filter("catalogItems", (i) => i.ownerUid === uid);
    return sendJson(res, 200, { ok: true, items: items.sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0)) });
  }

  if (pathname === "/api/business/catalog" && req.method === "POST") {
    const body = await readJson(req);
    const name = cleanString(body.name, 80, "");
    if (!name) return sendJson(res, 400, { error: "اسم المنتج أو الخدمة مطلوب." });
    const item = {
      id: newId("cat"),
      ownerUid: uid,
      name,
      description: cleanString(body.description, 400, ""),
      price: Math.max(0, Number(body.price) || 0),
      currency: cleanString(body.currency, 8, "SAR"),
      category: cleanString(body.category, 40, "عام"),
      collectionName: cleanString(body.collectionName, 50, ""),
      sku: cleanString(body.sku, 40, ""),
      mediaUrl: safeUrl(body.mediaUrl),
      isService: Boolean(body.isService),
      available: body.available !== false,
      createdAt: Date.now(),
      updatedAt: Date.now(),
    };
    await store.insert("catalogItems", item);
    return sendJson(res, 201, { ok: true, item });
  }

  const catMatch = pathname.match(/^\/api\/business\/catalog\/([^/]+)$/);
  if (catMatch && req.method === "PATCH") {
    const id = decodeURIComponent(catMatch[1]);
    const existing = store.findById("catalogItems", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "العنصر غير موجود." });
    const body = await readJson(req);
    const updated = await store.replace("catalogItems", id, (prev) => ({
      ...prev,
      name: typeof body.name === "string" && body.name.trim() ? cleanString(body.name, 80, prev.name) : prev.name,
      description: typeof body.description === "string" ? cleanString(body.description, 400, prev.description) : prev.description,
      price: body.price !== undefined ? Math.max(0, Number(body.price) || 0) : prev.price,
      currency: typeof body.currency === "string" ? cleanString(body.currency, 8, prev.currency) : prev.currency,
      available: typeof body.available === "boolean" ? body.available : prev.available,
      updatedAt: Date.now(),
    }));
    return sendJson(res, 200, { ok: true, item: updated });
  }

  if (catMatch && req.method === "DELETE") {
    const id = decodeURIComponent(catMatch[1]);
    const existing = store.findById("catalogItems", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "العنصر غير موجود." });
    await store.removeWhere("catalogItems", (i) => i.id === id);
    return sendJson(res, 200, { ok: true });
  }

  if (pathname === "/api/business/orders" && req.method === "GET") {
    const items = store
      .filter("orders", (o) => o.buyerUid === uid || o.businessUid === uid)
      .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0));
    return sendJson(res, 200, { ok: true, items });
  }

  if (pathname === "/api/business/orders" && req.method === "POST") {
    const body = await readJson(req);
    const businessUid = cleanString(body.businessUid, 80, "");
    const rawItems = Array.isArray(body.items) ? body.items : [];
    if (!businessUid || rawItems.length === 0) {
      return sendJson(res, 400, { error: "بيانات الطلب غير مكتملة." });
    }
    const items = rawItems.slice(0, 50).map((it) => {
      const cat = store.findById("catalogItems", String(it.itemId || ""));
      const qty = Math.max(1, Math.min(999, Number(it.quantity) || 1));
      const price = cat ? Number(cat.price) || 0 : Math.max(0, Number(it.price) || 0);
      return {
        itemId: cat ? cat.id : cleanString(it.itemId, 60, ""),
        name: cat ? cat.name : cleanString(it.name, 80, "منتج"),
        quantity: qty,
        price,
        lineTotal: Math.round(price * qty * 100) / 100,
      };
    });
    const subtotal = Math.round(items.reduce((s, i) => s + i.lineTotal, 0) * 100) / 100;
    const discount = Math.max(0, Math.min(subtotal, Number(body.discount) || 0));
    const order = {
      id: newId("ord"),
      buyerUid: uid,
      buyerName: authCtx.user.displayName || "عميل",
      businessUid,
      items,
      subtotal,
      discount,
      total: Math.round((subtotal - discount) * 100) / 100,
      currency: cleanString(body.currency, 8, "SAR"),
      note: cleanString(body.note, 300, ""),
      status: "pending",
      createdAt: Date.now(),
      updatedAt: Date.now(),
    };
    await store.insert("orders", order);
    return sendJson(res, 201, { ok: true, item: order });
  }

  const orderStatusMatch = pathname.match(/^\/api\/business\/orders\/([^/]+)\/status$/);
  if (orderStatusMatch && req.method === "PATCH") {
    const id = decodeURIComponent(orderStatusMatch[1]);
    const existing = store.findById("orders", id);
    if (!existing) return sendJson(res, 404, { error: "الطلب غير موجود." });
    if (existing.businessUid !== uid && existing.buyerUid !== uid && !userIsAdmin) {
      return sendJson(res, 403, { error: "غير مصرح بتحديث هذا الطلب." });
    }
    const body = await readJson(req);
    const allowed = new Set(["pending", "confirmed", "fulfilled", "cancelled"]);
    const nextStatus = allowed.has(body.status) ? body.status : existing.status;
    if (existing.buyerUid === uid && existing.businessUid !== uid && nextStatus !== "cancelled") {
      return sendJson(res, 403, { error: "يمكن للمشتري إلغاء الطلب فقط." });
    }
    const updated = await store.replace("orders", id, (prev) => {
      const now = Date.now();
      const history = Array.isArray(prev.statusHistory) && prev.statusHistory.length > 0
        ? [...prev.statusHistory]
        : [{ status: prev.status || "pending", at: prev.createdAt || now }];
      if (history[history.length - 1]?.status !== nextStatus) {
        history.push({ status: nextStatus, at: now, actorUid: uid });
      }
      return {
        ...prev,
        status: nextStatus,
        statusHistory: history,
        updatedAt: now,
      };
    });
    return sendJson(res, 200, { ok: true, item: updated });
  }

  if (pathname === "/api/business/auto-replies" && req.method === "GET") {
    const item = store.all("autoReplies").find((a) => a.ownerUid === uid) || {
      ownerUid: uid,
      greetingEnabled: false,
      greetingText: "مرحباً بك! يسعدنا تواصلك معنا.",
      awayEnabled: false,
      awayText: "نحن خارج ساعات العمل حالياً وسنرد عليك قريباً.",
      awayStartHour: 22,
      awayEndHour: 8,
    };
    return sendJson(res, 200, { ok: true, item });
  }

  if (pathname === "/api/business/auto-replies" && req.method === "PUT") {
    const body = await readJson(req);
    const existing = store.all("autoReplies").find((a) => a.ownerUid === uid);
    const record = {
      id: existing ? existing.id : newId("arp"),
      ownerUid: uid,
      greetingEnabled: Boolean(body.greetingEnabled),
      greetingText: cleanString(body.greetingText, 400, "مرحباً بك!"),
      awayEnabled: Boolean(body.awayEnabled),
      awayText: cleanString(body.awayText, 400, "نحن غير متاحين حالياً."),
      awayStartHour: Math.max(0, Math.min(23, Number(body.awayStartHour) || 22)),
      awayEndHour: Math.max(0, Math.min(23, Number(body.awayEndHour) || 8)),
      updatedAt: Date.now(),
    };
    if (existing) {
      await store.replace("autoReplies", existing.id, () => record);
    } else {
      await store.insert("autoReplies", record);
    }
    return sendJson(res, 200, { ok: true, item: record });
  }

  if (pathname === "/api/business/labels" && req.method === "GET") {
    return sendJson(res, 200, { ok: true, items: store.filter("customerLabels", (l) => l.ownerUid === uid) });
  }

  if (pathname === "/api/business/labels" && req.method === "POST") {
    const body = await readJson(req);
    const name = cleanString(body.name, 40, "");
    if (!name) return sendJson(res, 400, { error: "اسم التصنيف مطلوب." });
    const item = {
      id: newId("lbl"),
      ownerUid: uid,
      name,
      colorHex: /^#[0-9A-Fa-f]{6}$/.test(String(body.colorHex || "")) ? body.colorHex : "#6366F1",
      conversationIds: Array.isArray(body.conversationIds) ? body.conversationIds.map(String) : [],
      createdAt: Date.now(),
    };
    await store.insert("customerLabels", item);
    return sendJson(res, 201, { ok: true, item });
  }

  const lblMatch = pathname.match(/^\/api\/business\/labels\/([^/]+)$/);
  if (lblMatch && req.method === "DELETE") {
    const id = decodeURIComponent(lblMatch[1]);
    const existing = store.findById("customerLabels", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "التصنيف غير موجود." });
    await store.removeWhere("customerLabels", (l) => l.id === id);
    return sendJson(res, 200, { ok: true });
  }

  if (pathname === "/api/business/broadcasts" && req.method === "GET") {
    const items = store
      .filter("broadcastCampaigns", (b) => b.ownerUid === uid)
      .sort((a, b) => (b.sentAt || 0) - (a.sentAt || 0));
    return sendJson(res, 200, { ok: true, items });
  }

  if (pathname === "/api/business/broadcasts" && req.method === "POST") {
    const body = await readJson(req);
    const title = cleanString(body.title, 80, "حملة بث");
    const text = cleanString(body.body, 1500, "");
    if (!text) return sendJson(res, 400, { error: "نص رسالة البث مطلوب." });
    const labelId = cleanString(body.targetLabelId, 60, "");
    let targetConvs = store.filter(
      "conversations",
      (c) => c.conversationType === "direct" && (c.memberUids || []).includes(uid)
    );
    if (labelId) {
      const lbl = store.findById("customerLabels", labelId);
      if (lbl && lbl.ownerUid === uid) {
        const set = new Set(lbl.conversationIds || []);
        targetConvs = targetConvs.filter((c) => set.has(c.id));
      }
    }
    const now = Date.now();
    let delivered = 0;
    for (const conv of targetConvs.slice(0, 100)) {
      const msg = {
        id: newId("msg"),
        conversationId: conv.id,
        senderUid: uid,
        senderName: authCtx.user.displayName || "الأعمال",
        body: text,
        kind: "text",
        isBroadcast: true,
        createdAt: now,
        updatedAt: now,
      };
      await store.insert("messages", msg);
      await store.replace("conversations", conv.id, (prev) => ({
        ...prev,
        lastMessageText: text.slice(0, 120),
        lastMessageSenderUid: uid,
        updatedAt: now,
      }));
      store.notify("messages", { conversationId: conv.id, targetUids: conv.memberUids || [] });
      delivered++;
    }
    const campaign = {
      id: newId("brc"),
      ownerUid: uid,
      title,
      body: text,
      targetLabelId: labelId,
      recipientCount: delivered,
      sentAt: now,
    };
    await store.insert("broadcastCampaigns", campaign);
    return sendJson(res, 201, { ok: true, item: campaign });
  }

  // ---- Owner Admin v3 Platform Controls ----
  if (pathname === "/api/admin/platform" && req.method === "GET") {
    if (!userIsOwner) return sendJson(res, 403, { error: "متاح لمالك التطبيق فقط." });
    return sendJson(res, 200, { ok: true, config: getPlatformConfig(store) });
  }

  if (pathname === "/api/admin/platform" && req.method === "PATCH") {
    if (!userIsOwner) return sendJson(res, 403, { error: "متاح لمالك التطبيق فقط." });
    const body = await readJson(req);
    const current = getPlatformConfig(store);
    const next = {
      maintenanceMode: typeof body.maintenanceMode === "boolean" ? body.maintenanceMode : current.maintenanceMode,
      maintenanceMessage: typeof body.maintenanceMessage === "string"
        ? cleanString(body.maintenanceMessage, 300, current.maintenanceMessage)
        : current.maintenanceMessage,
      minAppVersion: typeof body.minAppVersion === "string"
        ? cleanString(body.minAppVersion, 20, current.minAppVersion)
        : current.minAppVersion,
      latestAppVersion: typeof body.latestAppVersion === "string"
        ? cleanString(body.latestAppVersion, 20, current.latestAppVersion)
        : current.latestAppVersion,
      businessFeaturesEnabled: typeof body.businessFeaturesEnabled === "boolean"
        ? body.businessFeaturesEnabled
        : current.businessFeaturesEnabled,
      registrationEnabled: typeof body.registrationEnabled === "boolean"
        ? body.registrationEnabled
        : current.registrationEnabled,
    };
    await store.setConfig("platformConfig", next);
    await store.insert("adminLogs", {
      id: newId("log"),
      actorUid: uid,
      actorEmail: authCtx.user.email,
      action: "platform:config_updated",
      targetType: "platform",
      targetId: "global",
      note: `maintenance=${next.maintenanceMode}, reg=${next.registrationEnabled}, biz=${next.businessFeaturesEnabled}`,
      createdAt: Date.now(),
    });
    return sendJson(res, 200, { ok: true, config: next });
  }

  if (pathname === "/api/admin/businesses" && req.method === "GET") {
    if (!userIsOwner) return sendJson(res, 403, { error: "متاح لمالك التطبيق فقط." });
    const items = store.all("businessProfiles").map((b) => ({
      ...b,
      catalogCount: store.filter("catalogItems", (i) => i.ownerUid === b.ownerUid).length,
      ordersCount: store.filter("orders", (o) => o.businessUid === b.ownerUid).length,
    }));
    return sendJson(res, 200, { ok: true, items });
  }

  const bizVerifyMatch = pathname.match(/^\/api\/admin\/businesses\/([^/]+)\/verify$/);
  if (bizVerifyMatch && req.method === "PATCH") {
    if (!userIsOwner) return sendJson(res, 403, { error: "متاح لمالك التطبيق فقط." });
    const targetOwnerUid = decodeURIComponent(bizVerifyMatch[1]);
    const existing = store.all("businessProfiles").find((b) => b.ownerUid === targetOwnerUid);
    if (!existing) return sendJson(res, 404, { error: "النشاط التجاري غير موجود." });
    const body = await readJson(req);
    const updated = await store.replace("businessProfiles", existing.id, (prev) => ({
      ...prev,
      verified: typeof body.verified === "boolean" ? body.verified : !prev.verified,
      updatedAt: Date.now(),
    }));
    return sendJson(res, 200, { ok: true, item: updated });
  }

  if (pathname === "/api/admin/security-summary" && req.method === "GET") {
    if (!userIsOwner) return sendJson(res, 403, { error: "متاح لمالك التطبيق فقط." });
    const users = store.all("users");
    const convs = store.all("conversations");
    const twoFaCount = users.filter((u) => Boolean(u.twoFactorEnabled)).length;
    const restrictedChats = convs.filter((c) => Boolean(c.restrictedFlag)).length;
    const secLogs = store.all("securityLogs");
    return sendJson(res, 200, {
      ok: true,
      twoFaUsers: twoFaCount,
      totalUsers: users.length,
      restrictedChats,
      securityEventsCount: secLogs.length,
      recentSecurityEvents: [...secLogs].sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0)).slice(0, 15),
    });
  }

  if (pathname === "/api/admin/analytics/extended" && req.method === "GET") {
    if (!userIsOwner) return sendJson(res, 403, { error: "متاح لمالك التطبيق فقط." });
    const msgs = store.all("messages");
    const byKind = {};
    for (const m of msgs) {
      const k = m.kind || "text";
      byKind[k] = (byKind[k] || 0) + 1;
    }
    return sendJson(res, 200, {
      ok: true,
      messagesByKind: byKind,
      businessCount: store.all("businessProfiles").length,
      catalogItemsCount: store.all("catalogItems").length,
      ordersCount: store.all("orders").length,
      broadcastsCount: store.all("broadcastCampaigns").length,
      customListsCount: store.all("customChatLists").length,
      uploadsBytes: store.all("media").reduce((s, m) => s + (Number(m.sizeBytes) || 0), 0),
    });
  }

  return false;
}

module.exports = { handleV3FeatureRoutes, DEFAULT_GROUP_PERMISSIONS, logSecurityEvent };

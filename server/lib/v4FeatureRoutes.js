"use strict";

const { cleanString, newId, newInviteCode } = require("./security");
const { isUserOwner, isUserAdmin } = require("./authRoutes");
const { logSecurityEvent } = require("./v3FeatureRoutes");
const { buildInviteUrl } = require("./inviteLinks");

function isHourInRange(hour, startHour, endHour) {
  const h = Number(hour) || 0;
  const s = Number(startHour) || 0;
  const e = Number(endHour) || 0;
  if (s === e) return false;
  if (s < e) return h >= s && h < e;
  return h >= s || h < e;
}

/**
 * Server-side Business Auto-Reply Engine.
 * Fires Greeting (once per 24h per conversation) or Away message (during configured hours).
 * Uses `isAutoReply: true` and `autoReplyLog` to strictly prevent reply loops.
 */
async function maybeTriggerBusinessAutoReply({ store, conv, incomingMsg }) {
  try {
    if (!conv || conv.conversationType !== "direct") return false;
    if (!incomingMsg || incomingMsg.isAutoReply || incomingMsg.kind !== "text") return false;
    const members = Array.isArray(conv.memberUids) ? conv.memberUids : [];
    const recipientUid = members.find((m) => m !== incomingMsg.senderUid);
    if (!recipientUid) return false;

    const rule = store.all("autoReplies").find((r) => r.ownerUid === recipientUid);
    if (!rule || (!rule.greetingEnabled && !rule.awayEnabled)) return false;

    const now = Date.now();
    const hour = new Date(now).getHours();
    let mode = null;
    let replyText = "";

    if (rule.awayEnabled && isHourInRange(hour, rule.awayStartHour, rule.awayEndHour)) {
      mode = "away";
      replyText = cleanString(rule.awayText, 400, "");
    } else if (rule.greetingEnabled) {
      mode = "greeting";
      replyText = cleanString(rule.greetingText, 400, "");
    }
    if (!mode || !replyText) return false;

    const cooldownMs = mode === "greeting" ? 24 * 60 * 60 * 1000 : 2 * 60 * 60 * 1000;
    const logKey = `${conv.id}__${recipientUid}__${mode}`;
    const existingLog = store.all("autoReplyLog").find((l) => l.key === logKey);
    if (existingLog && now - (existingLog.lastSentAt || 0) < cooldownMs) {
      return false;
    }

    const bizUser = store.findById("users", recipientUid);
    const bizProfile = store.all("businessProfiles").find((b) => b.ownerUid === recipientUid);
    const senderName = (bizProfile && bizProfile.businessName) || (bizUser && bizUser.displayName) || "الأعمال";

    const replyMsg = {
      id: newId("msg"),
      conversationId: conv.id,
      senderUid: recipientUid,
      senderName,
      memberUids: members,
      body: replyText,
      kind: "text",
      isAutoReply: true,
      autoReplyMode: mode,
      deliveryState: "delivered",
      readBy: { [recipientUid]: now },
      starredBy: [],
      keptBy: [],
      reactions: {},
      createdAt: now + 5,
      updatedAt: now + 5,
    };
    await store.insert("messages", replyMsg);
    await store.replace("conversations", conv.id, (prev) => ({
      ...prev,
      lastMessageText: replyText.slice(0, 120),
      lastMessageSenderUid: recipientUid,
      lastMessageKind: "text",
      updatedAt: now + 5,
    }));
    await store.upsert(
      "autoReplyLog",
      (l) => l.key === logKey,
      (prev) => ({
        id: prev ? prev.id : newId("arl"),
        key: logKey,
        conversationId: conv.id,
        businessUid: recipientUid,
        mode,
        lastSentAt: now,
      })
    );
    store.notify("messages", { conversationId: conv.id, targetUids: members });
    store.notify("conversations", { targetUids: members });
    return true;
  } catch {
    return false;
  }
}

async function addGroupSystemNotice(store, conv, text) {
  const now = Date.now();
  const sys = {
    id: newId("msg"),
    conversationId: conv.id,
    senderUid: "system",
    senderName: "Digital Chat",
    memberUids: conv.memberUids || [],
    body: text,
    kind: "system",
    deliveryState: "sent",
    reactions: {},
    readBy: {},
    starredBy: [],
    keptBy: [],
    createdAt: now,
    updatedAt: now,
  };
  await store.insert("messages", sys);
  await store.replace("conversations", conv.id, (prev) => ({
    ...prev,
    lastMessageText: text.slice(0, 120),
    lastMessageSenderUid: "system",
    lastMessageKind: "system",
    updatedAt: now,
  }));
  store.notify("messages", { conversationId: conv.id, targetUids: conv.memberUids || [] });
  store.notify("conversations", { targetUids: conv.memberUids || [] });
}

async function handleV4FeatureRoutes({ store, req, res, pathname, readJson, sendJson, authCtx }) {
  if (!authCtx) return false;

  const uid = authCtx.user.userId;
  const userIsAdmin = isUserAdmin(authCtx.user);
  const userIsOwner = isUserOwner(authCtx.user);

  // ---- Business Quick Replies CRUD ----
  if (pathname === "/api/business/quick-replies" && req.method === "GET") {
    const items = store
      .filter("quickReplies", (q) => q.ownerUid === uid)
      .sort((a, b) => (b.updatedAt || 0) - (a.updatedAt || 0));
    return sendJson(res, 200, { ok: true, items });
  }

  if (pathname === "/api/business/quick-replies" && req.method === "POST") {
    const body = await readJson(req);
    const shortcut = cleanString(body.shortcut, 32, "").toLowerCase().replace(/^\/+/, "").replace(/\s+/g, "_");
    const message = cleanString(body.message, 1500, "");
    if (!shortcut || !message) {
      return sendJson(res, 400, { error: "أدخل الاختصار ونص الرد السريع." });
    }
    const now = Date.now();
    const item = {
      id: newId("qr"),
      ownerUid: uid,
      shortcut,
      message,
      createdAt: now,
      updatedAt: now,
    };
    await store.insert("quickReplies", item);
    return sendJson(res, 201, { ok: true, item });
  }

  const qrMatch = pathname.match(/^\/api\/business\/quick-replies\/([^/]+)$/);
  if (qrMatch && req.method === "PATCH") {
    const id = decodeURIComponent(qrMatch[1]);
    const existing = store.findById("quickReplies", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "الرد السريع غير موجود." });
    const body = await readJson(req);
    const updated = await store.replace("quickReplies", id, (prev) => ({
      ...prev,
      shortcut: typeof body.shortcut === "string" && body.shortcut.trim()
        ? cleanString(body.shortcut, 32, prev.shortcut).toLowerCase().replace(/^\/+/, "").replace(/\s+/g, "_")
        : prev.shortcut,
      message: typeof body.message === "string" && body.message.trim()
        ? cleanString(body.message, 1500, prev.message)
        : prev.message,
      updatedAt: Date.now(),
    }));
    return sendJson(res, 200, { ok: true, item: updated });
  }

  if (qrMatch && req.method === "DELETE") {
    const id = decodeURIComponent(qrMatch[1]);
    const existing = store.findById("quickReplies", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "الرد السريع غير موجود." });
    await store.removeWhere("quickReplies", (q) => q.id === id);
    return sendJson(res, 200, { ok: true });
  }

  // ---- Customer Label Assignment (connects labels to real broadcasts) ----
  const lblPatchMatch = pathname.match(/^\/api\/business\/labels\/([^/]+)$/);
  if (lblPatchMatch && req.method === "PATCH") {
    const id = decodeURIComponent(lblPatchMatch[1]);
    const existing = store.findById("customerLabels", id);
    if (!existing || existing.ownerUid !== uid) return sendJson(res, 404, { error: "التصنيف غير موجود." });
    const body = await readJson(req);
    const updated = await store.replace("customerLabels", id, (prev) => ({
      ...prev,
      name: typeof body.name === "string" && body.name.trim() ? cleanString(body.name, 40, prev.name) : prev.name,
      colorHex: /^#[0-9A-Fa-f]{6}$/.test(String(body.colorHex || "")) ? body.colorHex : prev.colorHex,
      conversationIds: Array.isArray(body.conversationIds)
        ? [...new Set(body.conversationIds.map(String).filter(Boolean))].slice(0, 500)
        : prev.conversationIds,
      updatedAt: Date.now(),
    }));
    return sendJson(res, 200, { ok: true, item: updated });
  }

  // ---- Order Details & Invoice ----
  const orderDetailMatch = pathname.match(/^\/api\/business\/orders\/([^/]+)$/);
  if (orderDetailMatch && req.method === "GET") {
    const id = decodeURIComponent(orderDetailMatch[1]);
    const order = store.findById("orders", id);
    if (!order) return sendJson(res, 404, { error: "الطلب غير موجود." });
    if (order.buyerUid !== uid && order.businessUid !== uid && !userIsAdmin) {
      return sendJson(res, 403, { error: "غير مصرح بعرض هذا الطلب." });
    }
    const biz = store.all("businessProfiles").find((b) => b.ownerUid === order.businessUid);
    const invoiceNumber = `INV-${String(order.id || "").slice(-6).toUpperCase()}`;
    const history = Array.isArray(order.statusHistory) && order.statusHistory.length > 0
      ? order.statusHistory
      : [{ status: order.status || "pending", at: order.createdAt || Date.now() }];
    return sendJson(res, 200, {
      ok: true,
      item: {
        ...order,
        invoiceNumber,
        businessName: (biz && biz.businessName) || "متجر ديجيتال شات",
        paymentMethod: "invoice_cod",
        paymentNote: "فاتورة طلب / تأكيد عند الاستلام (لا يتم خصم بطاقة داخل التطبيق)",
        statusHistory: history,
      },
    });
  }

  // ---- Group Governance: Mute, Warn, Transfer Owner, Slow Mode, Logs ----
  const muteMemberMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/members\/([^/]+)\/mute$/);
  if (muteMemberMatch && req.method === "POST") {
    const convId = decodeURIComponent(muteMemberMatch[1]);
    const targetUid = decodeURIComponent(muteMemberMatch[2]);
    const conv = store.findById("conversations", convId);
    if (!conv || conv.conversationType !== "group") return sendJson(res, 404, { error: "المجموعة غير موجودة." });
    const isConvAdmin = (conv.adminUids || []).includes(uid) || conv.creatorUid === uid || userIsAdmin;
    if (!isConvAdmin) return sendJson(res, 403, { error: "كتم الأعضاء متاح للمشرفين فقط." });
    if (targetUid === conv.creatorUid) return sendJson(res, 400, { error: "لا يمكن كتم مالك المجموعة." });

    const body = await readJson(req);
    const minutes = Math.max(0, Math.min(43200, Number(body.minutes) || 0)); // max 30 days, 0 = unmute
    const mutedUntil = minutes > 0 ? Date.now() + minutes * 60_000 : 0;
    const updated = await store.replace("conversations", convId, (prev) => {
      const map = { ...(prev.mutedMembers || {}) };
      if (mutedUntil > 0) map[targetUid] = mutedUntil;
      else delete map[targetUid];
      return { ...prev, mutedMembers: map, updatedAt: Date.now() };
    });
    await store.insert("groupModerationLogs", {
      id: newId("gmod"),
      conversationId: convId,
      actorUid: uid,
      targetUid,
      action: mutedUntil > 0 ? "mute" : "unmute",
      detail: mutedUntil > 0 ? `كتم لمدة ${minutes} دقيقة` : "إلغاء الكتم",
      createdAt: Date.now(),
    });
    store.notify("conversations", { targetUids: updated.memberUids || [] });
    return sendJson(res, 200, { ok: true, mutedUntil });
  }

  const warnMemberMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/members\/([^/]+)\/warn$/);
  if (warnMemberMatch && req.method === "POST") {
    const convId = decodeURIComponent(warnMemberMatch[1]);
    const targetUid = decodeURIComponent(warnMemberMatch[2]);
    const conv = store.findById("conversations", convId);
    if (!conv || conv.conversationType !== "group") return sendJson(res, 404, { error: "المجموعة غير موجودة." });
    const isConvAdmin = (conv.adminUids || []).includes(uid) || conv.creatorUid === uid || userIsAdmin;
    if (!isConvAdmin) return sendJson(res, 403, { error: "إرسال التحذير متاح للمشرفين فقط." });
    const body = await readJson(req);
    const reason = cleanString(body.reason, 200, "مخالفة قواعد المجموعة");
    const targetUser = store.findById("users", targetUid);
    const log = {
      id: newId("gmod"),
      conversationId: convId,
      actorUid: uid,
      targetUid,
      targetName: (targetUser && targetUser.displayName) || targetUid,
      action: "warn",
      detail: reason,
      createdAt: Date.now(),
    };
    await store.insert("groupModerationLogs", log);
    await addGroupSystemNotice(store, conv, `تنبيه إداري للعضو ${log.targetName}: ${reason}`);
    return sendJson(res, 201, { ok: true, item: log });
  }

  const transferOwnerMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/transfer-owner$/);
  if (transferOwnerMatch && req.method === "POST") {
    const convId = decodeURIComponent(transferOwnerMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || conv.conversationType !== "group") return sendJson(res, 404, { error: "المجموعة غير موجودة." });
    if (conv.creatorUid !== uid && !userIsAdmin) {
      return sendJson(res, 403, { error: "نقل الملكية متاح لمالك المجموعة الحالي فقط." });
    }
    const body = await readJson(req);
    const newOwnerUid = cleanString(body.newOwnerUid, 80, "");
    if (!newOwnerUid || !(conv.memberUids || []).includes(newOwnerUid)) {
      return sendJson(res, 400, { error: "المالك الجديد يجب أن يكون عضواً في المجموعة." });
    }
    const updated = await store.replace("conversations", convId, (prev) => ({
      ...prev,
      creatorUid: newOwnerUid,
      adminUids: Array.from(new Set([...(prev.adminUids || []), newOwnerUid])),
      updatedAt: Date.now(),
    }));
    await store.insert("groupModerationLogs", {
      id: newId("gmod"),
      conversationId: convId,
      actorUid: uid,
      targetUid: newOwnerUid,
      action: "transfer_owner",
      detail: "تم نقل ملكية المجموعة",
      createdAt: Date.now(),
    });
    const nextUser = store.findById("users", newOwnerUid);
    await addGroupSystemNotice(store, updated, `تم نقل ملكية المجموعة إلى ${(nextUser && nextUser.displayName) || newOwnerUid}.`);
    await logSecurityEvent(store, uid, "group:owner_transferred", `${convId}->${newOwnerUid}`);
    return sendJson(res, 200, { ok: true, creatorUid: newOwnerUid });
  }

  const slowModeMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/slow-mode$/);
  if (slowModeMatch && req.method === "PATCH") {
    const convId = decodeURIComponent(slowModeMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || conv.conversationType !== "group") return sendJson(res, 404, { error: "المجموعة غير موجودة." });
    const isConvAdmin = (conv.adminUids || []).includes(uid) || conv.creatorUid === uid || userIsAdmin;
    if (!isConvAdmin) return sendJson(res, 403, { error: "إعداد الوضع البطيء متاح للمشرفين فقط." });
    const body = await readJson(req);
    const seconds = Math.max(0, Math.min(3600, Number(body.slowModeSeconds) || 0));
    const updated = await store.replace("conversations", convId, (prev) => ({
      ...prev,
      slowModeSeconds: seconds,
      updatedAt: Date.now(),
    }));
    store.notify("conversations", { targetUids: updated.memberUids || [] });
    return sendJson(res, 200, { ok: true, slowModeSeconds: seconds });
  }

  const modLogsMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/moderation-logs$/);
  if (modLogsMatch && req.method === "GET") {
    const convId = decodeURIComponent(modLogsMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || conv.conversationType !== "group") return sendJson(res, 404, { error: "المجموعة غير موجودة." });
    if (!(conv.adminUids || []).includes(uid) && conv.creatorUid !== uid && !userIsAdmin) {
      return sendJson(res, 403, { error: "السجل الإداري متاح للمشرفين فقط." });
    }
    const items = store
      .filter("groupModerationLogs", (l) => l.conversationId === convId)
      .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))
      .slice(0, 60);
    return sendJson(res, 200, { ok: true, items });
  }

  // ---- Community Sub-Group Creation ----
  const commSubMatch = pathname.match(/^\/api\/communities\/([^/]+)\/subgroups$/);
  if (commSubMatch && req.method === "POST") {
    const commId = decodeURIComponent(commSubMatch[1]);
    const comm = store.findById("communities", commId);
    if (!comm) return sendJson(res, 404, { error: "المجتمع غير موجود." });
    if (comm.ownerUid !== uid && !(comm.adminUids || []).includes(uid) && !userIsAdmin) {
      return sendJson(res, 403, { error: "إنشاء المجموعات الفرعية متاح لمشرفي المجتمع فقط." });
    }
    const body = await readJson(req);
    const title = cleanString(body.title, 80, "");
    if (!title) return sendJson(res, 400, { error: "أدخل اسم المجموعة الفرعية." });
    const now = Date.now();
    const inviteCode = newInviteCode("GP");
    const conv = {
      id: newId("conv"),
      title,
      description: cleanString(body.description, 300, ""),
      conversationType: "group",
      communityId: commId,
      creatorUid: uid,
      memberUids: Array.from(new Set([uid, ...(comm.memberUids || []).slice(0, 50)])),
      adminUids: [uid],
      inviteCode,
      lastMessageText: "مجموعة فرعية جديدة داخل المجتمع",
      lastMessageSenderUid: "system",
      lastMessageKind: "system",
      unreadCount: 0,
      unreadByUid: {},
      aiEnabled: true,
      createdAt: now,
      updatedAt: now,
    };
    await store.insert("conversations", conv);
    await store.insert("inviteCodes", {
      id: inviteCode,
      code: inviteCode,
      targetType: "group",
      targetId: conv.id,
      creatorUid: uid,
      activeFlag: true,
      createdAt: now,
    });
    await store.replace("communities", commId, (prev) => ({
      ...prev,
      groupIds: Array.from(new Set([...(prev.groupIds || []), conv.id])),
      updatedAt: now,
    }));
    store.notify("communities", { targetUids: comm.memberUids || [] });
    store.notify("conversations", { targetUids: conv.memberUids });
    return sendJson(res, 201, {
      ok: true,
      item: { ...conv, inviteLink: buildInviteUrl("group", inviteCode) },
    });
  }

  // ---- Channel Post Pin & Channel Polls ----
  const chPinMatch = pathname.match(/^\/api\/channels\/([^/]+)\/posts\/([^/]+)\/pin$/);
  if (chPinMatch && req.method === "PATCH") {
    const chId = decodeURIComponent(chPinMatch[1]);
    const postId = decodeURIComponent(chPinMatch[2]);
    const ch = store.findById("channels", chId);
    const post = store.findById("channelPosts", postId);
    if (!ch || !post || post.channelId !== chId) return sendJson(res, 404, { error: "المنشور غير موجود." });
    if (ch.ownerUid !== uid && !(ch.adminUids || []).includes(uid) && !userIsAdmin) {
      return sendJson(res, 403, { error: "تثبيت المنشورات متاح لمديري القناة فقط." });
    }
    const body = await readJson(req);
    const pinned = typeof body.pinned === "boolean" ? body.pinned : !post.pinned;
    const updated = await store.replace("channelPosts", postId, (prev) => ({
      ...prev,
      pinned,
      updatedAt: Date.now(),
    }));
    store.notify("channelPosts", { channelId: chId });
    return sendJson(res, 200, { ok: true, item: updated });
  }

  const chPollsMatch = pathname.match(/^\/api\/channels\/([^/]+)\/polls$/);
  if (chPollsMatch && req.method === "POST") {
    const chId = decodeURIComponent(chPollsMatch[1]);
    const ch = store.findById("channels", chId);
    if (!ch) return sendJson(res, 404, { error: "القناة غير موجودة." });
    if (ch.ownerUid !== uid && !(ch.adminUids || []).includes(uid) && !userIsAdmin) {
      return sendJson(res, 403, { error: "إنشاء استطلاعات القناة متاح للمديرين فقط." });
    }
    const body = await readJson(req);
    const question = cleanString(body.question, 300, "");
    const options = Array.isArray(body.options)
      ? body.options.map((o) => cleanString(o, 100, "")).filter(Boolean).slice(0, 10)
      : [];
    if (!question || options.length < 2) {
      return sendJson(res, 400, { error: "أدخل سؤالاً وخيارين على الأقل." });
    }
    const now = Date.now();
    const post = {
      id: newId("chp"),
      channelId: chId,
      authorUid: uid,
      authorName: authCtx.user.displayName || "Admin",
      body: question,
      kind: "poll",
      pollQuestion: question,
      pollOptions: options,
      pollVoterMap: {},
      reactionCount: 0,
      reactedBy: [],
      viewedBy: [uid],
      viewsCount: 1,
      pinned: false,
      createdAt: now,
      updatedAt: now,
    };
    await store.insert("channelPosts", post);
    store.notify("channelPosts", { channelId: chId });
    return sendJson(res, 201, { ok: true, item: post });
  }

  const chPollVoteMatch = pathname.match(/^\/api\/channels\/([^/]+)\/posts\/([^/]+)\/vote$/);
  if (chPollVoteMatch && req.method === "POST") {
    const chId = decodeURIComponent(chPollVoteMatch[1]);
    const postId = decodeURIComponent(chPollVoteMatch[2]);
    const post = store.findById("channelPosts", postId);
    if (!post || post.channelId !== chId || post.kind !== "poll") {
      return sendJson(res, 404, { error: "الاستطلاع غير موجود." });
    }
    const body = await readJson(req);
    const idx = Number(body.optionIndex);
    if (!Number.isInteger(idx) || idx < 0 || idx >= (post.pollOptions || []).length) {
      return sendJson(res, 400, { error: "خيار غير صالح." });
    }
    const updated = await store.replace("channelPosts", postId, (prev) => ({
      ...prev,
      pollVoterMap: { ...(prev.pollVoterMap || {}), [uid]: String(idx) },
      updatedAt: Date.now(),
    }));
    store.notify("channelPosts", { channelId: chId });
    return sendJson(res, 200, { ok: true, item: updated });
  }

  // ---- Status Audience, Mute & Viewers ----
  if (pathname === "/api/statuses/muted" && req.method === "GET") {
    const user = store.findById("users", uid);
    return sendJson(res, 200, { ok: true, mutedUids: Array.isArray(user?.mutedStatusUids) ? user.mutedStatusUids : [] });
  }

  const muteStatusMatch = pathname.match(/^\/api\/statuses\/mute\/([^/]+)$/);
  if (muteStatusMatch && req.method === "POST") {
    const targetUid = decodeURIComponent(muteStatusMatch[1]);
    let muted = false;
    await store.replace("users", uid, (prev) => {
      const list = new Set(Array.isArray(prev.mutedStatusUids) ? prev.mutedStatusUids : []);
      if (list.has(targetUid)) {
        list.delete(targetUid);
        muted = false;
      } else {
        list.add(targetUid);
        muted = true;
      }
      return { ...prev, mutedStatusUids: Array.from(list), updatedAt: Date.now() };
    });
    return sendJson(res, 200, { ok: true, targetUid, muted });
  }

  const stsAudienceMatch = pathname.match(/^\/api\/statuses\/([^/]+)\/audience$/);
  if (stsAudienceMatch && req.method === "PATCH") {
    const statusId = decodeURIComponent(stsAudienceMatch[1]);
    const st = store.findById("statuses", statusId);
    if (!st || st.authorUid !== uid) return sendJson(res, 404, { error: "الحالة غير موجودة." });
    const body = await readJson(req);
    const allowed = new Set(["everyone", "contacts", "contacts_except", "only", "nobody"]);
    const privacy = allowed.has(body.privacy) ? body.privacy : st.privacy;
    const audienceUids = Array.isArray(body.audienceUids)
      ? [...new Set(body.audienceUids.map(String).filter(Boolean))].slice(0, 300)
      : [];
    const updated = await store.replace("statuses", statusId, (prev) => ({
      ...prev,
      privacy,
      allowedUids: privacy === "only" ? audienceUids : [],
      excludedUids: privacy === "contacts_except" ? audienceUids : [],
      updatedAt: Date.now(),
    }));
    store.notify("statuses");
    return sendJson(res, 200, { ok: true, item: updated });
  }

  const stsViewersMatch = pathname.match(/^\/api\/statuses\/([^/]+)\/viewers$/);
  if (stsViewersMatch && req.method === "GET") {
    const statusId = decodeURIComponent(stsViewersMatch[1]);
    const st = store.findById("statuses", statusId);
    if (!st) return sendJson(res, 404, { error: "الحالة غير موجودة." });
    if (st.authorUid !== uid && !userIsAdmin) {
      return sendJson(res, 403, { error: "قائمة المشاهدين متاحة لصاحب الحالة فقط." });
    }
    const viewerIds = Array.isArray(st.viewerUids) ? st.viewerUids.filter((id) => id !== st.authorUid) : [];
    const viewers = viewerIds.map((vid) => {
      const p = store.all("publicProfiles").find((u) => u.userId === vid);
      return {
        userId: vid,
        displayName: (p && p.displayName) || "مستخدم",
        username: (p && p.username) || "",
        avatarColorHex: (p && p.avatarColorHex) || "#6366F1",
        viewedAt: (st.viewerTimestamps && st.viewerTimestamps[vid]) || st.updatedAt || st.createdAt,
      };
    });
    return sendJson(res, 200, { ok: true, count: viewers.length, viewers });
  }

  // ---- Starred Messages Browser & Direct Chat Export ----
  if (pathname === "/api/messages/starred" && req.method === "GET") {
    const myConvs = store.filter("conversations", (c) => (c.memberUids || []).includes(uid));
    const convMap = new Map(myConvs.map((c) => [c.id, c]));
    const items = store
      .filter("messages", (m) => convMap.has(m.conversationId) && !m.deletedForAll && Array.isArray(m.starredBy) && m.starredBy.includes(uid))
      .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))
      .slice(0, 100)
      .map((m) => ({
        id: m.id,
        conversationId: m.conversationId,
        conversationTitle: convMap.get(m.conversationId)?.title || "محادثة",
        senderUid: m.senderUid,
        senderName: m.senderName || "مستخدم",
        body: m.body || m.kind || "",
        kind: m.kind || "text",
        createdAt: m.createdAt || 0,
      }));
    return sendJson(res, 200, { ok: true, items });
  }

  const exportMatch = pathname.match(/^\/api\/conversations\/([^/]+)\/export$/);
  if (exportMatch && req.method === "GET") {
    const convId = decodeURIComponent(exportMatch[1]);
    const conv = store.findById("conversations", convId);
    if (!conv || !(conv.memberUids || []).includes(uid)) {
      return sendJson(res, 404, { error: "المحادثة غير موجودة." });
    }
    const msgs = store
      .filter("messages", (m) => m.conversationId === convId && !m.deletedForAll && !m.viewOnce)
      .sort((a, b) => (a.createdAt || 0) - (b.createdAt || 0))
      .slice(-500);
    const transcriptLines = msgs.map((m) => {
      const ts = new Date(m.createdAt || Date.now()).toISOString().replace("T", " ").slice(0, 16);
      return `[${ts}] ${m.senderName || "User"}: ${m.body || `[${m.kind || "media"}]`}`;
    });
    return sendJson(res, 200, {
      ok: true,
      conversationId: convId,
      title: conv.title || "محادثة",
      exportedAt: Date.now(),
      messageCount: msgs.length,
      transcript: transcriptLines.join("\n"),
    });
  }

  // ---- Owner Admin v4 RBAC & Security Feed ----
  const roleMatch = pathname.match(/^\/api\/admin\/users\/([^/]+)\/role$/);
  if (roleMatch && req.method === "PATCH") {
    if (!userIsOwner) return sendJson(res, 403, { error: "تعديل الأدوار متاح لمالك التطبيق فقط." });
    const targetUid = decodeURIComponent(roleMatch[1]);
    const target = store.findById("users", targetUid);
    if (!target) return sendJson(res, 404, { error: "المستخدم غير موجود." });
    const body = await readJson(req);
    const allowed = new Set(["user", "moderator", "admin"]);
    const nextRole = allowed.has(body.role) ? body.role : null;
    if (!nextRole) return sendJson(res, 400, { error: "الدور غير صالح (user / moderator / admin)." });
    if (target.role === "owner" || isUserOwner(target)) {
      return sendJson(res, 400, { error: "لا يمكن تعديل دور مالك النظام الأساسي." });
    }
    const updated = await store.replace("users", targetUid, (prev) => ({
      ...prev,
      role: nextRole,
      isAdmin: nextRole === "admin",
      updatedAt: Date.now(),
    }));
    await store.insert("adminLogs", {
      id: newId("log"),
      actorUid: uid,
      actorEmail: authCtx.user.email,
      action: "user:role_changed",
      targetType: "user",
      targetId: targetUid,
      note: `${target.email || targetUid} -> ${nextRole}`,
      createdAt: Date.now(),
    });
    await logSecurityEvent(store, targetUid, "role:changed", `تم تغيير الدور إلى ${nextRole}`);
    return sendJson(res, 200, { ok: true, userId: updated.userId, role: updated.role });
  }

  if (pathname === "/api/admin/security-events" && req.method === "GET") {
    if (!userIsOwner) return sendJson(res, 403, { error: "متاح لمالك التطبيق فقط." });
    const items = [...store.all("securityLogs")]
      .sort((a, b) => (b.createdAt || 0) - (a.createdAt || 0))
      .slice(0, 100);
    return sendJson(res, 200, { ok: true, items });
  }

  return false;
}

module.exports = { handleV4FeatureRoutes, maybeTriggerBusinessAutoReply };

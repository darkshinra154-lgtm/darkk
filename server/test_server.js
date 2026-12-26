"use strict";

const assert = require("assert");
const fs = require("fs");
const os = require("os");
const path = require("path");
const crypto = require("crypto");
const { createDarkChatServer } = require("./server");

async function runTests() {
  const tmpDir = fs.mkdtempSync(path.join(os.tmpdir(), "darkchat-test-"));
  const { server } = createDarkChatServer(tmpDir);

  await new Promise((resolve) => server.listen(0, "127.0.0.1", resolve));
  const port = server.address().port;
  const base = `http://127.0.0.1:${port}`;

  async function req(method, urlPath, { token, body } = {}) {
    const res = await fetch(`${base}${urlPath}`, {
      method,
      headers: {
        ...(body ? { "Content-Type": "application/json" } : {}),
        ...(token ? { Authorization: `Bearer ${token}` } : {}),
      },
      body: body ? JSON.stringify(body) : undefined,
    });
    const data = await res.json();
    return { status: res.status, data };
  }

  try {
    // 1. Health check
    const health = await req("GET", "/api/health");
    assert.strictEqual(health.status, 200);
    assert.strictEqual(health.data.ok, true);
    assert.strictEqual(health.data.storage, "json-files");
    assert.strictEqual(typeof health.data.brevoConfigured, "boolean");
    assert.strictEqual(typeof health.data.livekitConfigured, "boolean");
    assert.ok(!("brevoApiKey" in health.data) && !("livekitApiSecret" in health.data));

    // 2. Protected routes reject unauthenticated calls
    const unauth = await req("GET", "/api/conversations");
    assert.strictEqual(unauth.status, 401);

    // 3. Register Alice & duplicate rejection
    const reg = await req("POST", "/api/auth/register", {
      body: { email: "alice@example.com", password: "password123", displayName: "Alice" },
    });
    assert.strictEqual(reg.status, 201);
    const aliceToken = reg.data.token;
    assert.ok(aliceToken && reg.data.user.userId);

    const dup = await req("POST", "/api/auth/register", {
      body: { email: "alice@example.com", password: "password123", displayName: "Alice2" },
    });
    assert.strictEqual(dup.status, 409);

    // 4. Login works & wrong password fails
    const badLogin = await req("POST", "/api/auth/login", {
      body: { email: "alice@example.com", password: "wrong" },
    });
    assert.strictEqual(badLogin.status, 401);

    const goodLogin = await req("POST", "/api/auth/login", {
      body: { email: "alice@example.com", password: "password123" },
    });
    assert.strictEqual(goodLogin.status, 200);
    assert.ok(goodLogin.data.token);

    // 5. Non-admin cannot access admin endpoints
    const forbiddenAdmin = await req("GET", "/api/admin/reports", { token: aliceToken });
    assert.strictEqual(forbiddenAdmin.status, 403);

    // 6. Create group conversation + send message + poll + reaction
    const convRes = await req("POST", "/api/conversations", {
      token: aliceToken,
      body: { title: "Termux Devs", conversationType: "group", description: "Local JSON chat" },
    });
    assert.strictEqual(convRes.status, 201);
    const convId = convRes.data.item.id;
    assert.ok(convRes.data.item.inviteCode.startsWith("DC-"));

    const msgRes = await req("POST", `/api/conversations/${convId}/messages`, {
      token: aliceToken,
      body: { body: "Hello from JSON DB!", kind: "text" },
    });
    assert.strictEqual(msgRes.status, 201);
    const msgId = msgRes.data.item.id;

    const reactRes = await req("POST", `/api/conversations/${convId}/messages/${msgId}/react`, {
      token: aliceToken,
      body: { emoji: "🔥" },
    });
    assert.strictEqual(reactRes.status, 200);
    assert.strictEqual(reactRes.data.item.reactions[reg.data.user.userId], "🔥");

    const pollRes = await req("POST", `/api/conversations/${convId}/messages`, {
      token: aliceToken,
      body: { kind: "poll", pollQuestion: "Deploy host?", pollOptions: ["Render", "Railway"] },
    });
    assert.strictEqual(pollRes.status, 201);

    const voteRes = await req("POST", `/api/conversations/${convId}/messages/${pollRes.data.item.id}/vote`, {
      token: aliceToken,
      body: { optionIndex: 1 },
    });
    assert.strictEqual(voteRes.status, 200);
    assert.strictEqual(voteRes.data.item.pollVoterMap[reg.data.user.userId], "1");

    // 7. Community + channel + status + call + report
    const commRes = await req("POST", "/api/communities", {
      token: aliceToken,
      body: { name: "Dark Devs", description: "Main hub" },
    });
    assert.strictEqual(commRes.status, 201);

    const chRes = await req("POST", "/api/channels", {
      token: aliceToken,
      body: { name: "Announcements", category: "Tech" },
    });
    assert.strictEqual(chRes.status, 201);

    const postRes = await req("POST", `/api/channels/${chRes.data.item.id}/posts`, {
      token: aliceToken,
      body: { body: "Server v1 live!" },
    });
    assert.strictEqual(postRes.status, 201);

    const stRes = await req("POST", "/api/statuses", {
      token: aliceToken,
      body: { caption: "Testing on Termux", bgColorHex: "#0B3F36" },
    });
    assert.strictEqual(stRes.status, 201);

    const callRes = await req("POST", "/api/calls", {
      token: aliceToken,
      body: { peerName: "Bob", callType: "voice" },
    });
    assert.strictEqual(callRes.status, 201);

    const rptRes = await req("POST", "/api/reports", {
      token: aliceToken,
      body: { targetType: "user", targetId: "u2", targetLabel: "Spammer", reason: "spam" },
    });
    assert.strictEqual(rptRes.status, 201);

    // 7b. LiveKit token minting (using ephemeral test-only env vars)
    process.env.LIVEKIT_URL = "wss://test.livekit.cloud";
    process.env.LIVEKIT_API_KEY = "APITESTKEY123";
    process.env.LIVEKIT_API_SECRET = "TestOnlySecretValueForUnitTestVerification_123456";
    const lkRes = await req("POST", "/api/livekit-token", {
      token: aliceToken,
      body: { roomName: "test room!", callType: "video", peerName: "Bob" },
    });
    assert.strictEqual(lkRes.status, 200);
    assert.strictEqual(lkRes.data.ok, true);
    assert.strictEqual(lkRes.data.url, "wss://test.livekit.cloud");
    assert.strictEqual(lkRes.data.roomName, "test-room");
    const jwtParts = String(lkRes.data.token).split(".");
    assert.strictEqual(jwtParts.length, 3);
    const expectedSig = crypto
      .createHmac("sha256", process.env.LIVEKIT_API_SECRET)
      .update(`${jwtParts[0]}.${jwtParts[1]}`)
      .digest("base64")
      .replace(/\+/g, "-")
      .replace(/\//g, "_")
      .replace(/=+$/g, "");
    assert.strictEqual(jwtParts[2], expectedSig);
    const claims = JSON.parse(Buffer.from(jwtParts[1], "base64").toString("utf8"));
    assert.strictEqual(claims.iss, "APITESTKEY123");
    assert.strictEqual(claims.video.room, "test-room");
    assert.strictEqual(claims.video.roomJoin, true);

    // 7c. Password reset rejects invalid OTP
    const badReset = await req("POST", "/api/auth/password/reset", {
      body: { email: "alice@example.com", code: "000000", newPassword: "newpassword123" },
    });
    assert.strictEqual(badReset.status, 400);

    // 7d. Register Bob & test real multi-user features
    const bobReg = await req("POST", "/api/auth/register", {
      body: { email: "bob@example.com", password: "password123", displayName: "Bob" },
    });
    assert.strictEqual(bobReg.status, 201);
    const bobToken = bobReg.data.token;
    const bobUid = bobReg.data.user.userId;

    // 7e. Non-member cannot read Alice's group messages (404)
    const bobSneak = await req("GET", `/api/conversations/${convId}/messages`, { token: bobToken });
    assert.strictEqual(bobSneak.status, 404);

    // 7f. Require approval -> Bob invite join creates pending join request -> Alice approves
    const settingsRes = await req("PATCH", `/api/conversations/${convId}/settings`, {
      token: aliceToken,
      body: { requireApproval: true, disappearingHours: 24 },
    });
    assert.strictEqual(settingsRes.status, 200);
    const invJoin = await req("POST", "/api/invites/join", {
      token: bobToken,
      body: { code: convRes.data.item.inviteCode },
    });
    assert.strictEqual(invJoin.status, 202);
    assert.strictEqual(invJoin.data.pending, true);
    const pendingList = await req("GET", `/api/conversations/${convId}/join-requests`, { token: aliceToken });
    assert.strictEqual(pendingList.data.items.length, 1);
    const decideRes = await req("POST", `/api/conversations/${convId}/join-requests/${pendingList.data.items[0].id}/decide`, {
      token: aliceToken,
      body: { approve: true },
    });
    assert.strictEqual(decideRes.status, 200);

    // 7g. Member tag & role check (Bob non-admin cannot promote or rotate invite)
    const bobTag = await req("PUT", `/api/conversations/${convId}/members/me/tag`, {
      token: bobToken,
      body: { tag: "QA Tester" },
    });
    assert.strictEqual(bobTag.status, 200);
    const bobRotate = await req("POST", `/api/conversations/${convId}/invite/rotate`, { token: bobToken });
    assert.strictEqual(bobRotate.status, 403);
    const details = await req("GET", `/api/conversations/${convId}/details`, { token: aliceToken });
    assert.strictEqual(details.status, 200);
    assert.ok(details.data.members.some((m) => m.userId === bobUid && m.memberTag === "QA Tester"));

    // 7h. Message idempotency via clientMessageId
    const idem1 = await req("POST", `/api/conversations/${convId}/messages`, {
      token: aliceToken,
      body: { body: "Idempotent hello", clientMessageId: "cid-001" },
    });
    const idem2 = await req("POST", `/api/conversations/${convId}/messages`, {
      token: aliceToken,
      body: { body: "Idempotent hello", clientMessageId: "cid-001" },
    });
    assert.strictEqual(idem1.status, 201);
    assert.strictEqual(idem2.status, 200);
    assert.strictEqual(idem1.data.item.id, idem2.data.item.id);
    assert.strictEqual(idem2.data.deduplicated, true);

    // 7i. Anonymous poll strips voter identity from other members while keeping counts
    const anonPoll = await req("POST", `/api/conversations/${convId}/messages`, {
      token: aliceToken,
      body: { kind: "poll", pollQuestion: "Secret vote?", pollOptions: ["A", "B"], pollAnonymous: true, pollAllowMultiple: true },
    });
    assert.strictEqual(anonPoll.status, 201);
    await req("POST", `/api/conversations/${convId}/messages/${anonPoll.data.item.id}/vote`, {
      token: bobToken,
      body: { optionIndex: 0 },
    });
    const aliceViewMsgs = await req("GET", `/api/conversations/${convId}/messages`, { token: aliceToken });
    const seenAnon = aliceViewMsgs.data.items.find((m) => m.id === anonPoll.data.item.id);
    assert.ok(!seenAnon.pollVoterMap[bobUid], "Anonymous poll must not expose Bob UID to Alice");
    assert.strictEqual(seenAnon.pollOptionCounts["0"], 1);

    // 7j. Events & RSVPs
    const evtRes = await req("POST", `/api/conversations/${convId}/events`, {
      token: aliceToken,
      body: { title: "Launch Party", location: "Online", allowGuests: true },
    });
    assert.strictEqual(evtRes.status, 201);
    const rsvpRes = await req("POST", `/api/conversations/${convId}/events/${evtRes.data.item.id}/rsvp`, {
      token: bobToken,
      body: { status: "maybe" },
    });
    assert.strictEqual(rsvpRes.status, 200);
    assert.strictEqual(rsvpRes.data.item.rsvps[bobUid], "maybe");

    // 7k. Media upload: reject fake executable, accept real PNG + enforce view-once 410
    const badUpload = await fetch(`${base}/api/media/upload?fileName=evil.apk`, {
      method: "POST",
      headers: { Authorization: `Bearer ${aliceToken}`, "Content-Type": "application/octet-stream" },
      body: Buffer.from("PK\x03\x04fake"),
    });
    assert.strictEqual(badUpload.status, 400);

    const pngBytes = Buffer.from([0x89, 0x50, 0x4e, 0x47, 0x0d, 0x0a, 0x1a, 0x0a, 0, 0, 0, 0]);
    const okUpload = await fetch(`${base}/api/media/upload?fileName=pic.png&conversationId=${convId}&viewOnce=true`, {
      method: "POST",
      headers: { Authorization: `Bearer ${aliceToken}`, "Content-Type": "image/png" },
      body: pngBytes,
    });
    assert.strictEqual(okUpload.status, 201);
    const uploadedMeta = (await okUpload.json()).item;
    assert.strictEqual(uploadedMeta.mimeType, "image/png");
    const bobFirstOpen = await fetch(`${base}/api/media/${uploadedMeta.id}`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    assert.strictEqual(bobFirstOpen.status, 200);
    const bobSecondOpen = await fetch(`${base}/api/media/${uploadedMeta.id}`, {
      headers: { Authorization: `Bearer ${bobToken}` },
    });
    assert.strictEqual(bobSecondOpen.status, 410);

    // 7l. Call signaling & Voice chat
    const sigStart = await req("POST", "/api/calls/signal", {
      token: aliceToken,
      body: { action: "start", peerUid: bobUid, peerName: "Bob", callType: "video" },
    });
    assert.strictEqual(sigStart.status, 201);
    const sigAccept = await req("POST", "/api/calls/signal", {
      token: bobToken,
      body: { action: "accept", signalId: sigStart.data.item.id },
    });
    assert.strictEqual(sigAccept.data.item.status, "connected");
    const vcStart = await req("POST", `/api/conversations/${convId}/voice-chat/start`, { token: aliceToken });
    assert.strictEqual(vcStart.status, 201);
    const vcJoin = await req("POST", `/api/conversations/${convId}/voice-chat/join`, { token: bobToken });
    assert.strictEqual(vcJoin.data.item.participantUids.length, 2);

    // 7m. QR / Code Device Linking: challenge -> approve -> claim -> revoke
    const ch = await req("POST", "/api/devices/link/challenge", { token: aliceToken });
    assert.strictEqual(ch.status, 201);
    const approve = await req("POST", "/api/devices/link/approve", {
      token: aliceToken,
      body: { code: ch.data.item.qrPayload },
    });
    assert.strictEqual(approve.status, 200);
    const claim = await req("POST", "/api/devices/link/claim", {
      body: { code: ch.data.item.code, challengeToken: ch.data.item.challengeToken, deviceName: "Tablet" },
    });
    assert.strictEqual(claim.status, 200);
    assert.ok(claim.data.token);
    const devs = await req("GET", "/api/devices", { token: aliceToken });
    assert.ok(devs.data.items.length >= 1);
    await req("DELETE", `/api/devices/${devs.data.items[0].id}`, { token: aliceToken });
    const afterRevoke = await req("GET", "/api/me", { token: claim.data.token });
    assert.strictEqual(afterRevoke.status, 401);

    // 7n. Global search & Channel stats admin check & Export
    const searchRes = await req("GET", "/api/search?q=Launch", { token: aliceToken });
    assert.strictEqual(searchRes.status, 200);
    assert.strictEqual(searchRes.data.events.length, 1);
    const chStatsDenied = await req("GET", `/api/channels/${chRes.data.item.id}/stats`, { token: bobToken });
    assert.strictEqual(chStatsDenied.status, 403);
    const chStatsOk = await req("GET", `/api/channels/${chRes.data.item.id}/stats`, { token: aliceToken });
    assert.strictEqual(chStatsOk.status, 200);
    const exportRes = await req("GET", "/api/me/export", { token: aliceToken });
    assert.strictEqual(exportRes.status, 200);
    assert.ok(exportRes.data.profile && Array.isArray(exportRes.data.conversations));

    // 7o. Per-user unread count: sender sees 0, receiver sees >= 1, receiver read clears only theirs
    const aliceConvsAfter = await req("GET", "/api/conversations", { token: aliceToken });
    const bobConvsAfter = await req("GET", "/api/conversations", { token: bobToken });
    const aliceConvView = aliceConvsAfter.data.items.find((c) => c.id === convId);
    const bobConvView = bobConvsAfter.data.items.find((c) => c.id === convId);
    assert.strictEqual(aliceConvView.unreadCount, 0, "Sender must NEVER see unread count for own message");
    assert.ok(bobConvView.unreadCount >= 1, "Receiver should see unread messages");
    assert.ok(aliceConvView.inviteLink && aliceConvView.inviteLink.includes("/invite/group/"));

    await req("POST", `/api/conversations/${convId}/read`, { token: bobToken });
    const bobAfterRead = await req("GET", "/api/conversations", { token: bobToken });
    assert.strictEqual(bobAfterRead.data.items.find((c) => c.id === convId).unreadCount, 0);

    // 7p. Styled HTML invite landing page + full URL invite join
    const landingRes = await fetch(`${base}/invite/group/${convRes.data.item.inviteCode}`);
    assert.strictEqual(landingRes.status, 200);
    const landingHtml = await landingRes.text();
    assert.ok(landingHtml.includes("darkchat://invite/group/"));
    const joinFullUrl = await req("POST", "/api/invites/join", {
      token: aliceToken,
      body: { code: aliceConvView.inviteLink },
    });
    assert.strictEqual(joinFullUrl.status, 200);
    assert.strictEqual(joinFullUrl.data.targetId, convId);

    // 7q. Owner-only admin detection & delete channel/user
    const ownerReg = await req("POST", "/api/auth/register", {
      body: { email: "darkshinra154@gmail.com", password: "OwnerPassword123!", displayName: "Owner" },
    });
    assert.strictEqual(ownerReg.status, 201);
    assert.strictEqual(ownerReg.data.user.isOwner, true);
    assert.strictEqual(ownerReg.data.user.isAdmin, true);
    const ownerToken = ownerReg.data.token;

    const bobDeleteChDenied = await req("DELETE", `/api/admin/channels/${chRes.data.item.id}`, { token: bobToken });
    assert.strictEqual(bobDeleteChDenied.status, 403);
    const ownerDeleteCh = await req("DELETE", `/api/admin/channels/${chRes.data.item.id}`, { token: ownerToken });
    assert.strictEqual(ownerDeleteCh.status, 200);
    const ownerSelfDeleteDenied = await req("DELETE", `/api/admin/users/${ownerReg.data.user.userId}`, { token: ownerToken });
    assert.strictEqual(ownerSelfDeleteDenied.status, 403);

    // Built-in /admin fallback page + management APIs (full app is owner-admin-android/)
    const adminPage = await fetch(`${base}/admin`);
    assert.strictEqual(adminPage.status, 200);
    const adminHtml = await adminPage.text();
    assert.ok(adminHtml.includes("لوحة تحكم المالك — ديجيتال شات"));
    const ovDenied = await req("GET", "/api/admin/overview", { token: bobToken });
    assert.strictEqual(ovDenied.status, 403);
    const ovOk = await req("GET", "/api/admin/overview", { token: ownerToken });
    assert.strictEqual(ovOk.status, 200);
    assert.ok(ovOk.data.counts.users >= 3);
    const grpList = await req("GET", "/api/admin/groups", { token: ownerToken });
    assert.strictEqual(grpList.status, 200);
    assert.ok(grpList.data.items.some((g) => g.id === convId));
    const chList = await req("GET", "/api/admin/channels", { token: ownerToken });
    assert.strictEqual(chList.status, 200);
    const dmOwnerToBob = await req("POST", `/api/admin/users/${bobUid}/message`, {
      token: ownerToken,
      body: { body: "مرحبا من إدارة ديجيتال شات" },
    });
    assert.strictEqual(dmOwnerToBob.status, 201);
    assert.ok(dmOwnerToBob.data.conversationId);
    const bcastRes = await req("POST", "/api/admin/broadcast", {
      token: ownerToken,
      body: { target: "users", body: "تحديث رسمي" },
    });
    assert.strictEqual(bcastRes.status, 200);
    assert.ok(bcastRes.data.deliveredUsers >= 1);

    // Owner live chats, messages, group lock, member removal, and channel posts
    const chatsForbidden = await req("GET", "/api/admin/chats", { token: aliceToken });
    assert.strictEqual(chatsForbidden.status, 403);
    const adminChats = await req("GET", "/api/admin/chats", { token: ownerToken });
    assert.strictEqual(adminChats.status, 200);
    assert.ok(adminChats.data.items.some((c) => c.id === convId));
    const liveMsgs = await req("GET", `/api/admin/chats/${convId}/messages`, { token: ownerToken });
    assert.strictEqual(liveMsgs.status, 200);
    assert.ok(liveMsgs.data.items.length >= 1);
    const adminInject = await req("POST", `/api/admin/chats/${convId}/messages`, {
      token: ownerToken,
      body: { body: "تنبيه رسمي داخل المجموعة", asSystem: true },
    });
    assert.strictEqual(adminInject.status, 201);
    const injectedId = adminInject.data.item.id;
    const delInjected = await req("DELETE", `/api/admin/chats/${convId}/messages/${injectedId}`, { token: ownerToken });
    assert.strictEqual(delInjected.status, 200);
    const lockGrp = await req("PATCH", `/api/admin/groups/${convId}`, {
      token: ownerToken,
      body: { adminOnlyMessages: true },
    });
    assert.strictEqual(lockGrp.status, 200);
    assert.strictEqual(lockGrp.data.item.adminOnlyMessages, true);
    const rmMember = await req("POST", `/api/admin/groups/${convId}/members/${bobUid}/remove`, {
      token: ownerToken,
      body: { banUser: false },
    });
    assert.strictEqual(rmMember.status, 200);
    const ch2Res = await req("POST", "/api/channels", {
      token: aliceToken,
      body: { name: "Admin Channel Test", category: "News" },
    });
    assert.strictEqual(ch2Res.status, 201);
    const adminChPost = await req("POST", `/api/admin/channels/${ch2Res.data.item.id}/posts`, {
      token: ownerToken,
      body: { body: "منشور من تطبيق المالك", asOfficial: true },
    });
    assert.strictEqual(adminChPost.status, 201);
    const listChPosts = await req("GET", `/api/admin/channels/${ch2Res.data.item.id}/posts`, { token: ownerToken });
    assert.strictEqual(listChPosts.status, 200);
    assert.strictEqual(listChPosts.data.items.length, 1);
    const delChPost = await req("DELETE", `/api/admin/channels/${ch2Res.data.item.id}/posts/${adminChPost.data.item.id}`, { token: ownerToken });
    assert.strictEqual(delChPost.status, 200);

    // Banning returns structured 403 ACCOUNT_BANNED immediately
    const banBob = await req("PATCH", `/api/admin/users/${bobUid}/status`, {
      token: ownerToken,
      body: { accountStatus: "banned", reasonNote: "Test ban" },
    });
    assert.strictEqual(banBob.status, 200);
    const bobAfterBan = await req("GET", "/api/me", { token: bobToken });
    assert.strictEqual(bobAfterBan.status, 403);
    assert.strictEqual(bobAfterBan.data.code, "ACCOUNT_BANNED");

    const ownerDeleteBob = await req("DELETE", `/api/admin/users/${bobUid}`, { token: ownerToken });
    assert.strictEqual(ownerDeleteBob.status, 200);

    // 7r. Firebase-free AI proxy status, Call Links, Stickers, Guest Event RSVP, Sync feed, Keep Archived
    assert.strictEqual(health.data.firebaseRemoved, true);
    assert.strictEqual(health.data.aiProvider, "nodejs-gemini-proxy");
    const aiStatus = await req("GET", "/api/ai/status", { token: aliceToken });
    assert.strictEqual(aiStatus.status, 200);
    assert.strictEqual(aiStatus.data.provider, "nodejs-gemini-proxy");
    assert.strictEqual(aiStatus.data.textModel, "gemini-3.5-flash-lite");
    assert.strictEqual(aiStatus.data.apiMode, "interactions-v1beta");
    assert.ok(Array.isArray(aiStatus.data.features) && aiStatus.data.features.includes("rewrite"));

    const callLinkRes = await req("POST", "/api/call-links", {
      token: aliceToken,
      body: { title: "Team Sync", callType: "video" },
    });
    assert.strictEqual(callLinkRes.status, 201);
    const callPage = await fetch(`${base}/call/${callLinkRes.data.item.code}`);
    assert.strictEqual(callPage.status, 200);

    const packsRes = await req("GET", "/api/stickers/packs", { token: aliceToken });
    assert.strictEqual(packsRes.status, 200);
    assert.ok(packsRes.data.items.length >= 2);

    const evGuestRes = await req("POST", `/api/conversations/${convId}/events`, {
      token: aliceToken,
      body: { title: "Launch Meetup", allowGuests: true },
    });
    assert.strictEqual(evGuestRes.status, 201);
    const rsvpGuest = await req("POST", `/api/events/${evGuestRes.data.item.id}/guest-rsvp`, {
      body: { name: "Guest Sara", status: "going" },
    });
    assert.strictEqual(rsvpGuest.status, 201);
    const eventPage = await fetch(`${base}/event/${evGuestRes.data.item.id}`);
    assert.strictEqual(eventPage.status, 200);

    const syncRes = await req("GET", "/api/sync/notifications?since=0", { token: aliceToken });
    assert.strictEqual(syncRes.status, 200);
    assert.ok(Array.isArray(syncRes.data.unreadMessages));

    const archFlag = await req("PATCH", `/api/conversations/${convId}/flags`, {
      token: aliceToken,
      body: { archivedFlag: true, keepArchived: true },
    });
    assert.strictEqual(archFlag.status, 200);
    assert.strictEqual(archFlag.data.item.archivedFlag, true);
    assert.strictEqual(archFlag.data.item.keepArchived, true);

    // 7n. Ban/suspend returns structured 403 ACCOUNT_BANNED / ACCOUNT_SUSPENDED + appeal creates admin report
    const charlieReg = await req("POST", "/api/auth/register", {
      body: { email: "charlie@example.com", password: "password123", displayName: "Charlie" },
    });
    assert.strictEqual(charlieReg.status, 201);
    const charlieUid = charlieReg.data.user.userId;
    const charlieToken = charlieReg.data.token;

    const banStatusRes = await req("PATCH", `/api/admin/users/${charlieUid}/status`, {
      token: ownerToken,
      body: { accountStatus: "banned", reasonNote: "Spam test" },
    });
    assert.strictEqual(banStatusRes.status, 200);

    const charlieMe = await req("GET", "/api/me", { token: charlieToken });
    assert.strictEqual(charlieMe.status, 403);
    assert.strictEqual(charlieMe.data.code, "ACCOUNT_BANNED");
    assert.strictEqual(charlieMe.data.banReason, "Spam test");

    const charlieLogin = await req("POST", "/api/auth/login", {
      body: { email: "charlie@example.com", password: "password123" },
    });
    assert.strictEqual(charlieLogin.status, 403);
    assert.strictEqual(charlieLogin.data.code, "ACCOUNT_BANNED");

    const appealRes = await req("POST", "/api/auth/ban-appeal", {
      body: { email: "charlie@example.com", reason: "Please review my account, I followed all rules." },
    });
    assert.strictEqual(appealRes.status, 201);
    const reportsRes = await req("GET", "/api/admin/reports", { token: ownerToken });
    assert.ok(reportsRes.data.items.some((r) => r.targetType === "appeal" && r.targetId === charlieUid));
    await req("DELETE", `/api/admin/users/${charlieUid}`, { token: ownerToken });

    // 7s. v2.2.0: Query token restriction, Password session revocation, Group lock, Delete auth,
    // reaction dedup, sticker/mediaUri sanitization, server-side @Meta AI group mentions (start + mid + context + dedup + disabled),
    // and Owner Admin AI/backup/community/session-revoke endpoints.
    const queryTokenDenied = await fetch(`${base}/api/conversations?token=${encodeURIComponent(aliceToken)}`);
    assert.strictEqual(queryTokenDenied.status, 401);

    const sseAbort = new AbortController();
    const sseAllowed = await fetch(`${base}/api/events?token=${encodeURIComponent(aliceToken)}`, {
      signal: sseAbort.signal,
    });
    assert.strictEqual(sseAllowed.status, 200);
    sseAbort.abort();

    // Password change revokes other active sessions
    const aliceSecondLogin = await req("POST", "/api/auth/login", {
      body: { email: "alice@example.com", password: "password123" },
    });
    assert.strictEqual(aliceSecondLogin.status, 200);
    const aliceOtherToken = aliceSecondLogin.data.token;
    const pwChange = await req("POST", "/api/auth/password", {
      token: aliceToken,
      body: { currentPassword: "password123", newPassword: "newPassword456" },
    });
    assert.strictEqual(pwChange.status, 200);
    assert.ok(pwChange.data.revokedOtherSessions >= 1);
    const revokedCheck = await req("GET", "/api/me", { token: aliceOtherToken });
    assert.strictEqual(revokedCheck.status, 401);
    // Restore original password
    await req("POST", "/api/auth/password", {
      token: aliceToken,
      body: { currentPassword: "newPassword456", newPassword: "password123" },
    });

    // Multi-user group for mention, lock, delete-auth, sticker & URI sanitization tests
    const danaReg = await req("POST", "/api/auth/register", {
      body: { email: "dana@example.com", password: "password123", displayName: "Dana" },
    });
    assert.strictEqual(danaReg.status, 201);
    const danaUid = danaReg.data.user.userId;
    const danaToken = danaReg.data.token;

    const aiGrpRes = await req("POST", "/api/conversations", {
      token: aliceToken,
      body: {
        conversationType: "group",
        title: "AI Test Group",
        memberUids: [danaUid],
        aiEnabled: true,
      },
    });
    assert.strictEqual(aiGrpRes.status, 201);
    const aiGrpId = aiGrpRes.data.item.id;
    assert.strictEqual(aiGrpRes.data.item.aiEnabled, true);

    // Sticker kind accepted & javascript: mediaUri stripped
    const stickerMsg = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
      token: aliceToken,
      body: { body: "sticker_wave", kind: "sticker", mediaUri: "javascript:alert(1)" },
    });
    assert.strictEqual(stickerMsg.status, 201);
    assert.strictEqual(stickerMsg.data.item.kind, "sticker");
    assert.strictEqual(stickerMsg.data.item.mediaUri, "");

    // Regular member cannot delete the group
    const danaDeleteGrp = await req("DELETE", `/api/conversations/${aiGrpId}`, { token: danaToken });
    assert.strictEqual(danaDeleteGrp.status, 403);

    // Owner group lock blocks non-admin posting
    const ownerLock = await req("PATCH", `/api/admin/groups/${aiGrpId}`, {
      token: ownerToken,
      body: { adminOnlyMessages: true },
    });
    assert.strictEqual(ownerLock.status, 200);
    const danaLockedPost = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
      token: danaToken,
      body: { body: "Should be blocked" },
    });
    assert.strictEqual(danaLockedPost.status, 403);
    await req("PATCH", `/api/admin/groups/${aiGrpId}`, {
      token: ownerToken,
      body: { adminOnlyMessages: false },
    });

    // Channel post reaction & status reaction per-user toggle (cannot spam increment)
    const chReactRes = await req("POST", "/api/channels", {
      token: aliceToken,
      body: { name: "React Dedup Channel", category: "Tech" },
    });
    assert.strictEqual(chReactRes.status, 201);
    const chReactId = chReactRes.data.item.id;
    const chPostRes = await req("POST", `/api/channels/${chReactId}/posts`, {
      token: aliceToken,
      body: { body: "Hello reactions!" },
    });
    assert.strictEqual(chPostRes.status, 201);
    const chPostId = chPostRes.data.item.id;
    const r1 = await req("POST", `/api/channels/${chReactId}/posts/${chPostId}/react`, { token: danaToken });
    assert.strictEqual(r1.status, 200);
    assert.strictEqual(r1.data.item.reactionCount, 1);
    const r2 = await req("POST", `/api/channels/${chReactId}/posts/${chPostId}/react`, { token: danaToken });
    assert.strictEqual(r2.status, 200);
    assert.strictEqual(r2.data.item.reactionCount, 0);

    // Server-side @Meta AI / @Digital AI / @ai mentions with stubbed Gemini upstream fetch
    const origFetch = global.fetch;
    const prevGeminiKey = process.env.GEMINI_API_KEY;
    const capturedInteractions = [];
    process.env.GEMINI_API_KEY = "test-stub-key-not-real";
    global.fetch = async (url, opts) => {
      if (String(url).includes("generativelanguage.googleapis.com")) {
        const parsed = opts && opts.body ? JSON.parse(opts.body) : {};
        capturedInteractions.push({ url: String(url), body: parsed });
        const idx = capturedInteractions.length;
        return {
          ok: true,
          status: 200,
          text: async () => JSON.stringify({
            id: `inter_${idx}`,
            outputs: [{ type: "text", text: `AI_REPLY_${idx}` }],
          }),
          json: async () => ({
            id: `inter_${idx}`,
            outputs: [{ type: "text", text: `AI_REPLY_${idx}` }],
          }),
        };
      }
      return origFetch(url, opts);
    };

    try {
      const waitForAssistantCount = async (expectedCount) => {
        for (let i = 0; i < 40; i++) {
          const list = await req("GET", `/api/conversations/${aiGrpId}/messages`, { token: aliceToken });
          const aiMsgs = (list.data.items || []).filter((m) => m.senderUid === "assistant" || m.isAssistant);
          if (aiMsgs.length >= expectedCount) return aiMsgs;
          await new Promise((r) => setTimeout(r, 50));
        }
        const list = await req("GET", `/api/conversations/${aiGrpId}/messages`, { token: aliceToken });
        return (list.data.items || []).filter((m) => m.senderUid === "assistant" || m.isAssistant);
      };

      // Mention at start of message
      const mStart = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
        token: aliceToken,
        body: { body: "@Meta AI ما عاصمة مصر؟", clientMessageId: "ai-cid-1" },
      });
      assert.strictEqual(mStart.status, 201);
      assert.strictEqual(mStart.data.aiMentionDetected, true);
      let aiMsgs = await waitForAssistantCount(1);
      assert.strictEqual(aiMsgs.length, 1);
      assert.strictEqual(aiMsgs[0].senderUid, "assistant");
      assert.strictEqual(aiMsgs[0].senderName, "Digital Chat AI");
      assert.strictEqual(aiMsgs[0].isAssistant, true);
      assert.strictEqual(aiMsgs[0].body, "AI_REPLY_1");

      // Bob/Dana also sees the AI reply in the same group
      const danaMsgsRes = await req("GET", `/api/conversations/${aiGrpId}/messages`, { token: danaToken });
      assert.ok((danaMsgsRes.data.items || []).some((m) => m.body === "AI_REPLY_1" && m.senderUid === "assistant"));

      // Mention in the middle of a message + follow-up context carries previous_interaction_id
      const mMid = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
        token: danaToken,
        body: { body: "يا جماعة اسألوا @ai عن عدد سكانها", clientMessageId: "ai-cid-2" },
      });
      assert.strictEqual(mMid.status, 201);
      assert.strictEqual(mMid.data.aiMentionDetected, true);
      aiMsgs = await waitForAssistantCount(2);
      assert.strictEqual(aiMsgs.length, 2);
      assert.strictEqual(capturedInteractions[1].body.previous_interaction_id, "inter_1");

      // Duplicate clientMessageId does not generate a second AI reply
      const mDup = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
        token: danaToken,
        body: { body: "يا جماعة اسألوا @ai عن عدد سكانها", clientMessageId: "ai-cid-2" },
      });
      assert.strictEqual(mDup.status, 200);
      await new Promise((r) => setTimeout(r, 150));
      const afterDup = await req("GET", `/api/conversations/${aiGrpId}/messages`, { token: aliceToken });
      assert.strictEqual(
        (afterDup.data.items || []).filter((m) => m.senderUid === "assistant").length,
        2
      );

      // Email address containing @ai should not trigger AI
      const mEmail = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
        token: aliceToken,
        body: { body: "راسلني على test@ai.example.com" },
      });
      assert.strictEqual(mEmail.status, 201);
      assert.strictEqual(mEmail.data.aiMentionDetected, false);

      // Group aiEnabled = false blocks mention replies
      const disableGrpAi = await req("PATCH", `/api/conversations/${aiGrpId}/settings`, {
        token: aliceToken,
        body: { aiEnabled: false },
      });
      assert.strictEqual(disableGrpAi.status, 200);
      assert.strictEqual(disableGrpAi.data.item.aiEnabled, false);
      const mDisabled = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
        token: aliceToken,
        body: { body: "@Meta AI test when disabled" },
      });
      assert.strictEqual(mDisabled.status, 201);
      assert.strictEqual(mDisabled.data.aiMentionDetected, false);

      // Re-enable group AI, then disable globally via Owner Admin API
      await req("PATCH", `/api/conversations/${aiGrpId}/settings`, {
        token: aliceToken,
        body: { aiEnabled: true },
      });
      const globalOff = await req("PATCH", "/api/admin/ai/config", {
        token: ownerToken,
        body: { enabled: false },
      });
      assert.strictEqual(globalOff.status, 200);
      assert.strictEqual(globalOff.data.config.enabled, false);
      const mGlobalOff = await req("POST", `/api/conversations/${aiGrpId}/messages`, {
        token: aliceToken,
        body: { body: "@Digital AI global off check" },
      });
      assert.strictEqual(mGlobalOff.status, 201);
      assert.strictEqual(mGlobalOff.data.aiMentionDetected, false);
      await req("PATCH", "/api/admin/ai/config", {
        token: ownerToken,
        body: { enabled: true },
      });

      // Owner AI stats, user details, session revoke, communities, backups
      const aiStatsRes = await req("GET", "/api/admin/ai/stats", { token: ownerToken });
      assert.strictEqual(aiStatsRes.status, 200);
      assert.ok(aiStatsRes.data.stats.last24hSuccess >= 2);

      const userDetailsRes = await req("GET", `/api/admin/users/${danaUid}/details`, { token: ownerToken });
      assert.strictEqual(userDetailsRes.status, 200);
      assert.ok(userDetailsRes.data.activeSessionCount >= 1);

      const revokeRes = await req("POST", `/api/admin/users/${danaUid}/revoke-sessions`, { token: ownerToken });
      assert.strictEqual(revokeRes.status, 200);
      assert.ok(revokeRes.data.revokedSessions >= 1);
      const danaAfterRevoke = await req("GET", "/api/me", { token: danaToken });
      assert.strictEqual(danaAfterRevoke.status, 401);

      const commCreate = await req("POST", "/api/communities", {
        token: aliceToken,
        body: { name: "Owner Admin Comm", description: "Test community" },
      });
      assert.strictEqual(commCreate.status, 201);
      const commId = commCreate.data.item.id;
      const commList = await req("GET", "/api/admin/communities", { token: ownerToken });
      assert.strictEqual(commList.status, 200);
      assert.ok(commList.data.items.some((c) => c.id === commId));
      const commPatch = await req("PATCH", `/api/admin/communities/${commId}`, {
        token: ownerToken,
        body: { name: "Owner Admin Comm Updated", description: "Updated desc" },
      });
      assert.strictEqual(commPatch.status, 200);
      const commDel = await req("DELETE", `/api/admin/communities/${commId}`, { token: ownerToken });
      assert.strictEqual(commDel.status, 200);

      const backupCreate = await req("POST", "/api/admin/backup", { token: ownerToken, body: {} });
      assert.strictEqual(backupCreate.status, 201);
      assert.ok(backupCreate.data.backup.filename.startsWith("backup-"));
      const backupList = await req("GET", "/api/admin/backup", { token: ownerToken });
      assert.strictEqual(backupList.status, 200);
      assert.ok(backupList.data.backups.some((b) => b.filename === backupCreate.data.backup.filename));
    } finally {
      global.fetch = origFetch;
      if (prevGeminiKey === undefined) delete process.env.GEMINI_API_KEY;
      else process.env.GEMINI_API_KEY = prevGeminiKey;
    }

    await req("DELETE", `/api/admin/users/${danaUid}`, { token: ownerToken });

    // 7t. v3.0 Comprehensive Feature Suite tests
    const platformStatus = await req("GET", "/api/platform/status");
    assert.strictEqual(platformStatus.status, 200);
    assert.strictEqual(platformStatus.data.version, "4.0.0");
    assert.strictEqual(platformStatus.data.e2eeImplemented, false);
    assert.strictEqual(health.data.version, "4.0.0");
    assert.strictEqual(health.data.v3FeaturesEnabled, true);
    assert.strictEqual(health.data.v4FeaturesEnabled, true);

    // Username availability check
    const unameBad = await req("GET", "/api/users/username-available?username=admin", { token: aliceToken });
    assert.strictEqual(unameBad.status, 200);
    assert.strictEqual(unameBad.data.available, false);
    const unameOk = await req("GET", "/api/users/username-available?username=alice_v3_test", { token: aliceToken });
    assert.strictEqual(unameOk.status, 200);
    assert.strictEqual(unameOk.data.available, true);

    // Two-step verification (2FA PIN) + security logs
    const enable2fa = await req("POST", "/api/security/2fa/enable", {
      token: aliceToken,
      body: { pin: "123456", recoveryEmail: "alice-recovery@example.com" },
    });
    assert.strictEqual(enable2fa.status, 200);
    const verifyBad = await req("POST", "/api/security/2fa/verify", {
      token: aliceToken,
      body: { pin: "000000" },
    });
    assert.strictEqual(verifyBad.status, 403);
    const verifyGood = await req("POST", "/api/security/2fa/verify", {
      token: aliceToken,
      body: { pin: "123456" },
    });
    assert.strictEqual(verifyGood.status, 200);
    const secStatus = await req("GET", "/api/security/status", { token: aliceToken });
    assert.strictEqual(secStatus.data.twoFactorEnabled, true);
    const secLogs = await req("GET", "/api/security/logs", { token: aliceToken });
    assert.ok(secLogs.data.items.length >= 2);
    const disable2fa = await req("POST", "/api/security/2fa/disable", {
      token: aliceToken,
      body: { pin: "123456" },
    });
    assert.strictEqual(disable2fa.status, 200);
    assert.strictEqual(disable2fa.data.twoFactorEnabled, false);

    // Custom chat lists CRUD
    const lstCreate = await req("POST", "/api/chat-lists", {
      token: aliceToken,
      body: { name: "العمل", conversationIds: [convId] },
    });
    assert.strictEqual(lstCreate.status, 201);
    const lstId = lstCreate.data.item.id;
    const lstList = await req("GET", "/api/chat-lists", { token: aliceToken });
    assert.ok(lstList.data.items.some((l) => l.id === lstId));
    const lstPatch = await req("PATCH", `/api/chat-lists/${lstId}`, {
      token: aliceToken,
      body: { name: "مشاريع مهمة" },
    });
    assert.strictEqual(lstPatch.data.item.name, "مشاريع مهمة");
    const lstDel = await req("DELETE", `/api/chat-lists/${lstId}`, { token: aliceToken });
    assert.strictEqual(lstDel.status, 200);

    // Restricted chat + forward block
    const restrictOn = await req("PATCH", `/api/conversations/${convId}/restrict`, {
      token: aliceToken,
      body: { restrictedFlag: true },
    });
    assert.strictEqual(restrictOn.status, 200);
    assert.strictEqual(restrictOn.data.item.restrictedFlag, true);
    const fwdBlocked = await req("POST", `/api/conversations/${convId}/messages`, {
      token: aliceToken,
      body: { body: "Should block forward", forwarded: true },
    });
    assert.strictEqual(fwdBlocked.status, 403);
    await req("PATCH", `/api/conversations/${convId}/restrict`, {
      token: aliceToken,
      body: { restrictedFlag: false },
    });

    // Granular group permissions enforcement + share history
    const memberReg = await req("POST", "/api/auth/register", {
      body: { email: "v3member@example.com", password: "password123", displayName: "V3 Member" },
    });
    assert.strictEqual(memberReg.status, 201);
    const memberUid = memberReg.data.user.userId;
    const memberToken = memberReg.data.token;
    const v3Grp = await req("POST", "/api/conversations", {
      token: aliceToken,
      body: { conversationType: "group", title: "V3 Permissions Group", memberUids: [memberUid] },
    });
    assert.strictEqual(v3Grp.status, 201);
    const v3GrpId = v3Grp.data.item.id;
    const permPatch = await req("PATCH", `/api/conversations/${v3GrpId}/permissions`, {
      token: aliceToken,
      body: { sendLinks: false, sendStickers: false },
    });
    assert.strictEqual(permPatch.status, 200);
    assert.strictEqual(permPatch.data.permissions.sendLinks, false);
    const linkDenied = await req("POST", `/api/conversations/${v3GrpId}/messages`, {
      token: memberToken,
      body: { body: "Check https://example.com" },
    });
    assert.strictEqual(linkDenied.status, 403);
    const stickerDenied = await req("POST", `/api/conversations/${v3GrpId}/messages`, {
      token: memberToken,
      body: { kind: "sticker", body: "Wave" },
    });
    assert.strictEqual(stickerDenied.status, 403);
    const textAllowed = await req("POST", `/api/conversations/${v3GrpId}/messages`, {
      token: memberToken,
      body: { body: "Regular text still works" },
    });
    assert.strictEqual(textAllowed.status, 201);
    const shareHist = await req("POST", `/api/conversations/${v3GrpId}/share-history`, {
      token: aliceToken,
      body: { count: 10, targetUid: memberUid },
    });
    assert.strictEqual(shareHist.status, 200);
    assert.ok(shareHist.data.sharedCount >= 1);
    await req("DELETE", `/api/admin/users/${memberUid}`, { token: ownerToken });

    // Channel post edit, view tracking & analytics
    const chV3 = await req("POST", "/api/channels", {
      token: aliceToken,
      body: { name: "V3 Analytics Channel", category: "Tech" },
    });
    const chV3Id = chV3.data.item.id;
    const chPostV3 = await req("POST", `/api/channels/${chV3Id}/posts`, {
      token: aliceToken,
      body: { body: "Initial post" },
    });
    const chPostV3Id = chPostV3.data.item.id;
    const chPostEdit = await req("PATCH", `/api/channels/${chV3Id}/posts/${chPostV3Id}`, {
      token: aliceToken,
      body: { body: "Edited post v3" },
    });
    assert.strictEqual(chPostEdit.status, 200);
    assert.strictEqual(chPostEdit.data.item.body, "Edited post v3");
    const chPostView = await req("POST", `/api/channels/${chV3Id}/posts/${chPostV3Id}/view`, {
      token: aliceToken,
    });
    assert.strictEqual(chPostView.status, 200);
    assert.strictEqual(chPostView.data.viewsCount, 1);
    const chAnalytics = await req("GET", `/api/channels/${chV3Id}/analytics`, { token: aliceToken });
    assert.strictEqual(chAnalytics.status, 200);
    assert.strictEqual(chAnalytics.data.totalViews, 1);

    // Storage summary
    const storageRes = await req("GET", "/api/storage/summary", { token: aliceToken });
    assert.strictEqual(storageRes.status, 200);
    assert.ok(storageRes.data.totalEstimatedBytes > 0);
    assert.ok(Array.isArray(storageRes.data.perChat));

    // Business Suite (profile, catalog, order, auto-replies, labels, broadcasts)
    const bizProf = await req("PUT", "/api/business/profile", {
      token: aliceToken,
      body: { businessName: "متجر أليس", category: "تقنية", businessHours: "09:00 - 22:00" },
    });
    assert.strictEqual(bizProf.status, 200);
    const catItem = await req("POST", "/api/business/catalog", {
      token: aliceToken,
      body: { name: "سماعة برو", price: 299.5, currency: "SAR" },
    });
    assert.strictEqual(catItem.status, 201);
    const ordRes = await req("POST", "/api/business/orders", {
      token: aliceToken,
      body: { businessUid: reg.data.user.userId, items: [{ itemId: catItem.data.item.id, quantity: 2 }], discount: 10 },
    });
    assert.strictEqual(ordRes.status, 201);
    assert.strictEqual(ordRes.data.item.total, 589);
    const ordStatus = await req("PATCH", `/api/business/orders/${ordRes.data.item.id}/status`, {
      token: aliceToken,
      body: { status: "confirmed" },
    });
    assert.strictEqual(ordStatus.data.item.status, "confirmed");
    const autoRep = await req("PUT", "/api/business/auto-replies", {
      token: aliceToken,
      body: { greetingEnabled: true, greetingText: "أهلاً!", awayEnabled: true, awayText: "سنرد قريباً" },
    });
    assert.strictEqual(autoRep.status, 200);
    const lblRes = await req("POST", "/api/business/labels", {
      token: aliceToken,
      body: { name: "VIP", colorHex: "#6366F1", conversationIds: [convId] },
    });
    assert.strictEqual(lblRes.status, 201);
    const brcRes = await req("POST", "/api/business/broadcasts", {
      token: aliceToken,
      body: { title: "عرض جديد", body: "خصم 20% اليوم", targetLabelId: lblRes.data.item.id },
    });
    assert.strictEqual(brcRes.status, 201);
    const catDel = await req("DELETE", `/api/business/catalog/${catItem.data.item.id}`, { token: aliceToken });
    assert.strictEqual(catDel.status, 200);

    // Owner Admin v3 endpoints
    const admPlatGet = await req("GET", "/api/admin/platform", { token: ownerToken });
    assert.strictEqual(admPlatGet.status, 200);
    const admPlatPatch = await req("PATCH", "/api/admin/platform", {
      token: ownerToken,
      body: { maintenanceMode: false, latestAppVersion: "4.0.0", registrationEnabled: false },
    });
    assert.strictEqual(admPlatPatch.status, 200);
    const regClosed = await req("POST", "/api/auth/register", {
      body: { email: "blocked-reg@example.com", password: "password123", displayName: "Blocked" },
    });
    assert.strictEqual(regClosed.status, 403);
    await req("PATCH", "/api/admin/platform", {
      token: ownerToken,
      body: { registrationEnabled: true },
    });
    const admBizList = await req("GET", "/api/admin/businesses", { token: ownerToken });
    assert.strictEqual(admBizList.status, 200);
    assert.ok(admBizList.data.items.length >= 1);
    const admBizVerify = await req("PATCH", `/api/admin/businesses/${reg.data.user.userId}/verify`, {
      token: ownerToken,
      body: { verified: true },
    });
    assert.strictEqual(admBizVerify.data.item.verified, true);
    const admSec = await req("GET", "/api/admin/security-summary", { token: ownerToken });
    assert.strictEqual(admSec.status, 200);
    assert.ok(admSec.data.securityEventsCount >= 1);
    const admExtAnalytics = await req("GET", "/api/admin/analytics/extended", { token: ownerToken });
    assert.strictEqual(admExtAnalytics.status, 200);
    assert.ok(admExtAnalytics.data.businessCount >= 1);

    // 7u. v4.0 Feature Suite
    // Business quick replies CRUD
    const qrCreate = await req("POST", "/api/business/quick-replies", {
      token: aliceToken,
      body: { shortcut: "thanks", message: "شكراً لتواصلك مع متجر أليس!" },
    });
    assert.strictEqual(qrCreate.status, 201);
    const qrId = qrCreate.data.item.id;
    const qrList = await req("GET", "/api/business/quick-replies", { token: aliceToken });
    assert.ok(qrList.data.items.some((q) => q.id === qrId));
    const qrPatch = await req("PATCH", `/api/business/quick-replies/${qrId}`, {
      token: aliceToken,
      body: { message: "شكراً جزيلاً!" },
    });
    assert.strictEqual(qrPatch.status, 200);
    assert.strictEqual(qrPatch.data.item.message, "شكراً جزيلاً!");
    const qrDel = await req("DELETE", `/api/business/quick-replies/${qrId}`, { token: aliceToken });
    assert.strictEqual(qrDel.status, 200);

    // Label assignment PATCH
    const lblPatch = await req("PATCH", `/api/business/labels/${lblRes.data.item.id}`, {
      token: aliceToken,
      body: { name: "عملاء مميزون", conversationIds: [convId] },
    });
    assert.strictEqual(lblPatch.status, 200);
    assert.strictEqual(lblPatch.data.item.name, "عملاء مميزون");

    // Order invoice & status timeline
    const ordDetail = await req("GET", `/api/business/orders/${ordRes.data.item.id}`, { token: aliceToken });
    assert.strictEqual(ordDetail.status, 200);
    assert.ok(String(ordDetail.data.item.invoiceNumber || "").startsWith("INV-"));
    assert.strictEqual(ordDetail.data.item.paymentMethod, "invoice_cod");
    assert.ok(ordDetail.data.item.statusHistory.length >= 2);

    // Group governance: mute, slow-mode, warn, transfer-owner, moderation logs
    const v4Mem = await req("POST", "/api/auth/register", {
      body: { email: "v4member@example.com", password: "password123", displayName: "V4 Member" },
    });
    assert.strictEqual(v4Mem.status, 201);
    const v4MemUid = v4Mem.data.user.userId;
    const v4MemToken = v4Mem.data.token;
    const v4Grp = await req("POST", "/api/conversations", {
      token: aliceToken,
      body: { conversationType: "group", title: "V4 Gov Group", memberUids: [v4MemUid] },
    });
    assert.strictEqual(v4Grp.status, 201);
    const v4GrpId = v4Grp.data.item.id;
    const muteRes = await req("POST", `/api/conversations/${v4GrpId}/members/${v4MemUid}/mute`, {
      token: aliceToken,
      body: { minutes: 10 },
    });
    assert.strictEqual(muteRes.status, 200);
    const mutedSend = await req("POST", `/api/conversations/${v4GrpId}/messages`, {
      token: v4MemToken,
      body: { body: "Should be muted" },
    });
    assert.strictEqual(mutedSend.status, 403);
    await req("POST", `/api/conversations/${v4GrpId}/members/${v4MemUid}/mute`, {
      token: aliceToken,
      body: { minutes: 0 },
    });
    const slowRes = await req("PATCH", `/api/conversations/${v4GrpId}/slow-mode`, {
      token: aliceToken,
      body: { slowModeSeconds: 60 },
    });
    assert.strictEqual(slowRes.status, 200);
    const firstSlowOk = await req("POST", `/api/conversations/${v4GrpId}/messages`, {
      token: v4MemToken,
      body: { body: "First message ok" },
    });
    assert.strictEqual(firstSlowOk.status, 201);
    const secondSlowBlocked = await req("POST", `/api/conversations/${v4GrpId}/messages`, {
      token: v4MemToken,
      body: { body: "Second too fast" },
    });
    assert.strictEqual(secondSlowBlocked.status, 429);
    const warnRes = await req("POST", `/api/conversations/${v4GrpId}/members/${v4MemUid}/warn`, {
      token: aliceToken,
      body: { reason: "الالتزام بقواعد المجموعة" },
    });
    assert.strictEqual(warnRes.status, 201);
    const xferRes = await req("POST", `/api/conversations/${v4GrpId}/transfer-owner`, {
      token: aliceToken,
      body: { newOwnerUid: v4MemUid },
    });
    assert.strictEqual(xferRes.status, 200);
    assert.strictEqual(xferRes.data.creatorUid, v4MemUid);
    const modLogs = await req("GET", `/api/conversations/${v4GrpId}/moderation-logs`, { token: aliceToken });
    assert.strictEqual(modLogs.status, 200);
    assert.ok(modLogs.data.items.length >= 3);

    // Community subgroup creation
    const commV4 = await req("POST", "/api/communities", {
      token: aliceToken,
      body: { name: "V4 Community", description: "Hub" },
    });
    assert.strictEqual(commV4.status, 201);
    const subGrp = await req("POST", `/api/communities/${commV4.data.item.id}/subgroups`, {
      token: aliceToken,
      body: { title: "Announcements Sub-Group" },
    });
    assert.strictEqual(subGrp.status, 201);

    // Channel pin & poll & vote
    const chPin = await req("PATCH", `/api/channels/${chV3Id}/posts/${chPostV3Id}/pin`, {
      token: aliceToken,
      body: { pinnedFlag: true },
    });
    assert.strictEqual(chPin.status, 200);
    assert.strictEqual(chPin.data.item.pinnedFlag, true);
    const chPoll = await req("POST", `/api/channels/${chV3Id}/polls`, {
      token: aliceToken,
      body: { question: "أفضل ميزة؟", options: ["السلة", "الرد الآلي"] },
    });
    assert.strictEqual(chPoll.status, 201);
    const chVote = await req("POST", `/api/channels/${chV3Id}/posts/${chPoll.data.item.id}/vote`, {
      token: aliceToken,
      body: { optionIndex: 0 },
    });
    assert.strictEqual(chVote.status, 200);

    // Status audience, mute & viewers
    const stV4 = await req("POST", "/api/statuses", {
      token: aliceToken,
      body: { caption: "حالة v4" },
    });
    assert.strictEqual(stV4.status, 201);
    const stAud = await req("PATCH", `/api/statuses/${stV4.data.item.id}/audience`, {
      token: aliceToken,
      body: { privacy: "contacts_except", audienceUids: [v4MemUid] },
    });
    assert.strictEqual(stAud.status, 200);
    await req("POST", `/api/statuses/${stV4.data.item.id}/view`, { token: v4MemToken });
    const stViewers = await req("GET", `/api/statuses/${stV4.data.item.id}/viewers`, { token: aliceToken });
    assert.strictEqual(stViewers.status, 200);
    assert.strictEqual(stViewers.data.count, 1);
    const muteSt = await req("POST", `/api/statuses/mute/${v4MemUid}`, { token: aliceToken });
    assert.strictEqual(muteSt.status, 200);
    assert.strictEqual(muteSt.data.muted, true);

    // Starred messages & chat export
    const starredRes = await req("GET", "/api/messages/starred", { token: aliceToken });
    assert.strictEqual(starredRes.status, 200);
    assert.ok(Array.isArray(starredRes.data.items));
    const chatExportRes = await req("GET", `/api/conversations/${v4GrpId}/export`, { token: aliceToken });
    assert.strictEqual(chatExportRes.status, 200);
    assert.ok(chatExportRes.data.messageCount >= 1);
    assert.ok(typeof chatExportRes.data.transcript === "string");

    // Admin RBAC role change & security events feed
    const roleRes = await req("PATCH", `/api/admin/users/${v4MemUid}/role`, {
      token: ownerToken,
      body: { role: "moderator" },
    });
    assert.strictEqual(roleRes.status, 200);
    assert.strictEqual(roleRes.data.role, "moderator");
    const secFeed = await req("GET", "/api/admin/security-events", { token: ownerToken });
    assert.strictEqual(secFeed.status, 200);
    assert.ok(secFeed.data.items.length >= 1);

    // Clean up temporary v4 member so user count assertion stays 2
    await req("DELETE", `/api/admin/users/${v4MemUid}`, { token: ownerToken });

    // 8. Logout revokes session token
    const logoutRes = await req("POST", "/api/auth/logout", { token: aliceToken });
    assert.strictEqual(logoutRes.status, 200);
    const afterLogout = await req("GET", "/api/me", { token: aliceToken });
    assert.strictEqual(afterLogout.status, 401);

    // 9. Verify JSON files actually persisted to disk
    assert.ok(fs.existsSync(path.join(tmpDir, "users.json")));
    assert.ok(fs.existsSync(path.join(tmpDir, "messages.json")));
    const persistedUsers = JSON.parse(fs.readFileSync(path.join(tmpDir, "users.json"), "utf8"));
    assert.strictEqual(persistedUsers.length, 2); // Alice + Owner (Bob & Charlie deleted by Owner)
    assert.ok(!("passwordHash" in (reg.data.user || {})));

    console.log("ALL DARK CHAT SERVER TESTS PASSED ✅");
  } finally {
    await new Promise((resolve) => server.close(resolve));
    fs.rmSync(tmpDir, { recursive: true, force: true });
  }
}

runTests().catch((err) => {
  console.error("TEST FAILED:", err);
  process.exit(1);
});

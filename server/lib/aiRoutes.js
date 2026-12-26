"use strict";

const { cleanString, newId } = require("./security");

const GEMINI_API_BASE = "https://generativelanguage.googleapis.com/v1beta";
const DEFAULT_TEXT_MODEL = "gemini-3.5-flash-lite";
const DEFAULT_IMAGE_MODEL = "gemini-nano-banana-2.1";
const ALLOWED_THINKING_LEVELS = new Set(["minimal", "low", "medium", "high"]);
const AI_REQUEST_TIMEOUT_MS = 25_000;
const AI_MAX_RETRIES = 2;
const AI_LOG_LIMIT = 500;
const DEDUP_TTL_MS = 5 * 60 * 1000;

const ASSISTANT_UID = "assistant";
const ASSISTANT_NAME = "Digital Chat AI";

// In-memory rate limit buckets & deduplication cache
const aiRateBuckets = new Map(); // userId -> timestamps[]
const groupAiRateBuckets = new Map(); // convId -> timestamps[]
const aiDedupCache = new Map(); // key -> expiresAt

const DEFAULT_AI_CONFIG = {
  enabled: true,
  groupMentionsEnabled: true,
  textModel: "",
  imageModel: "",
  maxReqsPerMin: 25,
  maxGroupReqsPerMin: 12,
  systemPersona:
    "You are Digital Chat AI powered by Gemini via the user's self-hosted server. Reply clearly, helpfully, and concisely in the user's language (Arabic when asked in Arabic, English when asked in English).",
};

function getAiAdminConfig(store) {
  const saved = store && typeof store.getConfig === "function" ? store.getConfig("aiConfig", null) : null;
  const merged = { ...DEFAULT_AI_CONFIG, ...(saved && typeof saved === "object" ? saved : {}) };
  return {
    enabled: merged.enabled !== false,
    groupMentionsEnabled: merged.groupMentionsEnabled !== false,
    textModel: cleanString(merged.textModel, 80, ""),
    imageModel: cleanString(merged.imageModel, 80, ""),
    effectiveTextModel: cleanString(merged.textModel, 80, "") || getTextModel(),
    effectiveImageModel: cleanString(merged.imageModel, 80, "") || getImageModel(),
    maxReqsPerMin: Math.max(1, Math.min(120, Number(merged.maxReqsPerMin) || 25)),
    maxGroupReqsPerMin: Math.max(1, Math.min(60, Number(merged.maxGroupReqsPerMin) || 12)),
    systemPersona: cleanString(merged.systemPersona, 800, DEFAULT_AI_CONFIG.systemPersona),
    configured: isGeminiConfigured(),
    apiMode: useInteractionsApi() ? "interactions-v1beta" : "generateContent-v1beta",
  };
}

async function updateAiAdminConfig(store, patch) {
  const current = getAiAdminConfig(store);
  const next = {
    enabled: typeof patch.enabled === "boolean" ? patch.enabled : current.enabled,
    groupMentionsEnabled:
      typeof patch.groupMentionsEnabled === "boolean" ? patch.groupMentionsEnabled : current.groupMentionsEnabled,
    textModel: typeof patch.textModel === "string" ? cleanString(patch.textModel, 80, "") : current.textModel,
    imageModel: typeof patch.imageModel === "string" ? cleanString(patch.imageModel, 80, "") : current.imageModel,
    maxReqsPerMin: Number.isFinite(Number(patch.maxReqsPerMin))
      ? Math.max(1, Math.min(120, Math.floor(Number(patch.maxReqsPerMin))))
      : current.maxReqsPerMin,
    maxGroupReqsPerMin: Number.isFinite(Number(patch.maxGroupReqsPerMin))
      ? Math.max(1, Math.min(60, Math.floor(Number(patch.maxGroupReqsPerMin))))
      : current.maxGroupReqsPerMin,
    systemPersona:
      typeof patch.systemPersona === "string" && patch.systemPersona.trim()
        ? cleanString(patch.systemPersona, 800, current.systemPersona)
        : current.systemPersona,
  };
  await store.setConfig("aiConfig", next);
  return getAiAdminConfig(store);
}

function checkBucket(buckets, key, limit) {
  const now = Date.now();
  const windowMs = 60_000;
  let list = buckets.get(key) || [];
  list = list.filter((ts) => now - ts < windowMs);
  if (list.length >= limit) return false;
  list.push(now);
  buckets.set(key, list);
  return true;
}

function checkRateLimit(uid, limit = 25) {
  return checkBucket(aiRateBuckets, uid, limit);
}

function checkGroupRateLimit(convId, limit = 12) {
  return checkBucket(groupAiRateBuckets, convId, limit);
}

function claimDedupKey(key) {
  const now = Date.now();
  for (const [k, exp] of aiDedupCache.entries()) {
    if (exp <= now) aiDedupCache.delete(k);
  }
  if (aiDedupCache.has(key)) return false;
  aiDedupCache.set(key, now + DEDUP_TTL_MS);
  return true;
}

function getGeminiApiKey() {
  return String(process.env.GEMINI_API_KEY || "").trim();
}

function isGeminiConfigured() {
  return Boolean(getGeminiApiKey());
}

function getTextModel(store = null) {
  if (store && typeof store.getConfig === "function") {
    const saved = store.getConfig("aiConfig", null);
    if (saved && typeof saved.textModel === "string" && saved.textModel.trim()) {
      return saved.textModel.trim();
    }
  }
  return String(process.env.GEMINI_TEXT_MODEL || DEFAULT_TEXT_MODEL).trim() || DEFAULT_TEXT_MODEL;
}

function getImageModel(store = null) {
  if (store && typeof store.getConfig === "function") {
    const saved = store.getConfig("aiConfig", null);
    if (saved && typeof saved.imageModel === "string" && saved.imageModel.trim()) {
      return saved.imageModel.trim();
    }
  }
  return String(process.env.GEMINI_IMAGE_MODEL || DEFAULT_IMAGE_MODEL).trim() || DEFAULT_IMAGE_MODEL;
}

function useInteractionsApi() {
  const flag = String(process.env.GEMINI_USE_INTERACTIONS || "true").trim().toLowerCase();
  return flag !== "false" && flag !== "0" && flag !== "no";
}

function normalizeThinkingLevel(raw) {
  const lvl = String(raw || "minimal").trim().toLowerCase();
  return ALLOWED_THINKING_LEVELS.has(lvl) ? lvl : "minimal";
}

function classifyAiError(err) {
  const msg = String((err && err.message) || "").toLowerCase();
  const status = Number((err && err.status) || 0);
  if (err && err.code) {
    return { code: err.code, status: status || 502, userMessage: err.message };
  }
  if (!isGeminiConfigured()) {
    return {
      code: "NOT_CONFIGURED",
      status: 503,
      userMessage: "خدمة الذكاء الاصطناعي غير مفعّلة على الخادم بعد. أضف GEMINI_API_KEY في server/.env وأعد التشغيل.",
    };
  }
  if (err && (err.name === "AbortError" || msg.includes("timeout") || msg.includes("aborted"))) {
    return {
      code: "TIMEOUT",
      status: 504,
      userMessage: "انتهت مهلة انتظار استجابة الذكاء الاصطناعي. حاول مرة أخرى.",
    };
  }
  if (status === 404 || msg.includes("not found") || msg.includes("model")) {
    return {
      code: "MODEL_NOT_FOUND",
      status: 502,
      userMessage: "النموذج المحدد غير متاح حالياً على مزود Gemini. تحقّق من اسم النموذج في لوحة الإدارة.",
    };
  }
  if (status === 429 || msg.includes("quota") || msg.includes("resource_exhausted")) {
    return {
      code: "QUOTA_EXCEEDED",
      status: 429,
      userMessage: "تم تجاوز حد الاستخدام المؤقت لخدمة الذكاء الاصطناعي. يرجى المحاولة بعد قليل.",
    };
  }
  if (msg.includes("unsupported") || msg.includes("mime")) {
    return {
      code: "UNSUPPORTED_MEDIA",
      status: 415,
      userMessage: "صيغة الوسائط المرفقة غير مدعومة حالياً من الذكاء الاصطناعي.",
    };
  }
  return {
    code: status >= 500 || status === 0 ? "UPSTREAM_ERROR" : "AI_ERROR",
    status: status >= 400 && status < 600 ? status : 502,
    userMessage: "تعذر الحصول على رد من الذكاء الاصطناعي الآن. حاول مجدداً بعد لحظات.",
  };
}

function requireApiKey() {
  const key = getGeminiApiKey();
  if (!key) {
    const err = new Error(
      "ميزة الذكاء الاصطناعي غير مفعّلة على الخادم بعد. أضف GEMINI_API_KEY داخل ملف server/.env ثم أعد تشغيل الخادم."
    );
    err.status = 503;
    err.code = "NOT_CONFIGURED";
    throw err;
  }
  return key;
}

async function logAiEvent(store, entry) {
  if (!store || typeof store.insert !== "function") return;
  try {
    const record = {
      id: newId("ail"),
      feature: cleanString(entry.feature, 40, "chat"),
      userId: cleanString(entry.userId, 80, ""),
      conversationId: cleanString(entry.conversationId, 80, ""),
      model: cleanString(entry.model, 80, ""),
      status: entry.ok ? "ok" : "error",
      errorCode: entry.ok ? "" : cleanString(entry.errorCode, 40, "UNKNOWN"),
      latencyMs: Math.max(0, Math.round(Number(entry.latencyMs) || 0)),
      createdAt: Date.now(),
    };
    const list = store.all("aiLogs");
    if (list.length >= AI_LOG_LIMIT) {
      list.splice(0, list.length - AI_LOG_LIMIT + 1);
    }
    await store.insert("aiLogs", record);
  } catch {
    // Non-fatal telemetry failure
  }
}

function getAiStats(store) {
  const logs = store && typeof store.all === "function" ? store.all("aiLogs") : [];
  const last24h = Date.now() - 24 * 60 * 60 * 1000;
  const recent = logs.filter((l) => (l.createdAt || 0) >= last24h);
  const okCount = recent.filter((l) => l.status === "ok").length;
  const errorCount = recent.filter((l) => l.status !== "ok").length;
  const avgLatencyMs = okCount > 0
    ? Math.round(recent.filter((l) => l.status === "ok").reduce((acc, l) => acc + (l.latencyMs || 0), 0) / okCount)
    : 0;
  const byFeature = {};
  const byError = {};
  for (const l of recent) {
    byFeature[l.feature] = (byFeature[l.feature] || 0) + 1;
    if (l.status !== "ok" && l.errorCode) {
      byError[l.errorCode] = (byError[l.errorCode] || 0) + 1;
    }
  }
  return {
    totalLogged: logs.length,
    last24hTotal: recent.length,
    last24hSuccess: okCount,
    last24hErrors: errorCount,
    avgLatencyMs,
    byFeature,
    byError,
    recentErrors: recent
      .filter((l) => l.status !== "ok")
      .slice(-15)
      .reverse(),
  };
}

/**
 * Fetches JSON with AbortController timeout and bounded retries on transient 429/5xx/network errors.
 */
async function fetchGeminiWithRetry(url, options, timeoutMs = AI_REQUEST_TIMEOUT_MS, maxRetries = AI_MAX_RETRIES) {
  let lastErr = null;
  for (let attempt = 0; attempt <= maxRetries; attempt++) {
    const controller = new AbortController();
    const timer = setTimeout(() => controller.abort(), timeoutMs);
    try {
      const resp = await fetch(url, { ...options, signal: controller.signal });
      clearTimeout(timer);
      const data = await resp.json().catch(() => ({}));
      if (resp.ok) return data;

      const apiMsg =
        (data && data.error && (data.error.message || data.error.status)) ||
        (data && data.message) ||
        `Gemini HTTP ${resp.status}`;
      const err = new Error(apiMsg);
      err.status = resp.status >= 400 && resp.status < 600 ? resp.status : 502;
      lastErr = err;

      const retryable = resp.status === 429 || resp.status >= 500;
      if (!retryable || attempt >= maxRetries) throw err;
    } catch (err) {
      clearTimeout(timer);
      lastErr = err;
      const isTransient = err && (err.name === "AbortError" || !err.status || err.status === 429 || err.status >= 500);
      if (!isTransient || attempt >= maxRetries) throw err;
    }
    const backoffMs = 350 * Math.pow(2, attempt);
    await new Promise((r) => setTimeout(r, backoffMs));
  }
  throw lastErr || new Error("Gemini request failed");
}

/**
 * Detects AI mentions anywhere in a message (start, middle, end).
 * Matches: @Meta AI, @Digital AI, @Digital Chat AI, @ai, @gemini (case-insensitive).
 * Avoids matching email addresses like user@ai.com.
 */
function detectAiMention(rawText) {
  const text = String(rawText || "").trim();
  if (!text) return null;

  // Ordered longest-first so "@Digital Chat AI" / "@Meta AI" match completely before "@ai"
  const mentionPattern = /(^|[\s،,.;:!?()\[\]{}"'«»])(@(?:digital\s+chat\s+ai|digital\s+ai|meta\s+ai|gemini|ai))(?=$|[\s،,.;:!?()\[\]{}"'«»])/gi;
  const matches = [...text.matchAll(mentionPattern)];
  if (matches.length === 0) return null;

  const firstLabel = matches[0][2];
  // Remove all AI mention tags to leave the clean prompt while preserving surrounding words
  const cleanedPrompt = text
    .replace(mentionPattern, "$1")
    .replace(/\s{2,}/g, " ")
    .replace(/^[\s،,.:;-]+|[\s،,.:;-]+$/g, "")
    .trim();

  return {
    mentionLabel: firstLabel,
    prompt: cleanedPrompt,
    originalText: text,
  };
}

/**
 * Calls the modern Gemini Interactions API (POST /v1beta/interactions).
 * Note: gemini-3.5-flash-lite uses generation_config.thinking_level and does NOT
 * accept legacy sampling parameters (temperature, topP, topK, penalties).
 */
async function callGeminiInteraction({
  model,
  input,
  systemInstruction,
  previousInteractionId,
  thinkingLevel = "minimal",
  store = false,
}) {
  const key = requireApiKey();
  const payload = {
    model,
    input,
    store: Boolean(store),
    stream: false,
    generation_config: {
      thinking_level: normalizeThinkingLevel(thinkingLevel),
    },
  };
  if (systemInstruction) {
    payload.system_instruction = systemInstruction;
  }
  if (previousInteractionId) {
    payload.previous_interaction_id = previousInteractionId;
  }

  return fetchGeminiWithRetry(`${GEMINI_API_BASE}/interactions`, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": key,
    },
    body: JSON.stringify(payload),
  });
}

/**
 * Calls generateContent endpoint (used for image generation models or if GEMINI_USE_INTERACTIONS=false).
 */
async function callGeminiGenerateContent({ model, contents, systemInstruction, generationConfig }) {
  const key = requireApiKey();
  const endpoint = `${GEMINI_API_BASE}/models/${encodeURIComponent(model)}:generateContent`;
  const payload = { contents };
  if (systemInstruction) {
    payload.systemInstruction = { parts: [{ text: systemInstruction }] };
  }
  if (generationConfig) {
    payload.generationConfig = generationConfig;
  }

  return fetchGeminiWithRetry(endpoint, {
    method: "POST",
    headers: {
      "Content-Type": "application/json",
      "x-goog-api-key": key,
    },
    body: JSON.stringify(payload),
  });
}

function extractTextFromInteraction(data) {
  if (!data || typeof data !== "object") return "";

  if (typeof data.output_text === "string" && data.output_text.trim()) {
    return data.output_text.trim();
  }

  if (Array.isArray(data.steps)) {
    const chunks = [];
    for (const step of data.steps) {
      if (!step || step.type === "thought") continue;
      if (step.type === "model_output" || !step.type) {
        if (typeof step.text === "string" && step.text.trim()) {
          chunks.push(step.text);
        } else if (Array.isArray(step.content)) {
          for (const block of step.content) {
            if (block && typeof block.text === "string" && block.text.length > 0) {
              chunks.push(block.text);
            }
          }
        }
      }
    }
    const joined = chunks.join("\n").trim();
    if (joined) return joined;
  }

  if (Array.isArray(data.outputs)) {
    const chunks = [];
    for (const out of data.outputs) {
      if (!out || out.type === "thought") continue;
      if (typeof out.text === "string" && out.text.length > 0) {
        chunks.push(out.text);
      } else if (Array.isArray(out.content)) {
        for (const block of out.content) {
          if (block && typeof block.text === "string" && block.text.length > 0) {
            chunks.push(block.text);
          }
        }
      }
    }
    const joined = chunks.join("\n").trim();
    if (joined) return joined;
  }

  return extractTextFromCandidates(data);
}

function extractTextFromCandidates(data) {
  const candidates = (data && data.candidates) || [];
  const parts = (candidates[0] && candidates[0].content && candidates[0].content.parts) || [];
  return parts
    .filter((p) => typeof p.text === "string" && p.text.length > 0)
    .map((p) => p.text)
    .join("\n")
    .trim();
}

function extractImageFromResponse(data) {
  const candidates = (data && data.candidates) || [];
  const parts = (candidates[0] && candidates[0].content && candidates[0].content.parts) || [];
  for (const p of parts) {
    if (p.inlineData && p.inlineData.data) {
      return {
        mimeType: p.inlineData.mimeType || "image/png",
        base64: p.inlineData.data,
      };
    }
    if (p.inline_data && p.inline_data.data) {
      return {
        mimeType: p.inline_data.mime_type || "image/png",
        base64: p.inline_data.data,
      };
    }
  }
  return null;
}

async function runTextTask({
  store = null,
  prompt,
  contextSnippet = "",
  imageBase64 = "",
  imageMime = "image/jpeg",
  systemInstruction = "",
  previousInteractionId = "",
  thinkingLevel = "minimal",
  persistInteraction = false,
}) {
  const model = getTextModel(store);
  const fullText = contextSnippet ? `${contextSnippet}\n\nUser request:\n${prompt}` : prompt;

  if (useInteractionsApi()) {
    const input = imageBase64
      ? [
          {
            type: "image",
            data: imageBase64,
            mime_type: imageMime,
          },
          {
            type: "text",
            text: fullText || "Analyze this image clearly and concisely.",
          },
        ]
      : fullText;

    const data = await callGeminiInteraction({
      model,
      input,
      systemInstruction,
      previousInteractionId,
      thinkingLevel,
      store: persistInteraction,
    });
    return {
      text: extractTextFromInteraction(data),
      interactionId: typeof data.id === "string" ? data.id : "",
      model,
      apiMode: "interactions-v1beta",
    };
  }

  const parts = [];
  if (imageBase64) {
    parts.push({ inlineData: { mimeType: imageMime, data: imageBase64 } });
  }
  parts.push({ text: fullText || "Analyze this image clearly and concisely." });
  const data = await callGeminiGenerateContent({
    model,
    contents: [{ role: "user", parts }],
    systemInstruction,
  });
  return {
    text: extractTextFromCandidates(data),
    interactionId: "",
    model,
    apiMode: "generateContent-v1beta",
  };
}

/**
 * Generates and stores a real server-side Digital Chat AI reply when a user mentions
 * @Meta AI / @Digital AI / @ai / @gemini in a group or direct conversation.
 * Scopes context strictly to prior explicit AI invocations & assistant replies inside this conversation.
 */
async function generateGroupAiReply({
  store,
  conv,
  triggerMsg,
  mention,
  setTyping,
}) {
  const convId = conv.id;
  const dedupKey = `mention:${convId}:${triggerMsg.id}`;
  if (!claimDedupKey(dedupKey)) return null;

  const cfg = getAiAdminConfig(store);
  if (!cfg.enabled || !cfg.groupMentionsEnabled) return null;
  if (conv.aiEnabled === false) return null;

  if (!checkGroupRateLimit(convId, cfg.maxGroupReqsPerMin)) {
    const rateMsg = await insertAssistantMessage(store, conv, triggerMsg, {
      body: "تم تجاوز الحد المؤقت لطلبات الذكاء الاصطناعي في هذه المحادثة. انتظر قليلاً ثم أعد المحاولة.",
      aiErrorCode: "RATE_LIMITED",
      aiModel: "",
      aiInteractionId: "",
    });
    return rateMsg;
  }

  const promptText = mention.prompt || (triggerMsg.replyToPreview ? `أجب عن الرسالة المقتبسة: ${triggerMsg.replyToPreview}` : "مرحباً! كيف يمكنني مساعدتك؟");
  const startMs = Date.now();
  if (typeof setTyping === "function") setTyping("typing");

  try {
    // Scoped privacy-safe context: include ONLY prior explicit AI exchanges (never private unrelated chat messages)
    const priorAiTurns = store
      .filter(
        "messages",
        (m) =>
          m.conversationId === convId &&
          !m.deletedForAll &&
          m.id !== triggerMsg.id &&
          (m.senderUid === ASSISTANT_UID || m.isAssistant === true || Boolean(detectAiMention(m.body)))
      )
      .sort((a, b) => (a.createdAt || 0) - (b.createdAt || 0))
      .slice(-6);

    const contextSnippet = priorAiTurns.length > 0
      ? "Previous Digital Chat AI turns in this conversation:\n" +
        priorAiTurns
          .map((m) => `${m.senderUid === ASSISTANT_UID ? ASSISTANT_NAME : m.senderName}: ${String(m.body || "").slice(0, 300)}`)
          .join("\n")
      : "";

    const replyContext = triggerMsg.replyToPreview
      ? `The user replied to this quoted snippet: "${triggerMsg.replyToPreview.slice(0, 200)}"\n`
      : "";

    const prevInteractionId = useInteractionsApi() ? String(conv.lastAiInteractionId || "") : "";
    const result = await runTextTask({
      store,
      prompt: `${replyContext}${promptText}`,
      contextSnippet: prevInteractionId ? "" : contextSnippet,
      previousInteractionId: prevInteractionId,
      thinkingLevel: "minimal",
      persistInteraction: true,
      systemInstruction: cfg.systemPersona,
    });

    if (!result.text) {
      const emptyErr = new Error("لم يرجع نموذج الذكاء الاصطناعي نصاً.");
      emptyErr.code = "EMPTY_RESPONSE";
      emptyErr.status = 502;
      throw emptyErr;
    }

    const aiMsg = await insertAssistantMessage(store, conv, triggerMsg, {
      body: result.text,
      aiModel: result.model,
      aiInteractionId: result.interactionId,
      aiErrorCode: "",
    });

    if (result.interactionId) {
      await store.replace("conversations", convId, (prev) => ({
        ...prev,
        lastAiInteractionId: result.interactionId,
      }));
    }

    await logAiEvent(store, {
      feature: "group-mention",
      userId: triggerMsg.senderUid,
      conversationId: convId,
      model: result.model,
      ok: true,
      latencyMs: Date.now() - startMs,
    });
    return aiMsg;
  } catch (err) {
    const info = classifyAiError(err);
    await logAiEvent(store, {
      feature: "group-mention",
      userId: triggerMsg.senderUid,
      conversationId: convId,
      model: getTextModel(store),
      ok: false,
      errorCode: info.code,
      latencyMs: Date.now() - startMs,
    });
    return insertAssistantMessage(store, conv, triggerMsg, {
      body: `⚠️ ${info.userMessage}`,
      aiModel: getTextModel(store),
      aiInteractionId: "",
      aiErrorCode: info.code,
    });
  } finally {
    if (typeof setTyping === "function") setTyping("idle");
  }
}

async function insertAssistantMessage(store, conv, triggerMsg, { body, aiModel, aiInteractionId, aiErrorCode }) {
  const now = Date.now();
  const expiresAtMillis =
    conv.disappearingHours && Number(conv.disappearingHours) > 0
      ? now + Number(conv.disappearingHours) * 3_600_000
      : 0;
  const msg = {
    id: newId("msg"),
    clientMessageId: `ai_reply_${triggerMsg.id}`,
    conversationId: conv.id,
    senderUid: ASSISTANT_UID,
    senderName: ASSISTANT_NAME,
    isAssistant: true,
    aiModel: cleanString(aiModel, 80, ""),
    aiInteractionId: cleanString(aiInteractionId, 160, ""),
    aiErrorCode: cleanString(aiErrorCode, 40, ""),
    memberUids: conv.memberUids || [],
    body: cleanString(body, 6000, ""),
    kind: "text",
    mediaUri: "",
    mediaId: "",
    mediaMime: "",
    mediaName: "",
    mediaSize: 0,
    voiceDurationMs: 0,
    viewOnce: false,
    viewOnceOpenedBy: {},
    forwarded: false,
    replyToMessageId: triggerMsg.id,
    replyToPreview: cleanString(triggerMsg.body, 140, ""),
    deliveryState: "delivered",
    readBy: {},
    starredBy: [],
    keptBy: [],
    editedFlag: false,
    deletedForAll: false,
    pinnedFlag: false,
    expiresAtMillis,
    reactions: {},
    pollQuestion: "",
    pollOptions: [],
    pollVoterMap: {},
    createdAt: now,
    updatedAt: now,
  };
  await store.insert("messages", msg);
  const preview = `✨ ${msg.body}`.slice(0, 120);
  await store.replace("conversations", conv.id, (prev) => {
    const nextUnread = { ...(prev.unreadByUid || {}) };
    for (const mUid of prev.memberUids || []) {
      if (mUid !== triggerMsg.senderUid) {
        nextUnread[mUid] = Number(nextUnread[mUid] || 0) + 1;
      }
    }
    return {
      ...prev,
      lastMessageText: preview,
      lastMessageSenderUid: ASSISTANT_UID,
      lastMessageKind: "text",
      unreadByUid: nextUnread,
      updatedAt: now,
    };
  });
  store.notify("messages", { conversationId: conv.id, targetUids: conv.memberUids });
  store.notify("conversations", { targetUids: conv.memberUids });
  return msg;
}

async function handleAiRoutes({ store, req, res, pathname, readJson, sendJson, authCtx }) {
  if (!pathname.startsWith("/api/ai")) return false;
  if (!authCtx) {
    sendJson(res, 401, { error: "يجب تسجيل الدخول لاستخدام الذكاء الاصطناعي." });
    return true;
  }

  const uid = authCtx.user.userId;
  const cfg = getAiAdminConfig(store);

  if (pathname === "/api/ai/status" && req.method === "GET") {
    sendJson(res, 200, {
      ok: true,
      configured: isGeminiConfigured(),
      enabled: cfg.enabled,
      groupMentionsEnabled: cfg.groupMentionsEnabled,
      provider: "nodejs-gemini-proxy",
      apiMode: useInteractionsApi() ? "interactions-v1beta" : "generateContent-v1beta",
      textModel: getTextModel(store),
      imageModel: getImageModel(store),
      videoMode: "storyboard",
      features: [
        "chat",
        "group-mentions",
        "stateful-interactions",
        "thinking-level",
        "rewrite",
        "status-caption",
        "summarize",
        "voice-reply",
        "image",
        "video-storyboard",
      ],
    });
    return true;
  }

  if (req.method !== "POST") {
    sendJson(res, 405, { error: "Method not allowed" });
    return true;
  }

  if (!cfg.enabled) {
    sendJson(res, 503, { error: "خدمة الذكاء الاصطناعي معطلة مؤقتاً من إدارة النظام." });
    return true;
  }

  if (!checkRateLimit(uid, cfg.maxReqsPerMin)) {
    sendJson(res, 429, { error: "تم تجاوز الحد المسموح لطلبات الذكاء الاصطناعي في الدقيقة. انتظر قليلاً." });
    return true;
  }

  const startMs = Date.now();
  const wrapAiError = async (feature, err) => {
    const info = classifyAiError(err);
    await logAiEvent(store, {
      feature,
      userId: uid,
      model: feature === "image" ? getImageModel(store) : getTextModel(store),
      ok: false,
      errorCode: info.code,
      latencyMs: Date.now() - startMs,
    });
    sendJson(res, info.status, { error: info.userMessage, code: info.code });
    return true;
  };

  if (pathname === "/api/ai/chat") {
    try {
      const body = await readJson(req);
      const prompt = cleanString(body.prompt, 4000, "");
      const contextSnippet = cleanString(body.contextSnippet, 6000, "");
      const imageBase64 = typeof body.imageBase64 === "string" ? body.imageBase64.trim() : "";
      const imageMime = cleanString(body.imageMime, 60, "image/jpeg");
      const previousInteractionId = cleanString(body.previousInteractionId, 160, "");
      const thinkingLevel = normalizeThinkingLevel(body.thinkingLevel);

      if (!prompt && !imageBase64) {
        sendJson(res, 400, { error: "أدخل نصاً أو أرفق صورة." });
        return true;
      }
      if (imageBase64 && imageBase64.length > 6 * 1024 * 1024) {
        sendJson(res, 413, { error: "حجم الصورة المرفقة كبير جداً." });
        return true;
      }

      const result = await runTextTask({
        store,
        prompt,
        contextSnippet,
        imageBase64,
        imageMime,
        previousInteractionId,
        thinkingLevel,
        persistInteraction: true,
        systemInstruction: cfg.systemPersona,
      });

      if (!result.text) {
        const emptyErr = new Error("لم يرجع Gemini نصاً لهذه الرسالة.");
        emptyErr.code = "EMPTY_RESPONSE";
        emptyErr.status = 502;
        return wrapAiError("chat", emptyErr);
      }
      await logAiEvent(store, { feature: "chat", userId: uid, model: result.model, ok: true, latencyMs: Date.now() - startMs });
      sendJson(res, 200, {
        ok: true,
        text: result.text,
        interactionId: result.interactionId,
        model: result.model,
        apiMode: result.apiMode,
      });
      return true;
    } catch (err) {
      return wrapAiError("chat", err);
    }
  }

  if (pathname === "/api/ai/voice-reply") {
    try {
      const body = await readJson(req);
      const spokenText = cleanString(body.prompt || body.spokenText, 1200, "");
      const previousInteractionId = cleanString(body.previousInteractionId, 160, "");
      if (!spokenText) {
        sendJson(res, 400, { error: "النص الصوتي فارغ." });
        return true;
      }
      const result = await runTextTask({
        store,
        prompt: spokenText,
        previousInteractionId,
        thinkingLevel: "minimal",
        persistInteraction: true,
        systemInstruction:
          "You are on a live voice call inside Digital Chat. Keep answers conversational, very short (1-3 sentences), natural to speak aloud, with no markdown symbols. Match the user's language (Arabic or English).",
      });
      const text = result.text.replace(/[*#`_]/g, "").trim();
      await logAiEvent(store, { feature: "voice-reply", userId: uid, model: result.model, ok: true, latencyMs: Date.now() - startMs });
      sendJson(res, 200, {
        ok: true,
        text: text || "لم أسمعك بوضوح، هل يمكنك الإعادة؟",
        interactionId: result.interactionId,
        model: result.model,
      });
      return true;
    } catch (err) {
      return wrapAiError("voice-reply", err);
    }
  }

  if (pathname === "/api/ai/summarize") {
    try {
      const body = await readJson(req);
      const snippet = cleanString(body.contextSnippet || body.text, 8000, "");
      const isArabic = body.language !== "en";
      if (!snippet) {
        sendJson(res, 400, { error: "لا توجد رسائل لتلخيصها." });
        return true;
      }
      const prompt = isArabic
        ? `لخّص أهم النقاط والقرارات في هذه المحادثة في نقاط قصيرة وواضحة بالعربية:\n\n${snippet}`
        : `Summarize the key points and decisions from this chat in brief bullet points:\n\n${snippet}`;
      const result = await runTextTask({ store, prompt, thinkingLevel: "low", persistInteraction: false });
      await logAiEvent(store, { feature: "summarize", userId: uid, model: result.model, ok: true, latencyMs: Date.now() - startMs });
      sendJson(res, 200, { ok: true, text: result.text, model: result.model });
      return true;
    } catch (err) {
      return wrapAiError("summarize", err);
    }
  }

  if (pathname === "/api/ai/rewrite") {
    try {
      const body = await readJson(req);
      const text = cleanString(body.text, 3000, "");
      const tone = cleanString(body.tone, 40, "friendly").toLowerCase();
      const isArabic = body.language !== "en";
      if (!text) {
        sendJson(res, 400, { error: "أدخل النص المراد إعادة صياغته." });
        return true;
      }
      const toneMap = {
        formal: isArabic ? "أعد صياغة النص بأسلوب رسمي واحترافي واضح" : "Rewrite this message in a clear, professional, formal tone",
        friendly: isArabic ? "أعد صياغة النص بأسلوب ودّي ولطيف ومناسب للدردشة" : "Rewrite this message in a warm, friendly chat tone",
        short: isArabic ? "اختصر النص لأقل عدد ممكن من الكلمات مع الحفاظ على المعنى" : "Make this message very short and punchy while keeping the meaning",
        translate_en: "Translate this text accurately into natural English",
        translate_ar: "ترجم هذا النص إلى العربية الطبيعية السلسة",
        fix_grammar: isArabic ? "صحح الأخطاء الإملائية والنحوية فقط مع الحفاظ على نفس الأسلوب" : "Fix spelling and grammar only while keeping the original voice",
      };
      const instruction = toneMap[tone] || toneMap.friendly;
      const result = await runTextTask({
        store,
        prompt: `${instruction}:\n\n${text}`,
        thinkingLevel: "minimal",
        persistInteraction: false,
        systemInstruction: "Return ONLY the rewritten or translated message text with no preamble, quotes, or explanations.",
      });
      await logAiEvent(store, { feature: "rewrite", userId: uid, model: result.model, ok: true, latencyMs: Date.now() - startMs });
      sendJson(res, 200, { ok: true, text: result.text, model: result.model, tone });
      return true;
    } catch (err) {
      return wrapAiError("rewrite", err);
    }
  }

  if (pathname === "/api/ai/status-caption") {
    try {
      const body = await readJson(req);
      const mood = cleanString(body.mood || body.topic, 300, "");
      const isArabic = body.language !== "en";
      const prompt = isArabic
        ? `اكتب حالة ديجيتال شات قصيرة وجذابة (جملة واحدة مع إيموجي مناسب)${mood ? ` عن: ${mood}` : ""}. بدون علامات تنصيص أو شرح.`
        : `Write one catchy, short status update caption (one sentence with a fitting emoji)${mood ? ` about: ${mood}` : ""}. No quotes or explanations.`;
      const result = await runTextTask({ store, prompt, thinkingLevel: "minimal", persistInteraction: false });
      const palette = ["#0B3F36", "#1D4E89", "#5B2A86", "#8B2635", "#2E4057", "#134D37"];
      const colorHex = palette[Math.floor(Math.random() * palette.length)];
      await logAiEvent(store, { feature: "status-caption", userId: uid, model: result.model, ok: true, latencyMs: Date.now() - startMs });
      sendJson(res, 200, { ok: true, text: result.text.replace(/^["«]+|["»]+$/g, "").trim(), colorHex, model: result.model });
      return true;
    } catch (err) {
      return wrapAiError("status-caption", err);
    }
  }

  if (pathname === "/api/ai/image") {
    try {
      const body = await readJson(req);
      const prompt = cleanString(body.prompt, 1500, "");
      const sourceBase64 = typeof body.imageBase64 === "string" ? body.imageBase64.trim() : "";
      const sourceMime = cleanString(body.imageMime, 60, "image/jpeg");
      if (!prompt) {
        sendJson(res, 400, { error: "أدخل وصف الصورة المطلوبة." });
        return true;
      }
      const parts = [];
      if (sourceBase64 && sourceBase64.length <= 6 * 1024 * 1024) {
        parts.push({ inlineData: { mimeType: sourceMime, data: sourceBase64 } });
      }
      parts.push({ text: prompt });

      const model = getImageModel(store);
      const data = await callGeminiGenerateContent({
        model,
        contents: [{ role: "user", parts }],
        generationConfig: { responseModalities: ["TEXT", "IMAGE"] },
      });
      const img = extractImageFromResponse(data);
      if (!img) {
        const emptyErr = new Error(
          extractTextFromCandidates(data) || "لم يتم إنشاء صورة. جرّب وصفاً مختلفاً أو تحقق من GEMINI_IMAGE_MODEL في server/.env."
        );
        emptyErr.code = "EMPTY_RESPONSE";
        emptyErr.status = 502;
        return wrapAiError("image", emptyErr);
      }
      await logAiEvent(store, { feature: "image", userId: uid, model, ok: true, latencyMs: Date.now() - startMs });
      sendJson(res, 200, { ok: true, mimeType: img.mimeType, imageBase64: img.base64, model });
      return true;
    } catch (err) {
      return wrapAiError("image", err);
    }
  }

  if (pathname === "/api/ai/video-storyboard") {
    try {
      const body = await readJson(req);
      const topic = cleanString(body.topic, 1000, "");
      const style = cleanString(body.style, 80, "cinematic");
      const durationSeconds = Math.max(5, Math.min(120, Number(body.durationSeconds || 15) || 15));
      const isArabic = body.language !== "en";
      if (!topic) {
        sendJson(res, 400, { error: "أدخل فكرة الفيديو." });
        return true;
      }
      const prompt = isArabic
        ? `اكتب سيناريو وقصة مصوّرة (Storyboard) احترافية لفيديو قصير مدته ${durationSeconds} ثانية.\nالفكرة: ${topic}\nالأسلوب البصري: ${style}\nنظّم الناتج في مشاهد مرقّمة تشمل التوقيت، وصف اللقطة وحركة الكاميرا، التعليق الصوتي، والنص الظاهر.`
        : `Write a production-ready short video storyboard (${durationSeconds} seconds).\nConcept: ${topic}\nVisual style: ${style}\nBreak into numbered scenes with timestamp, camera movement & visual prompt, voice-over, and on-screen text.`;

      const result = await runTextTask({ store, prompt, thinkingLevel: "medium", persistInteraction: false });
      await logAiEvent(store, { feature: "video-storyboard", userId: uid, model: result.model, ok: true, latencyMs: Date.now() - startMs });
      sendJson(res, 200, { ok: true, text: result.text, model: result.model });
      return true;
    } catch (err) {
      return wrapAiError("video-storyboard", err);
    }
  }

  sendJson(res, 404, { error: "مسار الذكاء الاصطناعي غير موجود." });
  return true;
}

module.exports = {
  ASSISTANT_UID,
  ASSISTANT_NAME,
  handleAiRoutes,
  isGeminiConfigured,
  getTextModel,
  getImageModel,
  detectAiMention,
  generateGroupAiReply,
  getAiAdminConfig,
  updateAiAdminConfig,
  getAiStats,
};

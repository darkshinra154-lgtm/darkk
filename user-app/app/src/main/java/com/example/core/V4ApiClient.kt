package com.example.core

import org.json.JSONArray
import org.json.JSONObject

data class BusinessQuickReplyDto(
    val id: String,
    val shortcut: String,
    val message: String,
    val updatedAt: Long = 0L
)

data class CartLineDto(
    val itemId: String,
    val name: String,
    val price: Double,
    val currency: String,
    val quantity: Int
)

data class OrderStatusStepDto(
    val status: String,
    val at: Long
)

data class OrderInvoiceDto(
    val id: String,
    val invoiceNumber: String,
    val businessName: String,
    val buyerName: String,
    val subtotal: Double,
    val discount: Double,
    val total: Double,
    val currency: String,
    val status: String,
    val paymentMethod: String,
    val paymentNote: String,
    val note: String,
    val items: List<CartLineDto>,
    val statusHistory: List<OrderStatusStepDto>,
    val createdAt: Long
)

data class GroupModLogDto(
    val id: String,
    val actorUid: String,
    val targetUid: String,
    val targetName: String,
    val action: String,
    val detail: String,
    val createdAt: Long
)

data class StatusViewerDto(
    val userId: String,
    val displayName: String,
    val username: String,
    val avatarColorHex: String,
    val viewedAt: Long
)

data class StarredMessageItemDto(
    val id: String,
    val conversationId: String,
    val conversationTitle: String,
    val senderName: String,
    val body: String,
    val kind: String,
    val createdAt: Long
)

data class ChatExportDto(
    val conversationId: String,
    val title: String,
    val messageCount: Int,
    val transcript: String
)

/**
 * Typed client for Digital Chat v4.0 endpoints.
 * Reuses [ServerApiClient] connection pool, base URL, and Bearer session token.
 */
class V4ApiClient(private val api: ServerApiClient) {

    // ---- Business Quick Replies ----
    suspend fun getQuickReplies(): List<BusinessQuickReplyDto> {
        val arr = api.getJson("/api/business/quick-replies").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    BusinessQuickReplyDto(
                        id = o.optString("id"),
                        shortcut = o.optString("shortcut"),
                        message = o.optString("message"),
                        updatedAt = o.optLong("updatedAt")
                    )
                )
            }
        }
    }

    suspend fun createQuickReply(shortcut: String, message: String) {
        api.postJson(
            "/api/business/quick-replies",
            JSONObject().put("shortcut", shortcut.trim()).put("message", message.trim())
        )
    }

    suspend fun deleteQuickReply(id: String) {
        api.deleteJson("/api/business/quick-replies/${ServerApiClient.encodeSegment(id)}")
    }

    // ---- Label Assignment ----
    suspend fun updateLabelConversations(id: String, name: String, conversationIds: List<String>) {
        api.patchJson(
            "/api/business/labels/${ServerApiClient.encodeSegment(id)}",
            JSONObject()
                .put("name", name.trim())
                .put("conversationIds", JSONArray(conversationIds))
        )
    }

    // ---- Public Storefront Catalog, Cart Order & Invoice ----
    suspend fun getPublicCatalog(ownerUid: String): List<CatalogItemDto> {
        val enc = ServerApiClient.encodeSegment(ownerUid)
        val arr = api.getJson("/api/business/catalog?ownerUid=$enc").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    CatalogItemDto(
                        id = o.optString("id"),
                        ownerUid = o.optString("ownerUid"),
                        name = o.optString("name"),
                        description = o.optString("description"),
                        price = o.optDouble("price", 0.0),
                        currency = o.optString("currency", "SAR"),
                        category = o.optString("category", "عام"),
                        isService = o.optBoolean("isService", false),
                        available = o.optBoolean("available", true)
                    )
                )
            }
        }
    }

    suspend fun placeOrder(
        businessUid: String,
        items: List<CartLineDto>,
        note: String,
        currency: String = "SAR"
    ): String {
        val arr = JSONArray()
        items.forEach {
            arr.put(
                JSONObject()
                    .put("itemId", it.itemId)
                    .put("name", it.name)
                    .put("price", it.price)
                    .put("quantity", it.quantity)
            )
        }
        val j = api.postJson(
            "/api/business/orders",
            JSONObject()
                .put("businessUid", businessUid)
                .put("items", arr)
                .put("currency", currency)
                .put("note", note.trim())
        )
        return j.optJSONObject("item")?.optString("id").orEmpty()
    }

    suspend fun getOrderInvoice(orderId: String): OrderInvoiceDto {
        val o = api.getJson("/api/business/orders/${ServerApiClient.encodeSegment(orderId)}")
            .optJSONObject("item") ?: JSONObject()
        val itemsArr = o.optJSONArray("items") ?: JSONArray()
        val lines = buildList {
            for (i in 0 until itemsArr.length()) {
                val it = itemsArr.optJSONObject(i) ?: continue
                add(
                    CartLineDto(
                        itemId = it.optString("itemId"),
                        name = it.optString("name"),
                        price = it.optDouble("price", 0.0),
                        currency = o.optString("currency", "SAR"),
                        quantity = it.optInt("quantity", 1)
                    )
                )
            }
        }
        val histArr = o.optJSONArray("statusHistory") ?: JSONArray()
        val hist = buildList {
            for (i in 0 until histArr.length()) {
                val h = histArr.optJSONObject(i) ?: continue
                add(OrderStatusStepDto(status = h.optString("status"), at = h.optLong("at")))
            }
        }
        return OrderInvoiceDto(
            id = o.optString("id"),
            invoiceNumber = o.optString("invoiceNumber"),
            businessName = o.optString("businessName"),
            buyerName = o.optString("buyerName"),
            subtotal = o.optDouble("subtotal", 0.0),
            discount = o.optDouble("discount", 0.0),
            total = o.optDouble("total", 0.0),
            currency = o.optString("currency", "SAR"),
            status = o.optString("status", "pending"),
            paymentMethod = o.optString("paymentMethod", "invoice_cod"),
            paymentNote = o.optString("paymentNote"),
            note = o.optString("note"),
            items = lines,
            statusHistory = hist,
            createdAt = o.optLong("createdAt")
        )
    }

    // ---- Group Governance ----
    suspend fun muteGroupMember(conversationId: String, memberUid: String, minutes: Int): Long {
        val j = api.postJson(
            "/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/members/${ServerApiClient.encodeSegment(memberUid)}/mute",
            JSONObject().put("minutes", minutes)
        )
        return j.optLong("mutedUntil", 0L)
    }

    suspend fun warnGroupMember(conversationId: String, memberUid: String, reason: String) {
        api.postJson(
            "/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/members/${ServerApiClient.encodeSegment(memberUid)}/warn",
            JSONObject().put("reason", reason.trim())
        )
    }

    suspend fun transferGroupOwner(conversationId: String, newOwnerUid: String) {
        api.postJson(
            "/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/transfer-owner",
            JSONObject().put("newOwnerUid", newOwnerUid)
        )
    }

    suspend fun setGroupSlowMode(conversationId: String, seconds: Int): Int {
        val j = api.patchJson(
            "/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/slow-mode",
            JSONObject().put("slowModeSeconds", seconds)
        )
        return j.optInt("slowModeSeconds", seconds)
    }

    suspend fun getGroupModerationLogs(conversationId: String): List<GroupModLogDto> {
        val arr = api.getJson("/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/moderation-logs")
            .optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    GroupModLogDto(
                        id = o.optString("id"),
                        actorUid = o.optString("actorUid"),
                        targetUid = o.optString("targetUid"),
                        targetName = o.optString("targetName", o.optString("targetUid")),
                        action = o.optString("action"),
                        detail = o.optString("detail"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
    }

    // ---- Community Sub-Group ----
    suspend fun createCommunitySubGroup(communityId: String, title: String, description: String = ""): String {
        val j = api.postJson(
            "/api/communities/${ServerApiClient.encodeSegment(communityId)}/subgroups",
            JSONObject().put("title", title.trim()).put("description", description.trim())
        )
        return j.optJSONObject("item")?.optString("id").orEmpty()
    }

    // ---- Channel Pin & Polls ----
    suspend fun pinChannelPost(channelId: String, postId: String, pinned: Boolean) {
        api.patchJson(
            "/api/channels/${ServerApiClient.encodeSegment(channelId)}/posts/${ServerApiClient.encodeSegment(postId)}/pin",
            JSONObject().put("pinnedFlag", pinned)
        )
    }

    suspend fun createChannelPoll(channelId: String, question: String, options: List<String>) {
        api.postJson(
            "/api/channels/${ServerApiClient.encodeSegment(channelId)}/polls",
            JSONObject().put("question", question.trim()).put("options", JSONArray(options))
        )
    }

    // ---- Status Audience, Mute & Viewers ----
    suspend fun getMutedStatusUsers(): Set<String> {
        val arr = api.getJson("/api/statuses/muted").optJSONArray("mutedUids") ?: JSONArray()
        return buildSet {
            for (i in 0 until arr.length()) {
                val v = arr.optString(i)
                if (v.isNotBlank()) add(v)
            }
        }
    }

    suspend fun toggleMuteStatusUser(targetUid: String): Boolean {
        val j = api.postJson("/api/statuses/mute/${ServerApiClient.encodeSegment(targetUid)}")
        return j.optBoolean("muted", false)
    }

    suspend fun updateStatusAudience(statusId: String, privacy: String, audienceUids: List<String>) {
        api.patchJson(
            "/api/statuses/${ServerApiClient.encodeSegment(statusId)}/audience",
            JSONObject().put("privacy", privacy).put("audienceUids", JSONArray(audienceUids))
        )
    }

    suspend fun getStatusViewers(statusId: String): List<StatusViewerDto> {
        val arr = api.getJson("/api/statuses/${ServerApiClient.encodeSegment(statusId)}/viewers")
            .optJSONArray("viewers") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    StatusViewerDto(
                        userId = o.optString("userId"),
                        displayName = o.optString("displayName"),
                        username = o.optString("username"),
                        avatarColorHex = o.optString("avatarColorHex", "#6366F1"),
                        viewedAt = o.optLong("viewedAt")
                    )
                )
            }
        }
    }

    // ---- Starred Messages & Chat Export ----
    suspend fun getStarredMessages(): List<StarredMessageItemDto> {
        val arr = api.getJson("/api/messages/starred").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    StarredMessageItemDto(
                        id = o.optString("id"),
                        conversationId = o.optString("conversationId"),
                        conversationTitle = o.optString("conversationTitle"),
                        senderName = o.optString("senderName"),
                        body = o.optString("body"),
                        kind = o.optString("kind", "text"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
    }

    suspend fun exportConversation(conversationId: String): ChatExportDto {
        val j = api.getJson("/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/export")
        return ChatExportDto(
            conversationId = j.optString("conversationId"),
            title = j.optString("title"),
            messageCount = j.optInt("messageCount"),
            transcript = j.optString("transcript")
        )
    }
}

package com.example.core

import org.json.JSONArray
import org.json.JSONObject

data class PlatformStatusDto(
    val version: String = "3.0.0",
    val maintenanceMode: Boolean = false,
    val maintenanceMessage: String = "",
    val minAppVersion: String = "1.0.0",
    val latestAppVersion: String = "3.0.0",
    val businessFeaturesEnabled: Boolean = true,
    val registrationEnabled: Boolean = true,
    val e2eeImplemented: Boolean = false,
    val fcmPushEnabled: Boolean = false
)

data class UsernameCheckResult(
    val username: String,
    val available: Boolean,
    val reason: String = ""
)

data class SecurityStatusDto(
    val twoFactorEnabled: Boolean = false,
    val hasRecoveryEmail: Boolean = false,
    val recoveryEmailMasked: String = "",
    val securityEventCount: Int = 0
)

data class SecurityLogDto(
    val id: String,
    val eventType: String,
    val detail: String,
    val createdAt: Long
)

data class CustomChatListDto(
    val id: String,
    val name: String,
    val conversationIds: List<String> = emptyList()
)

data class GroupPermissionsDto(
    val sendMessages: Boolean = true,
    val sendImages: Boolean = true,
    val sendVideos: Boolean = true,
    val sendDocs: Boolean = true,
    val sendLinks: Boolean = true,
    val sendStickers: Boolean = true,
    val sendPolls: Boolean = true,
    val createEvents: Boolean = true,
    val pinMessages: Boolean = false,
    val deleteOthers: Boolean = false,
    val editInfo: Boolean = false,
    val addMembers: Boolean = false,
    val removeMembers: Boolean = false,
    val shareHistory: Boolean = false,
    val startCalls: Boolean = true
) {
    fun toJson(): JSONObject = JSONObject()
        .put("sendMessages", sendMessages)
        .put("sendImages", sendImages)
        .put("sendVideos", sendVideos)
        .put("sendDocs", sendDocs)
        .put("sendLinks", sendLinks)
        .put("sendStickers", sendStickers)
        .put("sendPolls", sendPolls)
        .put("createEvents", createEvents)
        .put("pinMessages", pinMessages)
        .put("deleteOthers", deleteOthers)
        .put("editInfo", editInfo)
        .put("addMembers", addMembers)
        .put("removeMembers", removeMembers)
        .put("shareHistory", shareHistory)
        .put("startCalls", startCalls)

    companion object {
        fun fromJson(obj: JSONObject?): GroupPermissionsDto {
            if (obj == null) return GroupPermissionsDto()
            return GroupPermissionsDto(
                sendMessages = obj.optBoolean("sendMessages", true),
                sendImages = obj.optBoolean("sendImages", true),
                sendVideos = obj.optBoolean("sendVideos", true),
                sendDocs = obj.optBoolean("sendDocs", true),
                sendLinks = obj.optBoolean("sendLinks", true),
                sendStickers = obj.optBoolean("sendStickers", true),
                sendPolls = obj.optBoolean("sendPolls", true),
                createEvents = obj.optBoolean("createEvents", true),
                pinMessages = obj.optBoolean("pinMessages", false),
                deleteOthers = obj.optBoolean("deleteOthers", false),
                editInfo = obj.optBoolean("editInfo", false),
                addMembers = obj.optBoolean("addMembers", false),
                removeMembers = obj.optBoolean("removeMembers", false),
                shareHistory = obj.optBoolean("shareHistory", false),
                startCalls = obj.optBoolean("startCalls", true)
            )
        }
    }
}

data class ChannelTopPostDto(
    val id: String,
    val bodyPreview: String,
    val viewsCount: Int,
    val reactionCount: Int,
    val createdAt: Long
)

data class ChannelAnalyticsDto(
    val followerCount: Int = 0,
    val postsCount: Int = 0,
    val totalViews: Int = 0,
    val totalReactions: Int = 0,
    val topPosts: List<ChannelTopPostDto> = emptyList()
)

data class ChatStorageItemDto(
    val conversationId: String,
    val title: String,
    val conversationType: String,
    val messageCount: Int,
    val mediaCount: Int,
    val estimatedBytes: Long
)

data class StorageSummaryDto(
    val totalEstimatedBytes: Long = 0L,
    val uploadsCount: Int = 0,
    val uploadsBytes: Long = 0L,
    val perChat: List<ChatStorageItemDto> = emptyList()
)

data class BusinessProfileDto(
    val ownerUid: String = "",
    val businessName: String = "",
    val description: String = "",
    val category: String = "عام",
    val address: String = "",
    val website: String = "",
    val contactEmail: String = "",
    val contactPhone: String = "",
    val businessHours: String = "09:00 - 18:00",
    val verified: Boolean = false
)

data class CatalogItemDto(
    val id: String,
    val ownerUid: String,
    val name: String,
    val description: String,
    val price: Double,
    val currency: String,
    val category: String,
    val isService: Boolean,
    val available: Boolean
)

data class BusinessOrderDto(
    val id: String,
    val buyerName: String,
    val total: Double,
    val currency: String,
    val status: String,
    val itemCount: Int,
    val note: String,
    val createdAt: Long
)

data class AutoRepliesDto(
    val greetingEnabled: Boolean = false,
    val greetingText: String = "مرحباً بك! يسعدنا تواصلك معنا.",
    val awayEnabled: Boolean = false,
    val awayText: String = "نحن خارج ساعات العمل حالياً وسنرد عليك قريباً.",
    val awayStartHour: Int = 22,
    val awayEndHour: Int = 8
)

data class CustomerLabelDto(
    val id: String,
    val name: String,
    val colorHex: String,
    val conversationIds: List<String>
)

data class BroadcastCampaignDto(
    val id: String,
    val title: String,
    val body: String,
    val recipientCount: Int,
    val sentAt: Long
)

/**
 * Typed client for all Digital Chat v3.0 server endpoints.
 * Reuses [ServerApiClient] base URL, OkHttp pool, and Bearer session token.
 */
class V3ApiClient(private val api: ServerApiClient) {

    suspend fun fetchPlatformStatus(): PlatformStatusDto {
        val j = api.getJson("/api/platform/status", requireAuth = false)
        return PlatformStatusDto(
            version = j.optString("version", "3.0.0"),
            maintenanceMode = j.optBoolean("maintenanceMode", false),
            maintenanceMessage = j.optString("maintenanceMessage"),
            minAppVersion = j.optString("minAppVersion", "1.0.0"),
            latestAppVersion = j.optString("latestAppVersion", "3.0.0"),
            businessFeaturesEnabled = j.optBoolean("businessFeaturesEnabled", true),
            registrationEnabled = j.optBoolean("registrationEnabled", true),
            e2eeImplemented = j.optBoolean("e2eeImplemented", false),
            fcmPushEnabled = j.optBoolean("fcmPushEnabled", false)
        )
    }

    suspend fun checkUsernameAvailable(username: String): UsernameCheckResult {
        val encoded = ServerApiClient.encodeSegment(username.trim())
        val j = api.getJson("/api/users/username-available?username=$encoded")
        return UsernameCheckResult(
            username = j.optString("username", username),
            available = j.optBoolean("available", false),
            reason = j.optString("reason")
        )
    }

    // ---- Security & 2FA ----
    suspend fun getSecurityStatus(): SecurityStatusDto {
        val j = api.getJson("/api/security/status")
        return SecurityStatusDto(
            twoFactorEnabled = j.optBoolean("twoFactorEnabled", false),
            hasRecoveryEmail = j.optBoolean("hasRecoveryEmail", false),
            recoveryEmailMasked = j.optString("recoveryEmailMasked"),
            securityEventCount = j.optInt("securityEventCount", 0)
        )
    }

    suspend fun enable2fa(pin: String, recoveryEmail: String): Boolean {
        val j = api.postJson(
            "/api/security/2fa/enable",
            JSONObject().put("pin", pin.trim()).put("recoveryEmail", recoveryEmail.trim())
        )
        return j.optBoolean("twoFactorEnabled", false)
    }

    suspend fun verify2fa(pin: String): Boolean {
        val j = api.postJson("/api/security/2fa/verify", JSONObject().put("pin", pin.trim()))
        return j.optBoolean("verified", false)
    }

    suspend fun disable2fa(pin: String): Boolean {
        val j = api.postJson("/api/security/2fa/disable", JSONObject().put("pin", pin.trim()))
        return !j.optBoolean("twoFactorEnabled", true)
    }

    suspend fun getSecurityLogs(): List<SecurityLogDto> {
        val arr = api.getJson("/api/security/logs").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    SecurityLogDto(
                        id = o.optString("id"),
                        eventType = o.optString("eventType"),
                        detail = o.optString("detail"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
    }

    // ---- Custom Chat Lists ----
    suspend fun getChatLists(): List<CustomChatListDto> {
        val arr = api.getJson("/api/chat-lists").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val ids = o.optJSONArray("conversationIds") ?: JSONArray()
                val convIds = (0 until ids.length()).mapNotNull { ids.optString(it).takeIf(String::isNotBlank) }
                add(CustomChatListDto(id = o.optString("id"), name = o.optString("name"), conversationIds = convIds))
            }
        }
    }

    suspend fun createChatList(name: String, conversationIds: List<String>): CustomChatListDto {
        val body = JSONObject()
            .put("name", name.trim())
            .put("conversationIds", JSONArray(conversationIds))
        val o = api.postJson("/api/chat-lists", body).optJSONObject("item") ?: JSONObject()
        return CustomChatListDto(
            id = o.optString("id"),
            name = o.optString("name", name),
            conversationIds = conversationIds
        )
    }

    suspend fun updateChatList(id: String, name: String? = null, conversationIds: List<String>? = null) {
        val body = JSONObject()
        if (name != null) body.put("name", name.trim())
        if (conversationIds != null) body.put("conversationIds", JSONArray(conversationIds))
        api.patchJson("/api/chat-lists/${ServerApiClient.encodeSegment(id)}", body)
    }

    suspend fun deleteChatList(id: String) {
        api.deleteJson("/api/chat-lists/${ServerApiClient.encodeSegment(id)}")
    }

    // ---- Restricted Chats & Group Permissions ----
    suspend fun setChatRestricted(conversationId: String, restricted: Boolean): Boolean {
        val j = api.patchJson(
            "/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/restrict",
            JSONObject().put("restrictedFlag", restricted)
        )
        return j.optJSONObject("item")?.optBoolean("restrictedFlag", restricted) ?: restricted
    }

    suspend fun getGroupPermissions(conversationId: String): GroupPermissionsDto {
        val j = api.getJson("/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/permissions")
        return GroupPermissionsDto.fromJson(j.optJSONObject("permissions"))
    }

    suspend fun updateGroupPermissions(conversationId: String, perms: GroupPermissionsDto): GroupPermissionsDto {
        val j = api.patchJson(
            "/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/permissions",
            perms.toJson()
        )
        return GroupPermissionsDto.fromJson(j.optJSONObject("permissions"))
    }

    suspend fun shareRecentHistory(conversationId: String, count: Int = 20): Int {
        val j = api.postJson(
            "/api/conversations/${ServerApiClient.encodeSegment(conversationId)}/share-history",
            JSONObject().put("count", count.coerceIn(1, 50))
        )
        return j.optInt("sharedCount", 0)
    }

    // ---- Channel Post Edit, View & Analytics ----
    suspend fun editChannelPost(channelId: String, postId: String, body: String) {
        api.patchJson(
            "/api/channels/${ServerApiClient.encodeSegment(channelId)}/posts/${ServerApiClient.encodeSegment(postId)}",
            JSONObject().put("body", body.trim())
        )
    }

    suspend fun recordChannelPostView(channelId: String, postId: String): Int {
        val j = api.postJson(
            "/api/channels/${ServerApiClient.encodeSegment(channelId)}/posts/${ServerApiClient.encodeSegment(postId)}/view"
        )
        return j.optInt("viewsCount", 0)
    }

    suspend fun getChannelAnalytics(channelId: String): ChannelAnalyticsDto {
        val j = api.getJson("/api/channels/${ServerApiClient.encodeSegment(channelId)}/analytics")
        val arr = j.optJSONArray("topPosts") ?: JSONArray()
        val top = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ChannelTopPostDto(
                        id = o.optString("id"),
                        bodyPreview = o.optString("bodyPreview"),
                        viewsCount = o.optInt("viewsCount"),
                        reactionCount = o.optInt("reactionCount"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
        return ChannelAnalyticsDto(
            followerCount = j.optInt("followerCount"),
            postsCount = j.optInt("postsCount"),
            totalViews = j.optInt("totalViews"),
            totalReactions = j.optInt("totalReactions"),
            topPosts = top
        )
    }

    // ---- Storage Manager ----
    suspend fun getStorageSummary(): StorageSummaryDto {
        val j = api.getJson("/api/storage/summary")
        val arr = j.optJSONArray("perChat") ?: JSONArray()
        val perChat = buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    ChatStorageItemDto(
                        conversationId = o.optString("conversationId"),
                        title = o.optString("title"),
                        conversationType = o.optString("conversationType"),
                        messageCount = o.optInt("messageCount"),
                        mediaCount = o.optInt("mediaCount"),
                        estimatedBytes = o.optLong("estimatedBytes")
                    )
                )
            }
        }
        return StorageSummaryDto(
            totalEstimatedBytes = j.optLong("totalEstimatedBytes"),
            uploadsCount = j.optInt("uploadsCount"),
            uploadsBytes = j.optLong("uploadsBytes"),
            perChat = perChat
        )
    }

    // ---- Business Suite ----
    suspend fun getBusinessProfile(uid: String? = null): BusinessProfileDto? {
        val query = if (!uid.isNullOrBlank()) "?uid=${ServerApiClient.encodeSegment(uid)}" else ""
        val o = api.getJson("/api/business/profile$query").optJSONObject("item") ?: return null
        return BusinessProfileDto(
            ownerUid = o.optString("ownerUid"),
            businessName = o.optString("businessName"),
            description = o.optString("description"),
            category = o.optString("category", "عام"),
            address = o.optString("address"),
            website = o.optString("website"),
            contactEmail = o.optString("contactEmail"),
            contactPhone = o.optString("contactPhone"),
            businessHours = o.optString("businessHours", "09:00 - 18:00"),
            verified = o.optBoolean("verified", false)
        )
    }

    suspend fun saveBusinessProfile(profile: BusinessProfileDto): BusinessProfileDto {
        val body = JSONObject()
            .put("businessName", profile.businessName)
            .put("description", profile.description)
            .put("category", profile.category)
            .put("address", profile.address)
            .put("website", profile.website)
            .put("contactEmail", profile.contactEmail)
            .put("contactPhone", profile.contactPhone)
            .put("businessHours", profile.businessHours)
        val o = api.putJson("/api/business/profile", body).optJSONObject("item") ?: return profile
        return profile.copy(ownerUid = o.optString("ownerUid"), verified = o.optBoolean("verified"))
    }

    suspend fun getCatalog(): List<CatalogItemDto> {
        val arr = api.getJson("/api/business/catalog").optJSONArray("items") ?: JSONArray()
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

    suspend fun createCatalogItem(
        name: String,
        description: String,
        price: Double,
        currency: String,
        isService: Boolean
    ) {
        api.postJson(
            "/api/business/catalog",
            JSONObject()
                .put("name", name.trim())
                .put("description", description.trim())
                .put("price", price)
                .put("currency", currency.trim().ifBlank { "SAR" })
                .put("isService", isService)
        )
    }

    suspend fun deleteCatalogItem(id: String) {
        api.deleteJson("/api/business/catalog/${ServerApiClient.encodeSegment(id)}")
    }

    suspend fun getOrders(): List<BusinessOrderDto> {
        val arr = api.getJson("/api/business/orders").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    BusinessOrderDto(
                        id = o.optString("id"),
                        buyerName = o.optString("buyerName"),
                        total = o.optDouble("total", 0.0),
                        currency = o.optString("currency", "SAR"),
                        status = o.optString("status", "pending"),
                        itemCount = o.optJSONArray("items")?.length() ?: 0,
                        note = o.optString("note"),
                        createdAt = o.optLong("createdAt")
                    )
                )
            }
        }
    }

    suspend fun updateOrderStatus(orderId: String, status: String) {
        api.patchJson(
            "/api/business/orders/${ServerApiClient.encodeSegment(orderId)}/status",
            JSONObject().put("status", status)
        )
    }

    suspend fun getAutoReplies(): AutoRepliesDto {
        val o = api.getJson("/api/business/auto-replies").optJSONObject("item") ?: return AutoRepliesDto()
        return AutoRepliesDto(
            greetingEnabled = o.optBoolean("greetingEnabled", false),
            greetingText = o.optString("greetingText"),
            awayEnabled = o.optBoolean("awayEnabled", false),
            awayText = o.optString("awayText"),
            awayStartHour = o.optInt("awayStartHour", 22),
            awayEndHour = o.optInt("awayEndHour", 8)
        )
    }

    suspend fun saveAutoReplies(dto: AutoRepliesDto) {
        api.putJson(
            "/api/business/auto-replies",
            JSONObject()
                .put("greetingEnabled", dto.greetingEnabled)
                .put("greetingText", dto.greetingText)
                .put("awayEnabled", dto.awayEnabled)
                .put("awayText", dto.awayText)
                .put("awayStartHour", dto.awayStartHour)
                .put("awayEndHour", dto.awayEndHour)
        )
    }

    suspend fun getLabels(): List<CustomerLabelDto> {
        val arr = api.getJson("/api/business/labels").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val cArr = o.optJSONArray("conversationIds") ?: JSONArray()
                val cIds = (0 until cArr.length()).mapNotNull { cArr.optString(it).takeIf(String::isNotBlank) }
                add(
                    CustomerLabelDto(
                        id = o.optString("id"),
                        name = o.optString("name"),
                        colorHex = o.optString("colorHex", "#6366F1"),
                        conversationIds = cIds
                    )
                )
            }
        }
    }

    suspend fun createLabel(name: String, colorHex: String) {
        api.postJson(
            "/api/business/labels",
            JSONObject().put("name", name.trim()).put("colorHex", colorHex)
        )
    }

    suspend fun deleteLabel(id: String) {
        api.deleteJson("/api/business/labels/${ServerApiClient.encodeSegment(id)}")
    }

    suspend fun getBroadcasts(): List<BroadcastCampaignDto> {
        val arr = api.getJson("/api/business/broadcasts").optJSONArray("items") ?: JSONArray()
        return buildList {
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                add(
                    BroadcastCampaignDto(
                        id = o.optString("id"),
                        title = o.optString("title"),
                        body = o.optString("body"),
                        recipientCount = o.optInt("recipientCount"),
                        sentAt = o.optLong("sentAt")
                    )
                )
            }
        }
    }

    suspend fun sendBroadcast(title: String, body: String, targetLabelId: String = ""): Int {
        val j = api.postJson(
            "/api/business/broadcasts",
            JSONObject()
                .put("title", title.trim())
                .put("body", body.trim())
                .put("targetLabelId", targetLabelId)
        )
        return j.optJSONObject("item")?.optInt("recipientCount", 0) ?: 0
    }
}

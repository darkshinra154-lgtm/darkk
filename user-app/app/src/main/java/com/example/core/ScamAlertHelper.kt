package com.example.core

/**
 * Local heuristic safety analyzer for suspicious phishing/scam patterns in messages.
 * Honest on-device check only — does not scan files or replace cloud threat intelligence.
 */
object ScamAlertHelper {

    data class AlertResult(
        val suspicious: Boolean,
        val reason: String = ""
    )

    private val IP_URL_REGEX = Regex("""https?://\d{1,3}(?:\.\d{1,3}){3}""", RegexOption.IGNORE_CASE)
    private val SHORTENER_REGEX = Regex("""https?://(?:bit\.ly|tinyurl\.com|t\.co|cutt\.ly|rb\.gy|goo\.gl)/""", RegexOption.IGNORE_CASE)
    private val CREDENTIAL_KEYWORDS = listOf(
        "otp", "verification code", "bank password", "cvv", "pin code", "seed phrase",
        "رمز التحقق", "كلمة المرور", "الرقم السري", "بطاقتك البنكية", "فزت بجائزة",
        "تأكيد حسابك فوراً", "urgent account suspend", "verify immediately"
    )
    private val SUSPICIOUS_TLDS = listOf(".zip", ".mov", ".xyz", ".top", ".click", ".gq", ".tk", ".ml")

    fun inspect(text: String): AlertResult {
        if (text.isBlank()) return AlertResult(false)
        val lower = text.lowercase()
        if (IP_URL_REGEX.containsMatchIn(lower)) {
            return AlertResult(
                suspicious = true,
                reason = "تحتوي هذه الرسالة على رابط بعنوان IP مباشر وقد يكون غير آمن."
            )
        }
        val urls = RichTextFormatter.extractUrls(text)
        val hasShortener = SHORTENER_REGEX.containsMatchIn(lower)
        val hasSuspiciousTld = urls.any { url ->
            val host = url.substringAfter("://").substringBefore("/").substringBefore("?").lowercase()
            SUSPICIOUS_TLDS.any { host.endsWith(it) }
        }
        val hasCredentialAsk = CREDENTIAL_KEYWORDS.any { lower.contains(it) }

        if (hasCredentialAsk && urls.isNotEmpty()) {
            return AlertResult(
                suspicious = true,
                reason = "تحذير احتيال محتمل: تطلب الرسالة بيانات حساسة أو رموز تحقق عبر رابط."
            )
        }
        if (hasSuspiciousTld) {
            return AlertResult(
                suspicious = true,
                reason = "تحذير: نطاق الرابط غير شائع. تأكد من المصدر قبل فتحه."
            )
        }
        if (hasShortener && hasCredentialAsk) {
            return AlertResult(
                suspicious = true,
                reason = "رابط مختصر مرتبط بطلب تحقق عاجل — يرجى الحذر."
            )
        }
        return AlertResult(false)
    }
}

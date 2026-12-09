package app.shilex.android.messaging

import android.content.Context
import app.shilex.android.messaging.adapters.MessagingPlatform
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/** Optional user-configured rule for preparing or confirming auto-replies. */
data class AutoReplyRule(
    val id: String,
    val platform: MessagingPlatform?,
    val senderContains: String,
    val keywordContains: String,
    val replyText: String,
    val enabled: Boolean = true,
    val requireConfirmation: Boolean = true,
) {
    fun toJson(): JSONObject = JSONObject()
        .put("id", id)
        .put("platform", platform?.id ?: "")
        .put("senderContains", senderContains)
        .put("keywordContains", keywordContains)
        .put("replyText", replyText)
        .put("enabled", enabled)
        .put("requireConfirmation", requireConfirmation)

    companion object {
        fun fromJson(obj: JSONObject): AutoReplyRule? {
            val id = obj.optString("id").takeIf { it.isNotBlank() } ?: return null
            val reply = obj.optString("replyText").takeIf { it.isNotBlank() } ?: return null
            val platform = obj.optString("platform").takeIf { it.isNotBlank() }?.let(MessagingPlatform::fromName)
            return AutoReplyRule(
                id = id,
                platform = platform,
                senderContains = obj.optString("senderContains"),
                keywordContains = obj.optString("keywordContains"),
                replyText = reply,
                enabled = obj.optBoolean("enabled", true),
                requireConfirmation = obj.optBoolean("requireConfirmation", true),
            )
        }
    }
}

/** Pure rule matching logic for unit tests. */
object AutoReplyMatcher {
    fun match(
        platform: MessagingPlatform,
        sender: String,
        messageText: String,
        rules: List<AutoReplyRule>,
    ): AutoReplyRule? {
        val cleanSender = sender.trim().lowercase()
        val cleanText = messageText.trim().lowercase()
        return rules.firstOrNull { rule ->
            if (!rule.enabled) return@firstOrNull false
            if (rule.platform != null && rule.platform != platform) return@firstOrNull false
            val senderOk = rule.senderContains.isBlank() || rule.senderContains.trim().lowercase() in cleanSender
            val keywordOk = rule.keywordContains.isBlank() || rule.keywordContains.trim().lowercase() in cleanText
            senderOk && keywordOk
        }
    }
}

/**
 * Manages optional, user-configured auto-reply rules.
 * - Disabled by default (master switch OFF).
 * - Never secretly sends messages without user configuration and confirmation policy.
 */
class AutoReplyManager(context: Context) {
    private val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun isMasterEnabled(): Boolean = prefs.getBoolean(KEY_MASTER_ENABLED, false)

    fun setMasterEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_MASTER_ENABLED, enabled).apply()
    }

    fun listRules(): List<AutoReplyRule> {
        val raw = prefs.getString(KEY_RULES, null) ?: return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    arr.optJSONObject(i)?.let(AutoReplyRule::fromJson)?.let(::add)
                }
            }
        }.getOrDefault(emptyList())
    }

    fun addRule(
        platform: MessagingPlatform?,
        senderContains: String,
        keywordContains: String,
        replyText: String,
        requireConfirmation: Boolean = true,
    ): AutoReplyRule {
        val rule = AutoReplyRule(
            id = "ar_${UUID.randomUUID().toString().take(8)}",
            platform = platform,
            senderContains = senderContains.trim(),
            keywordContains = keywordContains.trim(),
            replyText = replyText.trim(),
            enabled = true,
            requireConfirmation = requireConfirmation,
        )
        persistRules(listRules() + rule)
        return rule
    }

    fun setRuleEnabled(id: String, enabled: Boolean): Boolean {
        val all = listRules()
        if (all.none { it.id == id }) return false
        persistRules(all.map { if (it.id == id) it.copy(enabled = enabled) else it })
        return true
    }

    fun deleteRule(id: String): Boolean {
        val all = listRules()
        val updated = all.filterNot { it.id == id }
        if (updated.size == all.size) return false
        persistRules(updated)
        return true
    }

    fun findMatchingRule(platform: MessagingPlatform, sender: String, messageText: String): AutoReplyRule? {
        if (!isMasterEnabled()) return null
        return AutoReplyMatcher.match(platform, sender, messageText, listRules())
    }

    private fun persistRules(rules: List<AutoReplyRule>) {
        val arr = JSONArray().apply { rules.forEach { put(it.toJson()) } }
        prefs.edit().putString(KEY_RULES, arr.toString()).apply()
    }

    companion object {
        private const val PREFS_NAME = "jarvis_messaging_auto_reply"
        private const val KEY_MASTER_ENABLED = "master_enabled"
        private const val KEY_RULES = "rules_v1"
    }
}

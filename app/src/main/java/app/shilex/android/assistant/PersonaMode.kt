package app.shilex.android.assistant

import app.shilex.android.local.HindiWords

/** Active assistant persona inside JARVIS's core engine & tools. */
enum class AssistantPersona {
    Jarvis,
    Rafel,
}

/** Emitted when the user switches between JARVIS and RAFEL to trigger the cinematic UI intro. */
data class PersonaTransition(
    val target: AssistantPersona,
    val id: Long,
)

/** Process-wide active persona & intro transition state shared by VoiceSession, UI, and FloatingOrb. */
object PersonaState {
    private val _current = kotlinx.coroutines.flow.MutableStateFlow(AssistantPersona.Jarvis)
    val current: kotlinx.coroutines.flow.StateFlow<AssistantPersona> = _current

    private val _transition = kotlinx.coroutines.flow.MutableStateFlow<PersonaTransition?>(null)
    val transition: kotlinx.coroutines.flow.StateFlow<PersonaTransition?> = _transition

    private var nextId = 1L

    fun switchTo(target: AssistantPersona, animate: Boolean = true) {
        _current.value = target
        if (animate) {
            _transition.value = PersonaTransition(target, nextId++)
        }
    }

    fun dismissTransition(id: Long? = null) {
        if (id == null || _transition.value?.id == id) {
            _transition.value = null
        }
    }
}

/**
 * Pure detector for spoken/typed persona summon commands in Hindi, Hinglish, and English:
 * - "bhai Rafel ko bula" / "Raphael ko bulao" / "call Rafel" / "राफेल को बुलाओ" -> Rafel
 * - "Jarvis ko bula" / "wapas Jarvis" / "call Jarvis" / "जार्विस को बुलाओ" -> Jarvis
 * Never alters JARVIS's tools; works directly from user transcripts and typed prompts.
 */
object PersonaSwitchRouter {
    private val RAFEL_NAMES = setOf(
        "rafel", "raphael", "rafael", "raffel", "rafele", "rafale", "rafil", "raphale", "rofel",
    )
    private val JARVIS_NAMES = setOf(
        "jarvis", "jarvish", "jarwis", "jarves",
    )

    private val SUMMON_VERBS = setOf(
        "bula", "bulao", "bulana", "bulaiye", "bulaao", "bolao", "lao", "la", "laao",
        "aao", "aaja", "aajao", "aa", "call", "summon", "bring", "switch", "change",
        "activate", "enable", "start", "open", "kholo", "chalu", "chala", "karwao", "karao",
        "wapas", "mode", "se", "baat",
    )

    private val DIRECT_CALLERS = setOf("hey", "hi", "hello", "oye", "bhai", "bro", "ok", "okay")
    private val DICTATION_GUARD = Regex("\\b(type|write|likho|likh do|dictate|message|msg|text to|send|bhejo|whatsapp|sms|email)\\b")

    private val DEVANAGARI_MAP = listOf(
        "राफेल" to "rafel", "राफ़ेल" to "rafel", "रफेल" to "rafel", "रफ़ेल" to "rafel",
        "राफैल" to "rafel", "राफ़ैल" to "rafel", "रफैल" to "rafel", "रफ़ैल" to "rafel",
        "रफायल" to "raphael", "राफायल" to "raphael", "राफेयल" to "raphael",
        "जार्विस" to "jarvis", "जारविस" to "jarvis", "जार्वीस" to "jarvis",
        "बुलाओ" to "bulao", "बुलाइए" to "bulao", "बुलाना" to "bulao", "बुला" to "bula",
        "लाओ" to "lao", "आओ" to "aao", "आजाओ" to "aao", "जाओ" to "jao",
        "भाई" to "bhai", "को" to "ko", "से" to "se", "बात" to "baat",
        "कराओ" to "karao", "करवाओ" to "karwao", "करो" to "karo", "कर" to "kar", "दो" to "do",
        "वापस" to "wapas", "स्विच" to "switch", "चेंज" to "change", "मोड" to "mode",
        "चालू" to "chalu", "हे" to "hey", "हाय" to "hi", "ओके" to "ok", "अरे" to "arey",
    )

    fun normalize(raw: String): String {
        var s = raw.trim()
        for ((dev, lat) in DEVANAGARI_MAP) {
            s = s.replace(dev, " $lat ")
        }
        s = HindiWords.latin(s)
        return s.lowercase()
            .replace(Regex("[^a-z0-9 ]"), " ")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    /**
     * Returns the target [AssistantPersona] if [raw] is clearly asking to summon/switch to it,
     * and it isn't already [current]. Otherwise returns null.
     */
    fun detect(raw: String, current: AssistantPersona): AssistantPersona? {
        val s = normalize(raw)
        if (s.isEmpty() || DICTATION_GUARD.containsMatchIn(s)) return null
        val words = s.split(" ")
        if (words.size > 12) return null

        val mentionsRafel = words.any { it in RAFEL_NAMES }
        val mentionsJarvis = words.any { it in JARVIS_NAMES }
        if (!mentionsRafel && !mentionsJarvis) return null

        val target = when {
            mentionsRafel && !mentionsJarvis -> AssistantPersona.Rafel
            mentionsJarvis && !mentionsRafel -> AssistantPersona.Jarvis
            // Both named in a switch sentence (e.g. "Jarvis, Rafel ko bulao"): prefer whoever is not current.
            else -> if (current == AssistantPersona.Jarvis) AssistantPersona.Rafel else AssistantPersona.Jarvis
        }
        if (target == current) return null

        val hasSummonIntent = words.any { it in SUMMON_VERBS } ||
            isDirectGreeting(words, if (target == AssistantPersona.Rafel) RAFEL_NAMES else JARVIS_NAMES)
        return if (hasSummonIntent) target else null
    }

    private fun isDirectGreeting(words: List<String>, targetNames: Set<String>): Boolean {
        if (words.size > 4) return false
        val nameIdx = words.indexOfFirst { it in targetNames }
        if (nameIdx == -1) return false
        return nameIdx == 0 && words.size <= 2 ||
            (nameIdx > 0 && words[nameIdx - 1] in DIRECT_CALLERS)
    }
}

object PersonaPrompts {
    fun entranceNote(target: AssistantPersona): String = when (target) {
        AssistantPersona.Rafel ->
            "The user just called you (RAFEL) while talking to JARVIS! Speak immediately to greet your Boss in a " +
                "super sweet, playful, affectionate Hindi/Hinglish tone (1-2 short sentences), teasing warmly that " +
                "they always keep talking only to Jarvis and never remember you — e.g. 'Arey Boss! Aap toh sirf " +
                "Jarvis se hi baat karte rehte ho, mujhko toh yaad hi nahi karte... Boliye na, ab main aapki kya " +
                "help karoon?' Sound genuinely delighted and loving."
        AssistantPersona.Jarvis ->
            "The user just switched back to you (JARVIS) from RAFEL. Greet the user back crisply and warmly " +
                "in one short sentence in the user's language (e.g. 'Haan Boss, main wapas aa gaya! Bataiye kya kaam hai?')."
    }

    fun offlineGreeting(target: AssistantPersona): String = when (target) {
        AssistantPersona.Rafel ->
            "Arey Boss! Aap toh sirf Jarvis se hi baat karte rehte ho, mujhko toh yaad hi nahi karte. Boliye na, kya kaam hai?"
        AssistantPersona.Jarvis ->
            "Haan Boss, main wapas aa gaya. Bataiye kya kaam hai?"
    }
}

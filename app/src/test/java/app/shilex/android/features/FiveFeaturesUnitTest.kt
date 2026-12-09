package app.shilex.android.features

import android.provider.CallLog
import android.provider.Settings
import android.telephony.TelephonyManager
import app.shilex.android.automation.AutomationRoutine
import app.shilex.android.automation.AutomationStep
import app.shilex.android.automation.AutomationStepType
import app.shilex.android.automation.RoutineManager
import app.shilex.android.automation.RoutineMatcher
import app.shilex.android.camera.CameraVisionManager
import app.shilex.android.camera.QrScanner
import app.shilex.android.local.LocalCommand
import app.shilex.android.local.LocalRouter
import app.shilex.android.location.LocationSnapshot
import app.shilex.android.messaging.AutoReplyMatcher
import app.shilex.android.messaging.AutoReplyRule
import app.shilex.android.messaging.IncomingMessageItem
import app.shilex.android.messaging.MessagingTextHelper
import app.shilex.android.messaging.adapters.MessagingPlatform
import app.shilex.android.phone.CallState
import app.shilex.android.phone.IncomingCallManager
import app.shilex.android.phone.PhoneControlManager
import app.shilex.android.task.Capabilities
import app.shilex.android.tools.AutomationTools
import com.google.mlkit.vision.barcode.common.Barcode
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FiveFeaturesUnitTest {
    @Test
    fun cameraVisionQrLabelsAndGeminiParser() {
        assertEquals("QR Code", QrScanner.formatName(Barcode.FORMAT_QR_CODE))
        assertEquals("EAN-13", QrScanner.formatName(Barcode.FORMAT_EAN_13))
        assertEquals("URL", QrScanner.typeName(Barcode.TYPE_URL))
        assertEquals("Wi-Fi", QrScanner.typeName(Barcode.TYPE_WIFI))

        val sampleJson = """
            {"candidates":[{"content":{"parts":[{"text":"A coffee mug on a desk."}]}}]}
        """.trimIndent()
        assertEquals("A coffee mug on a desk.", CameraVisionManager.extractGeminiText(sampleJson))
        assertEquals("", CameraVisionManager.extractGeminiText("invalid-json"))
    }

    @Test
    fun phoneControlMappingsAndSettingsRoutes() {
        assertEquals(CallState.Idle, IncomingCallManager.mapCallState(TelephonyManager.CALL_STATE_IDLE))
        assertEquals(CallState.Ringing, IncomingCallManager.mapCallState(TelephonyManager.CALL_STATE_RINGING))
        assertEquals(CallState.OffHook, IncomingCallManager.mapCallState(TelephonyManager.CALL_STATE_OFFHOOK))

        assertEquals(Settings.ACTION_WIFI_SETTINGS to "Wi-Fi", PhoneControlManager.resolveSettingsAction("wifi"))
        assertEquals(Settings.ACTION_BLUETOOTH_SETTINGS to "Bluetooth", PhoneControlManager.resolveSettingsAction("bluetooth"))
        assertEquals(Settings.ACTION_LOCATION_SOURCE_SETTINGS to "Location", PhoneControlManager.resolveSettingsAction("gps"))
        assertEquals(Settings.ACTION_SETTINGS to "System", PhoneControlManager.resolveSettingsAction("unknown"))

        assertEquals("missed", PhoneControlManager.mapCallLogType(CallLog.Calls.MISSED_TYPE))
        assertEquals("incoming", PhoneControlManager.mapCallLogType(CallLog.Calls.INCOMING_TYPE))
    }

    @Test
    fun gpsLocationFormattingAndFreshness() {
        val snap = LocationSnapshot(
            latitude = 28.613900,
            longitude = 77.209000,
            accuracyMeters = 12.4f,
            address = "Connaught Place, New Delhi",
            timestampMillis = 1_000_000L,
        )
        assertEquals("28.61390, 77.20900", snap.coordinatesLabel())
        assertTrue(snap.mapsUrl().contains("28.613900,77.209000"))
        assertTrue(snap.formatSpoken().contains("Connaught Place, New Delhi"))
        assertTrue(snap.formatSpoken().contains("12 meters"))
        assertTrue(snap.formatShareText().contains("https://maps.google.com/"))
        assertTrue(snap.isFresh(1_060_000L))
        assertFalse(snap.isFresh(1_500_000L))
    }

    @Test
    fun advancedAutomationRoutineMatchingAndSerialization() {
        val defaults = RoutineManager.defaultRoutines()
        assertEquals("DJ Mode", RoutineMatcher.find("JARVIS DJ mode start karo", defaults)?.name)
        assertEquals("Night Mode", RoutineMatcher.find("night mode routine start karo", defaults)?.name)
        assertEquals("YouTube Music", RoutineMatcher.find("YouTube kholo aur music chalao", defaults)?.name)

        val parsed = AutomationTools.parseStepSpec("set_volume::80")
        assertNotNull(parsed)
        assertEquals(AutomationStepType.SET_VOLUME, parsed?.type)
        assertEquals("80", parsed?.value)

        val routine = AutomationRoutine(
            id = "test_1",
            name = "Focus",
            triggerPhrases = listOf("focus mode"),
            steps = listOf(
                AutomationStep(AutomationStepType.MUTE, value = "true"),
                AutomationStep(AutomationStepType.BRIGHTNESS, value = "40"),
            ),
        )
        val restored = AutomationRoutine.fromJson(routine.toJson())
        assertEquals(routine, restored)
    }

    @Test
    fun messagingHubPlatformsAutoReplyAndSuggestions() {
        assertEquals(MessagingPlatform.WHATSAPP, MessagingPlatform.fromName("WhatsApp"))
        assertEquals(MessagingPlatform.TELEGRAM, MessagingPlatform.fromName("tg"))
        assertEquals(MessagingPlatform.INSTAGRAM, MessagingPlatform.fromName("insta"))
        assertEquals(MessagingPlatform.MESSENGER, MessagingPlatform.fromName("Facebook Messenger"))
        assertEquals(MessagingPlatform.SIGNAL, MessagingPlatform.fromName("Signal"))
        assertEquals(MessagingPlatform.SMS, MessagingPlatform.fromName("text"))

        val rules = listOf(
            AutoReplyRule("r1", MessagingPlatform.WHATSAPP, "Mom", "where", "On my way home!", enabled = true),
            AutoReplyRule("r2", MessagingPlatform.TELEGRAM, "", "urgent", "Will call soon", enabled = false),
        )
        assertEquals("r1", AutoReplyMatcher.match(MessagingPlatform.WHATSAPP, "Mom", "Where are you?", rules)?.id)
        assertNull(AutoReplyMatcher.match(MessagingPlatform.TELEGRAM, "Alex", "urgent help", rules))

        val summary = MessagingTextHelper.summarize(
            listOf(
                IncomingMessageItem(MessagingPlatform.WHATSAPP, "WhatsApp", "Rahul", "Are you coming?", 1000L, false, 1),
                IncomingMessageItem(MessagingPlatform.SIGNAL, "Signal", "Maya", "See you at 6", 2000L, false, 2),
            ),
        )
        assertTrue(summary.contains("WhatsApp (1)"))
        assertTrue(summary.contains("Signal (1)"))

        val replies = MessagingTextHelper.suggestReplies("Where are you right now?")
        assertTrue(replies.any { "On my way" in it })
    }

    @Test
    fun integratedLocalRouterAndCapabilitiesRegistry() {
        assertEquals(LocalCommand.OpenCameraVision("qr"), LocalRouter.match("JARVIS QR scan karo"))
        assertEquals(LocalCommand.GetLocation, LocalRouter.match("JARVIS meri location batao"))
        assertEquals(LocalCommand.RunAutomation("DJ Mode"), LocalRouter.match("JARVIS DJ mode start karo"))
        assertEquals(LocalCommand.RunAutomation("Night Mode"), LocalRouter.match("JARVIS night mode routine start karo"))
        assertEquals(LocalCommand.StopAutomation, LocalRouter.match("automation stop karo"))
        assertEquals(LocalCommand.SetBrightness(50), LocalRouter.match("brightness 50 percent"))
        assertEquals(LocalCommand.OpenSettings("wifi"), LocalRouter.match("wifi settings kholo"))
        assertEquals(LocalCommand.PhoneStatus, LocalRouter.match("phone status"))

        val expectedNewTools = listOf(
            "camera_open", "camera_scan_qr", "camera_analyze",
            "contact_lookup", "call_history", "incoming_call_info", "phone_status",
            "open_settings", "set_brightness", "clipboard_action",
            "get_location", "open_maps", "share_location",
            "automation_run", "automation_create", "automation_list",
            "automation_toggle", "automation_stop", "automation_history",
            "messaging_prepare", "messaging_summary", "messaging_suggest_replies",
            "messaging_capabilities", "messaging_toggle_platform", "messaging_auto_reply",
        )
        expectedNewTools.forEach { tool ->
            assertNotNull("Missing capability for $tool", Capabilities.of(tool))
        }
    }
}

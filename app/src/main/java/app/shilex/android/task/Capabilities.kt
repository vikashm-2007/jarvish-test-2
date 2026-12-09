package app.shilex.android.task

/** How much harm a wrong action could do. Decides what needs the user's own confirmation. */
enum class Risk { Low, Medium, High, Financial }

/** Who finishes the job: the phone by itself, or the user in another app (Send, Pay…). */
enum class Finish { Phone, User }

/**
 * One thing the assistant may do. The model can only call tools listed here; anything else
 * is refused, so it can't invent actions or permissions.
 */
data class Capability(
    val tool: String,
    val title: String,
    val risk: Risk,
    val finish: Finish = Finish.Phone,
    /** For [Finish.User]: what the user still has to do. */
    val handover: String = "",
)

object Capabilities {
    private val all = listOf(
        Capability("open_app", "Open an app", Risk.Low),
        Capability("set_alarm", "Set an alarm", Risk.Low),
        Capability("set_timer", "Start a timer", Risk.Low),
        Capability("reminder_set", "Set a reminder", Risk.Low),
        Capability("reminders_list", "List reminders", Risk.Low),
        Capability("reminder_cancel", "Cancel a reminder", Risk.Medium),
        Capability("play_video", "Play a video on YouTube", Risk.Low),
        Capability("play_song", "Play a song", Risk.Low),
        Capability("media_control", "Control music", Risk.Low),
        Capability("device_control", "Phone controls", Risk.Low),
        Capability("get_current_datetime", "Check the time", Risk.Low),
        Capability("get_weather", "Check the weather", Risk.Low),
        Capability("open_web_search", "Search the web", Risk.Low),
        Capability("ui_read", "Read the screen", Risk.Medium),
        Capability("notifications_check", "Check notifications", Risk.Medium),
        Capability("watch_messages", "Watch messages", Risk.Low),
        Capability("reply_prepare", "Prepare a reply", Risk.Low),
        Capability("reply_send", "Send a reply", Risk.High),
        Capability("remember", "Remember", Risk.Low),
        Capability("recall", "Look up a note", Risk.Low),
        Capability("forget", "Forget a note", Risk.Medium),
        Capability("routine_save", "Save a routine", Risk.Low),
        Capability("routine_run", "Run a routine", Risk.Low),
        Capability("calendar_list", "Check calendar", Risk.Medium),
        Capability("calendar_add", "Add to calendar", Risk.Medium, Finish.User, "Check the event, then tap Save in Calendar."),
        Capability("calendar_change", "Change an event", Risk.Medium, Finish.User, "Check the change, then tap Save in Calendar."),
        Capability("ui_click", "Tap on screen", Risk.Medium),
        Capability("ui_tap_seen", "Tap by sight", Risk.Medium),
        Capability("ui_type", "Type on screen", Risk.Medium),
        Capability("ui_scroll", "Scroll", Risk.Low),
        Capability("ui_key", "Press a key", Risk.Low),
        Capability("hand_to_user", "Your turn", Risk.Low),
        Capability("call_contact", "Call", Risk.High, Finish.User, "Tap Call in the dialer."),
        Capability("whatsapp_send", "WhatsApp message", Risk.High, Finish.User, "Check the message, then tap Send in WhatsApp."),
        Capability("email_compose", "Email", Risk.High, Finish.User, "Check the email, then tap Send in the email app."),
        Capability("sms_send", "Text message", Risk.High, Finish.User, "Check the message, then tap Send in Messages."),
        Capability(
            "book_tickets", "Book tickets", Risk.Financial, Finish.User,
            "Check the show, seats and total, then pay in the booking app yourself. Nothing is booked until it confirms.",
        ),
        // Feature 1: Camera Vision
        Capability("camera_open", "Camera Vision", Risk.Low),
        Capability("camera_scan_qr", "QR & Barcode Scanner", Risk.Low),
        Capability("camera_analyze", "Analyze Camera Photo", Risk.Low),
        // Feature 2: Phone Control
        Capability("contact_lookup", "Contact lookup", Risk.Medium),
        Capability("call_history", "Call history", Risk.Medium),
        Capability("incoming_call_info", "Incoming call info", Risk.Low),
        Capability("phone_status", "Phone status", Risk.Low),
        Capability("open_settings", "Open Settings", Risk.Low),
        Capability("set_brightness", "Screen brightness", Risk.Low),
        Capability("clipboard_action", "Clipboard", Risk.Medium),
        // Feature 3: GPS Location
        Capability("get_location", "Current GPS location", Risk.Medium),
        Capability("open_maps", "Open Maps", Risk.Low),
        Capability("share_location", "Share location", Risk.High, Finish.User, "Choose who to share your location with."),
        // Feature 4: Advanced Automation
        Capability("automation_run", "Run automation routine", Risk.Medium),
        Capability("automation_create", "Create automation routine", Risk.Low),
        Capability("automation_list", "List automation routines", Risk.Low),
        Capability("automation_toggle", "Enable/disable routine", Risk.Low),
        Capability("automation_stop", "Stop automation", Risk.Low),
        Capability("automation_history", "Automation history", Risk.Low),
        // Feature 5: Messaging Hub
        Capability("messaging_prepare", "Prepare message", Risk.High, Finish.User, "Review the message and tap Send."),
        Capability("messaging_summary", "Messaging summary", Risk.Medium),
        Capability("messaging_suggest_replies", "Suggest replies", Risk.Low),
        Capability("messaging_capabilities", "Messaging platforms", Risk.Low),
        Capability("messaging_toggle_platform", "Toggle messaging platform", Risk.Low),
        Capability("messaging_auto_reply", "Auto-reply rules", Risk.Medium),
    ).associateBy { it.tool }

    fun of(tool: String): Capability? = all[tool]

    val tools: Set<String> get() = all.keys
}

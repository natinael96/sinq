package com.sinq.app.data

import androidx.datastore.preferences.core.Preferences
import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.core.app.NotificationCompat
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable

private val Context.settingsDataStore by preferencesDataStore(name = "settings")

enum class ReadingMode { VERTICAL, HORIZONTAL }
enum class ThemeChoice { SYSTEM, LIGHT, DARK, VIGIL_BLACK }
enum class HomeHorizonMode { DEVOTIONAL_HEATMAP, LITURGICAL_SEASON_HORIZON }
enum class JourneyViewMode { GRID, LIST }
enum class Language {
    ENGLISH,
    AMHARIC;

    companion object {
        fun fromString(value: String?): Language = when (value?.trim()?.uppercase()) {
            "ENGLISH" -> ENGLISH
            "AMHARIC" -> AMHARIC
            else -> AMHARIC
        }
    }
}
enum class PrayerLevel { PSALM_50, BEGINNING, GROWTH, STEADFAST, FULL }
enum class ReadingLineSpacing(val multiplier: Float) { COMPACT(1.3f), NORMAL(1.5f), RELAXED(1.75f) }
enum class ReadingAlignment { JUSTIFIED, LEFT, RIGHT, CENTER }

/**
 * Which bundled Ethiopic face renders the prayer text. [ABYSSINICA] is the
 * scripture-grade default; the rest are Ethiopic faces from Font.et. Stored by
 * name, so adding or removing a face never corrupts an existing preference.
 */
enum class ReadingFont { ABYSSINICA, ABAY_LIGHT, BELA_BEREKA, ZEMENAY, ABBA_GARIMA }

/**
 * A nightly window in which reminders stay silent.
 *
 * Times are minutes past midnight. A window that wraps midnight — the normal
 * case — simply has [startMinute] greater than [endMinute].
 */
data class QuietHours(
    val enabled: Boolean = false,
    val startMinute: Int = 22 * 60,
    val endMinute: Int = 6 * 60,
) {
    /** True when [minuteOfDay] falls inside the window. */
    fun covers(minuteOfDay: Int): Boolean {
        if (!enabled) return false
        if (startMinute == endMinute) return false            // zero-length window
        return if (startMinute < endMinute) {
            minuteOfDay >= startMinute && minuteOfDay < endMinute
        } else {
            minuteOfDay >= startMinute || minuteOfDay < endMinute   // wraps midnight
        }
    }
}

/**
 * How a fired reminder alerts: ring + vibrate, ring only, vibrate only, or
 * silent.
 *
 * [VIBRATE_ONLY] is the default. An hour arrives in church as often as it
 * arrives at home, and an alarm that rings out during ቅዳሴ is a worse failure
 * than one that is missed: the reader can always turn sound on, but nobody gets
 * to take back the noise. Vibration still summons, and summons only its owner.
 */
enum class AlarmAlert { SOUND_VIBRATE, SOUND_ONLY, VIBRATE_ONLY, SILENT }
/** Which sound a ringing alarm plays. */
enum class AlarmSound { ALARM, RINGTONE, NOTIFICATION }
/** Language used only for Gitsawe Misbak/Psalm readings. */
enum class MisbakLanguage { GEEZ, AMHARIC }

/** User preferences: reading mode, font size, theme, keep-screen-on. */
object SettingsRepository {

    @Serializable
    data class BackupSettings(
        val readingMode: String = ReadingMode.VERTICAL.name,
        val fontStep: Int = DEFAULT_FONT_STEP,
        val theme: String = ThemeChoice.LIGHT.name,
        val readingFont: String = ReadingFont.ABYSSINICA.name,
        val lineSpacing: String = ReadingLineSpacing.NORMAL.name,
        val readingAlignment: String = ReadingAlignment.JUSTIFIED.name,
        val keepScreenOn: Boolean = true,
        val language: String = DEFAULT_LANGUAGE.name,
        val prayerLevel: String = PrayerLevel.FULL.name,
        val alarmAlert: String = AlarmAlert.VIBRATE_ONLY.name,
        val alarmSound: String = AlarmSound.ALARM.name,
        val snoozeMinutes: Int = DEFAULT_SNOOZE_MINUTES,
        val misbakLanguage: String = MisbakLanguage.GEEZ.name,
        val profileName: String = "",
        val christianName: String = "",
        val journeyReminder: Boolean = true,
        val journeyReminderMinute: Int = DEFAULT_STREAK_REMINDER_MIN,
        val gitsaweReminder: Boolean = true,
        val gitsaweReminderMinute: Int = DEFAULT_GITSAWE_REMINDER_MIN,
        val breathReminder: Boolean = true,
        val quietEnabled: Boolean = false,
        val quietStart: Int = 22 * 60,
        val quietEnd: Int = 6 * 60,
        val almsReminders: List<com.sinq.app.model.SpecialReminder> = emptyList(),
        val titheReminders: List<com.sinq.app.model.SpecialReminder> = emptyList(),
        val repentanceReminders: List<com.sinq.app.model.SpecialReminder> = emptyList(),
        val notificationTimeoutMinutes: Int = DEFAULT_NOTIFICATION_TIMEOUT_MINUTES,
    )

    private val KEY_READING_MODE = stringPreferencesKey("reading_mode")
    private val KEY_FONT_STEP = intPreferencesKey("font_step")
    private val KEY_FONT_STEP_V2 = intPreferencesKey("font_step_v2")
    private val KEY_FONT_SIZE_SP = intPreferencesKey("font_size_sp_v3")
    private val KEY_THEME = stringPreferencesKey("theme")
    private val KEY_READING_FONT = stringPreferencesKey("reading_font")
    private val KEY_READING_LINE_SPACING = stringPreferencesKey("reading_line_spacing")
    private val KEY_READING_ALIGNMENT = stringPreferencesKey("reading_alignment")
    private val KEY_KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
    private val KEY_LANGUAGE = stringPreferencesKey("language")
    private val KEY_PRAYER_LEVEL = stringPreferencesKey("prayer_level")
    private val KEY_ALARM_ALERT = stringPreferencesKey("alarm_alert")
    private val KEY_ALARM_SOUND = stringPreferencesKey("alarm_sound")
    private val KEY_SNOOZE_MINUTES = intPreferencesKey("snooze_minutes")
    private val KEY_MISBAK_LANGUAGE = stringPreferencesKey("misbak_language")
    // Which ስንክሳር edition is read. The two are parallel editions rather than a
    // parallel text, so this is a choice of book, not a display toggle.
    private val KEY_SINKSAR_EDITION = stringPreferencesKey("sinksar_edition")
    private val KEY_SINKSAR_PUNCTUATION = booleanPreferencesKey("sinksar_punctuation")
    // Master switch for the automatic morning, afternoon and night reading reminders.
    private val KEY_READING_REMINDER = booleanPreferencesKey("reading_reminder")
    private val KEY_READING_REMINDER_TIMES = stringPreferencesKey("reading_reminder_times")
    val DEFAULT_READING_REMINDER_TIMES: List<Int> = listOf(6 * 60 + 30, 14 * 60, 20 * 60)
    // What travels with a copied verse, and what the four highlight colours
    // are called. Both belong to the reader, not to the app.
    private val KEY_COPY_VERSE_NUMBERS = booleanPreferencesKey("copy_verse_numbers")
    private val KEY_COPY_REFERENCE = booleanPreferencesKey("copy_reference")
    private val KEY_COPY_EDITION = booleanPreferencesKey("copy_edition")
    private val KEY_HIGHLIGHT_NAMES = stringPreferencesKey("highlight_names")
    private val KEY_JOURNEY_VIEW_MODE = stringPreferencesKey("journey_view_mode")
    private val KEY_FOLLOW_SYSTEM_FONT_SCALE = booleanPreferencesKey("follow_system_font_scale")
    private val KEY_TWO_PANE_READING = booleanPreferencesKey("two_pane_reading")
    private val KEY_ONBOARDED = booleanPreferencesKey("onboarded")
    private val KEY_ONBOARDING_STEP = intPreferencesKey("onboarding_step")
    // Set only when first-launch onboarding finishes. Existing installs should
    // not suddenly receive a setup prompt merely because the app was updated.
    private val KEY_SHOW_HOME_REMINDER_SETUP = booleanPreferencesKey("show_home_reminder_setup")
    private val KEY_SHOW_ALARM_SOUND_NOTICE = booleanPreferencesKey("show_alarm_sound_notice")
    private val KEY_NAME = stringPreferencesKey("profile_name")
    private val KEY_CHRISTIAN_NAME = stringPreferencesKey("profile_christian_name")
    private val KEY_STREAK_REMINDER = booleanPreferencesKey("streak_reminder")
    private val KEY_STREAK_REMINDER_TIME = intPreferencesKey("streak_reminder_min")

    /** 21:30 — the historical fixed time, kept as the default. */
    const val DEFAULT_STREAK_REMINDER_MIN = 21 * 60 + 30

    private val KEY_GITSAWE_REMINDER = booleanPreferencesKey("gitsawe_reminder")
    private val KEY_DAILY_QUOTE_LOCKSCREEN = booleanPreferencesKey("daily_quote_lockscreen")
    private val KEY_FAST_EVE = booleanPreferencesKey("fast_eve_reminder")
    private val KEY_DAILY_QUOTE_TIME = intPreferencesKey("daily_quote_reminder_min")
    private val KEY_WIDGET_CARDS = stringPreferencesKey("widget_cards")
    private val KEY_WIDGET_CLOCK_TIME = booleanPreferencesKey("widget_clock_time")
    private val KEY_WIDGET_GOLD_MEMENTO = booleanPreferencesKey("widget_gold_memento")
    private val KEY_WIDGET_ROLLOVER = booleanPreferencesKey("widget_evening_rollover")
    private val KEY_WIDGET_ROLLOVER_TIME = intPreferencesKey("widget_evening_rollover_time")
    private val KEY_WAZEMA_ROLLOVER = booleanPreferencesKey("wazema_rollover")
    private val KEY_WAZEMA_ROLLOVER_TIME = intPreferencesKey("wazema_rollover_time")
    private val KEY_HOME_HORIZON_MODE = stringPreferencesKey("home_horizon_mode")
    private val KEY_GITSAWE_REMINDER_TIME = intPreferencesKey("gitsawe_reminder_min")

    /** 18:00 (6:00 PM / 12:00 ምሽት) — traditional liturgical day rollover at Vespers (ሰርክ). */
    const val DEFAULT_WAZEMA_ROLLOVER_MIN = 18 * 60

    /** 06:00 — the old fixed Gitsawe time, now the editable default. */
    const val DEFAULT_GITSAWE_REMINDER_MIN = 6 * 60
    const val DEFAULT_DAILY_QUOTE_MIN = 6 * 60
    // Legacy single-reminder keys — read only, to migrate the one old alms /
    // repentance reminder into the first entry of the new lists below.
    private val KEY_ALMS_REMINDER = booleanPreferencesKey("alms_reminder")
    private val KEY_ALMS_REMINDER_TIME = intPreferencesKey("alms_reminder_min")
    private val KEY_ALMS_SCHEDULE = stringPreferencesKey("alms_schedule")
    private val KEY_REPENTANCE_REMINDER = booleanPreferencesKey("repentance_reminder")
    private val KEY_REPENTANCE_REMINDER_TIME = intPreferencesKey("repentance_reminder_min")
    private val KEY_REPENTANCE_SCHEDULE = stringPreferencesKey("repentance_schedule")

    // The lists of custom reminders, one JSON list per intention.
    private val KEY_ALMS_REMINDERS = stringPreferencesKey("alms_reminders_v2")
    private val KEY_REPENTANCE_REMINDERS = stringPreferencesKey("repentance_reminders_v2")
    // Entry ids last armed, so the scheduler can cancel ones that were removed.
    private val KEY_ALMS_SCHEDULED_IDS = stringPreferencesKey("alms_scheduled_ids")
    private val KEY_REPENTANCE_SCHEDULED_IDS = stringPreferencesKey("repentance_scheduled_ids")

    // አስራት keeps its reminders here beside the other intentions; the ledger
    // itself lives in OfferingRepository, since records are not preferences.
    private val KEY_TITHE_REMINDERS = stringPreferencesKey("tithe_reminders")
    private val KEY_TITHE_SCHEDULED_IDS = stringPreferencesKey("tithe_scheduled_ids")
    // ስዕለት reminders ARE the vows, stored in OfferingRepository — only the
    // armed-alarm bookkeeping belongs here. Likewise ቀኖና, whose records live
    // in PenanceRepository and never leave the device.
    private val KEY_VOW_SCHEDULED_IDS = stringPreferencesKey("vow_scheduled_ids")
    private val KEY_PENANCE_SCHEDULED_IDS = stringPreferencesKey("penance_scheduled_ids")

    // On by default. A hand-installed ስንቅ is one no update can reach on its own,
    // so an update no one is told about is an update no one gets — and left
    // opt-in, nobody found the switch and the notice never appeared for anyone.
    // See UpdateRepository: one request a day, carrying nothing about the
    // person, and the only one the app ever makes.
    //
    // Read but inert in a Play build, where UpdateRepository is compiled dark:
    // this says whether the person wants the notice, never whether the build is
    // allowed to show it.

    // The versionCode whose tour has been seen. Written when the tour is
    // finished OR skipped — never when it opens, so a tour interrupted by a
    // phone call is still there afterwards.
    private val KEY_LAST_OPENING = longPreferencesKey("last_opening_day")
    private val KEY_LAST_TOUR_VERSION = intPreferencesKey("last_tour_version_code")
    /** 09:00 — morning of the chosen alms day, before the day fills up. */
    const val DEFAULT_ALMS_REMINDER_MIN = 9 * 60

    /** 09:00 on the day the tithe is set aside. */
    const val DEFAULT_TITHE_REMINDER_MIN = 9 * 60

    /** 19:00 — the eve; ንስሐ and communion preparation are an evening's work. */
    const val DEFAULT_REPENTANCE_REMINDER_MIN = 19 * 60
    private val KEY_BREATH_REMINDER = booleanPreferencesKey("breath_reminder")
    private val KEY_BREATH_LAST_FIRED = stringPreferencesKey("breath_last_fired_day")
    private val KEY_LAST_BACKUP_AT = longPreferencesKey("last_backup_at")
    private val KEY_QUIET_ENABLED = booleanPreferencesKey("quiet_enabled")
    private val KEY_QUIET_START = intPreferencesKey("quiet_start_min")
    private val KEY_QUIET_END = intPreferencesKey("quiet_end_min")
    private val KEY_NOTIFICATION_TIMEOUT_MINUTES = intPreferencesKey("notification_timeout_minutes")
    const val DEFAULT_NOTIFICATION_TIMEOUT_MINUTES = 240 // 4 hours
    val NOTIFICATION_TIMEOUT_CHOICES = listOf(30, 60, 120, 240, 360, 0)

    suspend fun backupSettings(context: Context): BackupSettings {
        val prefs = context.settingsDataStore.data.first()
        return BackupSettings(
            readingMode = prefs[KEY_READING_MODE] ?: ReadingMode.VERTICAL.name,
            fontStep = fontStep(context).first(),
            theme = prefs[KEY_THEME] ?: ThemeChoice.LIGHT.name,
            readingFont = prefs[KEY_READING_FONT] ?: ReadingFont.ABYSSINICA.name,
            lineSpacing = prefs[KEY_READING_LINE_SPACING] ?: ReadingLineSpacing.NORMAL.name,
            readingAlignment = prefs[KEY_READING_ALIGNMENT] ?: ReadingAlignment.LEFT.name,
            keepScreenOn = prefs[KEY_KEEP_SCREEN_ON] ?: true,
            language = prefs[KEY_LANGUAGE] ?: DEFAULT_LANGUAGE.name,
            prayerLevel = prefs[KEY_PRAYER_LEVEL] ?: PrayerLevel.FULL.name,
            alarmAlert = prefs[KEY_ALARM_ALERT] ?: AlarmAlert.VIBRATE_ONLY.name,
            alarmSound = prefs[KEY_ALARM_SOUND] ?: AlarmSound.ALARM.name,
            snoozeMinutes = prefs[KEY_SNOOZE_MINUTES] ?: DEFAULT_SNOOZE_MINUTES,
            misbakLanguage = prefs[KEY_MISBAK_LANGUAGE] ?: MisbakLanguage.GEEZ.name,
            profileName = prefs[KEY_NAME] ?: "",
            christianName = prefs[KEY_CHRISTIAN_NAME] ?: "",
            journeyReminder = prefs[KEY_STREAK_REMINDER] ?: false,
            journeyReminderMinute = prefs[KEY_STREAK_REMINDER_TIME] ?: DEFAULT_STREAK_REMINDER_MIN,
            gitsaweReminder = prefs[KEY_GITSAWE_REMINDER] ?: true,
            gitsaweReminderMinute = prefs[KEY_GITSAWE_REMINDER_TIME] ?: DEFAULT_GITSAWE_REMINDER_MIN,
            breathReminder = prefs[KEY_BREATH_REMINDER] ?: true,
            quietEnabled = prefs[KEY_QUIET_ENABLED] ?: false,
            quietStart = prefs[KEY_QUIET_START] ?: 22 * 60,
            quietEnd = prefs[KEY_QUIET_END] ?: 6 * 60,
            titheReminders = prefs[KEY_TITHE_REMINDERS]?.let { raw ->
                runCatching {
                    scheduleJson.decodeFromString<List<com.sinq.app.model.SpecialReminder>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList(),
            almsReminders = readReminders(
                prefs, KEY_ALMS_REMINDERS, KEY_ALMS_REMINDER, false,
                KEY_ALMS_REMINDER_TIME, DEFAULT_ALMS_REMINDER_MIN,
                KEY_ALMS_SCHEDULE, com.sinq.app.model.HabitSchedule.DEFAULT_ALMS,
            ),
            repentanceReminders = readReminders(
                prefs, KEY_REPENTANCE_REMINDERS, KEY_REPENTANCE_REMINDER, true,
                KEY_REPENTANCE_REMINDER_TIME, DEFAULT_REPENTANCE_REMINDER_MIN,
                KEY_REPENTANCE_SCHEDULE, com.sinq.app.model.HabitSchedule.DEFAULT_REPENTANCE,
            ),
            notificationTimeoutMinutes = prefs[KEY_NOTIFICATION_TIMEOUT_MINUTES] ?: DEFAULT_NOTIFICATION_TIMEOUT_MINUTES,
        )
    }

    suspend fun restoreSettings(context: Context, value: BackupSettings) {
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_READING_MODE] = runCatching { ReadingMode.valueOf(value.readingMode) }.getOrDefault(ReadingMode.VERTICAL).name
            prefs[KEY_FONT_SIZE_SP] = FONT_STEPS_SP[value.fontStep.coerceIn(FONT_STEPS_SP.indices)]
            prefs[KEY_THEME] = runCatching { ThemeChoice.valueOf(value.theme) }.getOrDefault(ThemeChoice.LIGHT).name
            prefs[KEY_READING_FONT] = runCatching { ReadingFont.valueOf(value.readingFont) }.getOrDefault(ReadingFont.ABYSSINICA).name
            prefs[KEY_READING_LINE_SPACING] = runCatching { ReadingLineSpacing.valueOf(value.lineSpacing) }.getOrDefault(ReadingLineSpacing.NORMAL).name
            prefs[KEY_READING_ALIGNMENT] = runCatching { ReadingAlignment.valueOf(value.readingAlignment) }.getOrDefault(ReadingAlignment.JUSTIFIED).name
            prefs[KEY_KEEP_SCREEN_ON] = value.keepScreenOn
            prefs[KEY_LANGUAGE] = Language.fromString(value.language).name
            prefs[KEY_PRAYER_LEVEL] = runCatching { PrayerLevel.valueOf(value.prayerLevel) }.getOrDefault(PrayerLevel.FULL).name
            prefs[KEY_ALARM_ALERT] = runCatching { AlarmAlert.valueOf(value.alarmAlert) }.getOrDefault(AlarmAlert.VIBRATE_ONLY).name
            prefs[KEY_ALARM_SOUND] = runCatching { AlarmSound.valueOf(value.alarmSound) }.getOrDefault(AlarmSound.ALARM).name
            prefs[KEY_SNOOZE_MINUTES] = value.snoozeMinutes.takeIf { it in SNOOZE_CHOICES } ?: DEFAULT_SNOOZE_MINUTES
            prefs[KEY_MISBAK_LANGUAGE] = runCatching { MisbakLanguage.valueOf(value.misbakLanguage) }.getOrDefault(MisbakLanguage.GEEZ).name
            prefs[KEY_NAME] = value.profileName.take(200)
            prefs[KEY_CHRISTIAN_NAME] = value.christianName.take(200)
            prefs[KEY_STREAK_REMINDER] = value.journeyReminder
            prefs[KEY_STREAK_REMINDER_TIME] = value.journeyReminderMinute.coerceIn(0, 1439)
            prefs[KEY_GITSAWE_REMINDER] = value.gitsaweReminder
            prefs[KEY_GITSAWE_REMINDER_TIME] = value.gitsaweReminderMinute.coerceIn(0, 1439)
            prefs[KEY_BREATH_REMINDER] = value.breathReminder
            prefs[KEY_QUIET_ENABLED] = value.quietEnabled
            prefs[KEY_QUIET_START] = value.quietStart.coerceIn(0, 1439)
            prefs[KEY_QUIET_END] = value.quietEnd.coerceIn(0, 1439)
            prefs[KEY_ALMS_REMINDERS] = scheduleJson.encodeToString(sanitizeReminders(value.almsReminders))
            prefs[KEY_TITHE_REMINDERS] = scheduleJson.encodeToString(sanitizeReminders(value.titheReminders))
            prefs[KEY_REPENTANCE_REMINDERS] = scheduleJson.encodeToString(sanitizeReminders(value.repentanceReminders))
            prefs[KEY_NOTIFICATION_TIMEOUT_MINUTES] = value.notificationTimeoutMinutes.takeIf { it in NOTIFICATION_TIMEOUT_CHOICES } ?: DEFAULT_NOTIFICATION_TIMEOUT_MINUTES
        }
    }

    /**
     * A hand-edited or corrupted backup must not persist values that crash
     * later: an out-of-range minute would throw in LocalTime.of when the
     * scheduler next arms the entry. Clamp into a real minute-of-day.
     */
    private fun sanitizeReminders(
        list: List<com.sinq.app.model.SpecialReminder>,
    ): List<com.sinq.app.model.SpecialReminder> =
        list.take(100).map { it.copy(minute = it.minute.coerceIn(0, 1439)) }

    /**
     * The reading sizes A−/A+ step through, shared by every reader. The stored
     * preference is an INDEX into this list, so entries may only ever be added
     * at the ends — inserting in the middle silently changes every saved size.
     * 13/15 were prepended in 0.9.9 (the old floor of 17 was still large);
     * [KEY_FONT_STEP_V2] holds the index into this list, and an old
     * [KEY_FONT_STEP] value (an index into the 17..29 tail) migrates on read
     * by the +2 offset, so nobody's saved size changes.
     */
    private val LEGACY_FONT_STEPS_SP = listOf(13, 15, 17, 19, 22, 25, 29)
    val FONT_STEPS_SP = listOf(16, 18, 20, 22, 25, 28)

    const val DEFAULT_FONT_STEP = 1 // 18sp, nearest to the historical 19sp default

    fun readingMode(context: Context): Flow<ReadingMode> =
        context.settingsDataStore.data.map {
            runCatching { ReadingMode.valueOf(it[KEY_READING_MODE] ?: "") }
                .getOrDefault(ReadingMode.VERTICAL)
        }

    suspend fun setReadingMode(context: Context, mode: ReadingMode) {
        context.settingsDataStore.edit { it[KEY_READING_MODE] = mode.name }
    }

    fun fontStep(context: Context): Flow<Int> =
        context.settingsDataStore.data.map {
            val savedSp = it[KEY_FONT_SIZE_SP] ?: run {
                val legacyIndex = it[KEY_FONT_STEP_V2]
                    ?: it[KEY_FONT_STEP]?.plus(2)
                    ?: 3 // historical 19sp default in LEGACY_FONT_STEPS_SP
                LEGACY_FONT_STEPS_SP[legacyIndex.coerceIn(0, LEGACY_FONT_STEPS_SP.lastIndex)]
            }
            FONT_STEPS_SP.indices.minByOrNull { index -> kotlin.math.abs(FONT_STEPS_SP[index] - savedSp) }
                ?: DEFAULT_FONT_STEP
        }

    /** Reset reader presentation without touching marks, progress, language or reminders. */
    /** Puts the reading page back as it came, and answers with the way to undo that. */
    suspend fun resetReadingPresentation(context: Context): suspend () -> Unit {
        val before = mutableListOf<Preferences.Pair<*>>()
        fun <T> forget(prefs: androidx.datastore.preferences.core.MutablePreferences, key: Preferences.Key<T>) {
            prefs[key]?.let { before += key to it }
            prefs.remove(key)
        }
        context.settingsDataStore.edit { prefs ->
            before.clear()
            listOf(KEY_FONT_STEP, KEY_FONT_STEP_V2, KEY_FONT_SIZE_SP, KEY_READING_FONT, KEY_READING_LINE_SPACING, KEY_READING_ALIGNMENT,
                KEY_KEEP_SCREEN_ON, KEY_READING_MODE).forEach { forget(prefs, it) }
        }
        return { context.settingsDataStore.edit { it.putAll(*before.toTypedArray()) } }
    }

    suspend fun setFontStep(context: Context, step: Int) {
        val safe = step.coerceIn(0, FONT_STEPS_SP.lastIndex)
        context.settingsDataStore.edit { it[KEY_FONT_SIZE_SP] = FONT_STEPS_SP[safe] }
    }

    data class StartupAppearance(
        val theme: ThemeChoice = ThemeChoice.LIGHT,
        val language: Language = DEFAULT_LANGUAGE,
        val readingFont: ReadingFont = ReadingFont.ABYSSINICA,
        val readingLineSpacing: ReadingLineSpacing = ReadingLineSpacing.NORMAL,
        val readingAlignment: ReadingAlignment = ReadingAlignment.LEFT,
        val followSystemFontScale: Boolean = false,
        /** The day the opening page was last shown in full. */
        val lastOpening: Long = 0,
    )

    suspend fun setLastOpening(context: Context, epochDay: Long) {
        context.settingsDataStore.edit { it[KEY_LAST_OPENING] = epochDay }
    }

    fun startupAppearance(context: Context): Flow<StartupAppearance> =
        context.settingsDataStore.data.map { prefs ->
            StartupAppearance(
                theme = runCatching { ThemeChoice.valueOf(prefs[KEY_THEME] ?: "") }
                    .getOrDefault(ThemeChoice.LIGHT),
                language = Language.fromString(prefs[KEY_LANGUAGE]),
                readingFont = runCatching { ReadingFont.valueOf(prefs[KEY_READING_FONT] ?: "") }
                    .getOrDefault(ReadingFont.ABYSSINICA),
                readingLineSpacing = runCatching { ReadingLineSpacing.valueOf(prefs[KEY_READING_LINE_SPACING] ?: "") }
                    .getOrDefault(ReadingLineSpacing.NORMAL),
                readingAlignment = runCatching { ReadingAlignment.valueOf(prefs[KEY_READING_ALIGNMENT] ?: "") }
                    .getOrDefault(ReadingAlignment.LEFT),
                followSystemFontScale = followsSystemFontScale(prefs),
                lastOpening = prefs[KEY_LAST_OPENING] ?: 0,
            )
        }

    fun theme(context: Context): Flow<ThemeChoice> =
        context.settingsDataStore.data.map {
            runCatching { ThemeChoice.valueOf(it[KEY_THEME] ?: "") }
                .getOrDefault(ThemeChoice.LIGHT)
        }

    suspend fun setTheme(context: Context, choice: ThemeChoice) {
        context.settingsDataStore.edit { it[KEY_THEME] = choice.name }
    }

    fun isTalkBackEnabled(context: Context): Boolean {
        val am = context.getSystemService(Context.ACCESSIBILITY_SERVICE) as? android.view.accessibility.AccessibilityManager
        return am != null && am.isEnabled && am.isTouchExplorationEnabled
    }

    fun journeyViewMode(context: Context): Flow<JourneyViewMode> =
        context.settingsDataStore.data.map { prefs ->
            val stored = prefs[KEY_JOURNEY_VIEW_MODE]
            if (stored != null) {
                runCatching { JourneyViewMode.valueOf(stored) }.getOrDefault(JourneyViewMode.GRID)
            } else {
                if (isTalkBackEnabled(context)) JourneyViewMode.LIST else JourneyViewMode.GRID
            }
        }

    suspend fun setJourneyViewMode(context: Context, mode: JourneyViewMode) {
        context.settingsDataStore.edit { it[KEY_JOURNEY_VIEW_MODE] = mode.name }
    }

    /**
     * On from the first run for a new install; an install already in use keeps
     * the size it has been reading at until its owner says otherwise.
     */
    private fun followsSystemFontScale(prefs: Preferences): Boolean =
        prefs[KEY_FOLLOW_SYSTEM_FONT_SCALE] ?: (prefs[KEY_ONBOARDED] != true)

    fun followSystemFontScale(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map(::followsSystemFontScale)

    suspend fun setFollowSystemFontScale(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_FOLLOW_SYSTEM_FONT_SCALE] = value }
    }

    /** The face used for prayer/scripture body text. */
    fun readingFont(context: Context): Flow<ReadingFont> =
        context.settingsDataStore.data.map {
            runCatching { ReadingFont.valueOf(it[KEY_READING_FONT] ?: "") }
                .getOrDefault(ReadingFont.ABYSSINICA)
        }

    suspend fun setReadingFont(context: Context, font: ReadingFont) {
        context.settingsDataStore.edit { it[KEY_READING_FONT] = font.name }
    }

    fun readingLineSpacing(context: Context): Flow<ReadingLineSpacing> =
        context.settingsDataStore.data.map {
            runCatching { ReadingLineSpacing.valueOf(it[KEY_READING_LINE_SPACING] ?: "") }
                .getOrDefault(ReadingLineSpacing.NORMAL)
        }

    suspend fun setReadingLineSpacing(context: Context, value: ReadingLineSpacing) {
        context.settingsDataStore.edit { it[KEY_READING_LINE_SPACING] = value.name }
    }

    fun readingAlignment(context: Context): Flow<ReadingAlignment> =
        context.settingsDataStore.data.map {
            runCatching { ReadingAlignment.valueOf(it[KEY_READING_ALIGNMENT] ?: "") }
                .getOrDefault(ReadingAlignment.LEFT)
        }

    suspend fun setReadingAlignment(context: Context, value: ReadingAlignment) {
        context.settingsDataStore.edit { it[KEY_READING_ALIGNMENT] = value.name }
    }

    /** The reading plan's nudge. On, but silent until a plan is actually started. */
    fun readingReminder(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_READING_REMINDER] ?: true }

    suspend fun setReadingReminder(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_READING_REMINDER] = enabled }
    }

    fun readingReminderBlocking(context: Context): Boolean =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                readingReminder(context).first()
            }
        }.getOrDefault(true)

    internal fun parseReminderTimes(raw: String?): List<Int> {
        if (raw.isNullOrBlank()) return DEFAULT_READING_REMINDER_TIMES
        val parsed = raw.split(",")
            .mapNotNull { it.trim().toIntOrNull() }
            .filter { it in 0 until 1440 }
            .distinct()
            .sorted()
        return if (parsed.isEmpty()) DEFAULT_READING_REMINDER_TIMES else parsed
    }

    /** The custom times (minute of the day) when reading plan nudges fire. */
    fun readingReminderTimes(context: Context): Flow<List<Int>> =
        context.settingsDataStore.data.map { prefs ->
            parseReminderTimes(prefs[KEY_READING_REMINDER_TIMES])
        }

    suspend fun setReadingReminderTimes(context: Context, times: List<Int>) {
        val sanitized = times.filter { it in 0 until 1440 }.distinct().sorted()
        context.settingsDataStore.edit { prefs ->
            prefs[KEY_READING_REMINDER_TIMES] = sanitized.joinToString(",")
        }
    }

    fun readingReminderTimesBlocking(context: Context): List<Int> =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                readingReminderTimes(context).first()
            }
        }.getOrDefault(DEFAULT_READING_REMINDER_TIMES)

    fun synaxariumEdition(context: Context): Flow<String> =
        context.settingsDataStore.data.map {
            it[KEY_SINKSAR_EDITION]
                ?.takeIf { code -> code in com.sinq.app.model.SynaxariumEdition.all }
                ?: com.sinq.app.model.SynaxariumEdition.AMHARIC
        }

    suspend fun setSynaxariumEdition(context: Context, edition: String) {
        if (edition !in com.sinq.app.model.SynaxariumEdition.all) return
        context.settingsDataStore.edit { it[KEY_SINKSAR_EDITION] = edition }
    }

    /**
     * The edition a reader was last read in, as that reader names it: "" when
     * none has been chosen yet. [reader] is "psalter", "wudase" or "bible".
     */
    fun readerEdition(context: Context, reader: String): Flow<String> =
        context.settingsDataStore.data.map { it[stringPreferencesKey("edition_$reader")].orEmpty() }

    suspend fun setReaderEdition(context: Context, reader: String, edition: String) {
        context.settingsDataStore.edit { it[stringPreferencesKey("edition_$reader")] = edition }
    }

    fun sinksarPunctuation(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_SINKSAR_PUNCTUATION] ?: true }

    suspend fun setSinksarPunctuation(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_SINKSAR_PUNCTUATION] = enabled }
    }

    fun misbakLanguage(context: Context): Flow<MisbakLanguage> =
        context.settingsDataStore.data.map {
            runCatching { MisbakLanguage.valueOf(it[KEY_MISBAK_LANGUAGE] ?: "") }
                .getOrDefault(MisbakLanguage.GEEZ)
        }

    suspend fun setMisbakLanguage(context: Context, language: MisbakLanguage) {
        context.settingsDataStore.edit { it[KEY_MISBAK_LANGUAGE] = language.name }
    }

    /** Highlight names are a small string map; no schema to evolve. */
    private val highlightNameJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    /**
     * How a copied or shared passage is written. Everything on by default: a
     * verse that arrives somewhere else should be able to say what it is.
     */
    fun copyFormat(context: Context): Flow<com.sinq.app.ui.common.CopyFormat> =
        context.settingsDataStore.data.map {
            com.sinq.app.ui.common.CopyFormat(
                verseNumbers = it[KEY_COPY_VERSE_NUMBERS] ?: true,
                reference = it[KEY_COPY_REFERENCE] ?: true,
                edition = it[KEY_COPY_EDITION] ?: true,
            )
        }

    suspend fun setCopyFormat(context: Context, format: com.sinq.app.ui.common.CopyFormat) {
        context.settingsDataStore.edit {
            it[KEY_COPY_VERSE_NUMBERS] = format.verseNumbers
            it[KEY_COPY_REFERENCE] = format.reference
            it[KEY_COPY_EDITION] = format.edition
        }
    }

    /**
     * What the reader calls each highlight colour — ተስፋ, ትእዛዝ, ጸሎት, ማስተዋል, or
     * anything else. A colour is only useful if it means something, and what it
     * means is not the app's to decide; an unnamed colour keeps its own name.
     */
    fun highlightNames(context: Context): Flow<Map<String, String>> =
        context.settingsDataStore.data.map { prefs ->
            val raw = prefs[KEY_HIGHLIGHT_NAMES] ?: return@map emptyMap()
            runCatching {
                highlightNameJson.decodeFromString<Map<String, String>>(raw)
            }.getOrDefault(emptyMap())
        }

    suspend fun setHighlightName(context: Context, key: String, name: String) {
        context.settingsDataStore.edit { prefs ->
            val current = runCatching {
                highlightNameJson.decodeFromString<Map<String, String>>(prefs[KEY_HIGHLIGHT_NAMES] ?: "{}")
            }.getOrDefault(emptyMap())
            val next = if (name.isBlank()) current - key else current + (key to name.trim())
            prefs[KEY_HIGHLIGHT_NAMES] = highlightNameJson.encodeToString(next)
        }
    }

    fun keepScreenOn(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_KEEP_SCREEN_ON] ?: true }

    suspend fun setKeepScreenOn(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_KEEP_SCREEN_ON] = value }
    }

    fun language(context: Context): Flow<Language> =
        context.settingsDataStore.data.map {
            Language.fromString(it[KEY_LANGUAGE])
        }

    val DEFAULT_LANGUAGE = Language.AMHARIC

    suspend fun setLanguage(context: Context, value: Language) {
        context.settingsDataStore.edit { it[KEY_LANGUAGE] = value.name }
        com.sinq.app.widget.refreshWidgets(context)
    }

    fun prayerLevel(context: Context): Flow<PrayerLevel> =
        context.settingsDataStore.data.map {
            runCatching { PrayerLevel.valueOf(it[KEY_PRAYER_LEVEL] ?: "") }
                .getOrDefault(PrayerLevel.FULL)
        }

    suspend fun setPrayerLevel(context: Context, value: PrayerLevel) {
        context.settingsDataStore.edit { it[KEY_PRAYER_LEVEL] = value.name }
    }

    fun alarmAlert(context: Context): Flow<AlarmAlert> =
        context.settingsDataStore.data.map {
            runCatching { AlarmAlert.valueOf(it[KEY_ALARM_ALERT] ?: "") }.getOrDefault(AlarmAlert.VIBRATE_ONLY)
        }

    suspend fun setAlarmAlert(context: Context, value: AlarmAlert) {
        context.settingsDataStore.edit { it[KEY_ALARM_ALERT] = value.name }
    }

    // Every *Blocking helper below runs its coroutine on Dispatchers.IO: some
    // callers (the launch-time scheduler self-heal, Settings toggles) reach
    // these from the main thread, and plain runBlocking would run the flow
    // collection — including JSON decoding — on that thread.

    /** Blocking read for use inside the alarm service. */
    fun alarmAlertBlocking(context: Context): AlarmAlert =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { alarmAlert(context).first() }
        }.getOrDefault(AlarmAlert.VIBRATE_ONLY)

    fun alarmSound(context: Context): Flow<AlarmSound> =
        context.settingsDataStore.data.map {
            runCatching { AlarmSound.valueOf(it[KEY_ALARM_SOUND] ?: "") }.getOrDefault(AlarmSound.ALARM)
        }

    suspend fun setAlarmSound(context: Context, value: AlarmSound) {
        context.settingsDataStore.edit { it[KEY_ALARM_SOUND] = value.name }
    }

    /**
     * How long አሳድር postpones an hour, and how many times it may be asked for.
     *
     * The cap is the point: an alarm that can be snoozed without end is a way of
     * never praying the hour while feeling as though it is still coming. After
     * [MAX_SNOOZES] the alarm offers only Open and Dismiss.
     */
    val SNOOZE_CHOICES = listOf(5, 10, 15, 20)
    const val DEFAULT_SNOOZE_MINUTES = 10
    const val MAX_SNOOZES = 3

    fun snoozeMinutes(context: Context): Flow<Int> =
        context.settingsDataStore.data.map {
            it[KEY_SNOOZE_MINUTES]?.takeIf { m -> m in SNOOZE_CHOICES } ?: DEFAULT_SNOOZE_MINUTES
        }

    suspend fun setSnoozeMinutes(context: Context, value: Int) {
        context.settingsDataStore.edit {
            it[KEY_SNOOZE_MINUTES] = value.takeIf { m -> m in SNOOZE_CHOICES } ?: DEFAULT_SNOOZE_MINUTES
        }
    }

    /** Blocking read for use inside the alarm receiver. */
    fun snoozeMinutesBlocking(context: Context): Int =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { snoozeMinutes(context).first() }
        }.getOrDefault(DEFAULT_SNOOZE_MINUTES)

    fun notificationTimeoutMinutes(context: Context): Flow<Int> =
        context.settingsDataStore.data.map {
            it[KEY_NOTIFICATION_TIMEOUT_MINUTES]?.takeIf { m -> m in NOTIFICATION_TIMEOUT_CHOICES }
                ?: DEFAULT_NOTIFICATION_TIMEOUT_MINUTES
        }

    suspend fun setNotificationTimeoutMinutes(context: Context, value: Int) {
        context.settingsDataStore.edit {
            it[KEY_NOTIFICATION_TIMEOUT_MINUTES] =
                value.takeIf { m -> m in NOTIFICATION_TIMEOUT_CHOICES } ?: DEFAULT_NOTIFICATION_TIMEOUT_MINUTES
        }
    }

    /** Blocking read for use inside reminder broadcast receivers. */
    fun notificationTimeoutMinutesBlocking(context: Context): Int =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                notificationTimeoutMinutes(context).first()
            }
        }.getOrDefault(DEFAULT_NOTIFICATION_TIMEOUT_MINUTES)

    fun lastBackupAt(context: Context): Flow<Long> =
        context.settingsDataStore.data.map { it[KEY_LAST_BACKUP_AT] ?: 0L }

    suspend fun setLastBackupAt(context: Context, epochMillis: Long) {
        context.settingsDataStore.edit { it[KEY_LAST_BACKUP_AT] = epochMillis }
    }

    fun alarmSoundBlocking(context: Context): AlarmSound =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { alarmSound(context).first() }
        }.getOrDefault(AlarmSound.ALARM)

    // Local profile — never leaves the device (the app has no network access).
    fun profileName(context: Context): Flow<String> =
        context.settingsDataStore.data.map { it[KEY_NAME] ?: "" }

    suspend fun setProfileName(context: Context, value: String) {
        context.settingsDataStore.edit { it[KEY_NAME] = value.trim() }
    }

    fun christianName(context: Context): Flow<String> =
        context.settingsDataStore.data.map { it[KEY_CHRISTIAN_NAME] ?: "" }

    suspend fun setChristianName(context: Context, value: String) {
        context.settingsDataStore.edit { it[KEY_CHRISTIAN_NAME] = value.trim() }
    }

    /** Nightly nudge to close the day with prayer. Opt-in, default off, at [streakReminderTime]. */
    fun streakReminder(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_STREAK_REMINDER] ?: false }

    suspend fun setStreakReminder(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_STREAK_REMINDER] = value }
    }

    fun streakReminderBlocking(context: Context): Boolean =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                streakReminder(context).first()
            }
        }.getOrDefault(false)

    /** When the nightly streak nudge fires, as minutes into the day. */
    fun streakReminderTime(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { it[KEY_STREAK_REMINDER_TIME] ?: DEFAULT_STREAK_REMINDER_MIN }

    suspend fun setStreakReminderTime(context: Context, minuteOfDay: Int) {
        context.settingsDataStore.edit {
            it[KEY_STREAK_REMINDER_TIME] = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        }
    }

    /** For the scheduler, which arms alarms outside any coroutine (same shape as
     *  [alarmAlertBlocking]); falls back to the 21:30 default on any failure. */
    fun streakReminderTimeBlocking(context: Context): Int =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { streakReminderTime(context).first() }
        }.getOrDefault(DEFAULT_STREAK_REMINDER_MIN)

    /** Morning nudge (~06:00) with today's ግጻዌ reading heading. On by default. */
    fun gitsaweReminder(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_GITSAWE_REMINDER] ?: true }

    suspend fun setGitsaweReminder(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_GITSAWE_REMINDER] = value }
    }

    /** A reminder on the evening before a fast. Off until it is asked for. */
    fun fastEveReminder(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_FAST_EVE] ?: false }

    suspend fun setFastEveReminder(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_FAST_EVE] = value }
    }

    /** Daily quote displayed on lock screen (silent, ongoing notification). On by default. */
    fun dailyQuoteLockscreen(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_DAILY_QUOTE_LOCKSCREEN] ?: true }

    suspend fun setDailyQuoteLockscreen(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_DAILY_QUOTE_LOCKSCREEN] = value }
    }

    fun dailyQuoteLockscreenBlocking(context: Context): Boolean =
        kotlinx.coroutines.runBlocking {
            runCatching { dailyQuoteLockscreen(context).first() }.getOrDefault(true)
        }

    fun dailyQuoteTime(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { it[KEY_DAILY_QUOTE_TIME] ?: DEFAULT_DAILY_QUOTE_MIN }

    suspend fun setDailyQuoteTime(context: Context, value: Int) {
        context.settingsDataStore.edit { it[KEY_DAILY_QUOTE_TIME] = value }
    }

    fun dailyQuoteTimeBlocking(context: Context): Int =
        kotlinx.coroutines.runBlocking {
            runCatching { dailyQuoteTime(context).first() }.getOrDefault(DEFAULT_DAILY_QUOTE_MIN)
        }

    /** How the cards on the home screen look. */
    fun widgetLook(context: Context): Flow<WidgetLook> = context.settingsDataStore.data.map(::widgetLookOf)

    private fun widgetLookOf(stored: Preferences) = WidgetLook(
        cards = WidgetCards.entries.firstOrNull { it.name == stored[KEY_WIDGET_CARDS] } ?: WidgetCards.PHONE,
        clockTime = stored[KEY_WIDGET_CLOCK_TIME] ?: false,
        goldMemento = stored[KEY_WIDGET_GOLD_MEMENTO] ?: false,
    )

    /** [change] is given what is stored, not what a screen last showed: two quick taps both count. */
    suspend fun changeWidgetLook(context: Context, change: (WidgetLook) -> WidgetLook) {
        context.settingsDataStore.edit {
            val look = change(widgetLookOf(it))
            it[KEY_WIDGET_CARDS] = look.cards.name
            it[KEY_WIDGET_CLOCK_TIME] = look.clockTime
            it[KEY_WIDGET_GOLD_MEMENTO] = look.goldMemento
        }
        com.sinq.app.widget.refreshWidgets(context)
    }

    /** For the widget providers, which draw off the main thread of a receiver. */
    fun widgetLookBlocking(context: Context): WidgetLook = runCatching {
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { widgetLook(context).first() }
    }.getOrDefault(WidgetLook())

    /**
     * Whether the ግጻዌ widget moves to the next day in the evening.
     *
     * On by default, because the Church's day turns before midnight does and
     * someone reading the widget after supper is looking at what they will pray
     * at dawn. Off leaves the card following the calendar.
     *
     * Blocking reads, because the only caller is a widget provider running in a
     * broadcast receiver with no coroutine scope of its own.
     */
    fun widgetRollover(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_WIDGET_ROLLOVER] ?: true }

    suspend fun setWidgetRollover(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_WIDGET_ROLLOVER] = value }
        com.sinq.app.widget.refreshWidgets(context)
    }

    fun widgetRolloverTime(context: Context): Flow<Int> =
        context.settingsDataStore.data.map {
            it[KEY_WIDGET_ROLLOVER_TIME] ?: com.sinq.app.widget.DEFAULT_WIDGET_ROLLOVER_MIN
        }

    suspend fun setWidgetRolloverTime(context: Context, minuteOfDay: Int) {
        context.settingsDataStore.edit {
            it[KEY_WIDGET_ROLLOVER_TIME] = minuteOfDay.coerceIn(0, 1439)
        }
        com.sinq.app.widget.refreshWidgets(context)
    }

    /** The rollover as the widget wants it: the eve (ዋዜማ) minute, or null when it is off. */
    fun widgetRolloverMinuteBlocking(context: Context): Int? = runCatching {
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            if (wazemaRollover(context).first()) wazemaRolloverTime(context).first() else null
        }
    }.getOrDefault(DEFAULT_WAZEMA_ROLLOVER_MIN)

    /**
     * Liturgical Day Rollover (ዋዜማ). In EOTC tradition, the day rolls over at
     * Vespers (ሰርክ - 18:00 / 12:00 ምሽት). When active, after 18:00 the lectionary
     * and day preview switch to the coming day's commemorations marked with the
     * Eve (ዋዜማ) badge.
     */
    fun wazemaRollover(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_WAZEMA_ROLLOVER] ?: true }

    suspend fun setWazemaRollover(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_WAZEMA_ROLLOVER] = value }
        com.sinq.app.widget.refreshWidgets(context)
    }

    fun wazemaRolloverTime(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { it[KEY_WAZEMA_ROLLOVER_TIME] ?: DEFAULT_WAZEMA_ROLLOVER_MIN }

    suspend fun setWazemaRolloverTime(context: Context, minuteOfDay: Int) {
        context.settingsDataStore.edit { it[KEY_WAZEMA_ROLLOVER_TIME] = minuteOfDay.coerceIn(0, 1439) }
        com.sinq.app.widget.refreshWidgets(context)
    }

    fun wazemaRolloverBlocking(context: Context): Boolean = runCatching {
        kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
            wazemaRollover(context).first()
        }
    }.getOrDefault(true)

    fun homeHorizonMode(context: Context): Flow<HomeHorizonMode> =
        context.settingsDataStore.data.map {
            runCatching { HomeHorizonMode.valueOf(it[KEY_HOME_HORIZON_MODE] ?: "") }
                .getOrDefault(HomeHorizonMode.DEVOTIONAL_HEATMAP)
        }

    fun twoPaneReading(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_TWO_PANE_READING] ?: true }

    suspend fun setTwoPaneReading(context: Context, enabled: Boolean) {
        context.settingsDataStore.edit { it[KEY_TWO_PANE_READING] = enabled }
    }

    suspend fun setHomeHorizonMode(context: Context, mode: HomeHorizonMode) {
        context.settingsDataStore.edit { it[KEY_HOME_HORIZON_MODE] = mode.name }
    }

    fun gitsaweReminderBlocking(context: Context): Boolean =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                gitsaweReminder(context).first()
            }
        }.getOrDefault(true)

    fun gitsaweReminderTime(context: Context): Flow<Int> =
        context.settingsDataStore.data.map {
            it[KEY_GITSAWE_REMINDER_TIME] ?: DEFAULT_GITSAWE_REMINDER_MIN
        }

    suspend fun setGitsaweReminderTime(context: Context, minuteOfDay: Int) {
        context.settingsDataStore.edit {
            it[KEY_GITSAWE_REMINDER_TIME] = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        }
    }

    fun gitsaweReminderTimeBlocking(context: Context): Int =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                gitsaweReminderTime(context).first()
            }
        }.getOrDefault(DEFAULT_GITSAWE_REMINDER_MIN)

    // ---- የመሃል ጸሎት — the in-between breath prayer -----------------------------
    //
    // Once a day, at a random moment between the prayer hours, a one-line
    // nudge to pray. The scheduler needs three facts: whether the nudge is on,
    // when a prayer hour was last recorded (the window opens 10 minutes after
    // it), and the last day the nudge fired (so it never fires twice).

    /** The once-a-day in-between prayer nudge. On by default. */
    fun breathReminder(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_BREATH_REMINDER] ?: true }

    suspend fun setBreathReminder(context: Context, value: Boolean) {
        context.settingsDataStore.edit { it[KEY_BREATH_REMINDER] = value }
    }

    fun breathReminderBlocking(context: Context): Boolean =
        runCatching { kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { breathReminder(context).first() } }
            .getOrDefault(true)

    /** "yyyy-MM-dd" of the last day the nudge fired; empty if never. */
    fun breathLastFiredDayBlocking(context: Context): String =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                context.settingsDataStore.data.map { it[KEY_BREATH_LAST_FIRED] ?: "" }.first()
            }
        }.getOrDefault("")

    /**
     * Atomically reserve today's one-per-day breath reminder delivery.
     * DataStore serializes edits, so overlapping broadcasts cannot both win.
     */
    suspend fun claimBreathReminderDay(context: Context, day: String): Boolean {
        var claimed = false
        context.settingsDataStore.edit { prefs ->
            if ((prefs[KEY_BREATH_LAST_FIRED] ?: "") != day) {
                prefs[KEY_BREATH_LAST_FIRED] = day
                claimed = true
            }
        }
        return claimed
    }

    suspend fun setBreathLastFiredDay(context: Context, day: String) {
        context.settingsDataStore.edit { it[KEY_BREATH_LAST_FIRED] = day }
    }

    // ---- Special-habit reminders (ምጽዋት / ንስሐ) ------------------------------
    //
    // Each has an on/off switch, a time of day, and a HabitSchedule saying
    // which days it is due. Blocking variants exist for the scheduler, which
    // arms alarms outside any coroutine (same shape as streakReminderTime).

    private val scheduleJson = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }

    private fun decodeSchedule(raw: String?, fallback: com.sinq.app.model.HabitSchedule) =
        raw?.let {
            runCatching {
                scheduleJson.decodeFromString<com.sinq.app.model.HabitSchedule>(it)
            }.getOrNull()
        } ?: fallback

    // Decode a stored list, or migrate the one legacy reminder into a single
    // entry when the list has never been written. On a fresh install there is
    // no legacy key either, so the migrated entry simply carries the built-in
    // defaults (alms: Sunday 09:00, off; repentance: Saturday 19:00, on).
    private fun readReminders(
        prefs: androidx.datastore.preferences.core.Preferences,
        listKey: androidx.datastore.preferences.core.Preferences.Key<String>,
        legacyEnabledKey: androidx.datastore.preferences.core.Preferences.Key<Boolean>,
        legacyEnabledDefault: Boolean,
        legacyTimeKey: androidx.datastore.preferences.core.Preferences.Key<Int>,
        legacyTimeDefault: Int,
        legacyScheduleKey: androidx.datastore.preferences.core.Preferences.Key<String>,
        legacyScheduleDefault: com.sinq.app.model.HabitSchedule,
    ): List<com.sinq.app.model.SpecialReminder> {
        prefs[listKey]?.let { raw ->
            return runCatching {
                scheduleJson.decodeFromString<List<com.sinq.app.model.SpecialReminder>>(raw)
            }.getOrDefault(emptyList())
        }
        return listOf(
            com.sinq.app.model.SpecialReminder(
                id = "migrated",
                label = "",
                schedule = decodeSchedule(prefs[legacyScheduleKey], legacyScheduleDefault),
                minute = prefs[legacyTimeKey] ?: legacyTimeDefault,
                enabled = prefs[legacyEnabledKey] ?: legacyEnabledDefault,
            ),
        )
    }

    fun almsReminders(context: Context): Flow<List<com.sinq.app.model.SpecialReminder>> =
        context.settingsDataStore.data.map {
            readReminders(
                it, KEY_ALMS_REMINDERS,
                KEY_ALMS_REMINDER, false,
                KEY_ALMS_REMINDER_TIME, DEFAULT_ALMS_REMINDER_MIN,
                KEY_ALMS_SCHEDULE, com.sinq.app.model.HabitSchedule.DEFAULT_ALMS,
            )
        }

    fun repentanceReminders(context: Context): Flow<List<com.sinq.app.model.SpecialReminder>> =
        context.settingsDataStore.data.map {
            readReminders(
                it, KEY_REPENTANCE_REMINDERS,
                KEY_REPENTANCE_REMINDER, true,
                KEY_REPENTANCE_REMINDER_TIME, DEFAULT_REPENTANCE_REMINDER_MIN,
                KEY_REPENTANCE_SCHEDULE, com.sinq.app.model.HabitSchedule.DEFAULT_REPENTANCE,
            )
        }

    suspend fun setAlmsReminders(context: Context, list: List<com.sinq.app.model.SpecialReminder>) {
        context.settingsDataStore.edit { it[KEY_ALMS_REMINDERS] = scheduleJson.encodeToString(list) }
    }

    suspend fun setRepentanceReminders(
        context: Context,
        list: List<com.sinq.app.model.SpecialReminder>,
    ) {
        context.settingsDataStore.edit {
            it[KEY_REPENTANCE_REMINDERS] = scheduleJson.encodeToString(list)
        }
    }

    /**
     * አስራት reminders. Unlike alms and repentance there is no legacy single
     * reminder to migrate — the feature arrived as a list — so an unwritten key
     * simply means no reminders yet, and the person adds the first one.
     */
    fun titheReminders(context: Context): Flow<List<com.sinq.app.model.SpecialReminder>> =
        context.settingsDataStore.data.map { prefs ->
            prefs[KEY_TITHE_REMINDERS]?.let { raw ->
                runCatching {
                    scheduleJson.decodeFromString<List<com.sinq.app.model.SpecialReminder>>(raw)
                }.getOrDefault(emptyList())
            } ?: emptyList()
        }

    suspend fun setTitheReminders(context: Context, list: List<com.sinq.app.model.SpecialReminder>) {
        context.settingsDataStore.edit { it[KEY_TITHE_REMINDERS] = scheduleJson.encodeToString(list) }
    }

    fun titheRemindersBlocking(context: Context): List<com.sinq.app.model.SpecialReminder> =
        runCatching { kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { titheReminders(context).first() } }
            .getOrDefault(emptyList())

    fun almsRemindersBlocking(context: Context): List<com.sinq.app.model.SpecialReminder> =
        runCatching { kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { almsReminders(context).first() } }
            .getOrDefault(emptyList())

    fun repentanceRemindersBlocking(context: Context): List<com.sinq.app.model.SpecialReminder> =
        runCatching { kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { repentanceReminders(context).first() } }
            .getOrDefault(emptyList())

    /** Whether any alms entry is enabled — drives the Settings state subtitle. */
    fun almsReminder(context: Context): Flow<Boolean> =
        almsReminders(context).map { list -> list.any { it.enabled } }

    /** Whether any repentance entry is enabled. */
    fun repentanceReminder(context: Context): Flow<Boolean> =
        repentanceReminders(context).map { list -> list.any { it.enabled } }

    // The entry ids the scheduler last armed, so it can cancel any that the
    // person has since deleted or disabled. Stored as a newline-joined string.
    fun scheduledIds(
        context: Context,
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
    ): Set<String> =
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                context.settingsDataStore.data.first()[key]
                    ?.split('\n')?.filter { it.isNotBlank() }?.toSet() ?: emptySet()
            }
        }.getOrDefault(emptySet())

    fun setScheduledIds(
        context: Context,
        key: androidx.datastore.preferences.core.Preferences.Key<String>,
        ids: Set<String>,
    ) {
        runCatching {
            kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) {
                context.settingsDataStore.edit { it[key] = ids.joinToString("\n") }
            }
        }
    }

    val KEY_ALMS_SCHEDULED_IDS_PUBLIC get() = KEY_ALMS_SCHEDULED_IDS
    val KEY_REPENTANCE_SCHEDULED_IDS_PUBLIC get() = KEY_REPENTANCE_SCHEDULED_IDS
    val KEY_TITHE_SCHEDULED_IDS_PUBLIC get() = KEY_TITHE_SCHEDULED_IDS
    val KEY_VOW_SCHEDULED_IDS_PUBLIC get() = KEY_VOW_SCHEDULED_IDS
    val KEY_PENANCE_SCHEDULED_IDS_PUBLIC get() = KEY_PENANCE_SCHEDULED_IDS

    /** null when no tour has ever run here — a first install, or an old build. */
    fun lastTourVersion(context: Context): Flow<Int?> =
        context.settingsDataStore.data.map { it[KEY_LAST_TOUR_VERSION] }

    suspend fun setLastTourVersion(context: Context, versionCode: Int) {
        context.settingsDataStore.edit { it[KEY_LAST_TOUR_VERSION] = versionCode }
    }

    // ---- Quiet hours --------------------------------------------------------
    //
    // A window in which reminders stay silent. Stored as minutes past midnight
    // so a window that crosses midnight (22:00 → 06:00) is just start > end.

    /** Minutes past midnight; defaults to 22:00–06:00, off unless enabled. */
    fun quietHours(context: Context): Flow<QuietHours> =
        context.settingsDataStore.data.map {
            QuietHours(
                enabled = it[KEY_QUIET_ENABLED] ?: false,
                startMinute = it[KEY_QUIET_START] ?: (22 * 60),
                endMinute = it[KEY_QUIET_END] ?: (6 * 60),
            )
        }

    suspend fun setQuietHours(context: Context, value: QuietHours) {
        context.settingsDataStore.edit {
            it[KEY_QUIET_ENABLED] = value.enabled
            it[KEY_QUIET_START] = value.startMinute.coerceIn(0, 24 * 60 - 1)
            it[KEY_QUIET_END] = value.endMinute.coerceIn(0, 24 * 60 - 1)
        }
    }

    /**
     * Whether quiet hours cover this very moment.
     *
     * Every reminder in the app consults this before alerting: the ringing
     * prayer alarms, and — since they were the obvious omission — the nightly,
     * ግጻዌ, ሕሊና, ምጽዋት, ንስሐ, አስራት and ስዕለት notifications too. The rule they all
     * follow is the same: re-arm the chain first, then stay silent. A quiet
     * window suppresses one occurrence; it never stops the schedule, or
     * tomorrow's reminder would be lost along with tonight's.
     */
    fun inQuietHoursNow(context: Context): Boolean {
        val now = java.time.LocalTime.now()
        return quietHoursBlocking(context).covers(now.hour * 60 + now.minute)
    }

    /** Blocking read for the alarm receiver, which has no coroutine scope. */
    fun quietHoursBlocking(context: Context): QuietHours =
        runCatching { kotlinx.coroutines.runBlocking(kotlinx.coroutines.Dispatchers.IO) { quietHours(context).first() } }
            .getOrDefault(QuietHours())

    fun onboarded(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_ONBOARDED] ?: false }

    fun onboardingStep(context: Context): Flow<Int> =
        context.settingsDataStore.data.map { it[KEY_ONBOARDING_STEP] ?: 0 }

    suspend fun setOnboardingStep(context: Context, step: Int) {
        context.settingsDataStore.edit { it[KEY_ONBOARDING_STEP] = step.coerceIn(0, 2) }
    }

    suspend fun setOnboarded(context: Context) {
        context.settingsDataStore.edit {
            if (it[KEY_FOLLOW_SYSTEM_FONT_SCALE] == null && it[KEY_ONBOARDED] != true) {
                it[KEY_FOLLOW_SYSTEM_FONT_SCALE] = true
            }
            it[KEY_ONBOARDED] = true
            it[KEY_ONBOARDING_STEP] = 0
            it[KEY_SHOW_HOME_REMINDER_SETUP] = false
        }
    }

    fun showHomeReminderSetup(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_SHOW_HOME_REMINDER_SETUP] ?: false }

    suspend fun dismissHomeReminderSetup(context: Context) {
        context.settingsDataStore.edit { it[KEY_SHOW_HOME_REMINDER_SETUP] = false }
    }

    /**
     * Whether the reader still has to be told that an arriving hour vibrates
     * rather than rings — see [AlarmAlert].
     *
     * Raised once the notification permission is in place and not before: until
     * then there is nothing that can ring, and a notice about the manner of an
     * alarm that cannot fire is noise. Shown once, and never to someone who has
     * already chosen for themselves.
     *
     * **Absent means "not yet told", not "nothing to tell"** — hence `?: true`
     * rather than arming this at onboarding. The readers who most need the
     * notice are the ones already installed when the default changed: their
     * alarms rang until they updated and will vibrate afterwards, and they will
     * never onboard again. Anyone who had picked an alert of their own is spent
     * silently by the caller.
     */
    fun showAlarmSoundNotice(context: Context): Flow<Boolean> =
        context.settingsDataStore.data.map { it[KEY_SHOW_ALARM_SOUND_NOTICE] ?: true }

    suspend fun dismissAlarmSoundNotice(context: Context) {
        context.settingsDataStore.edit { it[KEY_SHOW_ALARM_SOUND_NOTICE] = false }
    }
}

/** Automatically cancel reminder notifications after the user's chosen retention period. */
fun NotificationCompat.Builder.applyNotificationTimeout(context: Context): NotificationCompat.Builder {
    val minutes = SettingsRepository.notificationTimeoutMinutesBlocking(context)
    if (minutes > 0) {
        setTimeoutAfter(minutes * 60_000L)
    }
    return this
}

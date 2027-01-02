package com.sinq.app.ui.strings

import androidx.compose.runtime.staticCompositionLocalOf
import com.sinq.app.data.Language
import com.sinq.app.ui.reading.geezNumeral

/**
 * All app-chrome strings in both languages. Prayer content (hour names, psalm
 * text, gospels) is never translated — it stays in Amharic as data.
 */
interface Strings {
    /** True for the Amharic chrome — lets bilingual UI (What's New, the memento
     *  mori gloss) pick the right member of a language pair. */
    val isAmharic: Boolean
    val languageMode: Language get() = if (isAmharic) Language.AMHARIC else Language.ENGLISH
    val back: String
    val tabHome: String
    val tabSearch: String
    val tabBookmarks: String
    val tabJourney: String
    val tabSettings: String
    val tabLibrary: String

    val libraryTitle: String
    val librarySubtitle: String
    val wudaseScheduleSubtitle: String
    val zewotrSubtitle: String
    val scripturesTitle: String
    val scripturesSubtitle: String
    val bahreHasabTitle: String
    val bahreHasabSubtitle: String
    val bahreHasabCurrentYear: String
    val bahreHasabCycleValues: String
    val bahreHasabFasika: String
    val annualTable: String
    val sundayCycleTitle: String
    val sundayCycleSubtitle: String
    val sundayMezmurTitle: String
    val supplicationLabel: String
    fun memorialDay(day: Int): String
    val newTestamentLabel: String
    /**
     * A `canon.json` section key as the Church names it. Unknown keys return the
     * key itself, which is visible enough to be reported rather than shipped.
     */
    fun canonSection(key: String): String
    val oldTestamentLabel: String
    val bibleTitle: String
    val chapterUnit: String
    val bookGroupGospels: String
    val bookGroupActs: String
    val bookGroupPaul: String
    val bookGroupCatholic: String
    val bookGroupRevelation: String

    val gitsaweTitle: String
    val gitsaweKicker: String
    /** "መጽሐፈ ግጻዌ ገጽ ፫፻፶፪" — the printed page a day was transcribed from. */
    fun gitsaweSourcePage(pages: List<Int>): String
    val srcDaily: String
    val srcSeasonal: String
    val srcMonthly: String
    val noGitsaweToday: String
    val gitsaweOpenNotAvailable: String
    val gitsaweChangeDay: String
    val previousDay: String
    val nextDay: String
    // The dedicated passage page a ግጻዌ section opens on, and the ቀጥል strip
    // at its foot — two chips on a psalm, three on a gospel.
    /** Said of a link that leaves the app — the Fathers live on the web. */
    val opensOutside: String
    /** ንባብ's second face: the map of the books, and a plan that can be finished. */
    val readingAdd: String
    fun readingConflict(other: String): String
    fun readingPerDay(minutes: String): String
    fun readingCost(verses: String, days: String): String
    val readingKeeping: String
    val readingAdjust: String
    val readingOwnTitle: String
    val readingOwnMake: String
    val readingOwnMakeDesc: String
    val readingOwnGroup: String
    val readingOwnBooks: String
    val readingOwnAll: String
    val readingOwnNone: String
    val readingOwnPerDay: String
    val readingOwnLength: String
    val readingOwnName: String
    val readingOwnShorterDay: String
    val readingOwnLongerDay: String
    val readingOwnFewerDays: String
    val readingOwnMoreDays: String
    val readingOwnKeeps: String
    val readingOwnDelete: String
    fun readingOwnMinutes(n: String): String
    fun readingOwnDays(n: String): String
    fun readingOwnCount(books: String, chapters: String): String
    val readingBegin: String
    val readingWholeBible: String
    val readingSuggested: String
    val readingOtherPlans: String
    val readingEnds: String
    val readingFirst: String
    val sundayOther: String
    val prayNext: String
    val catenaNotice: String
    val searchPlaces: String
    val searchReferenceHint: String
    val noResultsBody: String
    fun readingPlanLine(minutes: String, days: String): String
    val readingMapTitle: String
    fun readingChaptersOf(read: String, total: String): String
    fun readingBooksDone(n: String): String
    fun readingInBook(book: String, left: String): String
    fun readingSectionLeft(section: String, left: String): String
    fun readingWeekDays(days: String): String
    val readingMap: String
    val readingCompleteTitle: String
    fun readingCompleteBody(days: String): String
    val readingRestart: String
    val readingNothingToday: String
    fun readingBookChapters(read: String, total: String): String
    fun readingOpenChapter(n: String): String
    val readingPsalterAlongside: String
    val goToBook: String
    val goToChapter: String
    val ok: String
    val synaxariumTitle: String
    val synaxariumKicker: String
    /** The ስንክሳር of a day other than today, e.g. "የሐምሌ 8 ስንክሳር". */
    fun synaxariumFor(dateLabel: String): String

    /** Language of the closing ጸሎት, and the hint that tapping switches it. */
    val closingPrayerGeez: String
    val closingPrayerAmharic: String
    val closingPrayerSwitchHint: String

    val todayLabel: String
    val habitsHeader: String
    val habitPrayer: String
    val habitSynaxarium: String
    val habitChurch: String
    val habitProstrate: String
    val habitBible: String
    val manageHabits: String
    val newHabit: String
    val habitNameLabel: String
    val less: String
    val more: String
    val manage: String
    val noRecordOnDay: String

    // The Journey metric: distinct days with prayer in the current period —
    // the Ethiopian month, or the running fast. Never a consecutive count.
    /** "23 days of prayer this month" (handles 0 with its own quiet wording). */
    fun journeyMonthLine(days: Int): String
    /** "Day 18 of ዐቢይ ጾም — prayed 16 days". Fast names are content, in Amharic. */
    fun journeyFastLine(fastName: String, dayOfFast: Int, daysPrayed: Int): String
    /** Today's candle, described for the hero line and screen readers. */
    val journeyTodayLit: String
    val journeyTodayUnlit: String
    /** Shown after one or more missed days — a welcome, never a loss notice. */
    val welcomeBack: String
    /** Per-habit summary row: "12 days this month". */
    /** "፲፰/፴" — days kept of days asked for, in the numerals the app writes. */
    fun keptOf(kept: Int, of: Int): String
    fun daysThisMonth(n: Int): String
    /** Header over the year heatmap — the main historical view. */
    val yearJourneyHeader: String
    val monthJourneyHeader: String
    /** Legend label for the fasting-season wash on the heatmap. */
    val fastLegendLabel: String

    val nowPrayer: String
    /** The chip on ቤት's prayer hero: this hour, right now. */
    val nowChip: String
    val continueReading: String

    // Phrases the screens used to carry inside themselves.
    val catenaOfflineBody: String
    val actionFailed: String
    val dayNoPrayers: String
    val dayOnePrayer: String
    fun dayPrayers(level: Int): String
    val fastingDayLower: String
    val heatLess: String
    val heatThreePlus: String
    val heatFasting: String
    val heatFull: String
    fun prayedInWeeks(days: Int, weeks: Int): String
    fun weekSummary(prayed: Int, fasts: Int): String
    fun hoursPrayedOnDay(count: Int): String
    val noPrayerRecorded: String
    fun hoursShort(count: Int): String
    fun sayingNumber(geez: String, number: Int?): String
    val sayingsSource: String
    val sayingsCredit: String
    val filterSaved: String
    val suggestedByTime: String
    val close: String
    val computusCalculate: String
    val pickYear: String
    val computusFormulae: String
    val ameteAlemLabel: String
    val evangelistLabel: String
    val medebLabel: String
    val wenberLabel: String
    val abekteLabel: String
    val metqiLabel: String
    val metqiDateLabel: String
    val mebajaHamerLabel: String
    val librarySectionScripture: String
    val librarySectionChurch: String
    val librarySectionMarks: String
    val psalmWord: String
    val startReading: String
    val readingContinue: String
    val readingAgain: String
    val fifteenMinutesADay: String
    fun calendarDay(day: Int): String
    val linkFailed: String
    val homeGraphTitle: String
    val readingPreviewText: String
    val typographyHeader: String
    val misbakLanguageTitle: String
    val resetReader: String
    val prayerListDesc: String
    val fastingDesc: String
    val quoteLockscreenTitle: String
    val quoteTestSent: String
    val sendTest: String
    val textSmaller: String
    val textLarger: String
    fun sectionsCount(count: Int): String
    val gospelTag: String
    fun openHour(name: String): String
    val weekHasToday: String
    fun scriptureBooksCount(count: Int): String
    fun scriptureHubSubtitle(files: Int): String
    val oldTestamentDesc: String
    val newTestamentDesc: String
    fun psalmTag(n: Int): String
    val psalterHubDesc: String
    fun canonNote(files: Int): String
    fun seasonDay(day: Int, of: Int): String
    fun seasonWeekDay(week: Int, day: Int, of: Int): String
    val seasonNineveh: String
    val seasonLent: String
    val seasonFifty: String
    val seasonTsige: String
    val seasonProphets: String
    val seasonFilseta: String

    val hoursHeader: String

    val contents: String
    val bookmarkAction: String
    /** The selection bar's own two words — short, because they sit under icons. */
    val markAction: String
    /** The edition's own cross references, and the chapter stepper's two ends. */
    val crossRefsTitle: String
    /** The selection bar's reference action, with how many the verse carries. */
    fun crossRefsAction(n: Int): String
    val commentaryAction: String
    /** The Catena page, and the tradition it is asked to show. */
    val catenaEarlyFathers: String
    val catenaOpenInBrowser: String
    /** ስንክሳር's own row in ቤተ መጻሕፍት. */
    val synaxariumLibrarySubtitle: String
    val sinksarAmharic: String
    val sinksarGeez: String
    val sinksarEnglish: String
    val sinksarAnnualFeasts: String
    val sinksarMonthlyFeasts: String
    val sinksarReading: String
    fun mezmurFullHymn(book: String): String
    val readingStartAction: String
    val readingStartBody: String
    val readingReminderChannel: String
    val readingReminderTitle: String
    fun readingReminderBody(day: Int, passages: String): String
    fun readingReminderPlain(day: Int): String
    /** Headline and body when the plan is waiting on a day that was missed. */
    val readingResumeTitle: String
    fun readingResumeBody(day: Int, passages: String): String
    fun readingResumePlain(day: Int): String
    val settingsReadingReminder: String
    val settingsReadingReminderDesc: String
    val addReminderTime: String
    /** ሥርዓተ ማኅሌት — the orders of service sung on a feast. */
    val mahletTitle: String
    val mahletSubtitle: String
    val mahletVigil: String
    /** The heading over the feasts that fall on no fixed date. */
    val mahletMovable: String
    val mahletDawn: String
    /** The label for any kind of order — ዋዜማ, ነግሥ, አንገርጋሪ, and the rarer ones. */
    fun mahletKindLabel(kind: String): String
    /** The book's own text, numbered as edition nought so the editions count from it. */
    val mahletBookText: String
    /** "እትም ፫" — the nth Telegram edition of an order. */
    fun mahletEdition(n: Int): String
    /** Set between a part and the one it may be sung in place of. */
    val mahletOr: String
    /** "ዘንድሮ ሚያዝያ ፲፱" — when a movable feast falls this year. */
    fun mahletThisYearOn(date: String): String
    /** An edition that is the order's Amharic: "ትርጉም", or "ትርጉም ፪" when there are several. */
    fun mahletTranslation(n: Int, of: Int): String
    /** The row at the foot of an order naming where its text came from. */
    val mahletSource: String
    /** A post folded into the text named before it, being the same text again. */
    val mahletRepeats: String
    fun mahletParts(n: Int): String
    val mahletNone: String
    val mahletSearchHint: String
    val mahletBookTextPlain: String
    fun mahletOrders(n: Int): String
    val mahletToday: String
    val mahletUndated: String
    val mahletTsige: String
    fun mahletTsigeSubtitle(n: Int): String
    fun mahletTsigeThisYear(year: Int): String
    val mahletTsigeOtherYearsBody: String

    // መጽሐፈ ቅዳሴ
    val kidaseTitle: String
    val kidaseSubtitle: String
    val kidaseToday: String
    val kidaseOfDay: String
    val kidaseRead: String
    val kidaseGeezOnly: String
    fun kidaseTimes(times: Int): String
    val booksTitle: String
    val booksSubtitle: String
    fun booksCount(n: Int): String
    fun booksChapters(n: Int): String
    val booksInAmharic: String
    val booksBilingual: String
    fun booksOtherRecension(title: String): String
    val booksFullHymn: String
    fun pageOfTotal(current: Int, total: Int): String
    val jumpToPage: String
    val nextChapter: String
    /** ምልክቶቼ — the one home for bookmarks, highlights and passage notes. */
    val marksTitle: String
    val marksTabBookmarks: String
    val marksTabHighlights: String
    val marksTabNotes: String
    val marksExported: String
    val noMarksTitle: String
    /** How a single psalm is named in a citation, and the two Psalter editions. */
    val psalmName: String
    val amharicEdition: String
    val noteAction: String
    /** ቅንብሮች › ንባብ › ቅዳና አጋራ. */
    val copyFormatTitle: String
    val copyFormatSubtitle: String
    val sinksarPunctuation: String
    val sinksarPunctuationDesc: String
    val copyVerseNumbers: String
    val copyReference: String
    val copyEdition: String
    val copyAppAttribution: String
    val copyAppAttributionSubtitle: String
    val shareCardAction: String
    val copySignatureNote: String
    val highlightNamesTitle: String
    val highlight: String
    fun highlightColor(colorKey: String): String
    val removeHighlight: String

    val searchHint: String
    val noResults: String
    /** "ሌሎቹን ፲፬ አሳይ" — the rest of a long group of matches. */
    fun searchShowMore(remaining: Int): String
    val recentSearches: String
    val clearAction: String
    // The nightly nudge. Its wording never depends on history — no streak to
    // keep, nothing to lose; the invitation is the same on day 1 and day 1000.
    val nightReminderTitle: String
    val nightReminderBody: String
    /** Body on a fasting day (a fast period or the ረቡዕ/ዓርብ rule). */
    val nightReminderFastBody: String
    /** Body on a feast; the feast name is content and stays in Amharic. */
    fun nightReminderFeastBody(feast: String): String
    /** Appended when core daily items have not yet been checked off. */
    fun nightReminderPending(items: String): String
    val nightReminderChannel: String
    val gitsaweReminderTitle: String
    val gitsaweReminderBody: String
    val gitsaweChannelName: String
    val settingsGitsaweReminder: String
    val settingsNightReminder: String
    val dailyQuoteLockscreen: String
    val dailyQuoteChannelName: String
    val dailyQuoteTitle: String
    val dailyQuoteSample: String
    val dailyQuoteLockscreenPrompt: String
    val dailyQuoteSettingsAction: String
    val dailyQuoteTimeTitle: String
    val notificationTimeoutTitle: String
    fun notificationTimeoutOption(minutes: Int): String
    val anotherSaying: String
    val desertFathersHubTitle: String
    val desertFathersLibrarySubtitle: String
    val desertFathersViewAll: String
    val monasticGlossaryTitle: String

    val bookmarksTitle: String
    val noBookmarksTitle: String
    val noBookmarksBody: String
    val removeAction: String
    val bookmarkGroupScripture: String
    val bookmarkGroupSynaxarium: String

    val settingsTitle: String
    val prayerSettingsTitle: String
    val remindersSettingsTitle: String
    // The Reminders page's three groups: what arrives daily, what concerns
    // giving, and how any of it is allowed to sound.
    val remindersGroupDaily: String
    val remindersGroupGiving: String
    val remindersOff: String
    /** Said when the prayer hours themselves will not ring, whatever else does. */
    val noHourWillRingTitle: String
    val noHourWillRingBody: String
    val noHourWillRingAction: String
    val noBackupYet: String
    val backedUpToday: String
    val backedUpYesterday: String
    fun backedUpDays(days: Long): String
    /** The text-size stepper. Distinct from the font NAME above it. */
    val fontSizeLabel: String
    val twoPaneReadingTitle: String
    val twoPaneReadingSubtitle: String
    val lineSpacingLabel: String
    val textAlignmentLabel: String
    val alignJustified: String
    val alignLeft: String
    val alignRight: String
    val alignCenter: String
    val lineCompact: String
    val lineNormal: String
    val lineRelaxed: String
    val backgroundRestrictedTitle: String
    val allowBackground: String
    val addName: String
    val appearance: String
    val themeSystem: String
    val themeLight: String
    val themeDark: String
    val themeVigilBlack: String
    val keepScreenOn: String
    val languageLabel: String
    val langBilingual: String
    val langSystem: String
    val langAmharic: String
    val langEnglish: String
    val customizePrayers: String
    val reminderModes: String
    val whatsNew: String
    val licensesTitle: String
    val feedbackTitle: String
    val feedbackSubtitle: String
    val feedbackCta: String
    val about: String
    val aboutSinq: String
    val helpAndFeedback: String
    val helpAndFeedbackSubtitle: String
    val alarmSection: String
    /** The one-time notice that an arriving hour vibrates rather than rings. */
    val alarmVibratesTitle: String
    val alarmVibratesBody: String
    val alarmTurnOnSound: String
    val alarmKeepVibrating: String
    val alertSoundVibrate: String
    val alertSoundOnly: String
    val alertVibrateOnly: String
    val alertSilent: String
    val soundPreview: String
    val stopSoundPreview: String
    val soundLabel: String
    val soundAlarm: String
    val soundRingtone: String
    val soundNotification: String

    // The About page body is deliberately not part of this interface — it ships in English only,
    // so it lives on EnglishStrings alone. `about` above is the Settings row label and stays translated.

    val modesTitle: String
    val remindersNotFiring: String
    val deleteModeTitle: String
    fun deleteModeBody(name: String, count: Int): String
    val delete: String
    val cancel: String
    fun remindersOn(count: Int): String
    val newModeName: String

    val modeNameLabel: String
    val resetTimes: String
    val addReminder: String
    val save: String
    val noDaySelected: String
    val daysSummaryDaily: String

    val customizeTitle: String
    val customizeIntro: String
    val resetLayout: String
    val moveUp: String
    val moveDown: String

    val alarmPrayerTime: String
    val openPrayer: String
    val dismiss: String
    val reminderReached: String
    val itsTime: String
    /** The alarm headline when the hour is known: "ሰርክ ደርሷል" — the prayer has
     *  arrived, not merely the clock. Falls back to [itsTime] unnamed. */
    fun hourArrived(hourName: String): String
    val openShort: String
    val donePrompt: String
    val yesAction: String
    val shareAction: String

    // Psalter page + Home library row
    val psalterTitle: String
    val wholePsalter: String
    val dailyPsalms: String
    /** The Psalter's Sunday state: no daily division is appointed — a fact, not a promise. */
    val noSundayDivision: String
    val sundayCanticlesTitle: String
    val sundayCanticlesBody: String
    /** Generic in-progress label while a card's content loads. */
    val loadingLabel: String
    val zewotrTselot: String
    val wudaseMariam: String
    val wudaseLangAmharic: String
    val wudaseLangGeez: String
    fun psalterEditionSwitch(other: String): String
    val contentUnavailable: String
    val retryAction: String
    val mementoMoriGloss: String
    val fastingUpcoming: String
    val fastingTitle: String
    val fastingToday: String
    val fastingWeekly: String
    val fastingWeeklyNote: String
    fun fastingDays(n: Int): String
    fun fastingDayOf(day: Int, total: Int): String
    val restorePreviewTitle: String
    val restoreNothingNew: String
    val restoreMergeNote: String
    fun backupCreated(date: String): String
    fun backupContains(days: Int, bookmarks: Int, highlights: Int): String
    fun restoreWillAdd(days: Int, bookmarks: Int): String
    val backupTitle: String
    val backupExport: String
    val backupImport: String
    val backupSaved: String
    val backupFailed: String
    val restoreDone: String
    val restoreFailed: String
    val restoreOptionMerge: String
    val restoreOptionReplace: String
    val restorePreviousState: String
    val restorePreviousStateDesc: String
    val safetyBackupRestored: String
    val previousYear: String
    val nextYear: String
    val quietHours: String
    val quietHoursDesc: String
    fun quietHoursRange(from: String, to: String): String
    val filterAll: String
    /** Screen-reader state for a completed habit dot. */
    val doneLabel: String
    val currentHourBadge: String
    val remindersDayTitle: String
    fun reminderKindLabel(kind: com.sinq.app.data.DaySchedule.Kind): String
    val reminderSilenced: String
    val reminderNotToday: String
    val introLevelTitle: String
    val introLevelBody: String
    fun introLevelDesc(level: com.sinq.app.data.PrayerLevel): String
    val introLevelFooter: String
    val previousHour: String
    val nextHour: String
    val copyAction: String
    val copiedToast: String
    val readingFontTitle: String
    val readingFontSubtitle: String
    val fontFamilyLabel: String
    fun fontStepLabel(sp: Int): String
    val fontAbyssinica: String
    fun psalmRange(from: Int, to: Int): String
    val snooze: String
    /** How long አሳድር postpones an hour, and what it says when it does. */
    val snoozeLengthTitle: String
    fun snoozeMinutesLabel(n: Int): String
    fun snoozedUntil(hourName: String, time: String): String
    fun snoozedUntilPlain(time: String): String
    fun snoozedTimes(n: Int): String
    val snoozeLastOne: String
    val addPsalm: String
    val choosePsalm: String
    val remove: String
    val manageHours: String
    val newHour: String
    /** The row menu on ሰዓታት, and what a hidden hour says instead of a time. */
    val moreActions: String
    val hourNameLabel: String
    val rename: String

    val journeyViewTitle: String
    val journeyViewGrid: String
    val journeyViewList: String
    val followSystemFontScaleTitle: String
    val followSystemFontScaleSubtitle: String
    val fastingDayLabel: String


    // Profile (local only)
    val profileSection: String
    val yourNameLabel: String
    val christianNameLabel: String
    val introNameTitle: String
    val introNameBody: String
    fun greeting(name: String): String

    // First-launch intro
    val introTitle: String
    val introBody: String
    val introOfflineTitle: String
    val introOfflineBody: String
    val introRemindersTitle: String
    val introRemindersBody: String
    val introJourneyTitle: String
    val introJourneyBody: String
    val introPsalterTitle: String
    val introPsalterBody: String
    val tutorial: String
    val tutorialAskTitle: String
    val tutorialAskBody: String
    val userGuide: String
    val userGuideSubtitle: String
    val showTutorial: String
    val gotIt: String
    val getStarted: String
    val next: String
    val skip: String
    val onboardingStepLanguageTitle: String
    val onboardingStepTypographyTitle: String
    val onboardingStepRemindersTitle: String
    val onboardingReminderOptIn: String
    val onboardingReminderOptInDesc: String

    // Battery-optimization help
    val batteryHelp: String
    val batteryHelpIntro: String
    val batteryStepUnrestrict: String
    val batteryStepUnrestrictBody: String
    val batteryStepAutostart: String
    val batteryStepAutostartBody: String
    val openSettings: String
    val remindersNotFiringTitle: String

    /** What the checklist of ማስታወሻ አይሰራም? says of this phone. */
    val alarmChecksTitle: String
    val alarmCheckHours: String
    val alarmCheckHoursOn: String
    val alarmCheckAllowed: String
    val alarmTestTitle: String
    val alarmTestBody: String
    val alarmTestAction: String
    val alarmTestArmed: String
    val alarmTestRinging: String
    val otherPhones: String
    val oemTecnoTitle: String
    val oemTecnoSteps: String
    val oemInfinixTitle: String
    val oemInfinixSteps: String
    val oemXiaomiTitle: String
    val oemXiaomiSteps: String
    val oemSamsungTitle: String
    val oemSamsungSteps: String
    val oemGenericTitle: String
    val oemGenericSteps: String
    val exactAlarmWarningTitle: String
    val exactAlarmWarningBody: String
    val grantExactAlarmPermission: String
    val reminderSetupTitle: String
    val reminderSetupNotifications: String
    val reminderSetupNotificationsBody: String
    val reminderSetupBattery: String
    val reminderSetupBatteryBody: String
    val enableAction: String
    val notNow: String
    val alertChoiceTitle: String
    val alertChoiceBody: String
    val alertChoiceAlarmTitle: String
    val alertChoiceAlarmBody: String
    val alertChoiceVibrateTitle: String
    val alertChoiceVibrateBody: String
    val alertChoiceNotificationTitle: String
    val alertChoiceNotificationBody: String

    /** Day-of-week short labels, Monday..Sunday (ISO order). */
    val dayLabels: List<String>

    /** Full weekday names, Monday..Sunday (ISO order). */
    val previousMonth: String
    val nextMonth: String
    val weekdayNames: List<String>

    /** Ethiopian month names, መስከረም..ጳጉሜን (1..13). */
    val ethMonths: List<String>

    /** Ethiopian era suffix (ዓ.ም). */
    val eraSuffix: String

    /** Gregorian month abbreviations, January..December. */
    val gregorianMonths: List<String>

    /** Whether to spell Gregorian months out; false falls back to dd/MM/yyyy. */
    val usesGregorianMonthNames: Boolean

    /** Liturgical season names, keyed by BahreHasab's season keys. */
    fun seasonName(key: String): String?
    fun seasonWithWeek(name: String, week: Int): String

    fun habitsCount(n: Int): String

    // Interaction labels a screen reader needs but a sighted user reads from
    // the chevron's direction alone.
    val expand: String
    val collapse: String

    // Settings groups. The screen is long enough that it has to be scannable by
    // heading rather than by reading every row.
    val settingsGroupReading: String
    val prayerLevelTitle: String
    val prayerLevelPsalm50Description: String
    val prayerLevelBeginningDescription: String
    val prayerLevelGrowthDescription: String
    val prayerLevelSteadfastDescription: String
    val prayerLevelFullDescription: String
    val settingsGroupData: String
    /** መዝገብ — the records the app keeps, as opposed to the alarms it rings. */
    val settingsGroupRecords: String
    val settingsGroupRecordsDesc: String
    val settingsGroupMore: String

    /**
     * Failure messages. Each one answers three questions in order: what
     * happened, whether the user's own data is affected, and what to do next.
     * A file picker returning a broken URI is not the user's problem to parse.
     */
    val backupFailedBody: String
    val restoreFailedBody: String
    val contentMissingTitle: String
    val contentMissingBody: String

    val shareFailed: String

    /** የዕለቱ ቅዳሴ — the day's appointed anaphora, at the foot of the ግጻዌ. */

    // Prayer list — people to remember in prayer.
    val prayerListTitle: String
    val editPerson: String
    val personNameLabel: String
    val prayerNoteLabel: String
    val noPrayerListTitle: String
    val noPrayerListBody: String
    /** The two groups the ጸሎተ ማርያም at the foot of the list already prays apart. */
    val prayerListLiving: String
    val prayerListDeparted: String
    fun prayerListCount(count: Int): String
    /** Just the number, in the script the language counts in. */
    fun countMark(count: Int): String
    fun personRemoved(name: String): String
    val undoAction: String

    // Scheduled intentions (ምጽዋት / ንስሐ): reminders configured in Settings.
    // Deliberately not habits — nothing is recorded or streaked.
    val settingsAlmsReminder: String
    val settingsRepentReminder: String
    val almsReminderTitle: String
    val almsReminderBody: String
    val almsChannelName: String
    val repentReminderTitle: String
    val repentReminderBody: String
    val repentChannelName: String

    // የመሃል ጸሎት — the once-a-day nudge to pray, not read, at an unplanned
    // moment between the hours. The prayer itself is content and never
    // translated; only this chrome is.
    val settingsBreathReminder: String
    val settingsBreathReminderDesc: String
    val breathReminderTitle: String
    val breathChannelName: String


    val scheduleWeekly: String
    val scheduleEveryOtherDay: String
    val scheduleMonthly: String
    /** Summary for a monthly schedule; [day] is an ETHIOPIAN month day (1..30). */
    fun monthlyOnDay(day: Int): String

    // A person can keep several ምጽዋት / ንስሐ reminders, each with its own name.
    val addSpecialReminder: String
    val reminderNameHintAlms: String
    val reminderNameHintRepent: String
    val untitledReminder: String
    // ── ማስታወሻ (journal) ──────────────────────────────────────────────────────

    val journalTitle: String
    val journalEmpty: String
    val journalTodayHeader: String
    val entryBodyHint: String
    val journalKindReflection: String
    val journalKindPassage: String
    val journalKindChecklist: String
    val journalKindKenona: String
    val journalKindConfession: String
    val journalFilterAll: String
    val journalKindReflectionDesc: String
    val kenonaPresetMetanias: String
    val kenonaPresetWudase: String
    val kenonaPresetPsalter: String
    val kenonaPresetHours: String
    val kenonaPresetKirielayson: String
    val kenonaPresetSynaxarium: String
    val checklistAddItemHint: String
    val checklistNotesHint: String
    val checklistReminderTitle: String
    val checklistChannelName: String
    val checklistHourMorning: String
    val checklistHourTerce: String
    val checklistHourNoon: String
    val checklistHourNone: String
    val checklistHourVespers: String
    val checklistHourCompline: String
    val checklistHourAnytime: String
    val checklistAlarmOn: String
    val checklistAlarmOff: String
    val checklistTaskDone: String
    val checklistTaskPending: String
    val deleteEntryConfirm: String
    /** The Church's day an entry was written on, joined for the entry header. */
    fun writtenOn(date: String): String
    val journalMonthHeader: String
    /** Shown in the entry header once the text is on disk. */
    val entrySaving: String
    val entrySaveFailed: String
    val entrySaved: String
    /** Reader menu: start a journal entry about the passage on screen. */
    val writeAboutThis: String

    // The passphrase gate.
    val journalLockTitle: String
    val journalLockPrompt: String
    val journalSetPassphrase: String
    val journalChangePassphrase: String
    val journalRemovePassphrase: String
    val journalRemovePassphraseConfirm: String
    val passphraseLabel: String
    val passphraseConfirmLabel: String
    val passphraseMismatch: String
    val passphraseWrong: String
    val passphraseTooShort: String
    val passphraseNoRecovery: String
    val unlockAction: String

    // The export picker.
    val exportChooseTitle: String
    val exportChooseBody: String
    val exportSectionHabits: String
    val exportSectionBookmarks: String
    val exportSectionHighlights: String
    val exportSectionPrayerList: String
    val exportSectionSetup: String
    val exportSectionOfferings: String
    val exportSectionJournal: String
    val exportJournalWarning: String
    val exportNothingChosen: String
    val continueAction: String
    // ── አስራት and ስዕለት ───────────────────────────────────────────────────────
    //
    // The two obligations the app keeps a record of. Amounts are shown in a
    // currency the person names themselves, so the label is a string, not a
    // hardcoded ብር.

    val titheReminderTitle: String
    val titheReminderBody: String
    val titheChannelName: String
    val vowReminderTitle: String
    val vowReminderBody: String
    val vowChannelName: String
    /** Notification body for a vow that still owes [amount]. */
    fun vowReminderOwing(amount: String): String
    val reminderNameHintTithe: String

    /** Currency shown until the person names their own. */
    val currencyDefault: String
    val currencyLabel: String

    // The አስራት page: a reckoning over a period, then the ledger behind it.
    val titheTitle: String
    val periodMonth: String
    val periodYear: String
    val titheIncome: String
    val titheOwed: String
    val titheSettledNote: String
    val tithePercentLabel: String
    val addIncome: String
    val addGiven: String
    val incomeLabel: String
    val givenLabel: String
    val amountLabel: String
    val noteLabel: String
    val dateLabel: String
    val titheLedgerHeader: String
    val noTitheEntries: String
    val titheRemindersRow: String
    val previousPeriod: String
    val nextPeriod: String

    // The ስዕለት page.
    val vowsTitle: String
    val vowsIntro: String
    val addVow: String
    val noVows: String
    val vowNameHint: String
    val vowPledged: String
    val vowSettled: String
    val vowOneTime: String
    val vowOneTimeDesc: String
    val recordPayment: String
    val vowPaymentsHeader: String
    val noVowPayments: String
    val deleteVowConfirm: String

    // Feast-anchored cadences, for a vow kept on a saint's day.
    val scheduleYearly: String
    val scheduleFeast: String
    /** Summary for a yearly schedule, e.g. "በየዓመቱ መስከረም 17". */
    fun yearlyOn(month: String, day: Int): String
    val chooseFeast: String
    val feastMovableNote: String
    /** The saint kept on this day of every Ethiopian month. */
    fun monthlyFeastOf(name: String): String

    /** Header of the widget's second card: tomorrow's ግጻዌ, for preparing. */
    val tomorrowLabel: String

    /** The widget card's action line; an arrow is appended in the layout. */
    val readGitsawe: String

    // ── ንስሐ ዝግጅት (confession preparation) ───────────────────────────────────
    //
    // Nothing here is scored or streaked: the examination is read, not filled,
    // and its only product is a confession draft that discharge deletes.

    /** Shown where a screen exists but its content has not been written yet. */
    val comingSoon: String
    val comingSoonBody: String
    val confessionPrepTitle: String
    val confessionPrepDesc: String
    /** Step indicator, e.g. "፪ / ፭". */
    fun confessionPrepStepOf(step: Int, total: Int): String
    val confessionPrepStart: String
    val confessionPrepNoteHint: String
    val confessionPrepReviewHeader: String
    val confessionPrepNothingNoted: String
    val confessionPrepSave: String
    val confessionPrepSavedTitle: String
    val confessionPrepOpenDraft: String
    /** Leads the draft body so it is never blank; a dated fact, not a score. */
    val confessionPrepStamp: String
    /** Offered after discharge: was a ቀኖና received? */
    val confessionPrepPenancePrompt: String

    // ── ቀኖና (penance) ────────────────────────────────────────────────────────

    val settingsPenanceTitle: String
    val penanceTitle: String
    val penanceIntro: String
    val penanceAdd: String
    val noPenances: String
    val penanceNameLabel: String
    val penanceKindLabel: String
    val penanceKindProstrations: String
    val penanceKindFastingDays: String
    val penanceKindAlms: String
    val penanceKindPrayers: String
    val penanceKindOther: String
    val penanceQuotaLabel: String
    val penanceSettled: String
    val penanceLogProgress: String
    val penanceProgressHeader: String
    val noPenanceProgress: String
    val deletePenanceConfirm: String
    /** Deliberately generic: a ቀኖና's label never rides in a notification. */
    val penanceReminderTitle: String
    val penanceReminderBody: String
    val penanceChannelName: String
    val penancePrivacyNote: String

    // ── ንባብ (reading plan) ──────────────────────────────────────────────────
    //
    // A supplement to the ግጻዌ, never a replacement: the lectionary is what the
    // Church appoints, and the plan reads what it does not reach.

    val aboutTagline: String
    val aboutSourceTitle: String
    val aboutSourceBody: String
    val aboutFontTitle: String
    val aboutFontBody: String
    val aboutPrivacyTitle: String
    val aboutPrivacyBody: String
    val aboutPrivacyLink: String
    val rateAppTitle: String
    val rateAppSubtitle: String
    val supportEmailTitle: String
    val supportEmailSubtitle: String
    val readingTitle: String
    val readingIntro: String
    val readingChoose: String
    val readingStart: String
    val readingStop: String
    val readingStopConfirm: String
    /** Home card and screen header, e.g. "ቀን ፵፫". */
    fun readingDayLabel(day: String): String
    val readingTodayHeader: String
    val readingGitsaweHeader: String
    val prayerFinished: String
    val synaxariumFinished: String
    val readingMarkChapterDone: String
    val readingMarkDone: String
    val readingUnread: String
    val readingDone: String
    val readingAllDays: String
    /** Footer line: days read in the current period. Never a streak. */
    fun readingDaysRead(count: Int): String
    val readingBehindTitle: String
    val readingBehindBody: String
    val readingCatchOldest: String
    /** What "continue from the unread" costs: the finish date, not the day. */
    val readingCatchOldestDesc: String
    val readingRedistribute: String
    /** What "spread the rest out" costs: the day, not the finish date. */
    val readingRedistributeDesc: String
    val readingCatchMeUp: String
    fun readingCatchReadFrom(day: String): String
    val readingStudyReflection: String
    val fathersCommentary: String
    /** e.g. "፫፻፷ ቀን · በቀን ፫ ምዕራፍ". */
    fun readingPlanMeta(days: String, perDay: String): String
    val readingNoPlan: String

    // ── የአዲስ እትም ማሳወቂያ (update notice) ─────────────────────────────────────
    //
    // The app's only network-facing feature, and the only strings that mention
    // the internet at all.

    /** The Home line, e.g. "አዲስ እትም · 1.7.0". */
    fun updateAvailable(version: String): String
    /** Settings row that replays the newest what's-new tour. */
    val introGitsaweTitle: String
    val introGitsaweBody: String
    val introHoursTitle: String
    val introHoursBody: String
    val introJournalTitle: String
    val introJournalBody: String
    val introOfferingsTitle: String
    val introOfferingsBody: String
    val introReadingTitle: String
    val introReadingBody: String
    val introSearchTitle: String
    val introSearchBody: String
    /** The hours strip under the hero: "ቀጥሎ …" and the way to all seven. */
    val hoursNext: String
    val hoursAll: String
    val updateDownload: String
    val updateDismiss: String
    /** Play has downloaded the new build and only the restart is left. */
    val updateReady: String
    val updateRestart: String

    // ── The ግጻዌ widget's evening rollover ────────────────────────────────────
    val widgetsTitle: String
    val widgetsSubtitle: String
    val widgetCardsTitle: String
    val widgetCardsPhone: String
    val widgetCardsIvory: String
    val widgetCardsGreen: String
    val widgetCardsNote: String
    val widgetClockTime: String
    val widgetGoldMemento: String
    val widgetHowTo: String
    val widgetRolloverTitle: String
    val widgetRolloverBody: String
    val widgetRolloverTimeTitle: String
    /** The subtitle when it is off: the card just follows the calendar. */
    val widgetRolloverOff: String

    // ── Liturgical Day Rollover (ዋዜማ) & Home Horizon ───────────────────────────
    val wazemaBadge: String
    fun wazemaEveOf(name: String): String
    val wazemaRolloverTitle: String
    val wazemaRolloverSubtitle: String
    val wazemaRolloverTimeLabel: String
    val homeHorizonModeHeatmap: String
    val homeHorizonModeSeason: String
    val confessionAbsolvedConfirm: String
    val confessionAbsolveAction: String
    val andemtaSummaryTitle: String
    val andemtaCrossReferences: String
    val desertFatherWisdomTitle: String
    fun contentsAt(at: Int, of: Int): String
    fun readerPrevious(label: String): String
    fun readerNext(label: String): String
    val contentsFind: String
    val textAppearance: String
    val pageByPage: String
    val prayedTodayTitle: String
    fun nextHourAt(name: String, time: String): String
    val backHome: String
    val psalmsGroup: String
    val openingGroup: String
    val closingGroup: String
    val levelForThisPrayer: String
    val psalterDayDone: String
    fun chapterOf(at: Int, of: Int): String
    val nextReadingToday: String
    val notInThisBook: String
    fun partOf(at: Int, of: Int): String
    val needsInternet: String
    val openPsalm: String
    val finishReadings: String
    val sameBookOther: String
    val recentlyRead: String
    val firstReadTitle: String
    val canonRowTitle: String
    val yesterdayLabel: String
    fun inDays(n: Int): String
    val nextFeast: String
    fun goToMonth(month: String): String
    val nextOne: String
    val passedOne: String
    fun seasonBegins(date: String): String
    val seasonOtherDays: String
    val bookSearchHint: String
    val beingPrepared: String
    val geezOnly: String
    val openLabel: String
    val unreadOnly: String
    val readOnly: String
    fun dayRange(from: Int, to: Int): String
    fun dayRead(read: Int, of: Int): String
    val nothingUnread: String
    val shareMapPicture: String
    fun untilDate(date: String): String
    val nextFast: String
    val fastsPast: String
    val fastsWeeklyTitle: String
    val wednesdayFriday: String
    val fastEveTitle: String
    val fastEveBody: String
    fun fastBeginsTomorrow(name: String): String
    val fastMovable: String
    val fastFixed: String
    val fastFrom: String
    val fastTo: String
    val feastsAndFasts: String
    val howCalculated: String
    val yearHint: String
    fun ameteAlemHow(y: Int, v: Int): String
    fun remainderHow(a: Int, by: Int, v: Int): String
    fun wenberHow(m: Int, v: Int): String
    fun cycleHow(w: Int, by: Int, v: Int): String
    val metqiDateHow: String
    val mebajaHow: String
    fun readOf(n: Int, of: Int): String
    val topicPrayer: String
    val topicHumility: String
    val topicSilence: String
    val topicObedience: String
    val topicFasting: String
    val topicPatience: String
    val topicJudging: String
    val topicLove: String
    val topicRepentance: String
    val topicThoughts: String
    val topicPoverty: String
    val topicAnger: String
    val topicWork: String
    val topicDeath: String
    val filterFather: String
    val filterTopic: String
    val findFather: String
    val sayingsInEnglish: String
    fun sayingsCount(n: Int): String
    fun removedNotice(what: String): String
    val exportMarksFile: String
    val nameColours: String
    val marksEmptyTitle: String
    val marksEmptyBody: String
    val marksSample: String
    val moreChoices: String
    val whileReading: String
    val resetReaderDone: String
    val fontReadingOnly: String
    val goesWithVerse: String
    val tapToCopy: String
    val whenTitle: String
    val dayHalf: String
    val nightHalf: String
    val minuteLabel: String
    val minuteLess: String
    val minuteMore: String
    val scheduleOnce: String
    val weekdaysShortcut: String
    fun ringsNext(at: String): String
    val neverRings: String
    val findFeast: String
    val dragToReorder: String
    val setupOneLeft: String
    val setupReason: String
    val laterAction: String
    val allowAction: String
    val cannotRing: String
    val cannotRingBody: String
    val relatedHeader: String
    val titheNoIncome: String
    fun titheOf(due: String, given: String): String
    fun titheGift(amount: String): String
    val gaveShort: String
    val tithePercentHint: String
    val deleteTitheConfirm: String
    val nextVow: String
    val fulfilledHeader: String
    fun paidOf(paid: String, of: String): String
    val vowToWhom: String
    val vowWhichDay: String
    val vowWhatPromised: String
    val vowNoMoneyHint: String
    val vowDone: String
    val nextStep: String
    val remindMe: String
    val penancePrivateShort: String
    val penanceAll: String
    val amountOpen: String
    fun countOf(done: String, of: String): String
    val hiddenByLock: String
    fun inProgress(n: Int): String
    fun titheLeftThisMonth(amount: String): String
    val backupNever: String
    fun backupLast(date: String): String
    fun bookmarksCountLine(n: Int): String
    val suggestAlms: String
    val suggestRepent: String
    val suggestTithe: String
    val living: String
    val addNameHint: String
    val prayView: String
    val livingShort: String
    val departedShort: String
    val shownInJourney: String
    val hiddenGroup: String
    val monthView: String
    val yearView: String
    /** Under the year or the month on the map: how many of its days hold a prayer. */
    fun daysPrayed(n: Int): String
    val notesOnDay: String
    fun hoursPart(done: String, of: String): String
    fun journalEntriesCount(n: Int): String
    val expandedLabel: String
    val collapsedLabel: String
    val writeAction: String
    val searchNotesHint: String
    val noNotesFound: String
    val showPassphrase: String
    val hidePassphrase: String
    val passphraseUnderstood: String
    val confessionPrivateLine: String
    val taskNoReminder: String
    val laterButton: String
    val allWillRing: String
    val groupAppearance: String
    val groupOther: String
    val duringQuiet: String
    val newMode: String
    val startEmptyShort: String
    fun copyOf(name: String): String
    val changePrayers: String
    val hideHour: String
    val showHour: String
    fun partsAndMinutes(parts: String, minutes: String): String
    val layoutReset: String
    val deleteHourBody: String
    val noneSelected: String
    val quietFrom: String
    val quietTo: String
    val resetTimesBody: String
    val introWelcome: String
    val introWhenTitle: String
    val introWhenBody: String
    val introFirstTitle: String
    val introFirstBody: String
    val introGoHome: String
    fun stepOf(n: String, total: String): String
    val helpTitle: String
    val helpSearch: String
    val helpGoThere: String
    val helpNone: String
    val helpStart: String
    val helpReading: String
    val helpYours: String
    val helpSlides: String
    val helpBellQ: String
    val helpBellA: String
    val helpSilentQ: String
    val helpSilentA: String
    val helpSizeQ: String
    val helpSizeA: String
    val helpPlanQ: String
    val helpPlanA: String
    val helpMarkQ: String
    val helpMarkA: String
    val helpBothQ: String
    val helpBothA: String
    val helpMoveQ: String
    val helpMoveA: String
    val helpLockQ: String
    val helpLockA: String
    fun releaseNow(v: String): String
    val seeInPictures: String
    val olderReleases: String
    val newInThisRelease: String
    val aboutPlain: String
    val aboutPlainSub: String
    val aboutTexts: String
    val aboutReach: String
    fun aboutVersion(v: String): String
    val reportMistake: String
    val reportMistakeSub: String
    fun reportMistakeBody(place: String): String
    val licTexts: String
    val licFonts: String
    val licCode: String
    val licFullText: String
    val lookGreen: String
    val lookParchment: String
    val lookBlack: String
    val shapeSquare: String
    val shapeTall: String
    val asText: String
    val sharePicture: String
    val sharePictures: String
    val shareSplit: String
    val hourPrayed: String

    // Prayer rope, evening review, preparing for Holy Communion
    fun psalmNamed(n: Int): String
    val ropeTitle: String
    val ropeOpen: String
    val ropeRestart: String
    val ropeOf: String
    val ropeHint: String
    val ropeDone: String
    val ropeVibration: String
    val ropeVolume: String
    val ropeVolumeHint: String
    val ropeVolumeNotice: String
    val ropeVolumeStop: String
    val reviewTitle: String
    val reviewPrivate: String
    val reviewLead: String
    val reviewParts: List<String>
    val reviewPrompts: List<String>
    fun reviewReadPsalm(n: Int): String
    val reviewNote: String
    val reviewNoteHint: String
    fun reviewLit(n: Int): String
    val amen: String
    val communionTitle: String
    val communionEdit: String
    val communionArrange: String
    val communionFinishEdit: String
    val communionReset: String
    val communionResetDone: String
    val communionDay: String
    val communionDayEarlier: String
    val communionDayLater: String
    val communionHourEarlier: String
    val communionHourLater: String
    fun communionDaysLeft(n: Int): String
    fun communionNext(step: String): String
    fun communionOpen(prayer: String): String
    val communionSeeHour: String
    val communionReady: String
    val communionSteps: List<String>
    val communionBeforeEve: String
    val communionAfterwards: String
    fun communionFrom(time: String): String
    val communionAskFather: String
    fun communionStepDone(step: String): String
    val communionPrayerTitle: String
    val communionBefore: String
    val communionAfter: String
    val communionSource: String
}


val LocalStrings = staticCompositionLocalOf<Strings> { AmharicStrings }


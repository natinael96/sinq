package com.sinq.app.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.sinq.app.data.AlarmAlert
import com.sinq.app.data.ContentRepository
import com.sinq.app.data.DailyQuoteRepository
import com.sinq.app.data.DayReadings
import com.sinq.app.data.GitsaweRepository
import com.sinq.app.data.HabitsRepository
import com.sinq.app.data.HomeHorizonMode
import com.sinq.app.data.HoursRepository
import com.sinq.app.data.PlayUpdateRepository
import com.sinq.app.data.SettingsRepository
import com.sinq.app.data.TourRepository
import com.sinq.app.data.UpdateRepository
import com.sinq.app.data.UserDataRepository
import com.sinq.app.model.Bookmark
import com.sinq.app.model.DailyQuote
import com.sinq.app.model.HabitsState
import com.sinq.app.model.Hour
import com.sinq.app.model.HoursConfig
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface HomeReadingsState {
    data object Loading : HomeReadingsState
    data object Unavailable : HomeReadingsState
    data class Ready(val readings: DayReadings) : HomeReadingsState
}

data class HomePrefsState(
    val wazemaRolloverEnabled: Boolean = true,
    val wazemaRolloverTime: Int = SettingsRepository.DEFAULT_WAZEMA_ROLLOVER_MIN,
    val homeHorizonMode: HomeHorizonMode = HomeHorizonMode.DEVOTIONAL_HEATMAP,
    val offerReminderSetup: Boolean = false,
    val lastTourVersion: Int? = 0,
    val offerAlarmSoundNotice: Boolean = false,
    val alarmAlert: AlarmAlert = AlarmAlert.VIBRATE_ONLY,
)

data class HomeDynamicState(
    val hours: List<Hour> = emptyList(),
    val hoursLoading: Boolean = true,
    val hoursFailed: Boolean = false,
    val readingsState: HomeReadingsState = HomeReadingsState.Loading,
    val dailyQuote: DailyQuote? = null,
)

data class HomeUiState(
    val config: HoursConfig = HoursConfig(),
    val habitState: HabitsState = HabitsState(),
    val bookmarks: List<Bookmark> = emptyList(),
    val prefs: HomePrefsState = HomePrefsState(),
    val dynamic: HomeDynamicState = HomeDynamicState(),
    val update: UpdateRepository.Available? = null,
    val playUpdate: PlayUpdateRepository.Stage? = null,
)

/**
 * Coordinates repository and DataStore streams for [HomeScreen], keeping
 * data orchestration out of the Composable tree.
 */
class HomeViewModel(application: Application) : AndroidViewModel(application) {

    private val app = application
    val installedVersionCode: Int = TourRepository.installedVersionCode(app)

    private val dynamicState = MutableStateFlow(HomeDynamicState())
    private var loadedEffectiveDate: LocalDate? = null
    private var loadedQuoteDate: LocalDate? = null

    private val prefsFlow = combine(
        SettingsRepository.wazemaRollover(app),
        SettingsRepository.wazemaRolloverTime(app),
        SettingsRepository.homeHorizonMode(app),
        SettingsRepository.showHomeReminderSetup(app),
        SettingsRepository.lastTourVersion(app),
    ) { rollover, rolloverTime, horizonMode, reminderSetup, tourVersion ->
        HomePrefsState(
            wazemaRolloverEnabled = rollover,
            wazemaRolloverTime = rolloverTime,
            homeHorizonMode = horizonMode,
            offerReminderSetup = reminderSetup,
            lastTourVersion = tourVersion,
        )
    }.combine(
        combine(
            SettingsRepository.showAlarmSoundNotice(app),
            SettingsRepository.alarmAlert(app),
        ) { notice, alert -> notice to alert },
    ) { base, (notice, alert) ->
        base.copy(offerAlarmSoundNotice = notice, alarmAlert = alert)
    }

    val uiState: StateFlow<HomeUiState> = combine(
        HoursRepository.config(app),
        HabitsRepository.state(app),
        UserDataRepository.bookmarks(app),
        prefsFlow,
        dynamicState,
    ) { config, habits, bookmarks, prefs, dynamic ->
        HomeUiState(
            config = config,
            habitState = habits,
            bookmarks = bookmarks,
            prefs = prefs,
            dynamic = dynamic,
        )
    }.combine(
        combine(
            UpdateRepository.available(app),
            PlayUpdateRepository.stage,
        ) { update, play -> update to play },
    ) { state, (update, play) ->
        state.copy(update = update, playUpdate = play)
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(
            prefs = HomePrefsState(lastTourVersion = installedVersionCode),
        ),
    )

    init {
        loadHours()
    }

    fun loadHours() {
        viewModelScope.launch {
            dynamicState.value = dynamicState.value.copy(hoursLoading = true, hoursFailed = false)
            runCatching { ContentRepository.hours(app) }
                .onSuccess { list ->
                    dynamicState.value = dynamicState.value.copy(
                        hours = list,
                        hoursLoading = false,
                        hoursFailed = false,
                    )
                }
                .onFailure {
                    dynamicState.value = dynamicState.value.copy(
                        hoursLoading = false,
                        hoursFailed = true,
                    )
                }
        }
    }

    fun ensureDailyContent(today: LocalDate, effectiveDate: LocalDate) {
        if (loadedEffectiveDate != effectiveDate) {
            loadedEffectiveDate = effectiveDate
            viewModelScope.launch {
                dynamicState.value = dynamicState.value.copy(readingsState = HomeReadingsState.Loading)
                val next = runCatching { GitsaweRepository.readingsFor(app, effectiveDate) }
                    .fold(
                        onSuccess = { HomeReadingsState.Ready(it) },
                        onFailure = { HomeReadingsState.Unavailable },
                    )
                dynamicState.value = dynamicState.value.copy(readingsState = next)
            }
        }
        if (loadedQuoteDate != today) {
            loadedQuoteDate = today
            viewModelScope.launch {
                val quote = runCatching { DailyQuoteRepository.quoteFor(app, today) }.getOrNull()
                dynamicState.value = dynamicState.value.copy(dailyQuote = quote)
            }
        }
    }
}

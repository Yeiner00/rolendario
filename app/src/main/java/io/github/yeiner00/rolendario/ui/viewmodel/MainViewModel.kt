package io.github.yeiner00.rolendario.ui.viewmodel

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import io.github.yeiner00.rolendario.data.AppPrefs
import io.github.yeiner00.rolendario.data.ShiftConfigRules
import io.github.yeiner00.rolendario.data.ShiftChangeCodec
import io.github.yeiner00.rolendario.data.database.AppDatabase
import io.github.yeiner00.rolendario.data.entity.ReferenceType
import io.github.yeiner00.rolendario.data.entity.ShiftConfig
import io.github.yeiner00.rolendario.data.entity.ShiftPattern
import io.github.yeiner00.rolendario.data.repository.ShiftRepository
import io.github.yeiner00.rolendario.data.repository.DayNoteRepository
import io.github.yeiner00.rolendario.data.repository.MarkRepository
import io.github.yeiner00.rolendario.notifications.DayNoteReminders
import io.github.yeiner00.rolendario.ui.theme.ThemeMode
import io.github.yeiner00.rolendario.utils.HolidayCalendar
import io.github.yeiner00.rolendario.utils.Holidays
import io.github.yeiner00.rolendario.utils.MyPayKind
import io.github.yeiner00.rolendario.utils.MyPayRule
import io.github.yeiner00.rolendario.utils.detectPhoneCountry
import io.github.yeiner00.rolendario.ui.calendar.DayPanelAnchor
import java.time.Clock
import java.time.DayOfWeek
import java.time.Duration
import java.time.LocalDate
import java.time.YearMonth
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch
import io.github.yeiner00.rolendario.data.entity.Mark
import io.github.yeiner00.rolendario.data.entity.MarkDraft
import android.util.Log

sealed interface ConfigSaveState {
    data object Idle : ConfigSaveState
    data object Saving : ConfigSaveState
    data class Success(val config: ShiftConfig) : ConfigSaveState
    data object Error : ConfigSaveState
}

enum class ConfigLoadState { Loading, Ready, Error }

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModel(
    application: Application,
    private val repository: ShiftRepository,
    private val prefs: SharedPreferences,
    private val clockProvider: () -> Clock = { Clock.systemDefaultZone() },
    private val noteRepository: DayNoteRepository? = null,
    private val savedStateHandle: SavedStateHandle,
    private val markRepository: MarkRepository? = null,
    /** El país del teléfono (chip, red o región); en pruebas se fija. */
    private val phoneCountryProvider: (() -> String?)? = null
) : AndroidViewModel(application) {

    constructor(application: Application, savedStateHandle: SavedStateHandle) : this(
        application,
        ShiftRepository(AppDatabase.getDatabase(application).shiftConfigDao()),
        application.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE),
        savedStateHandle = savedStateHandle
    )

    companion object {
        const val PREFS_NAME = AppPrefs.NAME
        /** Rol original en el formato de [ShiftChangeCodec.encodePattern]. */
        const val KEY_BASE_PATTERN = "quick_base_pattern"
        // Instantánea anterior a los tramos: solo se lee para derivar el rol si falta la nueva.
        const val KEY_WORK_DAYS = "quick_work_days"
        const val KEY_FREE_DAYS = "quick_free_days"
        const val KEY_REFERENCE_DATE = "quick_reference_date"
        const val KEY_REFERENCE_TYPE = "quick_reference_type"
        private val LEGACY_PATTERN_KEYS = listOf(KEY_WORK_DAYS, KEY_FREE_DAYS, KEY_REFERENCE_DATE, KEY_REFERENCE_TYPE)
        const val KEY_SHIFT_CHANGES = "quick_shift_changes"
        const val KEY_WORK_LABEL = "quick_work_label"
        const val KEY_FREE_LABEL = "quick_free_label"
        const val KEY_THEME_MODE = "app_theme"
        /** Pagos: cuándo cobra ([MyPayKind]), día del mes, fecha de un pago, día de la semana y si se adelanta. */
        const val KEY_MY_PAY_KIND = "my_pay_kind"
        const val KEY_MY_PAY_DAY = "my_pay_day"
        const val KEY_MY_PAY_ANCHOR = "my_pay_anchor"
        const val KEY_MY_PAY_WEEKDAY = "my_pay_weekday"
        const val KEY_MY_PAY_MOVE = "my_pay_move_to_workday"
        /** País de los feriados (código ISO) o [NO_HOLIDAYS]. */
        const val KEY_HOLIDAY_COUNTRY = "holiday_country"
        const val NO_HOLIDAYS = "NONE"
        /** false mientras falta la bienvenida del primer arranque; true cuando ya se hizo o no hacía falta. */
        const val KEY_WELCOME_DONE = "welcome_done"
        private const val STATE_MONTH = "calendar_month"
        private const val STATE_DATE = "calendar_date"
        private const val STATE_PANEL = "calendar_panel"
        private const val STATE_NOTE_SEQUENCE = "note_open_sequence"
        private const val STATE_NOTE_HANDLED = "note_open_handled"
        private const val STATE_NOTE_INTENT = "note_intent_key"
    }

    // Se decide antes de leer el rol: al cargarlo se escriben las prefs quick_*, que son las que
    // distinguen a quien ya usaba la app de una instalación nueva.
    private val _needsWelcome = MutableStateFlow(decideWelcome())
    /** Una instalación nueva ve la presentación de la app antes del calendario. */
    val needsWelcome: StateFlow<Boolean> = _needsWelcome.asStateFlow()

    private val _holidays = MutableStateFlow(Holidays.forCountry(decideHolidayCountry()))
    /** Los feriados del país elegido; las fechas de pago del Gobierno solo existen en Costa Rica. */
    val holidays: StateFlow<HolidayCalendar> = _holidays.asStateFlow()

    /** El país que sugiere el teléfono ahora mismo, para señalarlo en Más opciones → Feriados. */
    fun phoneCountry(): String? = phoneCountryProvider.let { if (it != null) it() else detectPhoneCountry(getApplication()) }

    fun setHolidayCountry(country: String?) {
        val calendar = Holidays.forCountry(country)
        prefs.edit { putString(KEY_HOLIDAY_COUNTRY, calendar.country ?: NO_HOLIDAYS) }
        _holidays.value = calendar
    }

    /**
     * Se decide una vez y se guarda, para que un viaje no cambie los feriados: quien ya usaba la
     * app conserva los de Costa Rica; una instalación nueva toma el país del teléfono.
     */
    private fun decideHolidayCountry(): String? {
        prefs.getString(KEY_HOLIDAY_COUNTRY, null)?.let { return it.takeIf(Holidays::isSupported) }
        val country = if (_needsWelcome.value) phoneCountry() else Holidays.COSTA_RICA
        prefs.edit { putString(KEY_HOLIDAY_COUNTRY, country ?: NO_HOLIDAYS) }
        return country
    }

    private val _welcomeReplay = MutableStateFlow(false)
    /** La presentación se volvió a abrir desde Acerca de: atrás en la primera página la cierra. */
    val welcomeReplay: StateFlow<Boolean> = _welcomeReplay.asStateFlow()

    /** Más opciones → Acerca de → Ver la presentación: se muestra otra vez hasta terminarla. */
    fun replayWelcome() {
        _welcomeReplay.value = true
        _needsWelcome.value = true
    }

    fun finishWelcome() {
        prefs.edit { putBoolean(KEY_WELCOME_DONE, true) }
        _welcomeReplay.value = false
        _needsWelcome.value = false
    }

    /**
     * La primera vez se decide y se guarda: quien actualiza ya tiene el rol en las prefs (de
     * cualquier versión) y no la ve; una instalación nueva queda pendiente hasta terminarla, aunque
     * cierre la app a medias.
     */
    private fun decideWelcome(): Boolean {
        if (prefs.contains(KEY_WELCOME_DONE)) return !prefs.getBoolean(KEY_WELCOME_DONE, true)
        val fresh = !prefs.contains(KEY_BASE_PATTERN) && !prefs.contains(KEY_WORK_DAYS)
        prefs.edit {
            putBoolean(KEY_WELCOME_DONE, !fresh)
            // Cambió el tema de fábrica: a quien ya usaba la app sin elegir uno no se le cambia el aspecto.
            if (!fresh && !prefs.contains(KEY_THEME_MODE)) putString(KEY_THEME_MODE, ThemeMode.PREVIOUS_DEFAULT.name)
        }
        return fresh
    }

    private val initialShiftConfig = loadQuickShiftConfig()
    private var lastCachedConfig: ShiftConfig? = null

    private val _themeMode = MutableStateFlow(ThemeMode.fromPreference(prefs.getString(KEY_THEME_MODE, null)))
    val themeMode: StateFlow<ThemeMode> = _themeMode.asStateFlow()

    fun setThemeMode(mode: ThemeMode) {
        if (_themeMode.value == mode && prefs.getString(KEY_THEME_MODE, null) == mode.name) return
        prefs.edit { putString(KEY_THEME_MODE, mode.name) }
        _themeMode.value = mode
    }

    private val _myPay = MutableStateFlow(readMyPay())
    /**
     * Cuándo cobra la persona. Mientras no elija, los pagos del Gobierno si los feriados son de
     * Costa Rica; si no, ninguno.
     */
    val myPay: StateFlow<MyPayRule> = _myPay.asStateFlow()

    fun setMyPay(rule: MyPayRule) {
        if (_myPay.value == rule) return
        prefs.edit {
            putString(KEY_MY_PAY_KIND, rule.kind.name)
            putInt(KEY_MY_PAY_DAY, rule.day)
            if (rule.anchor != null) putString(KEY_MY_PAY_ANCHOR, rule.anchor.toString()) else remove(KEY_MY_PAY_ANCHOR)
            putInt(KEY_MY_PAY_WEEKDAY, rule.weekday.value)
            putBoolean(KEY_MY_PAY_MOVE, rule.moveToWorkday)
        }
        _myPay.value = rule
    }

    private fun readMyPay(): MyPayRule {
        val kind = prefs.getString(KEY_MY_PAY_KIND, null)
            ?.let { name -> MyPayKind.entries.firstOrNull { it.name == name } }
            ?: return if (_holidays.value.country == Holidays.COSTA_RICA) MyPayRule.GOVERNMENT else MyPayRule.NONE
        val defaults = MyPayRule()
        return MyPayRule(
            kind = kind,
            day = prefs.getInt(KEY_MY_PAY_DAY, defaults.day).coerceIn(1, 31),
            anchor = prefs.getString(KEY_MY_PAY_ANCHOR, null)?.let { runCatching { LocalDate.parse(it) }.getOrNull() },
            weekday = prefs.getInt(KEY_MY_PAY_WEEKDAY, defaults.weekday.value).let { DayOfWeek.of(it.coerceIn(1, 7)) },
            moveToWorkday = prefs.getBoolean(KEY_MY_PAY_MOVE, defaults.moveToWorkday)
        )
    }

    private val markStore by lazy { markRepository ?: MarkRepository(AppDatabase.getDatabase(getApplication())) }

    /**
     * El catálogo de marcas en el orden que eligió la persona; vacío en una instalación nueva y
     * null mientras se lee: hasta entonces la interfaz no sabría dibujar las marcas registradas.
     */
    val marks: StateFlow<List<Mark>?> by lazy {
        markStore.observeAll()
            .catch { Log.e("Marks", "No se pudo leer el catálogo de marcas", it); emit(emptyList()) }
            .stateIn(viewModelScope, SharingStarted.Eagerly, null)
    }

    /** Registros por marca, para avisar al eliminar una que se usa. */
    val markUses: StateFlow<Map<String, Int>> by lazy {
        markStore.observeUses()
            .catch { Log.e("Marks", "No se pudieron contar los registros de marcas", it); emit(emptyMap()) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyMap())
    }

    fun createMark(draft: MarkDraft, preferredId: String? = null) = editMarks { create(draft, preferredId) }
    fun updateMark(id: String, draft: MarkDraft) = editMarks { update(id, draft) }
    fun moveMark(id: String, index: Int) = editMarks { move(id, index) }
    fun deleteMark(id: String) = editMarks { delete(id) }

    // El editor valida antes de llamar; aquí solo queda lo que cambió entre medio (otra ventana, una carrera).
    private fun editMarks(change: suspend MarkRepository.() -> Unit) {
        viewModelScope.launch {
            try { markStore.change() }
            catch (cancelled: CancellationException) { throw cancelled }
            catch (failure: Exception) { Log.e("Marks", "No se pudo cambiar el catálogo de marcas", failure) }
        }
    }

    private val _today = MutableStateFlow(LocalDate.now(clockProvider()))
    val today: StateFlow<LocalDate> = _today.asStateFlow()
    private val _patternSaveState = MutableStateFlow<ConfigSaveState>(ConfigSaveState.Idle)
    val patternSaveState: StateFlow<ConfigSaveState> = _patternSaveState.asStateFlow()
    private val _labelsSaveState = MutableStateFlow<ConfigSaveState>(ConfigSaveState.Idle)
    val labelsSaveState: StateFlow<ConfigSaveState> = _labelsSaveState.asStateFlow()
    private val _historySaveState = MutableStateFlow<ConfigSaveState>(ConfigSaveState.Idle)
    val historySaveState: StateFlow<ConfigSaveState> = _historySaveState.asStateFlow()

    // Calendar navigation states
    private val _currentMonth = MutableStateFlow(
        runCatching { YearMonth.parse(savedStateHandle.get<String>(STATE_MONTH)) }.getOrNull() ?: YearMonth.from(_today.value)
    )
    val currentMonth: StateFlow<YearMonth> = _currentMonth.asStateFlow()

    private val _selectedDate = MutableStateFlow(
        runCatching { LocalDate.parse(savedStateHandle.get<String>(STATE_DATE)) }.getOrNull() ?: _today.value
    )
    val selectedDate: StateFlow<LocalDate> = _selectedDate.asStateFlow()

    val restoredPanelAnchor: DayPanelAnchor
        get() = savedStateHandle.get<String>(STATE_PANEL)?.let { name ->
            DayPanelAnchor.entries.firstOrNull { it.name == name }
        } ?: DayPanelAnchor.Normal

    fun rememberPanelAnchor(anchor: DayPanelAnchor) { savedStateHandle[STATE_PANEL] = anchor.name }

    val notes by lazy {
        DayNotesState(noteRepository ?: DayNoteReminders.repository(application), viewModelScope, currentMonth, selectedDate)
    }
    private val _noteOpenRequest = MutableStateFlow<LocalDate?>(null)
    val noteOpenRequest = _noteOpenRequest.asStateFlow()
    private val _noteOpenSequence = MutableStateFlow(savedStateHandle.get<Int>(STATE_NOTE_SEQUENCE) ?: 0)
    val noteOpenSequence = _noteOpenSequence.asStateFlow()

    fun openNoteDate(date: LocalDate) {
        selectMonth(YearMonth.from(date))
        selectDate(date)
        _noteOpenRequest.value = date
        _noteOpenSequence.value++
        savedStateHandle[STATE_NOTE_SEQUENCE] = _noteOpenSequence.value
    }
    fun consumeNoteOpenRequest() { _noteOpenRequest.value = null }

    /**
     * Abre el día de una notificación. Al recrear la actividad el sistema vuelve a entregar el
     * mismo intent: si [intentKey] ya se atendió, no se renavega (una rotación no mueve el
     * calendario). Un intent distinto, o uno nuevo con [isRecreation] en false, siempre navega.
     */
    fun openNoteFromIntent(intentKey: String?, date: LocalDate, isRecreation: Boolean) {
        if (isRecreation && intentKey != null && intentKey == savedStateHandle.get<String>(STATE_NOTE_INTENT)) return
        savedStateHandle[STATE_NOTE_INTENT] = intentKey
        openNoteDate(date)
    }

    fun consumeNoteOpenSequence(sequence: Int): Boolean {
        if (sequence == 0 || sequence == savedStateHandle.get<Int>(STATE_NOTE_HANDLED)) return false
        savedStateHandle[STATE_NOTE_HANDLED] = sequence
        return true
    }

    // Config & Preferences
    private val configReload = MutableStateFlow(0)
    private val _configLoadState = MutableStateFlow(ConfigLoadState.Loading)
    val configLoadState = _configLoadState.asStateFlow()
    val shiftConfig: StateFlow<ShiftConfig> = configReload.flatMapLatest {
        flow {
            _configLoadState.value = ConfigLoadState.Loading
            repository.checkAndPrepopulate()
            emitAll(repository.shiftConfig.filterNotNull())
        }.distinctUntilChanged().onEach { config ->
            // Cache only confirmed Room values; failure must never publish defaults.
            cacheQuickShiftConfig(config)
            _configLoadState.value = ConfigLoadState.Ready
        }.catch { failure ->
            if (failure is CancellationException) throw failure
            _configLoadState.value = ConfigLoadState.Error
        }
    }
        .stateIn(viewModelScope, SharingStarted.Eagerly, initialShiftConfig)

    fun retryConfigLoad() { if (_configLoadState.value == ConfigLoadState.Error) configReload.value++ }

    fun selectDate(date: LocalDate) {
        savedStateHandle[STATE_DATE] = date.toString()
        _selectedDate.value = date
    }

    fun selectMonth(yearMonth: YearMonth) {
        savedStateHandle[STATE_MONTH] = yearMonth.toString()
        _currentMonth.value = yearMonth
    }

    fun goToToday() {
        refreshToday()
        val date = _today.value
        selectMonth(YearMonth.from(date))
        selectDate(date)
    }

    fun refreshToday() { _today.value = LocalDate.now(clockProvider()) }

    internal fun millisUntilNextDay(): Long {
        val now = ZonedDateTime.now(clockProvider())
        val nextDay = _today.value.plusDays(1).atStartOfDay(now.zone)
        return Duration.between(now, nextDay).toMillis().coerceAtLeast(1L)
    }

    /** Guarda un rol de dos tramos (trabajo y libres) anclado a una fecha. */
    fun saveShiftConfig(work: Int, free: Int, refDate: String, refType: ReferenceType,
                        effectiveFrom: String? = null) {
        launchSave(_patternSaveState) { repository.savePattern(work, free, refDate, refType, effectiveFrom) }
    }

    /** Guarda un ciclo de tramos: sin fecha reemplaza todo el calendario; con fecha, desde ese día. */
    fun saveShiftPattern(pattern: ShiftPattern, effectiveFrom: String? = null) {
        launchSave(_patternSaveState) { repository.savePattern(pattern, effectiveFrom) }
    }

    fun saveLabels(workLabel: String, freeLabel: String) {
        launchSave(_labelsSaveState) { repository.saveLabels(workLabel, freeLabel) }
    }

    /** Borra un cambio del historial sin cerrar el formulario. */
    fun deleteShiftChange(effectiveFrom: String) {
        launchSave(_historySaveState) { repository.deleteChange(effectiveFrom) }
    }

    fun consumeHistorySave(result: ConfigSaveState) { _historySaveState.compareAndSet(result, ConfigSaveState.Idle) }
    fun consumePatternSave(result: ConfigSaveState) { _patternSaveState.compareAndSet(result, ConfigSaveState.Idle) }
    fun consumeLabelsSave(result: ConfigSaveState) { _labelsSaveState.compareAndSet(result, ConfigSaveState.Idle) }

    private fun launchSave(state: MutableStateFlow<ConfigSaveState>, save: suspend () -> ShiftConfig) {
        val previous = state.value
        if (previous == ConfigSaveState.Saving) return
        if (_configLoadState.value == ConfigLoadState.Error) { state.compareAndSet(previous, ConfigSaveState.Error); return }
        if (!state.compareAndSet(previous, ConfigSaveState.Saving)) return
        viewModelScope.launch {
            try {
                state.value = ConfigSaveState.Success(save())
            } catch (cancelled: CancellationException) {
                state.value = ConfigSaveState.Idle
                throw cancelled
            } catch (_: Exception) {
                state.value = ConfigSaveState.Error
            }
        }
    }

    private fun loadQuickShiftConfig(): ShiftConfig {
        val d = ShiftConfig.DEFAULT
        val base = prefs.getString(KEY_BASE_PATTERN, null)
            ?.let { runCatching { ShiftChangeCodec.decodePattern(it) }.getOrNull() }
            // Sin la instantánea nueva (versiones anteriores a los tramos), se deriva de la anterior.
            ?: ShiftPattern(
                prefs.getInt(KEY_WORK_DAYS, d.workDays),
                prefs.getInt(KEY_FREE_DAYS, d.freeDays),
                prefs.getString(KEY_REFERENCE_DATE, d.referenceDate) ?: d.referenceDate,
                ShiftConfigRules.parseReferenceType(prefs.getString(KEY_REFERENCE_TYPE, d.referenceType.name))
            )
        return d.copy(
            base = base,
            workLabel = prefs.getString(KEY_WORK_LABEL, d.workLabel) ?: d.workLabel,
            freeLabel = prefs.getString(KEY_FREE_LABEL, d.freeLabel) ?: d.freeLabel,
            // El códec también lee el historial guardado antes de los tramos.
            changes = runCatching { ShiftChangeCodec.decode(prefs.getString(KEY_SHIFT_CHANGES, "[]") ?: "[]") }
                .getOrDefault(emptyList())
        )
    }

    private fun cacheQuickShiftConfig(config: ShiftConfig) {
        if (lastCachedConfig == config) return
        prefs.edit {
            putString(KEY_BASE_PATTERN, ShiftChangeCodec.encodePattern(config.base))
            putString(KEY_SHIFT_CHANGES, ShiftChangeCodec.encode(config.changes))
            putString(KEY_WORK_LABEL, config.workLabel)
            putString(KEY_FREE_LABEL, config.freeLabel)
            LEGACY_PATTERN_KEYS.forEach { remove(it) }
        }
        lastCachedConfig = config
    }
}

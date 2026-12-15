package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceRepository
import com.example.model.AppSection
import com.example.model.CategoryBreakdownItem
import com.example.model.CreditAccount
import com.example.model.CreditComparisonSummary
import com.example.model.CreditsPortfolioSummary
import com.example.model.CustomCategory
import com.example.model.FinanceEntry
import com.example.model.Household
import com.example.model.MONTH_SHORT_ES
import com.example.model.MonthlyAnnualItem
import com.example.model.MovementType
import com.example.model.PeriodMetrics
import com.example.model.RecurringTemplate
import com.example.model.UiState
import com.example.model.buildCreditComparisons
import com.example.model.computePortfolioSummary
import com.example.model.parseExcelCsvFile
import com.example.model.parseHexColor
import com.example.model.resolvePayDayBucket
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.json.JSONArray
import org.json.JSONObject

data class FinanceDashboardUiState(
  val selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR),
  val selectedMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
  val activeSection: AppSection = AppSection.CHECKLISTS,
  val selectedHouseholdId: String = "",
  val selectedPayDayBucket: Int = 1,
  val selectedChartDayFilter: Int? = null, // null = full Month, else specific payDay bucket
  val isEditorOpen: Boolean = false,
  val editingEntry: FinanceEntry? = null,
  val isTemplatesSheetOpen: Boolean = false,
  val isCreditEditorOpen: Boolean = false,
  val editingCredit: CreditAccount? = null,
  val isCreditStatementRefresh: Boolean = false,
  val viewingPlanCreditId: String? = null,
  val isMutating: Boolean = false,
  val snackbarMessage: String? = null,
)

class MonthBackupStore(context: Context) {
  private val prefs = context.applicationContext.getSharedPreferences(
    "finanzas_month_backups",
    Context.MODE_PRIVATE,
  )

  private fun key(householdId: String, year: Int, month: Int): String =
    "$householdId|$year|$month"

  fun saveBackup(householdId: String, year: Int, month: Int, entries: List<FinanceEntry>) {
    if (entries.isEmpty()) return
    val arr = JSONArray()
    entries.forEach { e ->
      arr.put(
        JSONObject().apply {
          put("concept", e.concept)
          put("amountCop", e.amountCop)
          put("type", e.type)
          put("categoryId", e.categoryId)
          put("categoryName", e.categoryName)
          put("categoryColorHex", e.categoryColorHex)
          put("payDay", e.payDay)
          put("year", e.year)
          put("month", e.month)
          put("completed", e.completed)
          put("recurring", e.recurring)
          put("notes", e.notes)
          put("templateId", e.templateId)
        }
      )
    }
    prefs.edit().putString(key(householdId, year, month), arr.toString()).apply()
  }

  fun getBackup(householdId: String, year: Int, month: Int): List<FinanceEntry> {
    val raw = prefs.getString(key(householdId, year, month), null) ?: return emptyList()
    return runCatching {
      val arr = JSONArray(raw)
      buildList {
        for (i in 0 until arr.length()) {
          val obj = arr.getJSONObject(i)
          add(
            FinanceEntry(
              householdId = householdId,
              concept = obj.optString("concept"),
              amountCop = obj.optLong("amountCop", 0L),
              type = obj.optString("type", MovementType.GASTO.name),
              categoryId = obj.optString("categoryId"),
              categoryName = obj.optString("categoryName", "Casa"),
              categoryColorHex = obj.optString("categoryColorHex", "#F28C28"),
              payDay = obj.optLong("payDay", 1L),
              year = obj.optLong("year", year.toLong()),
              month = obj.optLong("month", month.toLong()),
              completed = obj.optBoolean("completed", false),
              recurring = obj.optBoolean("recurring", false),
              notes = obj.optString("notes"),
              templateId = obj.optString("templateId"),
            )
          )
        }
      }
    }.getOrDefault(emptyList())
  }

  fun hasBackup(householdId: String, year: Int, month: Int): Boolean =
    getBackup(householdId, year, month).isNotEmpty()

  fun clearBackup(householdId: String, year: Int, month: Int) {
    prefs.edit().remove(key(householdId, year, month)).apply()
  }
}

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(
  private val repository: FinanceRepository,
  private val currentUserId: String,
  private val currentUserEmail: String,
  private val backupStore: MonthBackupStore? = null,
) : ViewModel() {

  private val normalizedEmail = currentUserEmail.trim().lowercase()
  private val _controls = MutableStateFlow(FinanceDashboardUiState(selectedHouseholdId = currentUserId))
  val controls: StateFlow<FinanceDashboardUiState> = _controls.asStateFlow()
  private val _bootstrapError = MutableStateFlow<String?>(null)
  private val _monthBackups = MutableStateFlow<Map<String, List<FinanceEntry>>>(emptyMap())

  val householdsState: StateFlow<UiState<List<Household>>> =
    combine(
      repository.observeAccessibleHouseholds(normalizedEmail)
        .map<List<Household>, UiState<List<Household>>> { UiState.Success(it) }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val rootError = firestoreError ?: error
          Log.w(TAG, "Error observing households", rootError)
          emit(UiState.Error(rootError.localizedMessage ?: "Error al cargar espacios financieros."))
        },
      _bootstrapError,
    ) { hhState, bootErr ->
      if (hhState is UiState.Success && hhState.data.isEmpty() && bootErr != null) {
        UiState.Error(bootErr)
      } else {
        hhState
      }
    }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

  val activeHousehold: StateFlow<Household?> =
    combine(householdsState, _controls) { state, ctrl ->
      val list = (state as? UiState.Success)?.data.orEmpty()
      list.firstOrNull { it.id == ctrl.selectedHouseholdId } ?: list.firstOrNull()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

  val categoriesState: StateFlow<UiState<List<CustomCategory>>> =
    activeHousehold
      .flatMapLatest { hh ->
        if (hh == null) flowOf(UiState.Loading)
        else repository.observeCategories(hh.id, normalizedEmail)
          .map<List<CustomCategory>, UiState<List<CustomCategory>>> { UiState.Success(it) }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Error cargando categorías."))
          }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

  val entriesState: StateFlow<UiState<List<FinanceEntry>>> =
    combine(activeHousehold, householdsState, _bootstrapError) { hh, hhUi, bootErr ->
      Triple(hh, hhUi, bootErr)
    }
      .flatMapLatest { (hh, hhUi, bootErr) ->
        when {
          hh != null -> repository.observeEntries(hh.id, normalizedEmail)
            .map<List<FinanceEntry>, UiState<List<FinanceEntry>>> { UiState.Success(it) }
            .catch { error ->
              val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
              if (firestoreError == null && error is CancellationException) throw error
              emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Error cargando movimientos."))
            }
          hhUi is UiState.Error -> flowOf(UiState.Error(hhUi.message))
          bootErr != null -> flowOf(UiState.Error(bootErr))
          else -> flowOf(UiState.Loading)
        }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

  val templatesState: StateFlow<UiState<List<RecurringTemplate>>> =
    activeHousehold
      .flatMapLatest { hh ->
        if (hh == null) flowOf(UiState.Loading)
        else repository.observeTemplates(hh.id, normalizedEmail)
          .map<List<RecurringTemplate>, UiState<List<RecurringTemplate>>> { UiState.Success(it) }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Error cargando plantillas."))
          }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

  val creditsState: StateFlow<UiState<List<CreditAccount>>> =
    activeHousehold
      .flatMapLatest { hh ->
        if (hh == null) flowOf(UiState.Loading)
        else repository.observeCredits(hh.id, normalizedEmail)
          .map<List<CreditAccount>, UiState<List<CreditAccount>>> { UiState.Success(it) }
          .catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
              .filterIsInstance<FirebaseFirestoreException>()
              .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Error cargando créditos."))
          }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)

  val creditComparisons: StateFlow<List<CreditComparisonSummary>> =
    creditsState
      .map { state ->
        val list = (state as? UiState.Success)?.data.orEmpty()
        buildCreditComparisons(list)
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val creditsPortfolioSummary: StateFlow<CreditsPortfolioSummary> =
    creditComparisons
      .map(::computePortfolioSummary)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), CreditsPortfolioSummary())

  val activePlanComparison: StateFlow<CreditComparisonSummary?> =
    combine(creditComparisons, _controls) { items, ctrl ->
      val targetId = ctrl.viewingPlanCreditId ?: return@combine null
      items.firstOrNull { it.credit.id == targetId }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), null)

  val configuredPayDays: StateFlow<List<Int>> =
    activeHousehold
      .map { it?.sortedPayDays ?: listOf(1, 15) }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), listOf(1, 15))

  val effectivePayDayTab: StateFlow<Int> =
    combine(configuredPayDays, _controls) { days, ctrl ->
      if (ctrl.selectedPayDayBucket in days) ctrl.selectedPayDayBucket else days.first()
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), 1)

  val monthEntries: StateFlow<List<FinanceEntry>> =
    combine(entriesState, _controls) { state, ctrl ->
      val all = (state as? UiState.Success)?.data.orEmpty()
      all.filter { it.year.toInt() == ctrl.selectedYear && it.month.toInt() == ctrl.selectedMonth }
        .sortedWith(
          compareBy<FinanceEntry>(
            { it.completed },
            { it.payDay },
            { it.movementTypeEnum != MovementType.INGRESO },
            { it.concept.lowercase() },
          )
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val activeChecklistEntries: StateFlow<List<FinanceEntry>> =
    combine(monthEntries, configuredPayDays, effectivePayDayTab) { entries, days, selectedBucket ->
      entries.filter { resolvePayDayBucket(it.payDay.toInt(), days) == selectedBucket }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val checklistMetrics: StateFlow<PeriodMetrics> =
    activeChecklistEntries
      .map(::computeMetrics)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PeriodMetrics())

  val monthMetrics: StateFlow<PeriodMetrics> =
    monthEntries
      .map(::computeMetrics)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PeriodMetrics())

  val canRestoreCurrentMonth: StateFlow<Boolean> =
    combine(activeHousehold, _controls, _monthBackups) { hh, ctrl, backups ->
      if (hh == null) false
      else {
        val k = "${hh.id}|${ctrl.selectedYear}|${ctrl.selectedMonth}"
        !backups[k].isNullOrEmpty() || backupStore?.hasBackup(hh.id, ctrl.selectedYear, ctrl.selectedMonth) == true
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), false)

  val chartEntries: StateFlow<List<FinanceEntry>> =
    combine(monthEntries, configuredPayDays, _controls) { entries, days, ctrl ->
      val filterDay = ctrl.selectedChartDayFilter
      if (filterDay == null || filterDay !in days) entries
      else entries.filter { resolvePayDayBucket(it.payDay.toInt(), days) == filterDay }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val chartMetrics: StateFlow<PeriodMetrics> =
    chartEntries
      .map(::computeMetrics)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PeriodMetrics())

  val categoryBreakdown: StateFlow<List<CategoryBreakdownItem>> =
    combine(chartEntries, categoriesState) { list, catsUi ->
      val categories = (catsUi as? UiState.Success)?.data.orEmpty()
      val expenses = list.filter { it.movementTypeEnum == MovementType.GASTO }
      val expenseCats = categories.filter { it.movementTypeEnum == MovementType.GASTO }

      val fromDefined = expenseCats.map { cat ->
        val matching = expenses.filter { it.categoryId == cat.id || (it.categoryId.isBlank() && it.categoryName == cat.name) }
        val total = matching.sumOf { it.amountCop }
        val paid = matching.filter { it.completed }.sumOf { it.amountCop }
        CategoryBreakdownItem(
          categoryId = cat.id,
          name = cat.name,
          color = cat.color,
          totalCop = total,
          paidCop = paid,
          pendingCop = (total - paid).coerceAtLeast(0L),
        )
      }

      // Include historical entries whose category was later deleted
      val definedIds = expenseCats.map { it.id }.toSet()
      val orphanGroups = expenses
        .filter { it.categoryId !in definedIds }
        .groupBy { it.categoryName }
        .map { (name, items) ->
          val total = items.sumOf { it.amountCop }
          val paid = items.filter { it.completed }.sumOf { it.amountCop }
          CategoryBreakdownItem(
            categoryId = items.first().categoryId,
            name = name,
            color = parseHexColor(items.first().categoryColorHex),
            totalCop = total,
            paidCop = paid,
            pendingCop = (total - paid).coerceAtLeast(0L),
          )
        }

      (fromDefined + orphanGroups).sortedByDescending { it.totalCop }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val annualSummary: StateFlow<List<MonthlyAnnualItem>> =
    combine(entriesState, _controls) { state, ctrl ->
      val all = (state as? UiState.Success)?.data.orEmpty()
        .filter { it.year.toInt() == ctrl.selectedYear }
      (1..12).map { m ->
        val inMonth = all.filter { it.month.toInt() == m }
        val ingresos = inMonth.filter { it.movementTypeEnum == MovementType.INGRESO }.sumOf { it.amountCop }
        val gastos = inMonth.filter { it.movementTypeEnum == MovementType.GASTO }.sumOf { it.amountCop }
        MonthlyAnnualItem(
          month = m,
          shortName = MONTH_SHORT_ES[m - 1],
          ingresosCop = ingresos,
          gastosCop = gastos,
        )
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  init {
    viewModelScope.launch {
      val ctrl = _controls.value
      repository.ensurePersonalHouseholdAndDefaults(
        year = ctrl.selectedYear,
        month = ctrl.selectedMonth,
      ).onFailure { err ->
        val msg = err.localizedMessage ?: "No se pudo inicializar tu espacio financiero."
        _bootstrapError.value = msg
        _controls.update { it.copy(snackbarMessage = msg) }
      }
    }
  }

  fun selectSection(section: AppSection) {
    _controls.update { it.copy(activeSection = section) }
  }

  fun selectHousehold(householdId: String) {
    _controls.update {
      it.copy(
        selectedHouseholdId = householdId,
        selectedChartDayFilter = null,
      )
    }
  }

  fun selectPayDayBucket(day: Int) {
    _controls.update { it.copy(selectedPayDayBucket = day) }
  }

  fun selectChartDayFilter(day: Int?) {
    _controls.update { it.copy(selectedChartDayFilter = day) }
  }

  fun selectMonthYear(year: Int, month: Int) {
    _controls.update { it.copy(selectedYear = year, selectedMonth = month) }
  }

  fun stepMonth(delta: Int) {
    _controls.update { state ->
      val cal = Calendar.getInstance().apply {
        set(Calendar.YEAR, state.selectedYear)
        set(Calendar.MONTH, state.selectedMonth - 1)
        add(Calendar.MONTH, delta)
      }
      state.copy(
        selectedYear = cal.get(Calendar.YEAR),
        selectedMonth = cal.get(Calendar.MONTH) + 1,
      )
    }
  }

  fun openNewEntryEditor() {
    _controls.update { it.copy(isEditorOpen = true, editingEntry = null) }
  }

  fun openEditEntryEditor(entry: FinanceEntry) {
    _controls.update { it.copy(isEditorOpen = true, editingEntry = entry) }
  }

  fun closeEditor() {
    _controls.update { it.copy(isEditorOpen = false, editingEntry = null) }
  }

  fun openTemplatesSheet() {
    _controls.update { it.copy(isTemplatesSheetOpen = true) }
  }

  fun closeTemplatesSheet() {
    _controls.update { it.copy(isTemplatesSheetOpen = false) }
  }

  fun clearSnackbar() {
    _controls.update { it.copy(snackbarMessage = null) }
  }

  fun showMessage(msg: String) {
    _controls.update { it.copy(snackbarMessage = msg) }
  }

  fun toggleCompleted(entry: FinanceEntry) {
    val hh = activeHousehold.value ?: return
    val currentCredits = (creditsState.value as? UiState.Success)?.data.orEmpty()
    val nextCompleted = !entry.completed
    viewModelScope.launch {
      repository.toggleEntryCompleted(hh.id, entry, nextCompleted, currentCredits).fold(
        onSuccess = { syncedCredit ->
          if (syncedCredit != null) {
            val (creditName, rowNum) = syncedCredit
            val msg = if (nextCompleted) {
              "Cuota #$rowNum de $creditName marcada como pagada en Créditos."
            } else {
              "Cuota #$rowNum de $creditName marcada como pendiente en Créditos."
            }
            _controls.update { it.copy(snackbarMessage = msg) }
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(snackbarMessage = err.localizedMessage ?: "Error al actualizar estado.")
          }
        },
      )
    }
  }

  fun saveEntry(
    concept: String,
    amountCop: Long,
    type: MovementType,
    category: CustomCategory,
    payDay: Int,
    recurring: Boolean,
    notes: String,
    syncTemplate: Boolean,
  ) {
    val hh = activeHousehold.value ?: return
    val ctrl = _controls.value
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.saveEntry(
        household = hh,
        existingEntry = ctrl.editingEntry,
        concept = concept,
        amountCop = amountCop,
        type = type,
        category = category,
        payDay = payDay,
        year = ctrl.selectedYear,
        month = ctrl.selectedMonth,
        recurring = recurring,
        notes = notes,
        syncTemplate = syncTemplate,
      ).fold(
        onSuccess = {
          _controls.update {
            it.copy(
              isMutating = false,
              isEditorOpen = false,
              editingEntry = null,
              snackbarMessage = if (ctrl.editingEntry == null) "Movimiento agregado." else "Movimiento actualizado.",
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "No se pudo guardar el movimiento.",
            )
          }
        },
      )
    }
  }

  fun deleteEntry(entry: FinanceEntry) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.deleteEntry(hh.id, entry.id).fold(
        onSuccess = {
          _controls.update {
            it.copy(
              isMutating = false,
              isEditorOpen = false,
              editingEntry = null,
              snackbarMessage = "Movimiento eliminado.",
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "No se pudo eliminar el movimiento.",
            )
          }
        },
      )
    }
  }

  fun generateRecurringForCurrentMonth() {
    val hh = activeHousehold.value ?: return
    val ctrl = _controls.value
    val templates = (templatesState.value as? UiState.Success)?.data.orEmpty()
    val inMonth = monthEntries.value
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.generateRecurringForMonth(hh, ctrl.selectedYear, ctrl.selectedMonth, templates, inMonth).fold(
        onSuccess = { created ->
          val msg = if (created > 0) "Se cargaron $created conceptos recurrentes."
          else "Todos los conceptos recurrentes activos ya están en este mes."
          _controls.update { it.copy(isMutating = false, snackbarMessage = msg) }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error cargando recurrentes.")
          }
        },
      )
    }
  }

  fun clearCurrentMonth() {
    val hh = activeHousehold.value ?: return
    val ctrl = _controls.value
    val inMonth = monthEntries.value
    if (inMonth.isEmpty()) return
    val backupKey = "${hh.id}|${ctrl.selectedYear}|${ctrl.selectedMonth}"
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.clearEntriesForMonth(hh.id, inMonth).fold(
        onSuccess = {
          _monthBackups.update { it + (backupKey to inMonth) }
          backupStore?.saveBackup(hh.id, ctrl.selectedYear, ctrl.selectedMonth, inMonth)
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = "Mes vaciado. Puedes recuperarlo con 'Recuperar mes'.",
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error al vaciar el mes.")
          }
        },
      )
    }
  }

  fun restoreCurrentMonth() {
    val hh = activeHousehold.value ?: return
    val ctrl = _controls.value
    val backupKey = "${hh.id}|${ctrl.selectedYear}|${ctrl.selectedMonth}"
    val backedUp = _monthBackups.value[backupKey]?.takeIf { it.isNotEmpty() }
      ?: backupStore?.getBackup(hh.id, ctrl.selectedYear, ctrl.selectedMonth).orEmpty()
    if (backedUp.isEmpty()) {
      showMessage("No hay datos recientes para recuperar en este mes.")
      return
    }
    val existingKeys = monthEntries.value.map {
      "${it.concept.trim().lowercase()}|${it.payDay}|${it.amountCop}|${it.type}"
    }.toSet()
    val toRestore = backedUp.filter {
      "${it.concept.trim().lowercase()}|${it.payDay}|${it.amountCop}|${it.type}" !in existingKeys
    }.ifEmpty { backedUp }

    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.restoreEntriesForMonth(hh, toRestore).fold(
        onSuccess = { count ->
          _monthBackups.update { it - backupKey }
          backupStore?.clearBackup(hh.id, ctrl.selectedYear, ctrl.selectedMonth)
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = "Se recuperaron $count movimientos de ${monthNameEsLocal(ctrl.selectedMonth)}.",
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "No se pudieron recuperar los datos del mes.")
          }
        },
      )
    }
  }

  fun createCategory(name: String, colorHex: String, type: MovementType) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.createCategory(hh, name, colorHex, type).fold(
        onSuccess = {
          _controls.update { it.copy(isMutating = false, snackbarMessage = "Categoría creada.") }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error creando categoría.")
          }
        },
      )
    }
  }

  fun deleteCategory(category: CustomCategory) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.deleteCategory(hh.id, category.id).fold(
        onSuccess = {
          _controls.update { it.copy(isMutating = false, snackbarMessage = "Categoría eliminada.") }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error eliminando categoría.")
          }
        },
      )
    }
  }

  fun updatePayDays(count: Int, days: List<Int>) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.updatePayDays(hh.id, count, days).fold(
        onSuccess = {
          _controls.update {
            it.copy(
              isMutating = false,
              selectedPayDayBucket = days.sorted().firstOrNull() ?: 1,
              selectedChartDayFilter = null,
              snackbarMessage = "Días de pago actualizados en el panel.",
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error guardando días de pago.")
          }
        },
      )
    }
  }

  fun addCollaboratorEmail(email: String) {
    val hh = activeHousehold.value ?: return
    val clean = email.trim().lowercase()
    if (!clean.contains("@") || clean.length < 5) {
      showMessage("Ingresa un correo válido.")
      return
    }
    if (clean in hh.memberEmails) {
      showMessage("Ese correo ya tiene acceso compartido.")
      return
    }
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.updateCollaborators(hh, hh.memberEmails + clean).fold(
        onSuccess = {
          _controls.update { it.copy(isMutating = false, snackbarMessage = "Finanzas compartidas con $clean.") }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "No se pudo compartir.")
          }
        },
      )
    }
  }

  fun removeCollaboratorEmail(email: String) {
    val hh = activeHousehold.value ?: return
    val clean = email.trim().lowercase()
    if (clean == hh.ownerEmail.lowercase()) {
      showMessage("No puedes quitar el correo propietario.")
      return
    }
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.updateCollaborators(hh, hh.memberEmails.filterNot { it == clean }).fold(
        onSuccess = {
          _controls.update { it.copy(isMutating = false, snackbarMessage = "Se quitó el acceso a $clean.") }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error al quitar acceso.")
          }
        },
      )
    }
  }

  fun updateHouseholdName(name: String) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      repository.updateHouseholdName(hh.id, name).fold(
        onSuccess = { showMessage("Nombre del espacio actualizado.") },
        onFailure = { err -> showMessage(err.localizedMessage ?: "Error al actualizar nombre.") },
      )
    }
  }

  fun toggleTemplateActive(template: RecurringTemplate) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      repository.toggleTemplateActive(hh.id, template.id, !template.active)
    }
  }

  fun deleteTemplate(template: RecurringTemplate) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      repository.deleteTemplate(hh.id, template.id)
    }
  }

  fun openNewCreditEditor() {
    _controls.update {
      it.copy(
        isCreditEditorOpen = true,
        editingCredit = null,
        isCreditStatementRefresh = false,
      )
    }
  }

  fun openEditCreditEditor(credit: CreditAccount, refreshStatement: Boolean = false) {
    _controls.update {
      it.copy(
        isCreditEditorOpen = true,
        editingCredit = credit,
        isCreditStatementRefresh = refreshStatement,
      )
    }
  }

  fun closeCreditEditor() {
    _controls.update {
      it.copy(
        isCreditEditorOpen = false,
        editingCredit = null,
        isCreditStatementRefresh = false,
      )
    }
  }

  fun openCreditPlan(creditId: String) {
    _controls.update { it.copy(viewingPlanCreditId = creditId) }
  }

  fun closeCreditPlan() {
    _controls.update { it.copy(viewingPlanCreditId = null) }
  }

  fun saveCredit(
    name: String,
    principalBalanceCop: Long,
    originalPrincipalCop: Long,
    eaRatePercent: Double,
    totalInstallmentCop: Long,
    insuranceCop: Long,
    knownTermInstallments: Int,
    nextDueYear: Int,
    nextDueMonth: Int,
    nextDueDay: Int,
    simExtraSingleCop: Long,
    simExtraSingleInstallment: Int,
    simExtraMonthlyCop: Long,
    linkToMonthlyLists: Boolean,
    notes: String,
    clearRealExtraPayments: Boolean,
  ) {
    val hh = activeHousehold.value ?: return
    val editing = _controls.value.editingCredit
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.saveCredit(
        household = hh,
        existingCredit = editing,
        name = name,
        principalBalanceCop = principalBalanceCop,
        originalPrincipalCop = originalPrincipalCop,
        eaRatePercent = eaRatePercent,
        totalInstallmentCop = totalInstallmentCop,
        insuranceCop = insuranceCop,
        knownTermInstallments = knownTermInstallments,
        nextDueYear = nextDueYear,
        nextDueMonth = nextDueMonth,
        nextDueDay = nextDueDay,
        simExtraSingleCop = simExtraSingleCop,
        simExtraSingleInstallment = simExtraSingleInstallment,
        simExtraMonthlyCop = simExtraMonthlyCop,
        linkToMonthlyLists = linkToMonthlyLists,
        notes = notes,
        clearRealExtraPayments = clearRealExtraPayments,
      ).fold(
        onSuccess = {
          _controls.update {
            it.copy(
              isMutating = false,
              isCreditEditorOpen = false,
              editingCredit = null,
              isCreditStatementRefresh = false,
              snackbarMessage = when {
                editing == null -> "Crédito agregado."
                clearRealExtraPayments -> "Extracto actualizado y columna N reiniciada."
                else -> "Crédito y simulación actualizados."
              },
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "No se pudo guardar el crédito.",
            )
          }
        },
      )
    }
  }

  fun deleteCredit(credit: CreditAccount) {
    val hh = activeHousehold.value ?: return
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.deleteCredit(hh.id, credit.id).fold(
        onSuccess = {
          _controls.update {
            it.copy(
              isMutating = false,
              isCreditEditorOpen = false,
              editingCredit = null,
              viewingPlanCreditId = if (it.viewingPlanCreditId == credit.id) null else it.viewingPlanCreditId,
              snackbarMessage = "Crédito eliminado.",
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "Error al eliminar el crédito.",
            )
          }
        },
      )
    }
  }

  fun toggleCreditLinkToMonthlyLists(credit: CreditAccount) {
    val hh = activeHousehold.value ?: return
    val target = !credit.linkToMonthlyLists
    viewModelScope.launch {
      repository.toggleCreditLinkToMonthlyLists(hh.id, credit.id, target).fold(
        onSuccess = {
          showMessage(
            if (target) "Vinculación activada: cuotas y abonos de ${credit.name} se conectan con tus listas."
            else "Vinculación desactivada para ${credit.name}.",
          )
        },
        onFailure = { err ->
          showMessage(err.localizedMessage ?: "No se pudo cambiar la vinculación.")
        },
      )
    }
  }

  fun recordRealExtraPayment(
    credit: CreditAccount,
    installmentNumber: Int,
    amountCop: Long,
  ) {
    val hh = activeHousehold.value ?: return
    val ctrl = _controls.value
    val categories = (categoriesState.value as? UiState.Success)?.data.orEmpty()
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.recordRealExtraPayment(
        household = hh,
        credit = credit,
        installmentNumber = installmentNumber,
        amountCop = amountCop,
        targetYear = ctrl.selectedYear,
        targetMonth = ctrl.selectedMonth,
        categories = categories,
      ).fold(
        onSuccess = { createdEntry ->
          val msg = when {
            amountCop == 0L -> "Abono de la cuota #$installmentNumber limpiado."
            createdEntry -> "Abono registrado y agregado a tu lista de ${monthNameEsLocal(ctrl.selectedMonth)}."
            else -> "Abono a capital registrado en la cuota #$installmentNumber."
          }
          _controls.update { it.copy(isMutating = false, snackbarMessage = msg) }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "No se pudo registrar el abono.",
            )
          }
        },
      )
    }
  }

  fun toggleCreditInstallmentPaid(credit: CreditAccount, installmentNumber: Int) {
    val hh = activeHousehold.value ?: return
    val nextPaid = !(credit.paidInstallments[installmentNumber.toString()] == true)
    viewModelScope.launch {
      repository.toggleCreditInstallmentPaid(hh.id, credit, installmentNumber, nextPaid).fold(
        onSuccess = {
          showMessage(
            if (nextPaid) "Cuota #$installmentNumber marcada como pagada. Saldo actualizado."
            else "Cuota #$installmentNumber marcada como pendiente."
          )
        },
        onFailure = { err ->
          showMessage(err.localizedMessage ?: "No se pudo actualizar la cuota.")
        },
      )
    }
  }

  fun syncCreditInstallmentToCurrentMonth(credit: CreditAccount) {
    val hh = activeHousehold.value ?: return
    val ctrl = _controls.value
    val categories = (categoriesState.value as? UiState.Success)?.data.orEmpty()
    val inMonth = monthEntries.value
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.syncCreditInstallmentToMonth(
        household = hh,
        credit = credit,
        year = ctrl.selectedYear,
        month = ctrl.selectedMonth,
        categories = categories,
        existingMonthEntries = inMonth,
      ).fold(
        onSuccess = { installmentNum ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = if (installmentNum > 0) {
                "Cuota #$installmentNum de ${credit.name} agregada a ${monthNameEsLocal(ctrl.selectedMonth)}."
              } else {
                "La cuota de ${credit.name} ya existe en este mes."
              },
            )
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "No se pudo vincular la cuota al mes.",
            )
          }
        },
      )
    }
  }

  private fun monthNameEsLocal(month: Int): String =
    com.example.model.monthNameEs(month)

  fun importFromCsv(csvText: String) {
    val hh = activeHousehold.value ?: return
    val ctrl = _controls.value
    val categories = (categoriesState.value as? UiState.Success)?.data.orEmpty()
    val parsed = parseExcelCsvFile(
      csvText = csvText,
      fallbackYear = ctrl.selectedYear,
      fallbackMonth = ctrl.selectedMonth,
    )
    if (parsed.entries.isEmpty() && parsed.credits.isEmpty()) {
      showMessage("No se encontraron filas válidas en el archivo .csv.")
      return
    }
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.importCsvData(hh, parsed, categories).fold(
        onSuccess = { (importedEntries, importedCredits) ->
          val msg = when {
            importedCredits > 0 -> "Se importaron $importedCredits créditos desde CSV."
            parsed.skippedRows > 0 -> "Se importaron $importedEntries movimientos (${parsed.skippedRows} filas omitidas)."
            else -> "Se importaron $importedEntries movimientos desde CSV."
          }
          _controls.update { it.copy(isMutating = false, snackbarMessage = msg) }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "No se pudo importar el archivo CSV.",
            )
          }
        },
      )
    }
  }

  private fun computeMetrics(entries: List<FinanceEntry>): PeriodMetrics {
    val ingresos = entries.filter { it.movementTypeEnum == MovementType.INGRESO }
    val gastos = entries.filter { it.movementTypeEnum == MovementType.GASTO }
    val totalIngresos = ingresos.sumOf { it.amountCop }
    val ingresosRealizados = ingresos.filter { it.completed }.sumOf { it.amountCop }
    val totalGastos = gastos.sumOf { it.amountCop }
    val gastosPagados = gastos.filter { it.completed }.sumOf { it.amountCop }
    return PeriodMetrics(
      totalIngresos = totalIngresos,
      ingresosRealizados = ingresosRealizados,
      totalGastos = totalGastos,
      gastosPagados = gastosPagados,
      faltaPorPagar = (totalGastos - gastosPagados).coerceAtLeast(0L),
      disponibleProyectado = totalIngresos - totalGastos,
      disponibleEnCaja = ingresosRealizados - gastosPagados,
      completedCount = entries.count { it.completed },
      totalCount = entries.size,
    )
  }

  private companion object {
    const val TAG = "FinanceVM"
    const val STOP_TIMEOUT_MILLIS = 5000L
  }
}

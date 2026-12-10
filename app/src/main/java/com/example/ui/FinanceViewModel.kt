package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceRepository
import com.example.model.AppSection
import com.example.model.CategoryBreakdownItem
import com.example.model.ChartPeriodFilter
import com.example.model.FinanceCategory
import com.example.model.FinanceEntry
import com.example.model.MONTH_SHORT_ES
import com.example.model.MonthlyAnnualItem
import com.example.model.MovementType
import com.example.model.PayDayTab
import com.example.model.PeriodMetrics
import com.example.model.RecurringTemplate
import com.example.model.UiState
import com.google.firebase.firestore.FirebaseFirestoreException
import java.util.Calendar
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class FinanceDashboardUiState(
  val selectedYear: Int = Calendar.getInstance().get(Calendar.YEAR),
  val selectedMonth: Int = Calendar.getInstance().get(Calendar.MONTH) + 1,
  val activeSection: AppSection = AppSection.CHECKLISTS,
  val selectedPayDayTab: PayDayTab = PayDayTab.DAY_1,
  val selectedChartPeriod: ChartPeriodFilter = ChartPeriodFilter.MONTH,
  val isEditorOpen: Boolean = false,
  val editingEntry: FinanceEntry? = null,
  val isTemplatesSheetOpen: Boolean = false,
  val isMutating: Boolean = false,
  val snackbarMessage: String? = null,
)

class FinanceViewModel(
  private val repository: FinanceRepository,
  private val currentUserId: String,
) : ViewModel() {

  private val _controls = MutableStateFlow(FinanceDashboardUiState())
  val controls: StateFlow<FinanceDashboardUiState> = _controls.asStateFlow()

  val entriesState: StateFlow<UiState<List<FinanceEntry>>> =
    repository.observeEntries(currentUserId)
      .map<List<FinanceEntry>, UiState<List<FinanceEntry>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing finance entries", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar los movimientos."))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

  val templatesState: StateFlow<UiState<List<RecurringTemplate>>> =
    repository.observeTemplates(currentUserId)
      .map<List<RecurringTemplate>, UiState<List<RecurringTemplate>>> { UiState.Success(it) }
      .catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
          .filterIsInstance<FirebaseFirestoreException>()
          .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.w(TAG, "Error observing templates", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "No se pudieron cargar las plantillas."))
      }
      .stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading,
      )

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
    combine(monthEntries, _controls) { entries, ctrl ->
      when (ctrl.selectedPayDayTab) {
        PayDayTab.DAY_1 -> entries.filter { it.belongsToDay1 }
        PayDayTab.DAY_15 -> entries.filter { it.belongsToDay15Group }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val checklistMetrics: StateFlow<PeriodMetrics> =
    activeChecklistEntries
      .map(::computeMetrics)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PeriodMetrics())

  val monthMetrics: StateFlow<PeriodMetrics> =
    monthEntries
      .map(::computeMetrics)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PeriodMetrics())

  val chartEntries: StateFlow<List<FinanceEntry>> =
    combine(monthEntries, _controls) { entries, ctrl ->
      when (ctrl.selectedChartPeriod) {
        ChartPeriodFilter.MONTH -> entries
        ChartPeriodFilter.DAY_1 -> entries.filter { it.belongsToDay1 }
        ChartPeriodFilter.DAY_15 -> entries.filter { it.belongsToDay15Group }
      }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

  val chartMetrics: StateFlow<PeriodMetrics> =
    chartEntries
      .map(::computeMetrics)
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), PeriodMetrics())

  val categoryBreakdown: StateFlow<List<CategoryBreakdownItem>> =
    chartEntries
      .map { list ->
        val expenses = list.filter { it.movementTypeEnum == MovementType.GASTO }
        FinanceCategory.expenseCategories.map { cat ->
          val items = expenses.filter { it.categoryEnum == cat }
          val total = items.sumOf { it.amountCop }
          val paid = items.filter { it.completed }.sumOf { it.amountCop }
          CategoryBreakdownItem(
            category = cat,
            totalCop = total,
            paidCop = paid,
            pendingCop = (total - paid).coerceAtLeast(0L),
          )
        }.sortedByDescending { it.totalCop }
      }
      .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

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
      val nowCtrl = _controls.value
      repository.ensureInitialSampleData(
        userId = currentUserId,
        year = nowCtrl.selectedYear,
        month = nowCtrl.selectedMonth,
      )
    }
  }

  fun selectSection(section: AppSection) {
    _controls.update { it.copy(activeSection = section) }
  }

  fun selectPayDayTab(tab: PayDayTab) {
    _controls.update { it.copy(selectedPayDayTab = tab) }
  }

  fun selectChartPeriod(filter: ChartPeriodFilter) {
    _controls.update { it.copy(selectedChartPeriod = filter) }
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

  fun toggleCompleted(entry: FinanceEntry) {
    viewModelScope.launch {
      val result = repository.toggleEntryCompleted(
        userId = currentUserId,
        entryId = entry.id,
        completed = !entry.completed,
      )
      result.onFailure { err ->
        _controls.update {
          it.copy(snackbarMessage = err.localizedMessage ?: "Error al actualizar el estado.")
        }
      }
    }
  }

  fun saveEntry(
    concept: String,
    amountCop: Long,
    type: MovementType,
    category: FinanceCategory,
    payDay: Long,
    recurring: Boolean,
    notes: String,
    syncTemplate: Boolean,
  ) {
    val ctrl = _controls.value
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      val result = repository.saveEntry(
        userId = currentUserId,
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
      )
      result.fold(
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
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      val result = repository.deleteEntry(currentUserId, entry.id)
      result.fold(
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
    val ctrl = _controls.value
    val templates = (templatesState.value as? UiState.Success)?.data.orEmpty()
    val inMonth = monthEntries.value
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      val result = repository.generateRecurringForMonth(
        userId = currentUserId,
        year = ctrl.selectedYear,
        month = ctrl.selectedMonth,
        templates = templates,
        existingEntriesInMonth = inMonth,
      )
      result.fold(
        onSuccess = { created ->
          val msg = if (created > 0) {
            "Se cargaron $created conceptos recurrentes."
          } else {
            "Todos los conceptos recurrentes activos ya están en este mes."
          }
          _controls.update { it.copy(isMutating = false, snackbarMessage = msg) }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(
              isMutating = false,
              snackbarMessage = err.localizedMessage ?: "No se pudieron generar los recurrentes.",
            )
          }
        },
      )
    }
  }

  fun clearCurrentMonth() {
    val inMonth = monthEntries.value
    if (inMonth.isEmpty()) return
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.clearEntriesForMonth(currentUserId, inMonth).fold(
        onSuccess = {
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = "Mes limpiado por completo.")
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error al limpiar el mes.")
          }
        },
      )
    }
  }

  fun clearAllSampleOrUserData() {
    val allEntries = (entriesState.value as? UiState.Success)?.data.orEmpty()
    val allTemplates = (templatesState.value as? UiState.Success)?.data.orEmpty()
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.clearAllEntriesAndTemplates(currentUserId, allEntries, allTemplates).fold(
        onSuccess = {
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = "Todos los registros y plantillas fueron limpiados.")
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error al limpiar datos.")
          }
        },
      )
    }
  }

  fun reloadSampleData() {
    val ctrl = _controls.value
    val allEntries = (entriesState.value as? UiState.Success)?.data.orEmpty()
    val allTemplates = (templatesState.value as? UiState.Success)?.data.orEmpty()
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.reloadSampleTemplateData(
        userId = currentUserId,
        year = ctrl.selectedYear,
        month = ctrl.selectedMonth,
        currentEntries = allEntries,
        currentTemplates = allTemplates,
      ).fold(
        onSuccess = {
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = "Datos de ejemplo cargados para este mes.")
          }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error al cargar ejemplo.")
          }
        },
      )
    }
  }

  fun toggleTemplateActive(template: RecurringTemplate) {
    viewModelScope.launch {
      repository.toggleTemplateActive(currentUserId, template.id, !template.active).onFailure { err ->
        _controls.update {
          it.copy(snackbarMessage = err.localizedMessage ?: "No se pudo actualizar la plantilla.")
        }
      }
    }
  }

  fun deleteTemplate(template: RecurringTemplate) {
    viewModelScope.launch {
      repository.deleteTemplate(currentUserId, template.id).onFailure { err ->
        _controls.update {
          it.copy(snackbarMessage = err.localizedMessage ?: "No se pudo eliminar la plantilla.")
        }
      }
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

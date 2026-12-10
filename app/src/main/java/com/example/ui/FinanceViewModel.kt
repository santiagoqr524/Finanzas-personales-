package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.FinanceRepository
import com.example.model.AppSection
import com.example.model.CategoryBreakdownItem
import com.example.model.CustomCategory
import com.example.model.FinanceEntry
import com.example.model.Household
import com.example.model.MONTH_SHORT_ES
import com.example.model.MonthlyAnnualItem
import com.example.model.MovementType
import com.example.model.PeriodMetrics
import com.example.model.RecurringTemplate
import com.example.model.UiState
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
  val isMutating: Boolean = false,
  val snackbarMessage: String? = null,
)

@OptIn(ExperimentalCoroutinesApi::class)
class FinanceViewModel(
  private val repository: FinanceRepository,
  private val currentUserId: String,
  private val currentUserEmail: String,
) : ViewModel() {

  private val normalizedEmail = currentUserEmail.trim().lowercase()
  private val _controls = MutableStateFlow(FinanceDashboardUiState(selectedHouseholdId = currentUserId))
  val controls: StateFlow<FinanceDashboardUiState> = _controls.asStateFlow()
  private val _bootstrapError = MutableStateFlow<String?>(null)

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
    viewModelScope.launch {
      repository.toggleEntryCompleted(hh.id, entry.id, !entry.completed).onFailure { err ->
        _controls.update {
          it.copy(snackbarMessage = err.localizedMessage ?: "Error al actualizar estado.")
        }
      }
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
    val inMonth = monthEntries.value
    if (inMonth.isEmpty()) return
    viewModelScope.launch {
      _controls.update { it.copy(isMutating = true) }
      repository.clearEntriesForMonth(hh.id, inMonth).fold(
        onSuccess = {
          _controls.update { it.copy(isMutating = false, snackbarMessage = "Mes vaciado por completo.") }
        },
        onFailure = { err ->
          _controls.update {
            it.copy(isMutating = false, snackbarMessage = err.localizedMessage ?: "Error al vaciar el mes.")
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

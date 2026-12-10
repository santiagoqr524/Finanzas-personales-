package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.example.ui.theme.CatColorAbonosCapital
import com.example.ui.theme.CatColorAhorro
import com.example.ui.theme.CatColorAjusteGastos
import com.example.ui.theme.CatColorCasa
import com.example.ui.theme.CatColorCredito
import com.example.ui.theme.CatColorIngresos
import com.example.ui.theme.CatColorInversiones
import com.example.ui.theme.CatColorMercado
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

enum class MovementType(val label: String) {
  INGRESO("Ingreso"),
  GASTO("Gasto");

  companion object {
    fun fromRaw(raw: String?): MovementType =
      entries.firstOrNull { it.name == raw } ?: GASTO
  }
}

enum class FinanceCategory(
  val label: String,
  val color: Color,
  val defaultType: MovementType,
) {
  CREDITO("Crédito", CatColorCredito, MovementType.GASTO),
  MERCADO("Mercado", CatColorMercado, MovementType.GASTO),
  CASA("Casa", CatColorCasa, MovementType.GASTO),
  AHORRO("Ahorro", CatColorAhorro, MovementType.GASTO),
  ABONOS_CAPITAL("Abonos a Capital", CatColorAbonosCapital, MovementType.GASTO),
  AJUSTE_GASTOS("Ajuste de gastos pequeños", CatColorAjusteGastos, MovementType.GASTO),
  INVERSIONES("Inversiones", CatColorInversiones, MovementType.GASTO),
  INGRESOS("Ingresos", CatColorIngresos, MovementType.INGRESO);

  companion object {
    val expenseCategories: List<FinanceCategory> =
      listOf(
        CREDITO,
        MERCADO,
        CASA,
        AHORRO,
        ABONOS_CAPITAL,
        AJUSTE_GASTOS,
        INVERSIONES,
      )

    fun fromRaw(raw: String?): FinanceCategory =
      entries.firstOrNull { it.name == raw } ?: CASA
  }
}

enum class PayDayTab(val label: String, val subtitle: String) {
  DAY_1("Pago Día 1", "Movimientos de inicio de mes"),
  DAY_15("Pago Día 15", "Quincena y cierre de mes"),
}

enum class ChartPeriodFilter(val label: String) {
  MONTH("Mes"),
  DAY_1("Día 1"),
  DAY_15("Día 15"),
}

enum class AppSection(val label: String) {
  CHECKLISTS("Listas"),
  ANALYTICS("Gráficas"),
}

@Keep
@IgnoreExtraProperties
data class FinanceEntry(
  @DocumentId val id: String = "",
  val userId: String = "",
  val concept: String = "",
  val amountCop: Long = 0L,
  val type: String = MovementType.GASTO.name,
  val category: String = FinanceCategory.CASA.name,
  val payDay: Long = 1L,
  val year: Long = 2026L,
  val month: Long = 1L,
  val completed: Boolean = false,
  val recurring: Boolean = false,
  val notes: String = "",
  val templateId: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val movementTypeEnum: MovementType
    get() = MovementType.fromRaw(type)

  val categoryEnum: FinanceCategory
    get() = FinanceCategory.fromRaw(category)

  val belongsToDay1: Boolean
    get() = payDay == 1L

  val belongsToDay15Group: Boolean
    get() = payDay == 15L || payDay == 30L
}

@Keep
@IgnoreExtraProperties
data class RecurringTemplate(
  @DocumentId val id: String = "",
  val userId: String = "",
  val concept: String = "",
  val amountCop: Long = 0L,
  val type: String = MovementType.GASTO.name,
  val category: String = FinanceCategory.CASA.name,
  val payDay: Long = 1L,
  val notes: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val movementTypeEnum: MovementType
    get() = MovementType.fromRaw(type)

  val categoryEnum: FinanceCategory
    get() = FinanceCategory.fromRaw(category)
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
  val userId: String = "",
  val initialized: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class PeriodMetrics(
  val totalIngresos: Long = 0L,
  val ingresosRealizados: Long = 0L,
  val totalGastos: Long = 0L,
  val gastosPagados: Long = 0L,
  val faltaPorPagar: Long = 0L,
  val disponibleProyectado: Long = 0L,
  val disponibleEnCaja: Long = 0L,
  val completedCount: Int = 0,
  val totalCount: Int = 0,
)

data class CategoryBreakdownItem(
  val category: FinanceCategory,
  val totalCop: Long,
  val paidCop: Long,
  val pendingCop: Long,
)

data class MonthlyAnnualItem(
  val month: Int,
  val shortName: String,
  val ingresosCop: Long,
  val gastosCop: Long,
)

sealed interface UiState<out T> {
  data object Loading : UiState<Nothing>
  data class Success<T>(val data: T) : UiState<T>
  data class Error(val message: String) : UiState<Nothing>
}

private val copSymbols = DecimalFormatSymbols(
  Locale.Builder().setLanguage("es").setRegion("CO").build()
).apply {
  groupingSeparator = '.'
  decimalSeparator = ','
}

private val copFormatter = DecimalFormat("#,##0", copSymbols)

fun formatCop(amount: Long): String {
  val prefix = if (amount < 0L) "-$ " else "$ "
  return prefix + copFormatter.format(kotlin.math.abs(amount))
}

fun formatCopCompact(amount: Long): String {
  val abs = kotlin.math.abs(amount)
  val sign = if (amount < 0L) "-" else ""
  return when {
    abs >= 1_000_000L -> {
      val millions = abs / 1_000_000.0
      if (millions % 1.0 == 0.0) "${sign}$${millions.toLong()}M"
      else String.format(Locale.US, "%s$%.1fM", sign, millions)
    }
    abs >= 1_000L -> "${sign}$${abs / 1_000L}k"
    else -> "${sign}$${abs}"
  }
}

val MONTH_NAMES_ES = listOf(
  "Enero",
  "Febrero",
  "Marzo",
  "Abril",
  "Mayo",
  "Junio",
  "Julio",
  "Agosto",
  "Septiembre",
  "Octubre",
  "Noviembre",
  "Diciembre",
)

val MONTH_SHORT_ES = listOf(
  "Ene", "Feb", "Mar", "Abr", "May", "Jun",
  "Jul", "Ago", "Sep", "Oct", "Nov", "Dic",
)

fun monthNameEs(month: Int): String =
  MONTH_NAMES_ES.getOrElse((month - 1).coerceIn(0, 11)) { "Mes" }

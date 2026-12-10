package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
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

enum class AppSection(val label: String) {
  CHECKLISTS("Listas"),
  ANALYTICS("Gráficas"),
  SETTINGS("Configuración"),
}

@Keep
@IgnoreExtraProperties
data class Household(
  @DocumentId val id: String = "",
  val ownerId: String = "",
  val ownerEmail: String = "",
  val name: String = "Finanzas Familiares",
  val memberUids: List<String> = emptyList(),
  val memberEmails: List<String> = emptyList(),
  val payDaysCount: Long = 2L,
  val payDays: List<Long> = listOf(1L, 15L),
  val initialized: Boolean = false,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val sortedPayDays: List<Int>
    get() = payDays.map { it.toInt().coerceIn(1, 31) }.distinct().sorted().ifEmpty { listOf(1, 15) }
}

@Keep
@IgnoreExtraProperties
data class CustomCategory(
  @DocumentId val id: String = "",
  val householdId: String = "",
  val memberEmails: List<String> = emptyList(),
  val name: String = "",
  val colorHex: String = "#F28C28",
  val type: String = MovementType.GASTO.name,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val movementTypeEnum: MovementType
    get() = MovementType.fromRaw(type)

  val color: Color
    get() = parseHexColor(colorHex)
}

@Keep
@IgnoreExtraProperties
data class FinanceEntry(
  @DocumentId val id: String = "",
  val householdId: String = "",
  val memberEmails: List<String> = emptyList(),
  val createdByUid: String = "",
  val concept: String = "",
  val amountCop: Long = 0L,
  val type: String = MovementType.GASTO.name,
  val categoryId: String = "",
  val categoryName: String = "Casa",
  val categoryColorHex: String = "#F28C28",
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

  val color: Color
    get() = if (movementTypeEnum == MovementType.INGRESO) Color(0xFF2EA874) else parseHexColor(categoryColorHex)
}

@Keep
@IgnoreExtraProperties
data class RecurringTemplate(
  @DocumentId val id: String = "",
  val householdId: String = "",
  val memberEmails: List<String> = emptyList(),
  val concept: String = "",
  val amountCop: Long = 0L,
  val type: String = MovementType.GASTO.name,
  val categoryId: String = "",
  val categoryName: String = "Casa",
  val categoryColorHex: String = "#F28C28",
  val payDay: Long = 1L,
  val notes: String = "",
  val active: Boolean = true,
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val movementTypeEnum: MovementType
    get() = MovementType.fromRaw(type)

  val color: Color
    get() = if (movementTypeEnum == MovementType.INGRESO) Color(0xFF2EA874) else parseHexColor(categoryColorHex)
}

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
  val categoryId: String,
  val name: String,
  val color: Color,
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

data class DefaultCategorySeed(
  val name: String,
  val colorHex: String,
  val type: MovementType,
)

val DEFAULT_CATEGORY_SEEDS = listOf(
  DefaultCategorySeed("Crédito", "#9B72CF", MovementType.GASTO),
  DefaultCategorySeed("Mercado", "#F4C430", MovementType.GASTO),
  DefaultCategorySeed("Casa", "#F28C28", MovementType.GASTO),
  DefaultCategorySeed("Ahorro", "#3B82F6", MovementType.GASTO),
  DefaultCategorySeed("Abonos a Capital", "#8B5A2B", MovementType.GASTO),
  DefaultCategorySeed("Ajuste de gastos pequeños", "#E54868", MovementType.GASTO),
  DefaultCategorySeed("Inversiones", "#20B2AA", MovementType.GASTO),
  DefaultCategorySeed("Ingresos", "#2EA874", MovementType.INGRESO),
)

val CATEGORY_COLOR_SWATCHES = listOf(
  "#9B72CF", // Lila
  "#F4C430", // Amarillo
  "#F28C28", // Naranja
  "#3B82F6", // Azul
  "#8B5A2B", // Café
  "#E54868", // Rojo
  "#20B2AA", // Verdeagua
  "#2EA874", // Verde
  "#6366F1", // Índigo
  "#EC4899", // Rosa
  "#14B8A6", // Turquesa
  "#64748B", // Pizarra
)

fun parseHexColor(hex: String): Color {
  val clean = hex.trim().removePrefix("#")
  return try {
    val parsed = clean.toLong(16)
    when (clean.length) {
      6 -> Color((0xFF000000L or parsed).toInt())
      8 -> Color(parsed.toInt())
      else -> Color(0xFFF28C28)
    }
  } catch (_: Exception) {
    Color(0xFFF28C28)
  }
}

fun resolvePayDayBucket(entryPayDay: Int, configuredDays: List<Int>): Int {
  val sorted = configuredDays.distinct().sorted().ifEmpty { listOf(1, 15) }
  if (entryPayDay in sorted) return entryPayDay
  return sorted.lastOrNull { it <= entryPayDay } ?: sorted.first()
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

fun buildExcelCsvContent(
  entries: List<FinanceEntry>,
): String {
  val sb = StringBuilder()
  sb.append('\uFEFF') // UTF-8 BOM for Excel accents
  sb.append("sep=;\n")
  sb.append("Año;Mes;Día de Pago;Concepto;Tipo;Categoría;Monto (COP);Estado;Recurrente;Notas\n")
  entries
    .sortedWith(compareBy<FinanceEntry>({ it.year }, { it.month }, { it.payDay }, { it.concept.lowercase() }))
    .forEach { e ->
      fun csvCell(text: String): String {
        val escaped = text.replace("\"", "\"\"")
        return "\"$escaped\""
      }
      sb.append(e.year).append(';')
        .append(csvCell(monthNameEs(e.month.toInt()))).append(';')
        .append(e.payDay).append(';')
        .append(csvCell(e.concept)).append(';')
        .append(csvCell(e.movementTypeEnum.label)).append(';')
        .append(csvCell(e.categoryName)).append(';')
        .append(e.amountCop).append(';')
        .append(if (e.completed) "Realizado" else "Pendiente").append(';')
        .append(if (e.recurring) "Sí" else "No").append(';')
        .append(csvCell(e.notes)).append('\n')
    }
  return sb.toString()
}

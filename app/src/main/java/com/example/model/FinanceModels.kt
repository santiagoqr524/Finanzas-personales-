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
  CREDITS("Créditos"),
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
  val creditId: String = "",
  val creditInstallmentNumber: Long = 0L,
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

data class ParsedCsvEntry(
  val year: Int,
  val month: Int,
  val payDay: Int,
  val concept: String,
  val type: MovementType,
  val categoryName: String,
  val amountCop: Long,
  val completed: Boolean,
  val recurring: Boolean,
  val notes: String,
)

data class ParsedCsvCredit(
  val name: String,
  val principalBalanceCop: Long,
  val eaRatePercent: Double,
  val totalInstallmentCop: Long,
  val insuranceCop: Long,
  val nextDueYear: Int,
  val nextDueMonth: Int,
  val nextDueDay: Int,
  val linkToMonthlyLists: Boolean,
)

data class ParsedCsvImportResult(
  val entries: List<ParsedCsvEntry> = emptyList(),
  val credits: List<ParsedCsvCredit> = emptyList(),
  val skippedRows: Int = 0,
)

private fun normalizeCsvKey(raw: String): String =
  java.text.Normalizer.normalize(raw.trim().lowercase(Locale.US), java.text.Normalizer.Form.NFD)
    .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")
    .replace(Regex("[^a-z0-9]"), "")

private fun parseCsvRecords(rawText: String): List<List<String>> {
  val cleaned = rawText.removePrefix("\uFEFF").replace("\r\n", "\n").replace("\r", "\n")
  val rawLines = cleaned.split('\n').toMutableList()
  var forcedDelimiter: Char? = null

  if (rawLines.isNotEmpty()) {
    val firstTrim = rawLines.first().trim().lowercase(Locale.US)
    if (firstTrim.startsWith("sep=") && firstTrim.length >= 5) {
      forcedDelimiter = firstTrim[4]
      rawLines.removeAt(0)
    }
  }

  val body = rawLines.joinToString("\n").trim()
  if (body.isBlank()) return emptyList()

  val firstLine = rawLines.firstOrNull { it.isNotBlank() } ?: ""
  val delimiter = forcedDelimiter ?: run {
    val semis = firstLine.count { it == ';' }
    val commas = firstLine.count { it == ',' }
    if (semis >= commas) ';' else ','
  }

  val rows = mutableListOf<List<String>>()
  val currentRow = mutableListOf<String>()
  val cell = StringBuilder()
  var inQuotes = false
  var i = 0

  while (i < body.length) {
    val ch = body[i]
    if (inQuotes) {
      if (ch == '"') {
        if (i + 1 < body.length && body[i + 1] == '"') {
          cell.append('"')
          i += 2
          continue
        } else {
          inQuotes = false
        }
      } else {
        cell.append(ch)
      }
    } else {
      when (ch) {
        '"' -> inQuotes = true
        delimiter -> {
          currentRow.add(cell.toString().trim())
          cell.setLength(0)
        }
        '\n' -> {
          currentRow.add(cell.toString().trim())
          cell.setLength(0)
          if (currentRow.any { it.isNotEmpty() }) {
            rows.add(currentRow.toList())
          }
          currentRow.clear()
        }
        else -> cell.append(ch)
      }
    }
    i++
  }

  if (cell.isNotEmpty() || currentRow.isNotEmpty()) {
    currentRow.add(cell.toString().trim())
    if (currentRow.any { it.isNotEmpty() }) {
      rows.add(currentRow.toList())
    }
  }
  return rows
}

private fun parseMonthValue(raw: String, fallbackMonth: Int): Int {
  val trimmed = raw.trim()
  trimmed.toIntOrNull()?.let { n ->
    if (n in 1..12) return n
  }
  val norm = normalizeCsvKey(trimmed)
  val fullIndex = MONTH_NAMES_ES.indexOfFirst { normalizeCsvKey(it) == norm }
  if (fullIndex >= 0) return fullIndex + 1
  val shortIndex = MONTH_SHORT_ES.indexOfFirst { normalizeCsvKey(it) == norm || norm.startsWith(normalizeCsvKey(it)) }
  if (shortIndex >= 0) return shortIndex + 1
  return fallbackMonth.coerceIn(1, 12)
}

private fun parseCopDigits(raw: String): Long {
  val cleaned = raw.trim()
    .replace("$", "")
    .replace("COP", "", ignoreCase = true)
    .replace(".", "")
    .replace(",", "")
    .replace(" ", "")
  return cleaned.toLongOrNull() ?: 0L
}

private fun parseBooleanEs(raw: String, defaultValue: Boolean): Boolean {
  val norm = normalizeCsvKey(raw)
  return when {
    norm in setOf("realizado", "pagado", "si", "true", "1", "yes", "completado", "hecho") -> true
    norm in setOf("pendiente", "no", "false", "0") -> false
    else -> defaultValue
  }
}

fun parseExcelCsvFile(
  csvText: String,
  fallbackYear: Int,
  fallbackMonth: Int,
): ParsedCsvImportResult {
  val records = parseCsvRecords(csvText)
  if (records.size < 2) return ParsedCsvImportResult()

  val headers = records.first().map(::normalizeCsvKey)
  fun colIndex(vararg aliases: String): Int =
    headers.indexOfFirst { h -> aliases.any { a -> h == a || h.contains(a) } }

  val isCreditsCsv = colIndex("credito", "nombrecredito") >= 0 &&
    colIndex("saldocapital", "saldocapitalcop") >= 0

  if (isCreditsCsv) {
    val idxName = colIndex("credito", "nombre")
    val idxBal = colIndex("saldocapitalcop", "saldocapital")
    val idxEa = colIndex("tasaeapct", "tasaea", "ea")
    val idxCuota = colIndex("cuotatotalcop", "cuotatotal", "cuota")
    val idxSeg = colIndex("seguroscop", "seguros")
    val idxNext = colIndex("proximacuota", "proxima")
    val idxLink = colIndex("vinculadoalistas", "vinculado")

    val credits = mutableListOf<ParsedCsvCredit>()
    var skipped = 0
    for (row in records.drop(1)) {
      val name = row.getOrNull(idxName).orEmpty().trim().take(80)
      val bal = parseCopDigits(row.getOrNull(idxBal).orEmpty())
      val ea = row.getOrNull(idxEa).orEmpty().replace("%", "").replace(",", ".").trim().toDoubleOrNull()
      val cuota = parseCopDigits(row.getOrNull(idxCuota).orEmpty())
      val seg = if (idxSeg >= 0) parseCopDigits(row.getOrNull(idxSeg).orEmpty()) else 0L
      if (name.isBlank() || ea == null || cuota <= 0L) {
        skipped++
        continue
      }
      var dueDay = 15
      var dueMonth = fallbackMonth
      var dueYear = fallbackYear
      val rawDue = if (idxNext >= 0) row.getOrNull(idxNext).orEmpty().trim() else ""
      if (rawDue.isNotBlank()) {
        val parts = rawDue.split(Regex("\\s+"))
        if (parts.size >= 3) {
          dueDay = (parts[0].toIntOrNull() ?: 15).coerceIn(1, 31)
          dueMonth = parseMonthValue(parts[1], fallbackMonth)
          dueYear = (parts[2].toIntOrNull() ?: fallbackYear).coerceIn(2000, 2100)
        }
      }
      val linked = if (idxLink >= 0) parseBooleanEs(row.getOrNull(idxLink).orEmpty(), false) else false
      credits += ParsedCsvCredit(
        name = name,
        principalBalanceCop = bal.coerceIn(0L, 100_000_000_000L),
        eaRatePercent = ea.coerceIn(0.0, 200.0),
        totalInstallmentCop = cuota.coerceIn(1L, 100_000_000_000L),
        insuranceCop = seg.coerceIn(0L, 100_000_000_000L),
        nextDueYear = dueYear,
        nextDueMonth = dueMonth,
        nextDueDay = dueDay,
        linkToMonthlyLists = linked,
      )
    }
    return ParsedCsvImportResult(credits = credits, skippedRows = skipped)
  }

  val idxYear = colIndex("ano", "anio", "year")
  val idxMonth = colIndex("mes", "month")
  val idxDay = colIndex("diadepago", "diapago", "dia", "payday")
  val idxConcept = colIndex("concepto", "concept", "nombre", "descripcion")
  val idxType = colIndex("tipo", "type")
  val idxCat = colIndex("categoria", "category")
  val idxAmount = colIndex("montocop", "monto", "valor", "amount")
  val idxDone = colIndex("estado", "realizado", "completed", "status")
  val idxRec = colIndex("recurrente", "recurring")
  val idxNotes = colIndex("notas", "notes", "nota")

  if (idxConcept < 0 || idxAmount < 0) {
    return ParsedCsvImportResult(skippedRows = (records.size - 1).coerceAtLeast(0))
  }

  val entries = mutableListOf<ParsedCsvEntry>()
  var skipped = 0
  for (row in records.drop(1)) {
    val concept = row.getOrNull(idxConcept).orEmpty().trim().take(80)
    val amount = parseCopDigits(row.getOrNull(idxAmount).orEmpty())
    if (concept.isBlank() || amount <= 0L) {
      skipped++
      continue
    }
    val year = (if (idxYear >= 0) row.getOrNull(idxYear)?.toIntOrNull() else null)?.coerceIn(2000, 2100) ?: fallbackYear
    val month = if (idxMonth >= 0) parseMonthValue(row.getOrNull(idxMonth).orEmpty(), fallbackMonth) else fallbackMonth
    val payDay = (if (idxDay >= 0) row.getOrNull(idxDay)?.toIntOrNull() else null)?.coerceIn(1, 31) ?: 1
    val rawType = if (idxType >= 0) normalizeCsvKey(row.getOrNull(idxType).orEmpty()) else "gasto"
    val type = if (rawType.contains("ingres")) MovementType.INGRESO else MovementType.GASTO
    val catName = (if (idxCat >= 0) row.getOrNull(idxCat).orEmpty().trim() else "")
      .ifBlank { if (type == MovementType.INGRESO) "Ingresos" else "Casa" }
      .take(40)
    val completed = if (idxDone >= 0) parseBooleanEs(row.getOrNull(idxDone).orEmpty(), false) else false
    val recurring = if (idxRec >= 0) parseBooleanEs(row.getOrNull(idxRec).orEmpty(), true) else true
    val notes = (if (idxNotes >= 0) row.getOrNull(idxNotes).orEmpty().trim() else "").take(300)

    entries += ParsedCsvEntry(
      year = year,
      month = month,
      payDay = payDay,
      concept = concept,
      type = type,
      categoryName = catName,
      amountCop = amount.coerceIn(1L, 100_000_000_000L),
      completed = completed,
      recurring = recurring,
      notes = notes,
    )
  }
  return ParsedCsvImportResult(entries = entries, skippedRows = skipped)
}

package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.util.Calendar
import java.util.Locale
import kotlin.math.ceil
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

const val MAX_CREDIT_INSTALLMENTS = 360

@Keep
@IgnoreExtraProperties
data class CreditAccount(
  @DocumentId val id: String = "",
  val householdId: String = "",
  val memberEmails: List<String> = emptyList(),
  val createdByUid: String = "",
  val name: String = "",
  val principalBalanceCop: Long = 0L,
  val originalPrincipalCop: Long = 1L,
  val eaRatePercent: Double = 0.0,
  val totalInstallmentCop: Long = 0L,
  val insuranceCop: Long = 0L,
  val knownTermInstallments: Long = 0L,
  val nextDueYear: Long = 2026L,
  val nextDueMonth: Long = 12L,
  val nextDueDay: Long = 15L,
  val simExtraSingleCop: Long = 0L,
  val simExtraSingleInstallment: Long = 1L,
  val simExtraMonthlyCop: Long = 0L,
  val realExtraPayments: Map<String, Long> = emptyMap(),
  val linkToMonthlyLists: Boolean = false,
  val notes: String = "",
  @ServerTimestamp val createdAt: Timestamp? = null,
  @ServerTimestamp val updatedAt: Timestamp? = null,
) {
  val totalRealExtraPaidCop: Long
    get() = realExtraPayments.values.sumOf { it.coerceAtLeast(0L) }
}

data class CreditPlanRow(
  val installmentNumber: Int,
  val dueYear: Int,
  val dueMonth: Int,
  val dueDay: Int,
  val initialBalanceCop: Long,
  val interestCop: Long,
  val regularPrincipalCop: Long,
  val insuranceCop: Long,
  val simExtraCop: Long,
  val realExtraCop: Long,
  val totalPaidCop: Long,
  val endingBalanceCop: Long,
)

data class CreditSimulationResult(
  val rows: List<CreditPlanRow>,
  val installmentCount: Int,
  val exceeds360: Boolean,
  val payoffYear: Int,
  val payoffMonth: Int,
  val payoffDay: Int,
  val totalInterestCop: Long,
  val totalInsuranceCop: Long,
  val totalExtraPrincipalCop: Long,
  val totalPaidCop: Long,
)

data class CreditComparisonSummary(
  val credit: CreditAccount,
  val monthlyRatePercent: Double,
  val baseline: CreditSimulationResult,
  val withExtras: CreditSimulationResult,
  val installmentsSaved: Int,
  val interestSavedCop: Long,
  val insuranceSavedCop: Long,
  val totalSavedCop: Long,
  val totalRealExtraPaidCop: Long,
  val priorityRankByEa: Int?, // 1 = highest EA rate among active credits
)

data class CreditsPortfolioSummary(
  val activeCount: Int = 0,
  val totalPrincipalCop: Long = 0L,
  val totalOriginalPrincipalCop: Long = 0L,
  val totalMonthlyInstallmentsCop: Long = 0L,
  val totalRealExtraCop: Long = 0L,
  val totalInterestSavedCop: Long = 0L,
  val totalSavedCop: Long = 0L,
  val progressPercent: Int = 0,
)

fun monthlyRateFractionFromEa(eaRatePercent: Double): Double {
  val eaFraction = (eaRatePercent.coerceIn(0.0, 200.0)) / 100.0
  return (1.0 + eaFraction).pow(1.0 / 12.0) - 1.0
}

fun calculateInstallmentForTermCop(
  principalBalanceCop: Long,
  eaRatePercent: Double,
  termInstallments: Int,
  insuranceCop: Long = 0L,
): Long {
  if (principalBalanceCop <= 0L || termInstallments !in 1..MAX_CREDIT_INSTALLMENTS) return 0L
  val monthlyRate = monthlyRateFractionFromEa(eaRatePercent)
  val baseCuota = if (monthlyRate <= 0.0) {
    ceil(principalBalanceCop.toDouble() / termInstallments.toDouble()).toLong()
  } else {
    val denom = 1.0 - (1.0 + monthlyRate).pow(-termInstallments.toDouble())
    if (denom <= 0.0) {
      ceil(principalBalanceCop.toDouble() / termInstallments.toDouble()).toLong()
    } else {
      ceil((principalBalanceCop.toDouble() * monthlyRate) / denom).toLong()
    }
  }
  return (baseCuota.coerceAtLeast(1L) + insuranceCop.coerceAtLeast(0L))
    .coerceAtMost(100_000_000_000L)
}

private fun shiftYearMonthDay(
  startYear: Int,
  startMonth: Int,
  preferredDay: Int,
  monthOffset: Int,
): Triple<Int, Int, Int> {
  val totalMonths = (startYear * 12) + (startMonth - 1) + monthOffset
  val targetYear = totalMonths / 12
  val targetMonth = (totalMonths % 12) + 1
  val cal = Calendar.getInstance().apply {
    set(Calendar.YEAR, targetYear)
    set(Calendar.MONTH, targetMonth - 1)
    set(Calendar.DAY_OF_MONTH, 1)
  }
  val maxDayInMonth = cal.getActualMaximum(Calendar.DAY_OF_MONTH)
  return Triple(targetYear, targetMonth, preferredDay.coerceIn(1, maxDayInMonth))
}

fun simulateCreditSchedule(
  credit: CreditAccount,
  includeExtras: Boolean,
): CreditSimulationResult {
  val monthlyRate = monthlyRateFractionFromEa(credit.eaRatePercent)
  val startYear = credit.nextDueYear.toInt().coerceIn(2000, 2100)
  val startMonth = credit.nextDueMonth.toInt().coerceIn(1, 12)
  val dueDay = credit.nextDueDay.toInt().coerceIn(1, 31)

  var balance = credit.principalBalanceCop.coerceAtLeast(0L)
  if (balance == 0L) {
    return CreditSimulationResult(
      rows = emptyList(),
      installmentCount = 0,
      exceeds360 = false,
      payoffYear = startYear,
      payoffMonth = startMonth,
      payoffDay = dueDay,
      totalInterestCop = 0L,
      totalInsuranceCop = 0L,
      totalExtraPrincipalCop = 0L,
      totalPaidCop = 0L,
    )
  }

  val rows = mutableListOf<CreditPlanRow>()
  val insurancePerMonth = credit.insuranceCop.coerceAtLeast(0L)
  val baseCuota = (credit.totalInstallmentCop - insurancePerMonth).coerceAtLeast(0L)
  val singleTargetRow = credit.simExtraSingleInstallment.toInt().coerceIn(1, MAX_CREDIT_INSTALLMENTS)

  var totalInterest = 0L
  var totalInsurance = 0L
  var totalExtra = 0L
  var totalPaid = 0L

  for (n in 1..MAX_CREDIT_INSTALLMENTS) {
    if (balance <= 0L) break

    val (y, m, d) = shiftYearMonthDay(startYear, startMonth, dueDay, n - 1)
    val initialBal = balance
    val interest = (initialBal.toDouble() * monthlyRate).roundToLong().coerceAtLeast(0L)

    val regularPrincipal = if (initialBal + interest <= baseCuota) {
      initialBal
    } else {
      (baseCuota - interest).coerceAtLeast(0L).coerceAtMost(initialBal)
    }

    val afterRegular = (initialBal - regularPrincipal).coerceAtLeast(0L)

    var simExtra = 0L
    var realExtra = 0L
    if (includeExtras && afterRegular > 0L) {
      val plannedSingle = if (n == singleTargetRow) credit.simExtraSingleCop.coerceAtLeast(0L) else 0L
      val plannedMonthly = credit.simExtraMonthlyCop.coerceAtLeast(0L)
      val recordedReal = (credit.realExtraPayments[n.toString()] ?: 0L).coerceAtLeast(0L)

      realExtra = min(afterRegular, recordedReal)
      val remainingAfterReal = (afterRegular - realExtra).coerceAtLeast(0L)
      simExtra = min(remainingAfterReal, plannedSingle + plannedMonthly)
    }

    val appliedExtra = realExtra + simExtra
    val endingBal = (afterRegular - appliedExtra).coerceAtLeast(0L)
    val totalRowPaid = regularPrincipal + interest + insurancePerMonth + appliedExtra

    rows += CreditPlanRow(
      installmentNumber = n,
      dueYear = y,
      dueMonth = m,
      dueDay = d,
      initialBalanceCop = initialBal,
      interestCop = interest,
      regularPrincipalCop = regularPrincipal,
      insuranceCop = insurancePerMonth,
      simExtraCop = simExtra,
      realExtraCop = realExtra,
      totalPaidCop = totalRowPaid,
      endingBalanceCop = endingBal,
    )

    totalInterest += interest
    totalInsurance += insurancePerMonth
    totalExtra += appliedExtra
    totalPaid += totalRowPaid
    balance = endingBal
  }

  val exceeds360 = balance > 0L
  val lastRow = rows.lastOrNull()
  return CreditSimulationResult(
    rows = rows,
    installmentCount = rows.size,
    exceeds360 = exceeds360,
    payoffYear = lastRow?.dueYear ?: startYear,
    payoffMonth = lastRow?.dueMonth ?: startMonth,
    payoffDay = lastRow?.dueDay ?: dueDay,
    totalInterestCop = totalInterest,
    totalInsuranceCop = totalInsurance,
    totalExtraPrincipalCop = totalExtra,
    totalPaidCop = totalPaid,
  )
}

fun buildCreditComparisons(credits: List<CreditAccount>): List<CreditComparisonSummary> {
  val activeRankedIds = credits
    .filter { it.principalBalanceCop > 0L }
    .sortedWith(compareByDescending<CreditAccount> { it.eaRatePercent }.thenByDescending { it.principalBalanceCop })
    .mapIndexed { index, credit -> credit.id to (index + 1) }
    .toMap()

  return credits.map { credit ->
    val monthlyRatePct = monthlyRateFractionFromEa(credit.eaRatePercent) * 100.0
    val baseline = simulateCreditSchedule(credit, includeExtras = false)
    val withExtras = simulateCreditSchedule(credit, includeExtras = true)

    val installmentsSaved = if (!baseline.exceeds360 && !withExtras.exceeds360) {
      max(0, baseline.installmentCount - withExtras.installmentCount)
    } else {
      0
    }
    val interestSaved = if (!baseline.exceeds360 && !withExtras.exceeds360) {
      max(0L, baseline.totalInterestCop - withExtras.totalInterestCop)
    } else {
      0L
    }
    val insuranceSaved = if (!baseline.exceeds360 && !withExtras.exceeds360) {
      max(0L, baseline.totalInsuranceCop - withExtras.totalInsuranceCop)
    } else {
      0L
    }

    CreditComparisonSummary(
      credit = credit,
      monthlyRatePercent = monthlyRatePct,
      baseline = baseline,
      withExtras = withExtras,
      installmentsSaved = installmentsSaved,
      interestSavedCop = interestSaved,
      insuranceSavedCop = insuranceSaved,
      totalSavedCop = interestSaved + insuranceSaved,
      totalRealExtraPaidCop = credit.totalRealExtraPaidCop,
      priorityRankByEa = activeRankedIds[credit.id],
    )
  }.sortedWith(
    compareBy<CreditComparisonSummary>(
      { it.credit.principalBalanceCop <= 0L },
      { it.priorityRankByEa ?: Int.MAX_VALUE },
      { it.credit.name.lowercase() },
    )
  )
}

fun computePortfolioSummary(items: List<CreditComparisonSummary>): CreditsPortfolioSummary {
  val active = items.filter { it.credit.principalBalanceCop > 0L }
  val totalPrincipal = active.sumOf { it.credit.principalBalanceCop }
  val totalOriginal = items.sumOf { max(it.credit.originalPrincipalCop, it.credit.principalBalanceCop) }
  val progressPct = if (totalOriginal > 0L) {
    val paid = (totalOriginal - totalPrincipal).coerceAtLeast(0L)
    ((paid.toDouble() / totalOriginal.toDouble()) * 100.0).toInt().coerceIn(0, 100)
  } else {
    0
  }
  return CreditsPortfolioSummary(
    activeCount = active.size,
    totalPrincipalCop = totalPrincipal,
    totalOriginalPrincipalCop = totalOriginal,
    totalMonthlyInstallmentsCop = active.sumOf { it.credit.totalInstallmentCop },
    totalRealExtraCop = items.sumOf { it.totalRealExtraPaidCop },
    totalInterestSavedCop = items.sumOf { it.interestSavedCop },
    totalSavedCop = items.sumOf { it.totalSavedCop },
    progressPercent = progressPct,
  )
}

fun formatEaPercent(rate: Double): String =
  String.format(Locale.US, "%.2f%% EA", rate)

fun formatShortDueDate(year: Int, month: Int, day: Int): String =
  "${day.toString().padStart(2, '0')} ${MONTH_SHORT_ES[(month - 1).coerceIn(0, 11)]} $year"

fun buildCreditsExcelCsvContent(items: List<CreditComparisonSummary>): String {
  val sb = StringBuilder()
  sb.append('\uFEFF')
  sb.append("sep=;\n")
  sb.append("Prioridad EA;Crédito;Saldo Capital (COP);Tasa EA (%);Cuota Total (COP);Seguros (COP);Próxima Cuota;Cuotas Sin Abono;Cuotas Con Abono;Cuotas Ahorradas;Intereses Ahorrados (COP);Ahorro Total (COP);Abonos Reales Columna N (COP);Vinculado a Listas\n")
  items.forEach { item ->
    val c = item.credit
    fun csvCell(text: String): String = "\"${text.replace("\"", "\"\"")}\""
    sb.append(item.priorityRankByEa?.toString() ?: "-").append(';')
      .append(csvCell(c.name)).append(';')
      .append(c.principalBalanceCop).append(';')
      .append(String.format(Locale.US, "%.2f", c.eaRatePercent)).append(';')
      .append(c.totalInstallmentCop).append(';')
      .append(c.insuranceCop).append(';')
      .append(csvCell(formatShortDueDate(c.nextDueYear.toInt(), c.nextDueMonth.toInt(), c.nextDueDay.toInt()))).append(';')
      .append(if (item.baseline.exceeds360) ">360" else item.baseline.installmentCount.toString()).append(';')
      .append(if (item.withExtras.exceeds360) ">360" else item.withExtras.installmentCount.toString()).append(';')
      .append(item.installmentsSaved).append(';')
      .append(item.interestSavedCop).append(';')
      .append(item.totalSavedCop).append(';')
      .append(item.totalRealExtraPaidCop).append(';')
      .append(if (c.linkToMonthlyLists) "Sí" else "No")
      .append('\n')
  }
  return sb.toString()
}

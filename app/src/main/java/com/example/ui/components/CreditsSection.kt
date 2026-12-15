package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarToday
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlaylistAddCheck
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.TrendingDown
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CreditAccount
import com.example.model.CreditComparisonSummary
import com.example.model.CreditsPortfolioSummary
import com.example.model.buildCreditsExcelCsvContent
import com.example.model.formatCop
import com.example.model.formatEaPercent
import com.example.model.formatShortDueDate
import com.example.model.monthNameEs
import com.example.ui.theme.CatColorAbonosCapital
import com.example.ui.theme.CatColorCredito
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorIncomeGreen
import com.example.ui.theme.ColorPendingAmber
import com.example.ui.theme.MonetaryMediumStyle
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CreditsSection(
  comparisons: List<CreditComparisonSummary>,
  portfolio: CreditsPortfolioSummary,
  selectedYear: Int,
  selectedMonth: Int,
  isMutating: Boolean,
  onAddCredit: () -> Unit,
  onEditCredit: (CreditAccount) -> Unit,
  onRefreshStatement: (CreditAccount) -> Unit,
  onOpenPlan: (String) -> Unit,
  onToggleLinkToMonthlyLists: (CreditAccount) -> Unit,
  onSyncInstallmentToMonth: (CreditAccount) -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var showGuide by remember { mutableStateOf(false) }

  val exportCreditsLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv")
  ) { uri ->
    if (uri != null) {
      try {
        val csv = buildCreditsExcelCsvContent(comparisons)
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(csv.toByteArray(Charsets.UTF_8))
        }
        Toast.makeText(context, "Control de créditos exportado a Excel.", Toast.LENGTH_SHORT).show()
      } catch (e: Exception) {
        Toast.makeText(context, "No se pudo exportar: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
      }
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "credits_portfolio_summary") {
      PortfolioSummaryGrid(portfolio = portfolio)
    }

    item(key = "credits_action_bar") {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedButton(
          onClick = { showGuide = !showGuide },
          modifier = Modifier
            .weight(1f)
            .height(44.dp)
            .testTag("toggle_credits_guide_btn"),
        ) {
          Icon(
            imageVector = if (showGuide) Icons.Rounded.ExpandLess else Icons.Rounded.Info,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
          )
          Spacer(modifier = Modifier.width(6.dp))
          Text(
            text = if (showGuide) "Ocultar reglas" else "Cómo se calcula",
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }

        if (comparisons.isNotEmpty()) {
          OutlinedButton(
            onClick = {
              exportCreditsLauncher.launch("nido_creditos_${selectedYear}_${selectedMonth}.csv")
            },
            modifier = Modifier
              .height(44.dp)
              .testTag("export_credits_csv_btn"),
          ) {
            Icon(Icons.Rounded.Download, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Excel")
          }
        }
      }
    }

    item(key = "credits_guide_panel") {
      AnimatedVisibility(visible = showGuide) {
        CreditsMethodologyCard()
      }
    }

    if (comparisons.isEmpty()) {
      item(key = "credits_empty_state") {
        EmptyCreditsCard(onAddCredit = onAddCredit)
      }
    } else {
      items(comparisons, key = { it.credit.id }) { item ->
        CreditComparisonCard(
          summary = item,
          selectedMonthName = monthNameEs(selectedMonth),
          isMutating = isMutating,
          onEdit = { onEditCredit(item.credit) },
          onRefreshStatement = { onRefreshStatement(item.credit) },
          onOpenPlan = { onOpenPlan(item.credit.id) },
          onToggleLink = { onToggleLinkToMonthlyLists(item.credit) },
          onSyncInstallment = { onSyncInstallmentToMonth(item.credit) },
        )
      }
    }
  }
}

@Composable
private fun PortfolioSummaryGrid(portfolio: CreditsPortfolioSummary) {
  Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      CreditKpiTile(
        label = "Saldo de capital (${portfolio.activeCount})",
        value = formatCop(portfolio.totalPrincipalCop),
        sub = "Amortizado: ${portfolio.progressPercent}% del original",
        accentColor = CatColorCredito,
        modifier = Modifier.weight(1f),
      )
      CreditKpiTile(
        label = "Cuotas mensuales",
        value = formatCop(portfolio.totalMonthlyInstallmentsCop),
        sub = "Incluye seguros reportados",
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      CreditKpiTile(
        label = "Ahorro estimado",
        value = formatCop(portfolio.totalSavedCop),
        sub = "Intereses: ${formatCop(portfolio.totalInterestSavedCop)}",
        accentColor = ColorIncomeGreen,
        modifier = Modifier.weight(1f),
      )
      CreditKpiTile(
        label = "Abonos reales (Col. N)",
        value = formatCop(portfolio.totalRealExtraCop),
        sub = "Siempre reduce plazo",
        accentColor = CatColorAbonosCapital,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun CreditKpiTile(
  label: String,
  value: String,
  sub: String,
  accentColor: Color,
  modifier: Modifier = Modifier,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    modifier = modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
  ) {
    Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
      ) {
        Box(
          modifier = Modifier
            .size(8.dp)
            .clip(CircleShape)
            .background(accentColor),
        )
        Text(
          text = label,
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Spacer(modifier = Modifier.height(4.dp))
      Text(
        text = value,
        style = MonetaryMediumStyle,
        color = MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = sub,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun CreditsMethodologyCard() {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
  ) {
    Column(
      modifier = Modifier.padding(14.dp),
      verticalArrangement = Arrangement.spacedBy(6.dp),
    ) {
      Text(
        text = "Reglas de simulación y control (extractos + abonos)",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "• Ingresa el saldo de capital del extracto (no el valor para pago total), la tasa EA, cuota total, seguros y próxima cuota.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• Interés mensual = (1 + tasa EA)^(1/12) − 1 sobre el saldo de capital. Los abonos siempre reducen plazo manteniendo la cuota.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• El plan proyecta hasta 360 cuotas. Usa Prioridad por tasa EA para decidir qué crédito abonar primero.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Text(
        text = "• Al llegar un extracto nuevo, pulsa «Nuevo extracto» para actualizar los datos y reiniciar la Columna N.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CreditComparisonCard(
  summary: CreditComparisonSummary,
  selectedMonthName: String,
  isMutating: Boolean,
  onEdit: () -> Unit,
  onRefreshStatement: () -> Unit,
  onOpenPlan: () -> Unit,
  onToggleLink: () -> Unit,
  onSyncInstallment: () -> Unit,
) {
  val credit = summary.credit
  val original = credit.originalPrincipalCop.coerceAtLeast(credit.principalBalanceCop).coerceAtLeast(1L)
  val currentBal = summary.currentBalanceCop
  val paidRatio = ((original - currentBal).coerceAtLeast(0L).toFloat() / original.toFloat())
    .coerceIn(0f, 1f)
  val isSettled = currentBal <= 0L

  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    border = BorderStroke(1.dp, if (isSettled) ColorIncomeGreen.copy(alpha = 0.5f) else MaterialTheme.colorScheme.outlineVariant),
    modifier = Modifier
      .fillMaxWidth()
      .testTag("credit_card_${credit.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min),
    ) {
      Box(
        modifier = Modifier
          .width(6.dp)
          .fillMaxHeight()
          .background(if (isSettled) ColorIncomeGreen else CatColorCredito),
      )

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        // Header + priority badge
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.Top,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              text = credit.name,
              style = MaterialTheme.typography.titleMedium,
              fontWeight = FontWeight.Bold,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 2,
              overflow = TextOverflow.Ellipsis,
            )
            Text(
              text = "Saldo capital: ${formatCop(currentBal)}",
              style = MonetaryMediumStyle,
              color = if (isSettled) ColorIncomeGreen else MaterialTheme.colorScheme.primary,
            )
            if (summary.paidInstallmentCount > 0 || summary.totalRealExtraPaidCop > 0L) {
              Text(
                text = "Base extracto: ${formatCop(credit.principalBalanceCop)} • Pagadas: ${summary.paidInstallmentCount}/${summary.withExtras.installmentCount}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }

          if (isSettled) {
            Surface(
              shape = RoundedCornerShape(8.dp),
              color = ColorIncomeGreen.copy(alpha = 0.14f),
            ) {
              Text(
                text = "✓ Saldado",
                style = MaterialTheme.typography.labelSmall,
                fontWeight = FontWeight.Bold,
                color = ColorIncomeGreen,
                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
              )
            }
          } else {
            summary.priorityRankByEa?.let { rank ->
              val badgeBg = if (rank == 1) CatColorAbonosCapital.copy(alpha = 0.14f) else CatColorCredito.copy(alpha = 0.14f)
              val badgeText = if (rank == 1) CatColorAbonosCapital else CatColorCredito
              Surface(
                shape = RoundedCornerShape(8.dp),
                color = badgeBg,
              ) {
                Text(
                  text = if (rank == 1) "Prioridad #1 EA" else "Prioridad #$rank EA",
                  style = MaterialTheme.typography.labelSmall,
                  fontWeight = FontWeight.Bold,
                  color = badgeText,
                  modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                )
              }
            }
          }
        }

        // Progress bar
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
          LinearProgressIndicator(
            progress = { paidRatio },
            color = if (isSettled) ColorIncomeGreen else CatColorCredito,
            trackColor = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
              .fillMaxWidth()
              .height(7.dp)
              .clip(RoundedCornerShape(4.dp)),
          )
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "${(paidRatio * 100).toInt()}% amortizado",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Original: ${formatCop(original)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
        }

        // Key extract pills
        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(6.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          CreditChipBadge(
            text = "${formatEaPercent(credit.eaRatePercent)} (${String.format(Locale.US, "%.2f", summary.monthlyRatePercent)}% mes)",
            color = CatColorCredito,
          )
          CreditChipBadge(
            text = "Cuota: ${formatCop(credit.totalInstallmentCop)}",
            color = MaterialTheme.colorScheme.primary,
          )
          if (credit.knownTermInstallments > 0L) {
            CreditChipBadge(
              text = "Plazo: ${credit.knownTermInstallments} cuotas",
              color = CatColorCredito,
            )
          }
          if (credit.insuranceCop > 0L) {
            CreditChipBadge(
              text = "Seguros: ${formatCop(credit.insuranceCop)}",
              color = MaterialTheme.colorScheme.tertiary,
            )
          }
          CreditChipBadge(
            text = if (isSettled) {
              "✓ Crédito saldado"
            } else {
              "Próx (#${summary.nextUnpaidInstallmentNumber}): ${formatShortDueDate(summary.nextDueYear, summary.nextDueMonth, summary.nextDueDay)}"
            },
            color = if (isSettled) ColorIncomeGreen else ColorPendingAmber,
          )
        }

        // Warning if > 360 installments
        if (summary.baseline.exceeds360 || summary.withExtras.exceeds360) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = ColorDangerRed.copy(alpha = 0.1f),
            modifier = Modifier.fillMaxWidth(),
          ) {
            Row(
              modifier = Modifier.padding(10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
              Icon(Icons.Rounded.WarningAmber, contentDescription = null, tint = ColorDangerRed, modifier = Modifier.size(18.dp))
              Text(
                text = "Más de 360 cuotas: revisa si la cuota cubre los intereses mensuales y seguros.",
                style = MaterialTheme.typography.bodySmall,
                color = ColorDangerRed,
              )
            }
          }
        } else {
          // Section 4 Comparison: Sin abonos vs Con abonos
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
            modifier = Modifier
              .fillMaxWidth()
              .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
          ) {
            Column(
              modifier = Modifier.padding(10.dp),
              verticalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
              ) {
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "SIN ABONOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = if (summary.paidInstallmentCount > 0) "${summary.remainingBaselineInstallments} restantes" else "${summary.baseline.installmentCount} cuotas",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = "Fin: ${formatShortDueDate(summary.baseline.payoffYear, summary.baseline.payoffMonth, summary.baseline.payoffDay)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "Int. rest: ${formatCop(summary.remainingBaselineInterestCop)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }

                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = "CON ABONOS",
                    style = MaterialTheme.typography.labelSmall,
                    color = ColorIncomeGreen,
                    fontWeight = FontWeight.Bold,
                  )
                  Text(
                    text = if (summary.paidInstallmentCount > 0) "${summary.remainingExtrasInstallments} restantes" else "${summary.withExtras.installmentCount} cuotas",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = ColorIncomeGreen,
                  )
                  Text(
                    text = "Fin: ${formatShortDueDate(summary.withExtras.payoffYear, summary.withExtras.payoffMonth, summary.withExtras.payoffDay)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "Int. rest: ${formatCop(summary.remainingExtrasInterestCop)}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              if (summary.installmentsSaved > 0 || summary.totalSavedCop > 0L) {
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = ColorIncomeGreen.copy(alpha = 0.12f),
                  modifier = Modifier.fillMaxWidth(),
                ) {
                  Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                  ) {
                    Text(
                      text = "Ahorras ${summary.installmentsSaved} cuotas",
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = ColorIncomeGreen,
                    )
                    Text(
                      text = formatCop(summary.totalSavedCop),
                      style = MaterialTheme.typography.labelMedium,
                      fontWeight = FontWeight.Bold,
                      color = ColorIncomeGreen,
                    )
                  }
                }
              }
            }
          }
        }

        // Explicit toggle: "Vincular cuotas y abonos con las listas del mes"
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = if (credit.linkToMonthlyLists) {
            ColorIncomeGreen.copy(alpha = 0.08f)
          } else {
            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f)
          },
          modifier = Modifier
            .fillMaxWidth()
            .border(
              1.dp,
              if (credit.linkToMonthlyLists) ColorIncomeGreen.copy(alpha = 0.4f) else MaterialTheme.colorScheme.outlineVariant,
              MaterialTheme.shapes.medium,
            )
            .clip(MaterialTheme.shapes.medium)
            .clickable(enabled = !isMutating) { onToggleLink() },
        ) {
          Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f),
              ) {
                Icon(
                  imageVector = Icons.Rounded.Link,
                  contentDescription = null,
                  tint = if (credit.linkToMonthlyLists) ColorIncomeGreen else MaterialTheme.colorScheme.onSurfaceVariant,
                  modifier = Modifier.size(18.dp),
                )
                Column {
                  Text(
                    text = "Vincular cuotas y abonos con las listas del mes",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                  )
                  Text(
                    text = if (credit.linkToMonthlyLists) {
                      "Activo: marcar «Realizado» en Listas cancela la cuota aquí"
                    } else {
                      "Desactivado: usa casillas manuales dentro de Plan y Abonos"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }

              Switch(
                checked = credit.linkToMonthlyLists,
                onCheckedChange = { onToggleLink() },
                enabled = !isMutating,
                modifier = Modifier.testTag("link_credit_switch_${credit.id}"),
              )
            }

            if (credit.linkToMonthlyLists && !isSettled) {
              Spacer(modifier = Modifier.height(6.dp))
              OutlinedButton(
                onClick = onSyncInstallment,
                enabled = !isMutating,
                modifier = Modifier
                  .fillMaxWidth()
                  .height(38.dp)
                  .testTag("sync_installment_btn_${credit.id}"),
              ) {
                Icon(Icons.Rounded.PlaylistAddCheck, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(
                  text = "Enviar Cuota #${summary.nextUnpaidInstallmentNumber} a $selectedMonthName (Día ${summary.nextDueDay})",
                  style = MaterialTheme.typography.labelMedium,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
            }
          }
        }

        // Primary actions
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Button(
            onClick = onOpenPlan,
            colors = ButtonDefaults.buttonColors(
              containerColor = CatColorAbonosCapital,
              contentColor = Color.White,
            ),
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .testTag("open_plan_btn_${credit.id}"),
          ) {
            Icon(Icons.Rounded.TableChart, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("Plan y Abonos", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }

          OutlinedButton(
            onClick = onRefreshStatement,
            modifier = Modifier
              .height(44.dp)
              .testTag("refresh_extract_btn_${credit.id}"),
          ) {
            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, modifier = Modifier.size(16.dp))
            Spacer(modifier = Modifier.width(4.dp))
            Text("Extracto", maxLines = 1)
          }

          OutlinedButton(
            onClick = onEdit,
            modifier = Modifier
              .height(44.dp)
              .testTag("edit_credit_btn_${credit.id}"),
          ) {
            Icon(Icons.Rounded.Edit, contentDescription = "Editar crédito", modifier = Modifier.size(16.dp))
          }
        }
      }
    }
  }
}

@Composable
private fun CreditChipBadge(text: String, color: Color) {
  Surface(
    shape = RoundedCornerShape(8.dp),
    color = color.copy(alpha = 0.12f),
  ) {
    Text(
      text = text,
      style = MaterialTheme.typography.labelSmall,
      color = color,
      fontWeight = FontWeight.SemiBold,
      modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
    )
  }
}

@Composable
private fun EmptyCreditsCard(onAddCredit: () -> Unit) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
  ) {
    Column(
      modifier = Modifier.padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = CatColorCredito.copy(alpha = 0.14f),
        modifier = Modifier.size(56.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.AccountBalance,
            contentDescription = null,
            tint = CatColorCredito,
            modifier = Modifier.size(28.dp),
          )
        }
      }

      Text(
        text = "Control de Créditos y Abonos a Capital",
        style = MaterialTheme.typography.titleMedium,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = "Registra los datos de tu extracto (saldo de capital, tasa EA, cuota total y seguros), simula abonos extra con reducción de plazo y controla tus abonos reales en la Columna N.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Spacer(modifier = Modifier.height(4.dp))
      Button(
        onClick = onAddCredit,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp)
          .testTag("empty_add_credit_btn"),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null)
        Spacer(modifier = Modifier.width(6.dp))
        Text("Agregar crédito")
      }
    }
  }
}

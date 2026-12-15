package com.example.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CreditAccount
import com.example.model.CreditComparisonSummary
import com.example.model.CreditPlanRow
import com.example.model.MAX_CREDIT_INSTALLMENTS
import com.example.model.MONTH_SHORT_ES
import com.example.model.calculateInstallmentForTermCop
import com.example.model.formatCop
import com.example.model.formatShortDueDate
import com.example.model.simulateCreditSchedule
import com.example.ui.theme.CatColorAbonosCapital
import com.example.ui.theme.CatColorCredito
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorIncomeGreen
import java.util.Calendar

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditEditorSheet(
  editingCredit: CreditAccount?,
  isStatementRefresh: Boolean,
  defaultYear: Int,
  defaultMonth: Int,
  isMutating: Boolean,
  onDismiss: () -> Unit,
  onSave: (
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
  ) -> Unit,
  onDelete: (CreditAccount) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val cal = remember { Calendar.getInstance() }

  var name by remember(editingCredit) { mutableStateOf(editingCredit?.name ?: "") }
  var principalText by remember(editingCredit) {
    mutableStateOf(editingCredit?.principalBalanceCop?.toString() ?: "")
  }
  var originalText by remember(editingCredit) {
    mutableStateOf(editingCredit?.originalPrincipalCop?.toString() ?: "")
  }
  var eaRateText by remember(editingCredit) {
    mutableStateOf(editingCredit?.eaRatePercent?.toString() ?: "")
  }
  var knowsTerm by remember(editingCredit) {
    mutableStateOf((editingCredit?.knownTermInstallments ?: 0L) > 0L)
  }
  var knownTermText by remember(editingCredit) {
    mutableStateOf(
      if ((editingCredit?.knownTermInstallments ?: 0L) > 0L) {
        editingCredit!!.knownTermInstallments.toString()
      } else {
        ""
      }
    )
  }
  var installmentText by remember(editingCredit) {
    mutableStateOf(editingCredit?.totalInstallmentCop?.toString() ?: "")
  }
  var cuotaAutoSynced by remember(editingCredit) { mutableStateOf(false) }
  var insuranceText by remember(editingCredit) {
    mutableStateOf(editingCredit?.insuranceCop?.toString() ?: "0")
  }
  var nextDueYear by remember(editingCredit) {
    mutableIntStateOf(editingCredit?.nextDueYear?.toInt() ?: defaultYear)
  }
  var nextDueMonth by remember(editingCredit) {
    mutableIntStateOf(editingCredit?.nextDueMonth?.toInt() ?: defaultMonth)
  }
  var nextDueDayText by remember(editingCredit) {
    mutableStateOf((editingCredit?.nextDueDay?.toInt() ?: cal.get(Calendar.DAY_OF_MONTH).coerceIn(1, 28)).toString())
  }
  var simSingleText by remember(editingCredit) {
    mutableStateOf(editingCredit?.simExtraSingleCop?.toString() ?: "0")
  }
  var simSingleInstallmentText by remember(editingCredit) {
    mutableStateOf((editingCredit?.simExtraSingleInstallment ?: 1L).toString())
  }
  var simMonthlyText by remember(editingCredit) {
    mutableStateOf(editingCredit?.simExtraMonthlyCop?.toString() ?: "0")
  }
  var linkToMonthlyLists by remember(editingCredit) {
    mutableStateOf(editingCredit?.linkToMonthlyLists ?: false)
  }
  var notes by remember(editingCredit) { mutableStateOf(editingCredit?.notes ?: "") }
  var clearRealExtras by remember(editingCredit, isStatementRefresh) {
    mutableStateOf(isStatementRefresh)
  }
  var validationError by remember { mutableStateOf<String?>(null) }
  var confirmDelete by remember { mutableStateOf(false) }

  // Live preview based on current draft inputs
  val draftPrincipal = principalText.replace(".", "").replace(",", "").trim().toLongOrNull() ?: 0L
  val draftManualInstallment = installmentText.replace(".", "").replace(",", "").trim().toLongOrNull() ?: 0L
  val draftInsurance = insuranceText.replace(".", "").replace(",", "").trim().toLongOrNull() ?: 0L
  val draftRate = eaRateText.replace(",", ".").trim().toDoubleOrNull() ?: 0.0
  val draftKnownTerm = if (knowsTerm) (knownTermText.trim().toIntOrNull() ?: 0) else 0
  val suggestedInstallment = remember(knowsTerm, draftPrincipal, draftRate, draftKnownTerm, draftInsurance) {
    if (knowsTerm && draftPrincipal > 0L && draftKnownTerm in 1..MAX_CREDIT_INSTALLMENTS) {
      calculateInstallmentForTermCop(
        principalBalanceCop = draftPrincipal,
        eaRatePercent = draftRate.coerceIn(0.0, 200.0),
        termInstallments = draftKnownTerm,
        insuranceCop = draftInsurance,
      )
    } else 0L
  }
  val draftInstallment = if (draftManualInstallment > 0L) draftManualInstallment else suggestedInstallment

  LaunchedEffect(knowsTerm, suggestedInstallment) {
    if (knowsTerm && suggestedInstallment > 0L && (installmentText.isBlank() || cuotaAutoSynced)) {
      installmentText = suggestedInstallment.toString()
      cuotaAutoSynced = true
    }
  }

  val draftSimSingle = simSingleText.replace(".", "").replace(",", "").trim().toLongOrNull() ?: 0L
  val draftSimRow = (simSingleInstallmentText.trim().toIntOrNull() ?: 1).coerceIn(1, MAX_CREDIT_INSTALLMENTS)
  val draftSimMonthly = simMonthlyText.replace(".", "").replace(",", "").trim().toLongOrNull() ?: 0L
  val draftDueDay = (nextDueDayText.trim().toIntOrNull() ?: 15).coerceIn(1, 31)

  val previewBase = remember(
    draftPrincipal, draftInstallment, draftInsurance, draftRate,
    nextDueYear, nextDueMonth, draftDueDay,
  ) {
    if (draftPrincipal > 0L && draftInstallment > 0L) {
      val draft = CreditAccount(
        principalBalanceCop = draftPrincipal,
        originalPrincipalCop = draftPrincipal,
        eaRatePercent = draftRate,
        totalInstallmentCop = draftInstallment,
        insuranceCop = draftInsurance,
        nextDueYear = nextDueYear.toLong(),
        nextDueMonth = nextDueMonth.toLong(),
        nextDueDay = draftDueDay.toLong(),
      )
      simulateCreditSchedule(draft, includeExtras = false)
    } else null
  }
  val previewExtras = remember(
    draftPrincipal, draftInstallment, draftInsurance, draftRate,
    nextDueYear, nextDueMonth, draftDueDay, draftSimSingle, draftSimRow, draftSimMonthly,
    editingCredit, clearRealExtras,
  ) {
    if (draftPrincipal > 0L && draftInstallment > 0L) {
      val draft = CreditAccount(
        principalBalanceCop = draftPrincipal,
        originalPrincipalCop = draftPrincipal,
        eaRatePercent = draftRate,
        totalInstallmentCop = draftInstallment,
        insuranceCop = draftInsurance,
        nextDueYear = nextDueYear.toLong(),
        nextDueMonth = nextDueMonth.toLong(),
        nextDueDay = draftDueDay.toLong(),
        simExtraSingleCop = draftSimSingle,
        simExtraSingleInstallment = draftSimRow.toLong(),
        simExtraMonthlyCop = draftSimMonthly,
        realExtraPayments = if (clearRealExtras) emptyMap() else editingCredit?.realExtraPayments.orEmpty(),
      )
      simulateCreditSchedule(draft, includeExtras = true)
    } else null
  }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .navigationBarsPadding()
        .padding(horizontal = 20.dp, vertical = 8.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = when {
            editingCredit == null -> "Nuevo crédito"
            isStatementRefresh -> "Actualizar con nuevo extracto"
            else -> "Editar crédito y simulación"
          },
          style = MaterialTheme.typography.titleLarge,
          fontWeight = FontWeight.Bold,
        )
        if (editingCredit != null) {
          IconButton(
            onClick = { confirmDelete = true },
            modifier = Modifier.testTag("delete_credit_btn"),
          ) {
            Icon(Icons.Rounded.Delete, contentDescription = "Eliminar crédito", tint = ColorDangerRed)
          }
        }
      }

      if (isStatementRefresh) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = CatColorCredito.copy(alpha = 0.1f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(Icons.Rounded.ReceiptLong, contentDescription = null, tint = CatColorCredito)
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Extracto nuevo",
                style = MaterialTheme.typography.labelLarge,
                fontWeight = FontWeight.Bold,
                color = CatColorCredito,
              )
              Text(
                text = "Actualiza saldo de capital, tasa EA, cuota y fecha. Puedes limpiar la Columna N porque esos abonos ya están reflejados en el extracto.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
          }
        }
      }

      // Section 1: Extracto
      Text(
        text = "1. Datos del extracto",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = MaterialTheme.colorScheme.primary,
      )

      OutlinedTextField(
        value = name,
        onValueChange = { if (it.length <= 80) name = it; validationError = null },
        label = { Text("Nombre del crédito (ej. Hipotecario, Libre Inversión)") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("credit_name_input"),
      )

      OutlinedTextField(
        value = principalText,
        onValueChange = {
          principalText = it.filter(Char::isDigit)
          if (editingCredit == null && originalText.isBlank()) {
            // Keep originalText empty until save unless user sets it
          }
          validationError = null
        },
        label = { Text("Saldo de capital actual (COP)") },
        supportingText = { Text("Usa el saldo de capital, no el 'saldo total' ni 'pago total'") },
        prefix = { Text("$ ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("credit_principal_input"),
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = originalText,
          onValueChange = { originalText = it.filter(Char::isDigit) },
          label = { Text("Saldo original (opcional)") },
          prefix = { Text("$ ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = eaRateText,
          onValueChange = {
            eaRateText = it.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }
            validationError = null
          },
          label = { Text("Tasa EA (%)") },
          suffix = { Text("%") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
          modifier = Modifier
            .weight(0.8f)
            .testTag("credit_rate_input"),
        )
      }

      // Optional installment count choice
      Text(
        text = "Plazo en cuotas (opcional)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(4.dp),
          horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
          Surface(
            shape = MaterialTheme.shapes.small,
            color = if (!knowsTerm) MaterialTheme.colorScheme.primary else Color.Transparent,
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clickable {
                knowsTerm = false
                validationError = null
              }
              .testTag("credit_term_auto_btn"),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
              Text(
                text = "Calcular automáticamente",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (!knowsTerm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          Surface(
            shape = MaterialTheme.shapes.small,
            color = if (knowsTerm) MaterialTheme.colorScheme.primary else Color.Transparent,
            modifier = Modifier
              .weight(1f)
              .height(44.dp)
              .clickable {
                knowsTerm = true
                if (installmentText.isBlank()) cuotaAutoSynced = true
                validationError = null
              }
              .testTag("credit_term_known_btn"),
          ) {
            Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 8.dp)) {
              Text(
                text = "Sé a cuántas cuotas está",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.Bold,
                color = if (knowsTerm) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }
      }

      if (knowsTerm) {
        OutlinedTextField(
          value = knownTermText,
          onValueChange = {
            knownTermText = it.filter(Char::isDigit).take(3)
            validationError = null
          },
          label = { Text("¿A cuántas cuotas está? (1–360)") },
          supportingText = {
            Text(
              if (suggestedInstallment > 0L) {
                "Cuota estimada para $draftKnownTerm cuotas (con seguros): ${formatCop(suggestedInstallment)}"
              } else {
                "Ingresa el número de cuotas pendientes o pactadas; la cuota se calcula automáticamente si la dejas vacía."
              }
            )
          },
          suffix = { Text("cuotas") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier
            .fillMaxWidth()
            .testTag("credit_known_term_input"),
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = installmentText,
          onValueChange = {
            installmentText = it.filter(Char::isDigit)
            cuotaAutoSynced = false
            validationError = null
          },
          label = {
            Text(if (knowsTerm) "Cuota total (opcional)" else "Cuota total (COP)")
          },
          prefix = { Text("$ ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier
            .weight(1f)
            .testTag("credit_installment_input"),
        )
        OutlinedTextField(
          value = insuranceText,
          onValueChange = { insuranceText = it.filter(Char::isDigit) },
          label = { Text("Seguros en cuota") },
          prefix = { Text("$ ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier
            .weight(1f)
            .testTag("credit_insurance_input"),
        )
      }

      if (knowsTerm && suggestedInstallment > 0L && draftManualInstallment > 0L && draftManualInstallment != suggestedInstallment) {
        Surface(
          shape = MaterialTheme.shapes.small,
          color = CatColorCredito.copy(alpha = 0.08f),
          border = BorderStroke(1.dp, CatColorCredito.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Cuota calculada ($draftKnownTerm cuotas): ${formatCop(suggestedInstallment)}",
              style = MaterialTheme.typography.bodySmall,
              color = CatColorCredito,
              modifier = Modifier.weight(1f),
            )
            TextButton(
              onClick = {
                installmentText = suggestedInstallment.toString()
                cuotaAutoSynced = true
                validationError = null
              },
              modifier = Modifier.testTag("use_suggested_installment_btn"),
            ) {
              Text("Usar esta cuota", fontWeight = FontWeight.Bold)
            }
          }
        }
      }

      // Next due date selector
      Text(
        text = "Fecha de próxima cuota (Cuota #1)",
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        OutlinedTextField(
          value = nextDueDayText,
          onValueChange = { nextDueDayText = it.filter(Char::isDigit).take(2) },
          label = { Text("Día (1-31)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(0.75f),
        )

        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .weight(1.25f)
            .height(56.dp),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            TextButton(onClick = {
              if (nextDueMonth == 1) { nextDueMonth = 12; nextDueYear-- } else nextDueMonth--
            }) { Text("<") }
            Text(
              text = "${MONTH_SHORT_ES[(nextDueMonth - 1).coerceIn(0, 11)]} $nextDueYear",
              style = MaterialTheme.typography.labelLarge,
              fontWeight = FontWeight.Bold,
            )
            TextButton(onClick = {
              if (nextDueMonth == 12) { nextDueMonth = 1; nextDueYear++ } else nextDueMonth++
            }) { Text(">") }
          }
        }
      }

      HorizontalDivider()

      // Section 2: Simulation (always reduces term)
      Text(
        text = "2. Simulación de abonos a capital (reduce plazo)",
        style = MaterialTheme.typography.titleSmall,
        fontWeight = FontWeight.Bold,
        color = CatColorAbonosCapital,
      )

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = simSingleText,
          onValueChange = { simSingleText = it.filter(Char::isDigit) },
          label = { Text("Abono extra único") },
          prefix = { Text("$ ") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(1f),
        )
        OutlinedTextField(
          value = simSingleInstallmentText,
          onValueChange = { simSingleInstallmentText = it.filter(Char::isDigit).take(3) },
          label = { Text("En cuota # (1=próx)") },
          singleLine = true,
          keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
          modifier = Modifier.weight(0.75f),
        )
      }

      OutlinedTextField(
        value = simMonthlyText,
        onValueChange = { simMonthlyText = it.filter(Char::isDigit) },
        label = { Text("Abono extra mensual recurrente (opcional)") },
        prefix = { Text("$ ") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier.fillMaxWidth(),
      )

      if (previewBase != null && previewExtras != null) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = ColorIncomeGreen.copy(alpha = 0.08f),
          border = BorderStroke(1.dp, ColorIncomeGreen.copy(alpha = 0.35f)),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
              text = "Vista previa de simulación",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.Bold,
              color = ColorIncomeGreen,
            )
            if (previewBase.exceeds360 || previewExtras.exceeds360) {
              Text(
                text = "Más de 360 cuotas: verifica que la cuota total cubra los intereses mensuales y seguros.",
                style = MaterialTheme.typography.bodySmall,
                color = ColorDangerRed,
              )
            } else {
              val savedCuotas = (previewBase.installmentCount - previewExtras.installmentCount).coerceAtLeast(0)
              val savedMoney = ((previewBase.totalInterestCop + previewBase.totalInsuranceCop) -
                (previewExtras.totalInterestCop + previewExtras.totalInsuranceCop)).coerceAtLeast(0L)
              Text(
                text = "Sin abonos: ${previewBase.installmentCount} cuotas • Con abonos: ${previewExtras.installmentCount} cuotas (ahorras $savedCuotas cuotas / ${formatCop(savedMoney)})",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      if (editingCredit != null && (editingCredit.realExtraPayments.isNotEmpty() || editingCredit.paidInstallments.isNotEmpty())) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text("Reiniciar historial (Columna N y cuotas pagadas)", fontWeight = FontWeight.SemiBold, style = MaterialTheme.typography.bodyMedium)
              Text(
                "Actívalo al actualizar con extracto nuevo (${editingCredit.realExtraPayments.size} abonos, ${editingCredit.totalPaidInstallmentsCount} cuotas pagadas).",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = clearRealExtras,
              onCheckedChange = { clearRealExtras = it },
            )
          }
        }
      }

      // Toggle link to monthly lists
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          Column(modifier = Modifier.weight(1f)) {
            Text(
              "Vincular cuotas y abonos con las listas del mes",
              fontWeight = FontWeight.SemiBold,
              style = MaterialTheme.typography.bodyMedium,
            )
            Text(
              "Si lo activas, los abonos reales también se agregan a tu lista mensual.",
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
          }
          Switch(
            checked = linkToMonthlyLists,
            onCheckedChange = { linkToMonthlyLists = it },
          )
        }
      }

      OutlinedTextField(
        value = notes,
        onValueChange = { if (it.length <= 300) notes = it },
        label = { Text("Notas / entidad (opcional)") },
        maxLines = 2,
        modifier = Modifier.fillMaxWidth(),
      )

      if (validationError != null) {
        Text(
          text = validationError ?: "",
          color = ColorDangerRed,
          style = MaterialTheme.typography.bodySmall,
        )
      }

      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        OutlinedButton(
          onClick = onDismiss,
          modifier = Modifier
            .weight(1f)
            .height(50.dp),
        ) {
          Text("Cancelar")
        }
        Button(
          onClick = {
            val cleanName = name.trim()
            val principal = principalText.toLongOrNull()
            val original = originalText.toLongOrNull() ?: principal ?: 0L
            val ea = eaRateText.replace(",", ".").toDoubleOrNull()
            val knownTerm = if (knowsTerm) knownTermText.trim().toIntOrNull() else 0
            val insurance = insuranceText.toLongOrNull() ?: 0L
            val manualCuota = installmentText.toLongOrNull()
            val computedCuota = if (
              knowsTerm &&
              knownTerm != null &&
              knownTerm in 1..MAX_CREDIT_INSTALLMENTS &&
              principal != null &&
              principal > 0L &&
              ea != null &&
              ea in 0.0..200.0
            ) {
              calculateInstallmentForTermCop(principal, ea, knownTerm, insurance)
            } else null
            val cuota = if (manualCuota != null && manualCuota > 0L) manualCuota else computedCuota
            val dueDay = nextDueDayText.toIntOrNull()
            val single = simSingleText.toLongOrNull() ?: 0L
            val singleRow = simSingleInstallmentText.toIntOrNull() ?: 1
            val monthly = simMonthlyText.toLongOrNull() ?: 0L

            when {
              cleanName.isBlank() -> validationError = "Ingresa el nombre del crédito."
              principal == null || principal < 0L -> validationError = "Ingresa el saldo de capital."
              ea == null || ea < 0.0 || ea > 200.0 -> validationError = "Tasa EA inválida (0 a 200%)."
              knowsTerm && (knownTerm == null || knownTerm !in 1..MAX_CREDIT_INSTALLMENTS) ->
                validationError = "Indica a cuántas cuotas está (entre 1 y 360) o cambia a cálculo automático."
              cuota == null || cuota <= 0L -> validationError = "Ingresa la cuota total mensual."
              dueDay == null || dueDay !in 1..31 -> validationError = "El día de cuota debe estar entre 1 y 31."
              singleRow !in 1..MAX_CREDIT_INSTALLMENTS -> validationError = "La cuota del abono único debe estar entre 1 y 360."
              else -> onSave(
                cleanName,
                principal,
                original.coerceAtLeast(principal).coerceAtLeast(1L),
                ea,
                cuota,
                insurance,
                if (knowsTerm) (knownTerm ?: 0) else 0,
                nextDueYear,
                nextDueMonth,
                dueDay,
                single,
                singleRow,
                monthly,
                linkToMonthlyLists,
                notes.trim(),
                clearRealExtras,
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier
            .weight(1.4f)
            .height(50.dp)
            .testTag("save_credit_btn"),
        ) {
          Text(if (isMutating) "Guardando..." else "Guardar crédito")
        }
      }

      Spacer(modifier = Modifier.height(12.dp))
    }
  }

  if (confirmDelete && editingCredit != null) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Eliminar crédito") },
      text = { Text("¿Seguro que deseas eliminar «${editingCredit.name}» y su plan de abonos?") },
      confirmButton = {
        TextButton(onClick = {
          confirmDelete = false
          onDelete(editingCredit)
        }) {
          Text("Eliminar", color = ColorDangerRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) { Text("Cancelar") }
      },
    )
  }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CreditPlanSheet(
  summary: CreditComparisonSummary,
  isMutating: Boolean,
  onDismiss: () -> Unit,
  onToggleInstallmentPaid: (CreditAccount, Int) -> Unit,
  onRecordRealExtra: (CreditAccount, Int, Long) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
  val credit = summary.credit
  var editingRow by remember { mutableStateOf<CreditPlanRow?>(null) }
  var abonoAmountText by remember { mutableStateOf("") }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .navigationBarsPadding()
        .padding(horizontal = 16.dp, vertical = 6.dp),
    ) {
      Text(
        text = "Plan_* — ${credit.name}",
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
      )
      Text(
        text = if (credit.knownTermInstallments > 0L) {
          "Plazo indicado: ${credit.knownTermInstallments} cuotas • Toca una cuota para abono Col. N."
        } else {
          "Toca una cuota para registrar o editar el abono real (Columna N)."
        },
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      Spacer(modifier = Modifier.height(8.dp))

      // Verification mode banner
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = if (credit.linkToMonthlyLists) {
          ColorIncomeGreen.copy(alpha = 0.09f)
        } else {
          MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
        },
        border = BorderStroke(
          1.dp,
          if (credit.linkToMonthlyLists) ColorIncomeGreen.copy(alpha = 0.35f) else MaterialTheme.colorScheme.outlineVariant,
        ),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          Icon(
            imageVector = if (credit.linkToMonthlyLists) Icons.Rounded.Link else Icons.Rounded.TaskAlt,
            contentDescription = null,
            tint = if (credit.linkToMonthlyLists) ColorIncomeGreen else MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp),
          )
          Text(
            text = if (credit.linkToMonthlyLists) {
              "Modo vinculado con Listas: al marcar «Realizado» en tu lista del mes, la cuota se cancela automáticamente aquí."
            } else {
              "Modo manual: marca las casillas de verificación para indicar qué cuotas ya pagaste y actualizar tu saldo."
            },
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurface,
          )
        }
      }

      Spacer(modifier = Modifier.height(8.dp))

      // Bank-statement live summary card
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(
          modifier = Modifier.padding(10.dp),
          verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column {
              Text("Saldo actual (extracto)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                text = formatCop(summary.currentBalanceCop),
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (summary.currentBalanceCop == 0L) ColorIncomeGreen else MaterialTheme.colorScheme.primary,
              )
            }
            Column(horizontalAlignment = Alignment.End) {
              Text("Cuotas pagadas", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              Text(
                text = "${summary.paidInstallmentCount} / ${if (summary.withExtras.exceeds360) ">360" else summary.withExtras.installmentCount}",
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = if (summary.paidInstallmentCount > 0) ColorIncomeGreen else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Text(
              text = "Total pagado: ${formatCop(summary.totalPaidSoFarCop)}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
              text = "Abonos Col. N: ${formatCop(summary.totalRealExtraPaidCop)}",
              style = MaterialTheme.typography.labelSmall,
              fontWeight = FontWeight.SemiBold,
              color = CatColorAbonosCapital,
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      LazyColumn(
        modifier = Modifier
          .fillMaxWidth()
          .height(390.dp),
        contentPadding = PaddingValues(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        items(summary.withExtras.rows, key = { it.installmentNumber }) { row ->
          val hasRealExtra = row.realExtraCop > 0L
          val isPaid = row.paid
          val isNextDue = !isPaid && row.installmentNumber == summary.nextUnpaidInstallmentNumber
          Surface(
            shape = MaterialTheme.shapes.medium,
            color = when {
              isPaid -> ColorIncomeGreen.copy(alpha = 0.09f)
              hasRealExtra -> CatColorAbonosCapital.copy(alpha = 0.08f)
              isNextDue -> MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.25f)
              else -> MaterialTheme.colorScheme.surface
            },
            border = BorderStroke(
              width = if (isNextDue) 1.5.dp else 1.dp,
              color = when {
                isPaid -> ColorIncomeGreen.copy(alpha = 0.45f)
                hasRealExtra -> CatColorAbonosCapital.copy(alpha = 0.45f)
                isNextDue -> MaterialTheme.colorScheme.primary.copy(alpha = 0.65f)
                else -> MaterialTheme.colorScheme.outlineVariant
              },
            ),
            modifier = Modifier
              .fillMaxWidth()
              .clickable(enabled = !isMutating) {
                editingRow = row
                abonoAmountText = if (row.realExtraCop > 0L) row.realExtraCop.toString() else ""
              },
          ) {
            Row(
              modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 10.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              if (!credit.linkToMonthlyLists) {
                Checkbox(
                  checked = isPaid,
                  onCheckedChange = { onToggleInstallmentPaid(credit, row.installmentNumber) },
                  enabled = !isMutating,
                  colors = CheckboxDefaults.colors(
                    checkedColor = ColorIncomeGreen,
                    checkmarkColor = Color.White,
                  ),
                  modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("plan_paid_checkbox_${row.installmentNumber}"),
                )
              }

              Column(
                modifier = Modifier
                  .weight(1f)
                  .alpha(if (isPaid) 0.78f else 1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
              ) {
                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  Text(
                    text = "Cuota #${row.installmentNumber} • ${formatShortDueDate(row.dueYear, row.dueMonth, row.dueDay)}",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    textDecoration = if (isPaid) TextDecoration.LineThrough else TextDecoration.None,
                    modifier = Modifier.weight(1f),
                  )
                  when {
                    isPaid -> {
                      Surface(
                        shape = MaterialTheme.shapes.small,
                        color = ColorIncomeGreen.copy(alpha = 0.16f),
                      ) {
                        Row(
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                          verticalAlignment = Alignment.CenterVertically,
                          horizontalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                          Icon(
                            Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = ColorIncomeGreen,
                            modifier = Modifier.size(13.dp),
                          )
                          Text(
                            text = if (credit.linkToMonthlyLists) "Cancelada (Lista)" else "Cancelada",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = ColorIncomeGreen,
                          )
                        }
                      }
                    }
                    isNextDue -> {
                      Surface(
                        shape = MaterialTheme.shapes.small,
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                      ) {
                        Text(
                          text = "Próxima",
                          style = MaterialTheme.typography.labelSmall,
                          fontWeight = FontWeight.Bold,
                          color = MaterialTheme.colorScheme.primary,
                          modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
                        )
                      }
                    }
                    credit.linkToMonthlyLists -> {
                      Text(
                        text = "Pendiente (Lista)",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                      )
                    }
                  }
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                  Text(
                    text = "Cap: ${formatCop(row.regularPrincipalCop)} • Int: ${formatCop(row.interestCop)}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                  Text(
                    text = "Saldo: ${formatCop(row.endingBalanceCop)}",
                    style = MaterialTheme.typography.bodySmall,
                    fontWeight = FontWeight.SemiBold,
                  )
                }

                Row(
                  modifier = Modifier.fillMaxWidth(),
                  horizontalArrangement = Arrangement.SpaceBetween,
                  verticalAlignment = Alignment.CenterVertically,
                ) {
                  if (row.simExtraCop > 0L) {
                    Text(
                      text = "Sim: +${formatCop(row.simExtraCop)} cap.",
                      style = MaterialTheme.typography.labelSmall,
                      color = ColorIncomeGreen,
                    )
                  } else {
                    Text(
                      text = "Cuota mes: ${formatCop(row.regularPrincipalCop + row.interestCop + row.insuranceCop)}",
                      style = MaterialTheme.typography.labelSmall,
                      color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                  }
                  Text(
                    text = if (hasRealExtra) "Col. N: ${formatCop(row.realExtraCop)}" else "+ Abono Col. N",
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.Bold,
                    color = if (hasRealExtra) CatColorAbonosCapital else MaterialTheme.colorScheme.primary,
                  )
                }
              }
            }
          }
        }
      }

      OutlinedButton(
        onClick = onDismiss,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
      ) {
        Text("Cerrar plan")
      }
      Spacer(modifier = Modifier.height(10.dp))
    }
  }

  editingRow?.let { row ->
    AlertDialog(
      onDismissRequest = { editingRow = null },
      title = { Text("Abono extra real — Cuota #${row.installmentNumber}") },
      text = {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Text(
            text = "Fecha estimada: ${formatShortDueDate(row.dueYear, row.dueMonth, row.dueDay)}. ${if (credit.linkToMonthlyLists) "Como la vinculación está activa, si guardas un abono mayor a $0 también se agregará a tu lista del mes actual." else ""}",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          OutlinedTextField(
            value = abonoAmountText,
            onValueChange = { abonoAmountText = it.filter(Char::isDigit) },
            label = { Text("Abono a capital (COP, 0 para limpiar)") },
            prefix = { Text("$ ") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
            modifier = Modifier.fillMaxWidth(),
          )
        }
      },
      confirmButton = {
        TextButton(
          onClick = {
            val amount = abonoAmountText.toLongOrNull() ?: 0L
            editingRow = null
            onRecordRealExtra(credit, row.installmentNumber, amount)
          },
          enabled = !isMutating,
        ) {
          Text("Guardar")
        }
      },
      dismissButton = {
        TextButton(onClick = { editingRow = null }) {
          Text("Cancelar")
        }
      },
    )
  }
}

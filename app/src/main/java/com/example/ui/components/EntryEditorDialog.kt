package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.FinanceCategory
import com.example.model.FinanceEntry
import com.example.model.MovementType
import com.example.model.formatCop
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorIncomeGreen

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun EntryEditorSheet(
  editingEntry: FinanceEntry?,
  isMutating: Boolean,
  onDismiss: () -> Unit,
  onSave: (
    concept: String,
    amountCop: Long,
    type: MovementType,
    category: FinanceCategory,
    payDay: Long,
    recurring: Boolean,
    notes: String,
    syncTemplate: Boolean,
  ) -> Unit,
  onDelete: (FinanceEntry) -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  var concept by remember(editingEntry) { mutableStateOf(editingEntry?.concept ?: "") }
  var amountText by remember(editingEntry) {
    mutableStateOf(editingEntry?.amountCop?.toString() ?: "")
  }
  var type by remember(editingEntry) {
    mutableStateOf(editingEntry?.movementTypeEnum ?: MovementType.GASTO)
  }
  var category by remember(editingEntry) {
    mutableStateOf(editingEntry?.categoryEnum ?: FinanceCategory.CASA)
  }
  var payDay by remember(editingEntry) { mutableLongStateOf(editingEntry?.payDay ?: 1L) }
  var recurring by remember(editingEntry) { mutableStateOf(editingEntry?.recurring ?: true) }
  var syncTemplate by remember(editingEntry) { mutableStateOf(false) }
  var notes by remember(editingEntry) { mutableStateOf(editingEntry?.notes ?: "") }
  var validationError by remember { mutableStateOf<String?>(null) }
  var confirmDelete by remember { mutableStateOf(false) }

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .verticalScroll(rememberScrollState())
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = if (editingEntry == null) "Nuevo movimiento" else "Editar movimiento",
          style = MaterialTheme.typography.titleLarge,
        )
        if (editingEntry != null) {
          IconButton(
            onClick = { confirmDelete = true },
            enabled = !isMutating,
            modifier = Modifier.testTag("delete_entry_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.Delete,
              contentDescription = "Eliminar movimiento",
              tint = ColorDangerRed,
            )
          }
        }
      }

      // Tipo: Gasto vs Ingreso
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        MovementType.entries.forEach { option ->
          val selected = type == option
          val activeColor = if (option == MovementType.INGRESO) {
            ColorIncomeGreen
          } else {
            MaterialTheme.colorScheme.primary
          }
          Surface(
            shape = MaterialTheme.shapes.small,
            color = if (selected) activeColor else MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
              .weight(1f)
              .clip(MaterialTheme.shapes.small)
              .clickable {
                type = option
                if (option == MovementType.INGRESO) {
                  category = FinanceCategory.INGRESOS
                } else if (category == FinanceCategory.INGRESOS) {
                  category = FinanceCategory.CASA
                }
              }
              .minimumInteractiveComponentSize()
              .testTag("type_${option.name.lowercase()}"),
          ) {
            Box(
              contentAlignment = Alignment.Center,
              modifier = Modifier.padding(vertical = 10.dp),
            ) {
              Text(
                text = option.label,
                style = MaterialTheme.typography.titleSmall,
                color = if (selected) Color.White else MaterialTheme.colorScheme.onSurface,
              )
            }
          }
        }
      }

      OutlinedTextField(
        value = concept,
        onValueChange = {
          if (it.length <= 80) concept = it
          validationError = null
        },
        label = { Text("Concepto") },
        placeholder = { Text("Ej. Tarjeta de crédito, Arriendo, Nómina") },
        singleLine = true,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("concept_input"),
      )

      val parsedAmount = amountText.filter(Char::isDigit).toLongOrNull() ?: 0L
      OutlinedTextField(
        value = amountText,
        onValueChange = { raw ->
          val digits = raw.filter(Char::isDigit).take(11)
          amountText = digits
          validationError = null
        },
        label = { Text("Monto (COP)") },
        placeholder = { Text("Ej. 650000") },
        supportingText = {
          Text(if (parsedAmount > 0L) "Vista previa: ${formatCop(parsedAmount)}" else "Ingresa el valor en pesos colombianos")
        },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("amount_input"),
      )

      // Category selector with mandatory colors
      Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
          text = "Categoría",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )

        val availableCategories = if (type == MovementType.INGRESO) {
          listOf(FinanceCategory.INGRESOS)
        } else {
          FinanceCategory.expenseCategories
        }

        FlowRow(
          horizontalArrangement = Arrangement.spacedBy(8.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          availableCategories.forEach { cat ->
            val selected = category == cat
            Surface(
              shape = MaterialTheme.shapes.small,
              color = if (selected) cat.color.copy(alpha = 0.18f) else MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .border(
                  width = if (selected) 1.5.dp else 1.dp,
                  color = if (selected) cat.color else MaterialTheme.colorScheme.outlineVariant,
                  shape = MaterialTheme.shapes.small,
                )
                .clip(MaterialTheme.shapes.small)
                .clickable { category = cat }
                .testTag("category_${cat.name.lowercase()}"),
            ) {
              Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(cat.color),
                )
                Text(
                  text = cat.label,
                  style = MaterialTheme.typography.labelMedium,
                  fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                  color = MaterialTheme.colorScheme.onSurface,
                )
              }
            }
          }
        }
      }

      // Pay day selector (1, 15, 30)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
          text = "Día de pago",
          style = MaterialTheme.typography.labelLarge,
        )
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          listOf(1L, 15L, 30L).forEach { day ->
            val selected = payDay == day
            Surface(
              shape = MaterialTheme.shapes.small,
              color = if (selected) {
                MaterialTheme.colorScheme.primary
              } else {
                MaterialTheme.colorScheme.surfaceVariant
              },
              modifier = Modifier
                .weight(1f)
                .clip(MaterialTheme.shapes.small)
                .clickable { payDay = day }
                .minimumInteractiveComponentSize()
                .testTag("payday_$day"),
            ) {
              Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier.padding(vertical = 10.dp),
              ) {
                Text(
                  text = "Día $day",
                  style = MaterialTheme.typography.titleSmall,
                  color = if (selected) {
                    MaterialTheme.colorScheme.onPrimary
                  } else {
                    MaterialTheme.colorScheme.onSurface
                  },
                )
              }
            }
          }
        }
        Text(
          text = "Los pagos del Día 30 se agrupan automáticamente dentro de Pago Día 15.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      OutlinedTextField(
        value = notes,
        onValueChange = { if (it.length <= 300) notes = it },
        label = { Text("Notas (opcional)") },
        placeholder = { Text("Ej. Cuota variable o referencia bancaria") },
        maxLines = 3,
        keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
        modifier = Modifier
          .fillMaxWidth()
          .testTag("notes_input"),
      )

      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(
                text = "Concepto recurrente",
                style = MaterialTheme.typography.titleSmall,
              )
              Text(
                text = "Se incluirá al cargar meses nuevos",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
              )
            }
            Switch(
              checked = recurring,
              onCheckedChange = { recurring = it },
              modifier = Modifier.testTag("recurring_switch"),
            )
          }

          if (editingEntry != null && editingEntry.templateId.isNotBlank() && recurring) {
            Spacer(modifier = Modifier.height(6.dp))
            Row(
              modifier = Modifier.fillMaxWidth(),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(
                  text = "Actualizar valor base de plantilla",
                  style = MaterialTheme.typography.labelMedium,
                )
                Text(
                  text = "Desactívalo si solo cambia la cuota de este mes",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              Switch(
                checked = syncTemplate,
                onCheckedChange = { syncTemplate = it },
              )
            }
          }
        }
      }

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
        TextButton(
          onClick = onDismiss,
          enabled = !isMutating,
          modifier = Modifier
            .weight(1f)
            .height(48.dp),
        ) {
          Text("Cancelar")
        }
        Button(
          onClick = {
            val cleanConcept = concept.trim()
            val amount = amountText.filter(Char::isDigit).toLongOrNull() ?: 0L
            when {
              cleanConcept.isEmpty() -> validationError = "Escribe un concepto para el movimiento."
              amount <= 0L -> validationError = "Ingresa un monto en COP mayor a $0."
              else -> onSave(
                cleanConcept,
                amount,
                type,
                category,
                payDay,
                recurring,
                notes.trim(),
                syncTemplate,
              )
            }
          },
          enabled = !isMutating,
          modifier = Modifier
            .weight(1.6f)
            .height(48.dp)
            .testTag("save_entry_button"),
        ) {
          Text(if (isMutating) "Guardando..." else "Guardar")
        }
      }
    }
  }

  if (confirmDelete && editingEntry != null) {
    AlertDialog(
      onDismissRequest = { confirmDelete = false },
      title = { Text("Eliminar movimiento") },
      text = { Text("¿Seguro que deseas eliminar \"${editingEntry.concept}\" de este mes?") },
      confirmButton = {
        TextButton(
          onClick = {
            confirmDelete = false
            onDelete(editingEntry)
          },
        ) {
          Text("Eliminar", color = ColorDangerRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmDelete = false }) {
          Text("Cancelar")
        }
      },
    )
  }
}

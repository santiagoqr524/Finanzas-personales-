package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.MovementType
import com.example.model.RecurringTemplate
import com.example.model.formatCop
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorIncomeGreen
import com.example.ui.theme.MonetarySmallStyle

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TemplatesManagementSheet(
  templates: List<RecurringTemplate>,
  monthName: String,
  onDismiss: () -> Unit,
  onToggleActive: (RecurringTemplate) -> Unit,
  onDeleteTemplate: (RecurringTemplate) -> Unit,
  onGenerateIntoMonth: () -> Unit,
) {
  val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

  ModalBottomSheet(
    onDismissRequest = onDismiss,
    sheetState = sheetState,
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 20.dp)
        .navigationBarsPadding()
        .padding(bottom = 24.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Text(
        text = "Plantillas recurrentes",
        style = MaterialTheme.typography.titleLarge,
      )
      Text(
        text = "Activa o desactiva los conceptos fijos que se generan al abrir un nuevo mes.",
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (templates.isEmpty()) {
        Surface(
          shape = MaterialTheme.shapes.medium,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = "Aún no tienes plantillas recurrentes. Marca \"Concepto recurrente\" al crear cualquier movimiento.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(16.dp),
          )
        }
      } else {
        LazyColumn(
          modifier = Modifier
            .fillMaxWidth()
            .height(320.dp),
          verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          items(templates, key = { it.id }) { tpl ->
            val cat = tpl.categoryEnum
            val isIncome = tpl.movementTypeEnum == MovementType.INGRESO
            val accent = if (isIncome) ColorIncomeGreen else cat.color
            Surface(
              shape = MaterialTheme.shapes.medium,
              color = MaterialTheme.colorScheme.surface,
              modifier = Modifier
                .fillMaxWidth()
                .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
            ) {
              Row(
                modifier = Modifier
                  .fillMaxWidth()
                  .padding(horizontal = 12.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
              ) {
                Box(
                  modifier = Modifier
                    .size(10.dp)
                    .clip(CircleShape)
                    .background(accent),
                )
                Column(modifier = Modifier.weight(1f)) {
                  Text(
                    text = tpl.concept,
                    style = MaterialTheme.typography.titleSmall,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                  Text(
                    text = "${formatCop(tpl.amountCop)} • Día ${tpl.payDay} • ${cat.label}",
                    style = MonetarySmallStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                  )
                }
                Switch(
                  checked = tpl.active,
                  onCheckedChange = { onToggleActive(tpl) },
                )
                IconButton(onClick = { onDeleteTemplate(tpl) }) {
                  Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = "Eliminar plantilla",
                    tint = ColorDangerRed,
                  )
                }
              }
            }
          }
        }

        Button(
          onClick = {
            onGenerateIntoMonth()
            onDismiss()
          },
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp),
        ) {
          Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
          Spacer(Modifier.size(8.dp))
          Text("Sincronizar activos en $monthName")
        }
      }
    }
  }
}

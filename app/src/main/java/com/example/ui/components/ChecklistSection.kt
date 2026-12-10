package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EventRepeat
import androidx.compose.material.icons.rounded.PostAdd
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.FinanceEntry
import com.example.model.MovementType
import com.example.model.PayDayTab
import com.example.model.PeriodMetrics
import com.example.model.formatCop
import com.example.model.monthNameEs
import com.example.ui.theme.ColorIncomeGreen
import com.example.ui.theme.ColorPendingAmber
import com.example.ui.theme.MonetaryMediumStyle

@Composable
fun ChecklistSection(
  selectedTab: PayDayTab,
  onSelectTab: (PayDayTab) -> Unit,
  entriesInTab: List<FinanceEntry>,
  allEntriesInMonthCount: Int,
  hasActiveTemplates: Boolean,
  selectedYear: Int,
  selectedMonth: Int,
  tabMetrics: PeriodMetrics,
  monthMetrics: PeriodMetrics,
  onToggleCompleted: (FinanceEntry) -> Unit,
  onEditEntry: (FinanceEntry) -> Unit,
  onGenerateRecurring: () -> Unit,
  onNewEntry: () -> Unit,
  onReloadSample: () -> Unit,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(10.dp),
  ) {
    item(key = "kpi_grid") {
      MonthKpiGrid(
        metrics = monthMetrics,
        periodLabel = monthNameEs(selectedMonth),
      )
    }

    item(key = "payday_tabs") {
      PayDaySegmentedTabs(
        selectedTab = selectedTab,
        onSelectTab = onSelectTab,
      )
    }

    item(key = "tab_status_strip") {
      ChecklistSubHeader(
        tab = selectedTab,
        metrics = tabMetrics,
        onGenerateRecurring = if (hasActiveTemplates && entriesInTab.isNotEmpty()) onGenerateRecurring else null,
      )
    }

    if (allEntriesInMonthCount == 0) {
      item(key = "empty_month_card") {
        EmptyMonthCard(
          year = selectedYear,
          month = selectedMonth,
          hasActiveTemplates = hasActiveTemplates,
          onGenerateRecurring = onGenerateRecurring,
          onNewEntry = onNewEntry,
          onReloadSample = onReloadSample,
        )
      }
    } else if (entriesInTab.isEmpty()) {
      item(key = "empty_tab_card") {
        Surface(
          shape = MaterialTheme.shapes.large,
          color = MaterialTheme.colorScheme.surface,
          modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp),
          ) {
            Icon(
              imageVector = Icons.Rounded.PostAdd,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(34.dp),
            )
            Text(
              text = "Sin movimientos en ${selectedTab.label}",
              style = MaterialTheme.typography.titleMedium,
            )
            Text(
              text = if (selectedTab == PayDayTab.DAY_15) {
                "Aquí se agrupan tus movimientos de día 15 y día 30."
              } else {
                "Agrega un concepto para el inicio de mes o carga tus recurrentes."
              },
              style = MaterialTheme.typography.bodySmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              if (hasActiveTemplates) {
                OutlinedButton(onClick = onGenerateRecurring) {
                  Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(18.dp))
                  Spacer(Modifier.width(6.dp))
                  Text("Cargar recurrentes")
                }
              }
              Button(onClick = onNewEntry) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Agregar")
              }
            }
          }
        }
      }
    } else {
      items(entriesInTab, key = { it.id }) { entry ->
        FinanceChecklistItemCard(
          entry = entry,
          onToggleCompleted = { onToggleCompleted(entry) },
          onClick = { onEditEntry(entry) },
        )
      }
    }
  }
}

@Composable
private fun PayDaySegmentedTabs(
  selectedTab: PayDayTab,
  onSelectTab: (PayDayTab) -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .padding(4.dp),
      horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
      PayDayTab.entries.forEach { tab ->
        val selected = tab == selectedTab
        val bg by animateColorAsState(
          targetValue = if (selected) MaterialTheme.colorScheme.primary else Color.Transparent,
          label = "payday_tab_bg",
        )
        val fg by animateColorAsState(
          targetValue = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
          label = "payday_tab_fg",
        )
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .clickable { onSelectTab(tab) }
            .minimumInteractiveComponentSize()
            .padding(vertical = 10.dp, horizontal = 8.dp)
            .testTag("tab_${tab.name.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = tab.label,
            style = MaterialTheme.typography.titleSmall,
            color = fg,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
private fun ChecklistSubHeader(
  tab: PayDayTab,
  metrics: PeriodMetrics,
  onGenerateRecurring: (() -> Unit)?,
) {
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
      horizontalArrangement = Arrangement.SpaceBetween,
    ) {
      Column(modifier = Modifier.weight(1f)) {
        Text(
          text = "${tab.label} • ${metrics.completedCount}/${metrics.totalCount} realizados",
          style = MaterialTheme.typography.labelLarge,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Falta por pagar: ${formatCop(metrics.faltaPorPagar)}  •  Ingresos: ${formatCop(metrics.totalIngresos)}",
          style = MaterialTheme.typography.labelSmall,
          color = if (metrics.faltaPorPagar > 0L) ColorPendingAmber else ColorIncomeGreen,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      if (onGenerateRecurring != null) {
        OutlinedButton(
          onClick = onGenerateRecurring,
          contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
          modifier = Modifier.testTag("sync_recurring_chip_button"),
        ) {
          Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Sincronizar", style = MaterialTheme.typography.labelSmall)
        }
      }
    }
  }
}

@Composable
private fun EmptyMonthCard(
  year: Int,
  month: Int,
  hasActiveTemplates: Boolean,
  onGenerateRecurring: () -> Unit,
  onNewEntry: () -> Unit,
  onReloadSample: () -> Unit,
) {
  Surface(
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.large),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(24.dp),
      horizontalAlignment = Alignment.CenterHorizontally,
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.primaryContainer,
        modifier = Modifier.size(56.dp),
      ) {
        Box(contentAlignment = Alignment.Center) {
          Icon(
            imageVector = Icons.Rounded.EventRepeat,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier.size(28.dp),
          )
        }
      }

      Text(
        text = "${monthNameEs(month)} $year está vacío",
        style = MaterialTheme.typography.titleLarge,
        color = MaterialTheme.colorScheme.onSurface,
      )
      Text(
        text = if (hasActiveTemplates) {
          "Genera automáticamente tus ingresos, créditos y gastos recurrentes para este mes con un toque."
        } else {
          "Agrega tu primer movimiento del hogar o carga la plantilla de ejemplo para empezar de inmediato."
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
      )

      if (hasActiveTemplates) {
        Button(
          onClick = onGenerateRecurring,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("generate_recurring_button"),
        ) {
          Icon(Icons.Rounded.EventRepeat, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text("Cargar ítems recurrentes")
        }
      } else {
        Button(
          onClick = onReloadSample,
          modifier = Modifier
            .fillMaxWidth()
            .height(48.dp)
            .testTag("load_sample_button"),
        ) {
          Icon(Icons.Rounded.RestartAlt, contentDescription = null, modifier = Modifier.size(20.dp))
          Spacer(Modifier.width(8.dp))
          Text("Cargar plantilla de ejemplo")
        }
      }

      OutlinedButton(
        onClick = onNewEntry,
        modifier = Modifier
          .fillMaxWidth()
          .height(48.dp),
      ) {
        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(8.dp))
        Text("Agregar concepto manual")
      }
    }
  }
}

@Composable
private fun FinanceChecklistItemCard(
  entry: FinanceEntry,
  onToggleCompleted: () -> Unit,
  onClick: () -> Unit,
) {
  val cat = entry.categoryEnum
  val isIncome = entry.movementTypeEnum == MovementType.INGRESO
  val accentColor = if (isIncome) ColorIncomeGreen else cat.color

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = MaterialTheme.colorScheme.surface,
    modifier = Modifier
      .fillMaxWidth()
      .border(
        width = 1.dp,
        color = if (entry.completed) {
          ColorIncomeGreen.copy(alpha = 0.35f)
        } else {
          MaterialTheme.colorScheme.outlineVariant
        },
        shape = MaterialTheme.shapes.medium,
      )
      .clip(MaterialTheme.shapes.medium)
      .clickable(onClick = onClick)
      .testTag("entry_card_${entry.id}"),
  ) {
    Row(
      modifier = Modifier
        .fillMaxWidth()
        .height(IntrinsicSize.Min),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      // Category color indicator bar
      Box(
        modifier = Modifier
          .width(6.dp)
          .fillMaxHeight()
          .background(accentColor),
      )

      Column(
        modifier = Modifier
          .weight(1f)
          .padding(horizontal = 12.dp, vertical = 12.dp)
          .alpha(if (entry.completed) 0.72f else 1f),
        verticalArrangement = Arrangement.spacedBy(5.dp),
      ) {
        Text(
          text = entry.concept,
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
          textDecoration = if (entry.completed) TextDecoration.LineThrough else TextDecoration.None,
          maxLines = 2,
          overflow = TextOverflow.Ellipsis,
        )

        Text(
          text = (if (isIncome) "+ " else "- ") + formatCop(entry.amountCop),
          style = MonetaryMediumStyle,
          color = if (isIncome) ColorIncomeGreen else MaterialTheme.colorScheme.onSurface,
        )

        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
          // Category badge with exact color
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = accentColor.copy(alpha = 0.14f),
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 7.dp, vertical = 3.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
              Box(
                modifier = Modifier
                  .size(7.dp)
                  .clip(CircleShape)
                  .background(accentColor),
              )
              Text(
                text = cat.label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }

          // Pay day badge (shows Día 30 clearly when payDay == 30 inside Pago Día 15!)
          Surface(
            shape = RoundedCornerShape(6.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
          ) {
            Text(
              text = "Día ${entry.payDay}",
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.padding(horizontal = 6.dp, vertical = 3.dp),
            )
          }

          if (entry.recurring) {
            Icon(
              imageVector = Icons.Rounded.Repeat,
              contentDescription = "Recurrente",
              tint = MaterialTheme.colorScheme.onSurfaceVariant,
              modifier = Modifier.size(14.dp),
            )
          }
        }

        if (entry.notes.isNotBlank()) {
          Text(
            text = entry.notes,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }

      // Prominent "Realizado" toggle button right in front of the item
      Box(
        modifier = Modifier.padding(end = 10.dp),
      ) {
        val btnBg by animateColorAsState(
          targetValue = if (entry.completed) ColorIncomeGreen else MaterialTheme.colorScheme.surface,
          label = "done_bg",
        )
        val btnFg by animateColorAsState(
          targetValue = if (entry.completed) Color.White else MaterialTheme.colorScheme.primary,
          label = "done_fg",
        )
        Surface(
          shape = MaterialTheme.shapes.small,
          color = btnBg,
          border = if (entry.completed) null else BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
          modifier = Modifier
            .clip(MaterialTheme.shapes.small)
            .clickable(onClick = onToggleCompleted)
            .minimumInteractiveComponentSize()
            .testTag("toggle_done_${entry.id}"),
        ) {
          Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(5.dp),
          ) {
            Icon(
              imageVector = if (entry.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
              contentDescription = if (entry.completed) "Desmarcar realizado" else "Marcar realizado",
              tint = btnFg,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "Realizado",
              style = MaterialTheme.typography.labelMedium,
              fontWeight = FontWeight.SemiBold,
              color = btnFg,
            )
          }
        }
      }
    }
  }
}

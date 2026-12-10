package com.example.ui.components

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.MONTH_SHORT_ES
import com.example.model.PeriodMetrics
import com.example.model.formatCop
import com.example.model.monthNameEs
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorIncomeGreen
import com.example.ui.theme.ColorPendingAmber
import com.example.ui.theme.MonetaryMediumStyle

@Composable
fun InstitutionalTopHeader(
  userEmail: String?,
  selectedYear: Int,
  selectedMonth: Int,
  onPrevMonth: () -> Unit,
  onNextMonth: () -> Unit,
  onSelectMonthYear: (Int, Int) -> Unit,
  onOpenTemplates: () -> Unit,
  onClearMonth: () -> Unit,
  onClearAll: () -> Unit,
  onReloadSample: () -> Unit,
  onSignOut: () -> Unit,
) {
  var menuExpanded by remember { mutableStateOf(false) }
  var showPeriodPicker by remember { mutableStateOf(false) }
  var confirmClearAll by remember { mutableStateOf(false) }

  Surface(
    color = MaterialTheme.colorScheme.surface,
    tonalElevation = 1.dp,
    modifier = Modifier.fillMaxWidth(),
  ) {
    Column(
      modifier = Modifier
        .fillMaxWidth()
        .padding(horizontal = 16.dp, vertical = 12.dp),
    ) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(10.dp),
          modifier = Modifier.weight(1f),
        ) {
          Image(
            painter = painterResource(id = R.drawable.finanzas_icon_fg_1796902018054),
            contentDescription = "Finanzas Familiares",
            contentScale = ContentScale.Crop,
            modifier = Modifier
              .size(38.dp)
              .clip(RoundedCornerShape(10.dp)),
          )
          Column {
            Text(
              text = "Finanzas Familiares",
              style = MaterialTheme.typography.titleLarge,
              color = MaterialTheme.colorScheme.onSurface,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
            )
            if (!userEmail.isNullOrBlank()) {
              Text(
                text = userEmail,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
              )
            }
          }
        }

        Box {
          IconButton(
            onClick = { menuExpanded = true },
            modifier = Modifier.testTag("overflow_menu_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.MoreVert,
              contentDescription = "Opciones de administración",
            )
          }

          DropdownMenu(
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
          ) {
            DropdownMenuItem(
              text = { Text("Conceptos recurrentes") },
              leadingIcon = { Icon(Icons.Rounded.Repeat, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onOpenTemplates()
              },
            )
            DropdownMenuItem(
              text = { Text("Vaciar mes actual") },
              leadingIcon = { Icon(Icons.Rounded.DeleteSweep, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onClearMonth()
              },
            )
            DropdownMenuItem(
              text = { Text("Cargar datos de ejemplo") },
              leadingIcon = { Icon(Icons.Rounded.RestartAlt, contentDescription = null) },
              onClick = {
                menuExpanded = false
                onReloadSample()
              },
            )
            DropdownMenuItem(
              text = { Text("Limpiar todos los datos", color = ColorDangerRed) },
              leadingIcon = {
                Icon(Icons.Rounded.DeleteSweep, contentDescription = null, tint = ColorDangerRed)
              },
              onClick = {
                menuExpanded = false
                confirmClearAll = true
              },
            )
            HorizontalDivider()
            DropdownMenuItem(
              text = { Text("Cerrar sesión") },
              leadingIcon = {
                Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
              },
              onClick = {
                menuExpanded = false
                onSignOut()
              },
            )
          }
        }
      }

      Spacer(modifier = Modifier.height(10.dp))

      // Month & Year Selector Bar
      Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
        modifier = Modifier
          .fillMaxWidth()
          .border(1.dp, MaterialTheme.colorScheme.outlineVariant, MaterialTheme.shapes.medium),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 2.dp),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.SpaceBetween,
        ) {
          IconButton(
            onClick = onPrevMonth,
            modifier = Modifier.testTag("prev_month_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
              contentDescription = "Mes anterior",
            )
          }

          Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier
              .clip(MaterialTheme.shapes.small)
              .clickable { showPeriodPicker = true }
              .minimumInteractiveComponentSize()
              .padding(horizontal = 14.dp, vertical = 8.dp)
              .testTag("period_picker_button"),
          ) {
            Icon(
              imageVector = Icons.Rounded.CalendarMonth,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.primary,
              modifier = Modifier.size(18.dp),
            )
            Text(
              text = "${monthNameEs(selectedMonth)} $selectedYear",
              style = MaterialTheme.typography.titleMedium,
              color = MaterialTheme.colorScheme.onSurface,
            )
          }

          IconButton(
            onClick = onNextMonth,
            modifier = Modifier.testTag("next_month_button"),
          ) {
            Icon(
              imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
              contentDescription = "Mes siguiente",
            )
          }
        }
      }
    }
  }

  if (showPeriodPicker) {
    MonthYearPickerDialog(
      initialYear = selectedYear,
      initialMonth = selectedMonth,
      onDismiss = { showPeriodPicker = false },
      onConfirm = { y, m ->
        showPeriodPicker = false
        onSelectMonthYear(y, m)
      },
    )
  }

  if (confirmClearAll) {
    AlertDialog(
      onDismissRequest = { confirmClearAll = false },
      title = { Text("Limpiar todos los registros") },
      text = {
        Text("Se eliminarán todos los movimientos de todos los meses y todas las plantillas recurrentes para empezar desde cero.")
      },
      confirmButton = {
        TextButton(
          onClick = {
            confirmClearAll = false
            onClearAll()
          },
        ) {
          Text("Limpiar todo", color = ColorDangerRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { confirmClearAll = false }) {
          Text("Cancelar")
        }
      },
    )
  }
}

@Composable
fun MonthKpiGrid(
  metrics: PeriodMetrics,
  periodLabel: String,
  modifier: Modifier = Modifier,
) {
  Column(
    modifier = modifier.fillMaxWidth(),
    verticalArrangement = Arrangement.spacedBy(8.dp),
  ) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      KpiCard(
        title = "Ingresos ($periodLabel)",
        value = formatCop(metrics.totalIngresos),
        subtitle = "Recibido: ${formatCop(metrics.ingresosRealizados)}",
        accentColor = ColorIncomeGreen,
        modifier = Modifier.weight(1f),
      )
      KpiCard(
        title = "Gastos ($periodLabel)",
        value = formatCop(metrics.totalGastos),
        subtitle = "Pagado: ${formatCop(metrics.gastosPagados)}",
        accentColor = MaterialTheme.colorScheme.primary,
        modifier = Modifier.weight(1f),
      )
    }

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      KpiCard(
        title = "Falta por pagar",
        value = formatCop(metrics.faltaPorPagar),
        subtitle = "${metrics.completedCount}/${metrics.totalCount} realizados",
        accentColor = if (metrics.faltaPorPagar > 0L) ColorPendingAmber else ColorIncomeGreen,
        highlightBackground = metrics.faltaPorPagar > 0L,
        modifier = Modifier.weight(1f),
      )
      val dispColor = if (metrics.disponibleProyectado >= 0L) ColorIncomeGreen else ColorDangerRed
      KpiCard(
        title = "Disponible",
        value = formatCop(metrics.disponibleProyectado),
        subtitle = "En caja hoy: ${formatCop(metrics.disponibleEnCaja)}",
        accentColor = dispColor,
        modifier = Modifier.weight(1f),
      )
    }
  }
}

@Composable
private fun KpiCard(
  title: String,
  value: String,
  subtitle: String,
  accentColor: Color,
  highlightBackground: Boolean = false,
  modifier: Modifier = Modifier,
) {
  val bg = if (highlightBackground) {
    accentColor.copy(alpha = 0.08f)
  } else {
    MaterialTheme.colorScheme.surface
  }
  val borderColor = if (highlightBackground) {
    accentColor.copy(alpha = 0.35f)
  } else {
    MaterialTheme.colorScheme.outlineVariant
  }

  Surface(
    shape = MaterialTheme.shapes.medium,
    color = bg,
    modifier = modifier.border(1.dp, borderColor, MaterialTheme.shapes.medium),
  ) {
    Column(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
    ) {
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
          text = title,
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
        color = if (highlightBackground) accentColor else MaterialTheme.colorScheme.onSurface,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
      Spacer(modifier = Modifier.height(2.dp))
      Text(
        text = subtitle,
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
      )
    }
  }
}

@Composable
private fun MonthYearPickerDialog(
  initialYear: Int,
  initialMonth: Int,
  onDismiss: () -> Unit,
  onConfirm: (Int, Int) -> Unit,
) {
  var year by remember { mutableIntStateOf(initialYear) }
  var month by remember { mutableIntStateOf(initialMonth) }

  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Seleccionar período") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          IconButton(onClick = { if (year > 2020) year-- }) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowLeft, contentDescription = "Año anterior")
          }
          Text(
            text = year.toString(),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
          )
          IconButton(onClick = { if (year < 2040) year++ }) {
            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = "Año siguiente")
          }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
          for (row in 0 until 4) {
            Row(
              modifier = Modifier.fillMaxWidth(),
              horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
              for (col in 0 until 3) {
                val m = row * 3 + col + 1
                val selected = m == month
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
                    .clickable { month = m },
                ) {
                  Box(
                    contentAlignment = Alignment.Center,
                    modifier = Modifier.padding(vertical = 10.dp),
                  ) {
                    Text(
                      text = MONTH_SHORT_ES[m - 1],
                      style = MaterialTheme.typography.labelLarge,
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
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = { onConfirm(year, month) }) {
        Text("Aplicar")
      }
    },
    dismissButton = {
      TextButton(onClick = onDismiss) {
        Text("Cancelar")
      }
    },
  )
}

package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CategoryBreakdownItem
import com.example.model.ChartPeriodFilter
import com.example.model.MonthlyAnnualItem
import com.example.model.PeriodMetrics
import com.example.model.formatCop
import com.example.model.formatCopCompact
import com.example.model.monthNameEs
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorIncomeGreen
import com.example.ui.theme.MonetarySmallStyle

@Composable
fun AnalyticsSection(
  selectedPeriod: ChartPeriodFilter,
  onSelectPeriod: (ChartPeriodFilter) -> Unit,
  selectedYear: Int,
  selectedMonth: Int,
  chartMetrics: PeriodMetrics,
  categoryBreakdown: List<CategoryBreakdownItem>,
  annualSummary: List<MonthlyAnnualItem>,
  modifier: Modifier = Modifier,
) {
  LazyColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
  ) {
    item(key = "chart_period_filter") {
      ChartPeriodSegmentedBar(
        selected = selectedPeriod,
        onSelect = onSelectPeriod,
      )
    }

    item(key = "chart_kpi_grid") {
      val label = when (selectedPeriod) {
        ChartPeriodFilter.MONTH -> monthNameEs(selectedMonth)
        ChartPeriodFilter.DAY_1 -> "Día 1"
        ChartPeriodFilter.DAY_15 -> "Día 15"
      }
      MonthKpiGrid(
        metrics = chartMetrics,
        periodLabel = label,
      )
    }

    item(key = "category_bar_chart") {
      CategoryExpenseChartCard(
        periodFilter = selectedPeriod,
        selectedMonth = selectedMonth,
        totalGastos = chartMetrics.totalGastos,
        breakdown = categoryBreakdown,
      )
    }

    item(key = "annual_summary_chart") {
      AnnualComparisonChartCard(
        selectedYear = selectedYear,
        selectedMonth = selectedMonth,
        annualItems = annualSummary,
      )
    }
  }
}

@Composable
private fun ChartPeriodSegmentedBar(
  selected: ChartPeriodFilter,
  onSelect: (ChartPeriodFilter) -> Unit,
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
      ChartPeriodFilter.entries.forEach { filter ->
        val isSelected = filter == selected
        val bg by animateColorAsState(
          targetValue = if (isSelected) MaterialTheme.colorScheme.primary else Color.Transparent,
          label = "chart_filter_bg",
        )
        val fg by animateColorAsState(
          targetValue = if (isSelected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
          label = "chart_filter_fg",
        )
        Box(
          modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.small)
            .background(bg)
            .clickable { onSelect(filter) }
            .minimumInteractiveComponentSize()
            .padding(vertical = 10.dp)
            .testTag("chart_filter_${filter.name.lowercase()}"),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = filter.label,
            style = MaterialTheme.typography.titleSmall,
            color = fg,
            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
          )
        }
      }
    }
  }
}

@Composable
private fun CategoryExpenseChartCard(
  periodFilter: ChartPeriodFilter,
  selectedMonth: Int,
  totalGastos: Long,
  breakdown: List<CategoryBreakdownItem>,
) {
  val nonZero = breakdown.filter { it.totalCop > 0L }
  val maxAmount = (nonZero.maxOfOrNull { it.totalCop } ?: 1L).coerceAtLeast(1L)
  val scopeTitle = when (periodFilter) {
    ChartPeriodFilter.MONTH -> "Gastos por categoría (${monthNameEs(selectedMonth)})"
    ChartPeriodFilter.DAY_1 -> "Gastos por categoría (Día 1)"
    ChartPeriodFilter.DAY_15 -> "Gastos por categoría (Día 15)"
  }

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
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        Icon(
          imageVector = Icons.Rounded.BarChart,
          contentDescription = null,
          tint = MaterialTheme.colorScheme.primary,
          modifier = Modifier.size(20.dp),
        )
        Column {
          Text(
            text = scopeTitle,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = "Barra sólida = pagado • Fondo tenue = total asignado",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }

      if (nonZero.isEmpty()) {
        Box(
          modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 24.dp),
          contentAlignment = Alignment.Center,
        ) {
          Text(
            text = "No hay gastos registrados en este filtro.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      } else {
        // Vertical overview bar chart on Canvas using exact category colors
        val trackColor = MaterialTheme.colorScheme.surfaceVariant
        Canvas(
          modifier = Modifier
            .fillMaxWidth()
            .height(140.dp)
            .padding(top = 6.dp),
        ) {
          val count = nonZero.size
          val slotWidth = size.width / count.toFloat()
          val barWidth = (slotWidth * 0.52f).coerceAtMost(44.dp.toPx())
          val chartBottom = size.height

          nonZero.forEachIndexed { idx, item ->
            val left = idx * slotWidth + (slotWidth - barWidth) / 2f
            val totalRatio = (item.totalCop.toFloat() / maxAmount.toFloat()).coerceIn(0.05f, 1f)
            val totalHeight = chartBottom * totalRatio
            val paidRatio = if (item.totalCop > 0L) {
              (item.paidCop.toFloat() / item.totalCop.toFloat()).coerceIn(0f, 1f)
            } else 0f
            val paidHeight = totalHeight * paidRatio

            // Background full track
            drawRoundRect(
              color = trackColor,
              topLeft = Offset(left, 0f),
              size = Size(barWidth, chartBottom),
              cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
            // Allocated category bar (light tint)
            drawRoundRect(
              color = item.category.color.copy(alpha = 0.32f),
              topLeft = Offset(left, chartBottom - totalHeight),
              size = Size(barWidth, totalHeight),
              cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
            )
            // Paid portion (solid exact category color)
            if (paidHeight > 0f) {
              drawRoundRect(
                color = item.category.color,
                topLeft = Offset(left, chartBottom - paidHeight),
                size = Size(barWidth, paidHeight),
                cornerRadius = CornerRadius(8.dp.toPx(), 8.dp.toPx()),
              )
            }
          }
        }

        // Compact X-axis labels aligned below bars
        Row(modifier = Modifier.fillMaxWidth()) {
          nonZero.forEach { item ->
            Text(
              text = item.category.label.split(" ").first(),
              style = MaterialTheme.typography.labelSmall,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
              textAlign = TextAlign.Center,
              maxLines = 1,
              overflow = TextOverflow.Ellipsis,
              modifier = Modifier.weight(1f),
            )
          }
        }

        // Detailed category legend + horizontal breakdown
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
          breakdown.forEach { item ->
            val share = if (totalGastos > 0L) {
              ((item.totalCop * 100.0) / totalGastos.toDouble()).toInt()
            } else 0
            CategoryBreakdownRow(
              item = item,
              maxAmount = maxAmount,
              sharePercent = share,
            )
          }
        }
      }
    }
  }
}

@Composable
private fun CategoryBreakdownRow(
  item: CategoryBreakdownItem,
  maxAmount: Long,
  sharePercent: Int,
) {
  Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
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
        Box(
          modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(item.category.color),
        )
        Text(
          text = item.category.label,
          style = MaterialTheme.typography.bodySmall,
          fontWeight = FontWeight.SemiBold,
          color = MaterialTheme.colorScheme.onSurface,
          maxLines = 1,
          overflow = TextOverflow.Ellipsis,
        )
      }
      Text(
        text = if (item.totalCop > 0L) "${formatCop(item.totalCop)} ($sharePercent%)" else formatCop(0L),
        style = MonetarySmallStyle,
        color = if (item.totalCop > 0L) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
      )
    }

    val trackColor = MaterialTheme.colorScheme.surfaceVariant
    Canvas(
      modifier = Modifier
        .fillMaxWidth()
        .height(7.dp)
        .clip(RoundedCornerShape(4.dp)),
    ) {
      drawRect(color = trackColor, size = size)
      if (item.totalCop > 0L) {
        val totalFraction = (item.totalCop.toFloat() / maxAmount.toFloat()).coerceIn(0.03f, 1f)
        val totalW = size.width * totalFraction
        drawRoundRect(
          color = item.category.color.copy(alpha = 0.35f),
          size = Size(totalW, size.height),
          cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
        )
        val paidFraction = (item.paidCop.toFloat() / item.totalCop.toFloat()).coerceIn(0f, 1f)
        if (paidFraction > 0f) {
          drawRoundRect(
            color = item.category.color,
            size = Size(totalW * paidFraction, size.height),
            cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
          )
        }
      }
    }
  }
}

@Composable
private fun AnnualComparisonChartCard(
  selectedYear: Int,
  selectedMonth: Int,
  annualItems: List<MonthlyAnnualItem>,
) {
  val totalIngresosAnual = annualItems.sumOf { it.ingresosCop }
  val totalGastosAnual = annualItems.sumOf { it.gastosCop }
  val balanceAnual = totalIngresosAnual - totalGastosAnual
  val maxBar = annualItems
    .flatMap { listOf(it.ingresosCop, it.gastosCop) }
    .maxOrNull()
    ?.coerceAtLeast(1L)
    ?: 1L

  val expenseBarColor = MaterialTheme.colorScheme.primary
  val gridColor = MaterialTheme.colorScheme.outlineVariant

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
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Column {
        Text(
          text = "Resumen Anual $selectedYear (12 meses)",
          style = MaterialTheme.typography.titleMedium,
          color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
          text = "Comparativo mensual de ingresos vs. gastos",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }

      // Legend
      Row(
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
      ) {
        LegendDot(color = ColorIncomeGreen, label = "Ingresos: ${formatCop(totalIngresosAnual)}")
        LegendDot(color = expenseBarColor, label = "Gastos: ${formatCop(totalGastosAnual)}")
      }

      // 12-Month Grouped Bar Chart Canvas
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
      ) {
        Column(
          modifier = Modifier
            .height(170.dp)
            .padding(end = 6.dp),
          verticalArrangement = Arrangement.SpaceBetween,
          horizontalAlignment = Alignment.End,
        ) {
          Text(formatCopCompact(maxBar), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(formatCopCompact(maxBar / 2L), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text("$0", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        Column(modifier = Modifier.weight(1f)) {
          Canvas(
            modifier = Modifier
              .fillMaxWidth()
              .height(170.dp),
          ) {
            val h = size.height
            val w = size.width

            // Horizontal reference lines
            listOf(0f, h * 0.5f, h).forEach { y ->
              drawLine(
                color = gridColor,
                start = Offset(0f, y),
                end = Offset(w, y),
                strokeWidth = 1.dp.toPx(),
              )
            }

            if (annualItems.isNotEmpty()) {
              val slotW = w / 12f
              val pairBarW = (slotW * 0.34f).coerceAtMost(12.dp.toPx())
              val pairGap = 2.dp.toPx()

              annualItems.forEachIndexed { idx, item ->
                val centerX = idx * slotW + slotW / 2f
                val isCurrentMonth = item.month == selectedMonth

                if (isCurrentMonth) {
                  drawRoundRect(
                    color = gridColor.copy(alpha = 0.45f),
                    topLeft = Offset(idx * slotW + 2.dp.toPx(), 0f),
                    size = Size(slotW - 4.dp.toPx(), h),
                    cornerRadius = CornerRadius(4.dp.toPx(), 4.dp.toPx()),
                  )
                }

                if (item.ingresosCop > 0L) {
                  val incH = (h * (item.ingresosCop.toFloat() / maxBar.toFloat())).coerceAtLeast(3.dp.toPx())
                  drawRoundRect(
                    color = ColorIncomeGreen,
                    topLeft = Offset(centerX - pairBarW - pairGap / 2f, h - incH),
                    size = Size(pairBarW, incH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                  )
                }

                if (item.gastosCop > 0L) {
                  val expH = (h * (item.gastosCop.toFloat() / maxBar.toFloat())).coerceAtLeast(3.dp.toPx())
                  drawRoundRect(
                    color = expenseBarColor,
                    topLeft = Offset(centerX + pairGap / 2f, h - expH),
                    size = Size(pairBarW, expH),
                    cornerRadius = CornerRadius(3.dp.toPx(), 3.dp.toPx()),
                  )
                }
              }
            }
          }

          Spacer(modifier = Modifier.height(6.dp))

          Row(modifier = Modifier.fillMaxWidth()) {
            annualItems.forEach { item ->
              val isCurrent = item.month == selectedMonth
              Text(
                text = item.shortName.take(1) + item.shortName.drop(1).take(2),
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Normal,
                color = if (isCurrent) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                maxLines = 1,
                modifier = Modifier.weight(1f),
              )
            }
          }
        }
      }

      Surface(
        shape = MaterialTheme.shapes.small,
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
        modifier = Modifier.fillMaxWidth(),
      ) {
        Row(
          modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = "Balance neto $selectedYear",
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurface,
          )
          Text(
            text = formatCop(balanceAnual),
            style = MonetarySmallStyle,
            fontWeight = FontWeight.Bold,
            color = if (balanceAnual >= 0L) ColorIncomeGreen else ColorDangerRed,
          )
        }
      }
    }
  }
}

@Composable
private fun LegendDot(color: Color, label: String) {
  Row(
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(6.dp),
  ) {
    Box(
      modifier = Modifier
        .size(9.dp)
        .clip(CircleShape)
        .background(color),
    )
    Text(
      text = label,
      style = MaterialTheme.typography.labelSmall,
      color = MaterialTheme.colorScheme.onSurface,
    )
  }
}

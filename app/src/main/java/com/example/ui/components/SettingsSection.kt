package com.example.ui.components

import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.GroupAdd
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material.icons.rounded.Upload
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.CATEGORY_COLOR_SWATCHES
import com.example.model.CustomCategory
import com.example.model.FinanceEntry
import com.example.model.Household
import com.example.model.MovementType
import com.example.model.buildExcelCsvContent
import com.example.model.monthNameEs
import com.example.model.parseHexColor
import com.example.ui.theme.ColorDangerRed
import com.example.ui.theme.ColorIncomeGreen

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SettingsSection(
  userUid: String,
  userEmail: String,
  households: List<Household>,
  activeHousehold: Household?,
  categories: List<CustomCategory>,
  allEntries: List<FinanceEntry>,
  monthEntries: List<FinanceEntry>,
  selectedYear: Int,
  selectedMonth: Int,
  isMutating: Boolean,
  onSelectHousehold: (String) -> Unit,
  onUpdateHouseholdName: (String) -> Unit,
  onAddCollaborator: (String) -> Unit,
  onRemoveCollaborator: (String) -> Unit,
  onCreateCategory: (String, String, MovementType) -> Unit,
  onDeleteCategory: (CustomCategory) -> Unit,
  onSavePayDays: (Int, List<Int>) -> Unit,
  onImportCsv: (String) -> Unit,
  onSignOut: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val context = LocalContext.current
  var pendingExportEntries by remember { mutableStateOf<List<FinanceEntry>>(emptyList()) }

  val exportLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.CreateDocument("text/csv")
  ) { uri ->
    if (uri != null) {
      try {
        val csv = buildExcelCsvContent(pendingExportEntries)
        context.contentResolver.openOutputStream(uri)?.use { out ->
          out.write(csv.toByteArray(Charsets.UTF_8))
        }
        Toast.makeText(context, "Archivo Excel exportado correctamente.", Toast.LENGTH_SHORT).show()
      } catch (e: Exception) {
        Toast.makeText(context, "No se pudo exportar: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
      }
    }
  }

  val importLauncher = rememberLauncherForActivityResult(
    contract = ActivityResultContracts.OpenDocument()
  ) { uri ->
    if (uri != null) {
      try {
        val csvText = context.contentResolver.openInputStream(uri)?.bufferedReader(Charsets.UTF_8)?.use {
          it.readText()
        }.orEmpty()
        if (csvText.isBlank()) {
          Toast.makeText(context, "El archivo CSV está vacío.", Toast.LENGTH_SHORT).show()
        } else {
          onImportCsv(csvText)
        }
      } catch (e: Exception) {
        Toast.makeText(context, "No se pudo leer el CSV: ${e.localizedMessage}", Toast.LENGTH_LONG).show()
      }
    }
  }

  LazyColumn(
    modifier = modifier.fillMaxWidth(),
    contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 96.dp),
    verticalArrangement = Arrangement.spacedBy(14.dp),
  ) {
    // 1. Cuenta y Finanzas Compartidas
    item(key = "settings_account_sharing") {
      SettingsCard(
        icon = Icons.Rounded.Person,
        title = "Cuenta y Finanzas Compartidas",
        subtitle = "Tu sesión personal y espacios compartidos en tiempo real",
      ) {
        AccountAndSharingContent(
          userUid = userUid,
          userEmail = userEmail,
          households = households,
          activeHousehold = activeHousehold,
          isMutating = isMutating,
          onSelectHousehold = onSelectHousehold,
          onUpdateHouseholdName = onUpdateHouseholdName,
          onAddCollaborator = onAddCollaborator,
          onRemoveCollaborator = onRemoveCollaborator,
          onSignOut = onSignOut,
        )
      }
    }

    // 2. Exportar e Importar Excel (.csv)
    item(key = "settings_excel") {
      SettingsCard(
        icon = Icons.Rounded.Download,
        title = "Exportar e Importar Excel",
        subtitle = "Descarga o importa tus movimientos y créditos en formato .csv",
      ) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
          ) {
            Button(
              onClick = {
                pendingExportEntries = monthEntries
                exportLauncher.launch("nido_${monthNameEs(selectedMonth).lowercase()}_$selectedYear.csv")
              },
              enabled = monthEntries.isNotEmpty(),
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("export_month_excel_btn"),
            ) {
              Text("Mes actual", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }

            OutlinedButton(
              onClick = {
                pendingExportEntries = allEntries.filter { it.year.toInt() == selectedYear }
                exportLauncher.launch("nido_anual_$selectedYear.csv")
              },
              enabled = allEntries.any { it.year.toInt() == selectedYear },
              modifier = Modifier
                .weight(1f)
                .height(48.dp)
                .testTag("export_year_excel_btn"),
            ) {
              Text("Año $selectedYear", maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
          }

          OutlinedButton(
            onClick = {
              importLauncher.launch(arrayOf("text/csv", "text/comma-separated-values", "text/plain", "*/*"))
            },
            enabled = !isMutating,
            modifier = Modifier
              .fillMaxWidth()
              .height(48.dp)
              .testTag("import_csv_btn"),
          ) {
            Icon(Icons.Rounded.Upload, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(6.dp))
            Text("Importar desde Excel (.csv)", maxLines = 1, overflow = TextOverflow.Ellipsis)
          }
        }
      }
    }

    // 3. Días de pago (1, 2 o 4 días al mes y elección libre 1..31)
    item(key = "settings_paydays") {
      SettingsCard(
        icon = Icons.Rounded.CalendarMonth,
        title = "Días de pago",
        subtitle = "Elige 1, 2 o 4 fechas al mes y selecciona los días exactos",
      ) {
        PayDaysConfigContent(
          activeHousehold = activeHousehold,
          isMutating = isMutating,
          onSavePayDays = onSavePayDays,
        )
      }
    }

    // 4. Crear y administrar categorías
    item(key = "settings_categories") {
      SettingsCard(
        icon = Icons.Rounded.Category,
        title = "Crear categorías",
        subtitle = "Agrega categorías con su color o elimina las que no necesites",
      ) {
        CategoriesConfigContent(
          categories = categories,
          isMutating = isMutating,
          onCreateCategory = onCreateCategory,
          onDeleteCategory = onDeleteCategory,
        )
      }
    }
  }
}

@Composable
private fun SettingsCard(
  icon: ImageVector,
  title: String,
  subtitle: String,
  content: @Composable () -> Unit,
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
        .padding(16.dp),
      verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
      Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
      ) {
        Surface(
          shape = CircleShape,
          color = MaterialTheme.colorScheme.primaryContainer,
          modifier = Modifier.size(38.dp),
        ) {
          Box(contentAlignment = Alignment.Center) {
            Icon(
              imageVector = icon,
              contentDescription = null,
              tint = MaterialTheme.colorScheme.onPrimaryContainer,
              modifier = Modifier.size(20.dp),
            )
          }
        }
        Column(modifier = Modifier.weight(1f)) {
          Text(text = title, style = MaterialTheme.typography.titleMedium)
          Text(
            text = subtitle,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
        }
      }
      content()
    }
  }
}

@Composable
private fun AccountAndSharingContent(
  userUid: String,
  userEmail: String,
  households: List<Household>,
  activeHousehold: Household?,
  isMutating: Boolean,
  onSelectHousehold: (String) -> Unit,
  onUpdateHouseholdName: (String) -> Unit,
  onAddCollaborator: (String) -> Unit,
  onRemoveCollaborator: (String) -> Unit,
  onSignOut: () -> Unit,
) {
  var inviteEmail by remember { mutableStateOf("") }
  var spaceName by remember(activeHousehold?.id, activeHousehold?.name) {
    mutableStateOf(activeHousehold?.name ?: "Mi Nido Financiero")
  }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Surface(
      shape = MaterialTheme.shapes.small,
      color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.55f),
      modifier = Modifier.fillMaxWidth(),
    ) {
      Row(
        modifier = Modifier
          .fillMaxWidth()
          .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Column(modifier = Modifier.weight(1f)) {
          Text("Sesión activa", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
          Text(userEmail, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        TextButton(onClick = onSignOut, modifier = Modifier.testTag("settings_sign_out_btn")) {
          Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, modifier = Modifier.size(16.dp))
          Spacer(Modifier.width(4.dp))
          Text("Salir")
        }
      }
    }

    if (households.size > 1) {
      Text("Espacio financiero activo", style = MaterialTheme.typography.labelLarge)
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        households.forEach { hh ->
          val selected = hh.id == activeHousehold?.id
          Surface(
            shape = MaterialTheme.shapes.small,
            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
            modifier = Modifier
              .fillMaxWidth()
              .border(
                width = if (selected) 1.5.dp else 1.dp,
                color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                shape = MaterialTheme.shapes.small,
              )
              .clip(MaterialTheme.shapes.small)
              .clickable { onSelectHousehold(hh.id) },
          ) {
            Row(
              modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.SpaceBetween,
            ) {
              Column(modifier = Modifier.weight(1f)) {
                Text(hh.name, style = MaterialTheme.typography.titleSmall)
                Text(
                  text = if (hh.ownerId == userUid) "Tu espacio (${hh.memberEmails.size} correos)" else "Compartido por ${hh.ownerEmail}",
                  style = MaterialTheme.typography.labelSmall,
                  color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
              }
              if (selected) {
                Icon(Icons.Rounded.Check, contentDescription = "Activo", tint = MaterialTheme.colorScheme.primary)
              }
            }
          }
        }
      }
    }

    if (activeHousehold != null) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
      ) {
        OutlinedTextField(
          value = spaceName,
          onValueChange = { if (it.length <= 60) spaceName = it },
          label = { Text("Nombre del espacio") },
          singleLine = true,
          modifier = Modifier.weight(1f),
        )
        IconButton(
          onClick = { if (spaceName.isNotBlank()) onUpdateHouseholdName(spaceName) },
          enabled = !isMutating && spaceName.trim() != activeHousehold.name,
        ) {
          Icon(Icons.Rounded.Save, contentDescription = "Guardar nombre")
        }
      }

      Text("Correos con acceso en tiempo real", style = MaterialTheme.typography.labelLarge)
      activeHousehold.memberEmails.forEach { memberEmail ->
        val isOwnerEmail = memberEmail.equals(activeHousehold.ownerEmail, ignoreCase = true)
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Column(modifier = Modifier.weight(1f)) {
              Text(memberEmail, style = MaterialTheme.typography.bodySmall, fontWeight = FontWeight.Medium)
              if (isOwnerEmail) {
                Text("Propietario", style = MaterialTheme.typography.labelSmall, color = ColorIncomeGreen)
              }
            }
            if (activeHousehold.ownerId == userUid && !isOwnerEmail) {
              IconButton(
                onClick = { onRemoveCollaborator(memberEmail) },
                enabled = !isMutating,
              ) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Quitar acceso", tint = ColorDangerRed)
              }
            }
          }
        }
      }

      if (activeHousehold.ownerId == userUid) {
        Row(
          modifier = Modifier.fillMaxWidth(),
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
          OutlinedTextField(
            value = inviteEmail,
            onValueChange = { inviteEmail = it },
            label = { Text("Compartir con correo Google") },
            placeholder = { Text("esposa@gmail.com") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
            modifier = Modifier
              .weight(1f)
              .testTag("invite_email_input"),
          )
          Button(
            onClick = {
              onAddCollaborator(inviteEmail)
              inviteEmail = ""
            },
            enabled = !isMutating && inviteEmail.contains("@"),
            modifier = Modifier
              .height(52.dp)
              .testTag("invite_email_button"),
          ) {
            Icon(Icons.Rounded.GroupAdd, contentDescription = "Compartir")
          }
        }
      } else {
        Text(
          text = "Estás viendo un espacio compartido por ${activeHousehold.ownerEmail}. Todos los cambios se sincronizan en ambas cuentas.",
          style = MaterialTheme.typography.labelSmall,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
  }
}

@Composable
private fun PayDaysConfigContent(
  activeHousehold: Household?,
  isMutating: Boolean,
  onSavePayDays: (Int, List<Int>) -> Unit,
) {
  val currentDays = activeHousehold?.sortedPayDays ?: listOf(1, 15)
  var selectedCount by remember(activeHousehold?.id, activeHousehold?.payDaysCount) {
    mutableIntStateOf(activeHousehold?.payDaysCount?.toInt()?.takeIf { it in listOf(1, 2, 4) } ?: 2)
  }
  var daysList by remember(activeHousehold?.id, currentDays) {
    mutableStateOf(
      when (selectedCount) {
        1 -> listOf(currentDays.firstOrNull() ?: 1)
        4 -> if (currentDays.size == 4) currentDays else listOf(1, 8, 15, 22)
        else -> if (currentDays.size >= 2) currentDays.take(2) else listOf(1, 15)
      }
    )
  }
  var pickingSlotIndex by remember { mutableStateOf<Int?>(null) }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Text("¿Cuántos días de pago al mes?", style = MaterialTheme.typography.labelLarge)
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      listOf(1, 2, 4).forEach { count ->
        val selected = selectedCount == count
        Surface(
          shape = MaterialTheme.shapes.small,
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.small)
            .clickable {
              selectedCount = count
              daysList = when (count) {
                1 -> listOf(daysList.firstOrNull() ?: 1)
                2 -> listOf(daysList.getOrElse(0) { 1 }, daysList.getOrElse(1) { 15 }).distinct().let {
                  if (it.size == 2) it else listOf(1, 15)
                }
                else -> {
                  val base = (daysList + listOf(1, 8, 15, 22)).distinct().take(4)
                  if (base.size == 4) base.sorted() else listOf(1, 8, 15, 22)
                }
              }
            }
            .minimumInteractiveComponentSize()
            .testTag("paydays_count_$count"),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
            Text(
              text = if (count == 1) "1 día" else "$count días",
              style = MaterialTheme.typography.titleSmall,
              color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    Text("Toca cada posición para elegir el día del mes (1–31)", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)

    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      daysList.forEachIndexed { idx, day ->
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
          modifier = Modifier
            .weight(1f)
            .border(1.dp, MaterialTheme.colorScheme.outline, MaterialTheme.shapes.small)
            .clip(MaterialTheme.shapes.small)
            .clickable { pickingSlotIndex = idx }
            .minimumInteractiveComponentSize()
            .testTag("payday_slot_$idx"),
        ) {
          Column(
            modifier = Modifier.padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
          ) {
            Text("Corte ${idx + 1}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text("Día $day", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
          }
        }
      }
    }

    Button(
      onClick = { onSavePayDays(selectedCount, daysList) },
      enabled = !isMutating,
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .testTag("save_paydays_button"),
    ) {
      Text("Aplicar días de pago al panel")
    }
  }

  val slotIdx = pickingSlotIndex
  if (slotIdx != null) {
    DayOfMonthPickerDialog(
      selectedDay = daysList.getOrElse(slotIdx) { 1 },
      takenDays = daysList.filterIndexed { i, _ -> i != slotIdx }.toSet(),
      onDismiss = { pickingSlotIndex = null },
      onSelectDay = { picked ->
        val mutable = daysList.toMutableList()
        if (slotIdx in mutable.indices) {
          mutable[slotIdx] = picked
          daysList = mutable.sorted()
        }
        pickingSlotIndex = null
      },
    )
  }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun CategoriesConfigContent(
  categories: List<CustomCategory>,
  isMutating: Boolean,
  onCreateCategory: (String, String, MovementType) -> Unit,
  onDeleteCategory: (CustomCategory) -> Unit,
) {
  var name by remember { mutableStateOf("") }
  var type by remember { mutableStateOf(MovementType.GASTO) }
  var selectedHex by remember { mutableStateOf(CATEGORY_COLOR_SWATCHES.first()) }
  var categoryToDelete by remember { mutableStateOf<CustomCategory?>(null) }

  Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
      MovementType.entries.forEach { opt ->
        val selected = type == opt
        Surface(
          shape = MaterialTheme.shapes.small,
          color = if (selected) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceVariant,
          modifier = Modifier
            .weight(1f)
            .clip(MaterialTheme.shapes.small)
            .clickable { type = opt }
            .minimumInteractiveComponentSize(),
        ) {
          Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 8.dp)) {
            Text(
              text = opt.label,
              style = MaterialTheme.typography.labelLarge,
              color = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
            )
          }
        }
      }
    }

    OutlinedTextField(
      value = name,
      onValueChange = { if (it.length <= 40) name = it },
      label = { Text("Nombre de nueva categoría") },
      placeholder = { Text("Ej. Educación, Salud, Mascotas") },
      singleLine = true,
      keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.Sentences),
      modifier = Modifier
        .fillMaxWidth()
        .testTag("new_category_name_input"),
    )

    Text("Color de categoría", style = MaterialTheme.typography.labelMedium)
    FlowRow(
      horizontalArrangement = Arrangement.spacedBy(10.dp),
      verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
      CATEGORY_COLOR_SWATCHES.forEach { hex ->
        val color = parseHexColor(hex)
        val isSelected = selectedHex.equals(hex, ignoreCase = true)
        Box(
          modifier = Modifier
            .size(34.dp)
            .clip(CircleShape)
            .background(color)
            .then(
              if (isSelected) Modifier.border(3.dp, MaterialTheme.colorScheme.onSurface, CircleShape)
              else Modifier.border(1.dp, MaterialTheme.colorScheme.outlineVariant, CircleShape)
            )
            .clickable { selectedHex = hex }
            .testTag("color_swatch_${hex.removePrefix("#")}"),
          contentAlignment = Alignment.Center,
        ) {
          if (isSelected) {
            Icon(Icons.Rounded.Check, contentDescription = "Seleccionado", tint = Color.White, modifier = Modifier.size(16.dp))
          }
        }
      }
    }

    Button(
      onClick = {
        if (name.trim().isNotEmpty()) {
          onCreateCategory(name.trim(), selectedHex, type)
          name = ""
        }
      },
      enabled = !isMutating && name.trim().isNotEmpty(),
      modifier = Modifier
        .fillMaxWidth()
        .height(48.dp)
        .testTag("create_category_button"),
    ) {
      Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
      Spacer(Modifier.width(6.dp))
      Text("Crear categoría")
    }

    Text("Categorías activas (${categories.size})", style = MaterialTheme.typography.labelLarge)
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
      categories.forEach { cat ->
        Surface(
          shape = MaterialTheme.shapes.small,
          color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Row(
            modifier = Modifier
              .fillMaxWidth()
              .padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
          ) {
            Row(
              verticalAlignment = Alignment.CenterVertically,
              horizontalArrangement = Arrangement.spacedBy(10.dp),
              modifier = Modifier.weight(1f),
            ) {
              Box(
                modifier = Modifier
                  .size(14.dp)
                  .clip(CircleShape)
                  .background(cat.color),
              )
              Column {
                Text(cat.name, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
                Text(cat.movementTypeEnum.label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
              }
            }
            IconButton(
              onClick = { categoryToDelete = cat },
              enabled = !isMutating && categories.size > 1,
              modifier = Modifier.testTag("delete_category_${cat.id}"),
            ) {
              Icon(Icons.Rounded.DeleteOutline, contentDescription = "Borrar categoría", tint = ColorDangerRed)
            }
          }
        }
      }
    }
  }

  val targetDel = categoryToDelete
  if (targetDel != null) {
    AlertDialog(
      onDismissRequest = { categoryToDelete = null },
      title = { Text("Eliminar categoría") },
      text = { Text("¿Eliminar \"${targetDel.name}\"? Los movimientos anteriores conservarán su etiqueta histórica.") },
      confirmButton = {
        TextButton(
          onClick = {
            categoryToDelete = null
            onDeleteCategory(targetDel)
          },
        ) {
          Text("Eliminar", color = ColorDangerRed)
        }
      },
      dismissButton = {
        TextButton(onClick = { categoryToDelete = null }) {
          Text("Cancelar")
        }
      },
    )
  }
}

@Composable
private fun DayOfMonthPickerDialog(
  selectedDay: Int,
  takenDays: Set<Int>,
  onDismiss: () -> Unit,
  onSelectDay: (Int) -> Unit,
) {
  AlertDialog(
    onDismissRequest = onDismiss,
    title = { Text("Elegir día del mes") },
    text = {
      Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        for (row in 0 until 5) {
          Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
          ) {
            for (col in 0 until 7) {
              val day = row * 7 + col + 1
              if (day <= 31) {
                val isSelected = day == selectedDay
                val isTaken = day in takenDays
                Surface(
                  shape = MaterialTheme.shapes.small,
                  color = when {
                    isSelected -> MaterialTheme.colorScheme.primary
                    isTaken -> MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.35f)
                    else -> MaterialTheme.colorScheme.surfaceVariant
                  },
                  modifier = Modifier
                    .weight(1f)
                    .clip(MaterialTheme.shapes.small)
                    .clickable(enabled = !isTaken) { onSelectDay(day) },
                ) {
                  Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(vertical = 10.dp)) {
                    Text(
                      text = day.toString(),
                      style = MaterialTheme.typography.labelMedium,
                      color = when {
                        isSelected -> MaterialTheme.colorScheme.onPrimary
                        isTaken -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f)
                        else -> MaterialTheme.colorScheme.onSurface
                      },
                    )
                  }
                }
              } else {
                Spacer(modifier = Modifier.weight(1f))
              }
            }
          }
        }
      }
    },
    confirmButton = {
      TextButton(onClick = onDismiss) {
        Text("Cerrar")
      }
    },
  )
}

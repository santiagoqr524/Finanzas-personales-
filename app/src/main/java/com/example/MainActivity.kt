package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.Checklist
import androidx.compose.material.icons.outlined.CreditCard
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FinanceRepository
import com.example.model.AppSection
import com.example.model.UiState
import com.example.model.monthNameEs
import com.example.ui.FinanceViewModel
import com.example.ui.MonthBackupStore
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.attemptAutoSignIn
import com.example.ui.auth.signOut
import com.example.ui.components.AnalyticsSection
import com.example.ui.components.ChecklistSection
import com.example.ui.components.CreditEditorSheet
import com.example.ui.components.CreditPlanSheet
import com.example.ui.components.CreditsSection
import com.example.ui.components.EntryEditorSheet
import com.example.ui.components.InstitutionalTopHeader
import com.example.ui.components.SettingsSection
import com.example.ui.components.TemplatesManagementSheet
import com.example.ui.theme.FinanzasTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    enableEdgeToEdge()
    setContent {
      FinanzasTheme {
        AppContent()
      }
    }
  }
}

@Composable
fun AppContent() {
  val context = LocalContext.current
  val scope = rememberCoroutineScope()
  val credentialManager = remember(context) { CredentialManager.create(context) }

  var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
  var isCheckingAutoSignIn by remember { mutableStateOf(Firebase.auth.currentUser == null) }

  DisposableEffect(Unit) {
    val listener = FirebaseAuth.AuthStateListener { auth ->
      currentUser = auth.currentUser
      if (auth.currentUser != null) {
        isCheckingAutoSignIn = false
      }
    }
    Firebase.auth.addAuthStateListener(listener)
    onDispose { Firebase.auth.removeAuthStateListener(listener) }
  }

  LaunchedEffect(Unit) {
    if (Firebase.auth.currentUser == null) {
      attemptAutoSignIn(
        context = context,
        credentialManager = credentialManager,
        onAuthSuccess = {
          currentUser = Firebase.auth.currentUser
          isCheckingAutoSignIn = false
        },
        onUnauthenticated = {
          isCheckingAutoSignIn = false
        },
        scope = scope,
      )
    }
  }

  val user = currentUser
  when {
    user == null && isCheckingAutoSignIn -> {
      Box(
        modifier = Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.Center,
      ) {
        CircularProgressIndicator()
      }
    }
    user == null -> {
      AuthScreen(
        onAuthSuccess = {
          currentUser = Firebase.auth.currentUser
        },
      )
    }
    else -> {
      val uid = user.uid
      val userEmail = user.email.orEmpty()
      key(uid, userEmail) {
        val viewModel: FinanceViewModel = viewModel(
          key = "$uid:$userEmail",
          factory = viewModelFactory {
            initializer {
              val app = checkNotNull(this[APPLICATION_KEY]) {
                "APPLICATION_KEY missing from CreationExtras"
              }
              val databaseId = app.getString(R.string.firestore_database_id)
              val db = FirebaseFirestore.getInstance(databaseId)
              FinanceViewModel(
                repository = FinanceRepository(db),
                currentUserId = uid,
                currentUserEmail = userEmail,
                backupStore = MonthBackupStore(app.applicationContext),
              )
            }
          },
        )

        FinanzasDashboardScreen(
          userUid = uid,
          userEmail = userEmail,
          viewModel = viewModel,
          onSignOut = {
            signOut(credentialManager = credentialManager, scope = scope)
          },
        )
      }
    }
  }
}

@Composable
private fun FinanzasDashboardScreen(
  userUid: String,
  userEmail: String,
  viewModel: FinanceViewModel,
  onSignOut: () -> Unit,
) {
  val controls by viewModel.controls.collectAsStateWithLifecycle()
  val householdsState by viewModel.householdsState.collectAsStateWithLifecycle()
  val activeHousehold by viewModel.activeHousehold.collectAsStateWithLifecycle()
  val categoriesState by viewModel.categoriesState.collectAsStateWithLifecycle()
  val configuredPayDays by viewModel.configuredPayDays.collectAsStateWithLifecycle()
  val effectivePayDayTab by viewModel.effectivePayDayTab.collectAsStateWithLifecycle()
  val entriesState by viewModel.entriesState.collectAsStateWithLifecycle()
  val templatesState by viewModel.templatesState.collectAsStateWithLifecycle()
  val monthEntries by viewModel.monthEntries.collectAsStateWithLifecycle()
  val activeChecklistEntries by viewModel.activeChecklistEntries.collectAsStateWithLifecycle()
  val checklistMetrics by viewModel.checklistMetrics.collectAsStateWithLifecycle()
  val monthMetrics by viewModel.monthMetrics.collectAsStateWithLifecycle()
  val canRestoreCurrentMonth by viewModel.canRestoreCurrentMonth.collectAsStateWithLifecycle()
  val chartMetrics by viewModel.chartMetrics.collectAsStateWithLifecycle()
  val categoryBreakdown by viewModel.categoryBreakdown.collectAsStateWithLifecycle()
  val annualSummary by viewModel.annualSummary.collectAsStateWithLifecycle()
  val creditComparisons by viewModel.creditComparisons.collectAsStateWithLifecycle()
  val creditsPortfolioSummary by viewModel.creditsPortfolioSummary.collectAsStateWithLifecycle()
  val activePlanComparison by viewModel.activePlanComparison.collectAsStateWithLifecycle()

  val snackbarHostState = remember { SnackbarHostState() }

  LaunchedEffect(controls.snackbarMessage) {
    val msg = controls.snackbarMessage
    if (msg != null) {
      snackbarHostState.showSnackbar(msg)
      viewModel.clearSnackbar()
    }
  }

  BackHandler(enabled = controls.activeSection != AppSection.CHECKLISTS) {
    viewModel.selectSection(AppSection.CHECKLISTS)
  }

  val households = (householdsState as? UiState.Success)?.data.orEmpty()
  val categories = (categoriesState as? UiState.Success)?.data.orEmpty()
  val allEntries = (entriesState as? UiState.Success)?.data.orEmpty()
  val templates = (templatesState as? UiState.Success)?.data.orEmpty()
  val hasActiveTemplates = templates.any { it.active }

  BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
    val useNavigationRail = maxWidth >= 680.dp

    Scaffold(
      modifier = Modifier.fillMaxSize(),
      contentWindowInsets = WindowInsets.navigationBars,
      snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
      floatingActionButton = {
        when (controls.activeSection) {
          AppSection.CHECKLISTS, AppSection.ANALYTICS -> {
            BluePlusFloatingButton(
              contentDescription = "Agregar movimiento",
              testTag = "add_entry_fab",
              onClick = { viewModel.openNewEntryEditor() },
            )
          }
          AppSection.CREDITS -> {
            BluePlusFloatingButton(
              contentDescription = "Agregar crédito",
              testTag = "add_credit_fab",
              onClick = { viewModel.openNewCreditEditor() },
            )
          }
          AppSection.SETTINGS -> Unit
        }
      },
      bottomBar = {
        if (!useNavigationRail) {
          NavigationBar(
            windowInsets = WindowInsets.navigationBars,
          ) {
            AppSection.entries.forEach { section ->
              val selected = controls.activeSection == section
              NavigationBarItem(
                selected = selected,
                onClick = { viewModel.selectSection(section) },
                icon = {
                  Icon(
                    imageVector = when (section) {
                      AppSection.CHECKLISTS -> if (selected) Icons.Rounded.Checklist else Icons.Outlined.Checklist
                      AppSection.CREDITS -> if (selected) Icons.Rounded.CreditCard else Icons.Outlined.CreditCard
                      AppSection.ANALYTICS -> if (selected) Icons.Rounded.BarChart else Icons.Outlined.BarChart
                      AppSection.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
                    },
                    contentDescription = section.label,
                  )
                },
                label = { Text(section.label) },
                modifier = Modifier.testTag("nav_${section.name.lowercase()}"),
              )
            }
          }
        }
      },
    ) { innerPadding ->
      Row(
        modifier = Modifier
          .fillMaxSize()
          .background(MaterialTheme.colorScheme.background)
          .padding(innerPadding)
          .statusBarsPadding(),
      ) {
        if (useNavigationRail) {
          NavigationRail(
            modifier = Modifier.fillMaxHeight(),
          ) {
            AppSection.entries.forEach { section ->
              val selected = controls.activeSection == section
              NavigationRailItem(
                selected = selected,
                onClick = { viewModel.selectSection(section) },
                icon = {
                  Icon(
                    imageVector = when (section) {
                      AppSection.CHECKLISTS -> if (selected) Icons.Rounded.Checklist else Icons.Outlined.Checklist
                      AppSection.CREDITS -> if (selected) Icons.Rounded.CreditCard else Icons.Outlined.CreditCard
                      AppSection.ANALYTICS -> if (selected) Icons.Rounded.BarChart else Icons.Outlined.BarChart
                      AppSection.SETTINGS -> if (selected) Icons.Rounded.Settings else Icons.Outlined.Settings
                    },
                    contentDescription = section.label,
                  )
                },
                label = { Text(section.label) },
                modifier = Modifier.testTag("rail_${section.name.lowercase()}"),
              )
            }
          }
        }

        Box(
          modifier = Modifier
            .weight(1f)
            .fillMaxHeight(),
          contentAlignment = Alignment.TopCenter,
        ) {
          Column(
            modifier = Modifier
              .fillMaxWidth()
              .widthIn(max = 840.dp)
              .fillMaxHeight(),
          ) {
            InstitutionalTopHeader(
              selectedYear = controls.selectedYear,
              selectedMonth = controls.selectedMonth,
              hasEntriesInMonth = monthEntries.isNotEmpty(),
              canRestoreMonth = canRestoreCurrentMonth,
              onPrevMonth = { viewModel.stepMonth(-1) },
              onNextMonth = { viewModel.stepMonth(1) },
              onSelectMonthYear = { y, m -> viewModel.selectMonthYear(y, m) },
              onOpenTemplates = { viewModel.openTemplatesSheet() },
              onClearMonth = { viewModel.clearCurrentMonth() },
              onRestoreMonth = { viewModel.restoreCurrentMonth() },
              onSignOut = onSignOut,
            )

            when (val state = entriesState) {
              UiState.Loading -> {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f),
                  contentAlignment = Alignment.Center,
                ) {
                  CircularProgressIndicator()
                }
              }
              is UiState.Error -> {
                Box(
                  modifier = Modifier
                    .fillMaxWidth()
                    .weight(1f)
                    .padding(24.dp),
                  contentAlignment = Alignment.Center,
                ) {
                  Text(
                    text = state.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodyLarge,
                  )
                }
              }
              is UiState.Success -> {
                AnimatedContent(
                  targetState = controls.activeSection,
                  modifier = Modifier.weight(1f),
                  label = "main_section_switch",
                ) { section ->
                  when (section) {
                    AppSection.CHECKLISTS -> {
                      ChecklistSection(
                        configuredPayDays = configuredPayDays,
                        selectedPayDay = effectivePayDayTab,
                        onSelectPayDay = viewModel::selectPayDayBucket,
                        entriesInTab = activeChecklistEntries,
                        allEntriesInMonthCount = monthEntries.size,
                        hasActiveTemplates = hasActiveTemplates,
                        selectedYear = controls.selectedYear,
                        selectedMonth = controls.selectedMonth,
                        tabMetrics = checklistMetrics,
                        monthMetrics = monthMetrics,
                        onToggleCompleted = viewModel::toggleCompleted,
                        onEditEntry = viewModel::openEditEntryEditor,
                        onGenerateRecurring = viewModel::generateRecurringForCurrentMonth,
                        onNewEntry = viewModel::openNewEntryEditor,
                      )
                    }
                    AppSection.CREDITS -> {
                      CreditsSection(
                        comparisons = creditComparisons,
                        portfolio = creditsPortfolioSummary,
                        selectedYear = controls.selectedYear,
                        selectedMonth = controls.selectedMonth,
                        isMutating = controls.isMutating,
                        onAddCredit = viewModel::openNewCreditEditor,
                        onEditCredit = { credit -> viewModel.openEditCreditEditor(credit, refreshStatement = false) },
                        onRefreshStatement = { credit -> viewModel.openEditCreditEditor(credit, refreshStatement = true) },
                        onOpenPlan = viewModel::openCreditPlan,
                        onToggleLinkToMonthlyLists = viewModel::toggleCreditLinkToMonthlyLists,
                        onSyncInstallmentToMonth = viewModel::syncCreditInstallmentToCurrentMonth,
                      )
                    }
                    AppSection.ANALYTICS -> {
                      AnalyticsSection(
                        configuredPayDays = configuredPayDays,
                        selectedDayFilter = controls.selectedChartDayFilter,
                        onSelectDayFilter = viewModel::selectChartDayFilter,
                        selectedYear = controls.selectedYear,
                        selectedMonth = controls.selectedMonth,
                        chartMetrics = chartMetrics,
                        categoryBreakdown = categoryBreakdown,
                        annualSummary = annualSummary,
                      )
                    }
                    AppSection.SETTINGS -> {
                      SettingsSection(
                        userUid = userUid,
                        userEmail = userEmail,
                        households = households,
                        activeHousehold = activeHousehold,
                        categories = categories,
                        allEntries = allEntries,
                        monthEntries = monthEntries,
                        selectedYear = controls.selectedYear,
                        selectedMonth = controls.selectedMonth,
                        isMutating = controls.isMutating,
                        onSelectHousehold = viewModel::selectHousehold,
                        onUpdateHouseholdName = viewModel::updateHouseholdName,
                        onAddCollaborator = viewModel::addCollaboratorEmail,
                        onRemoveCollaborator = viewModel::removeCollaboratorEmail,
                        onCreateCategory = viewModel::createCategory,
                        onDeleteCategory = viewModel::deleteCategory,
                        onSavePayDays = viewModel::updatePayDays,
                        onImportCsv = viewModel::importFromCsv,
                        onSignOut = onSignOut,
                      )
                    }
                  }
                }
              }
            }
          }
        }
      }
    }
  }

  if (controls.isEditorOpen) {
    EntryEditorSheet(
      editingEntry = controls.editingEntry,
      categories = categories,
      configuredPayDays = configuredPayDays,
      defaultPayDay = effectivePayDayTab,
      isMutating = controls.isMutating,
      onDismiss = viewModel::closeEditor,
      onSave = viewModel::saveEntry,
      onDelete = viewModel::deleteEntry,
    )
  }

  if (controls.isTemplatesSheetOpen) {
    TemplatesManagementSheet(
      templates = templates,
      monthName = "${monthNameEs(controls.selectedMonth)} ${controls.selectedYear}",
      onDismiss = viewModel::closeTemplatesSheet,
      onToggleActive = viewModel::toggleTemplateActive,
      onDeleteTemplate = viewModel::deleteTemplate,
      onGenerateIntoMonth = viewModel::generateRecurringForCurrentMonth,
    )
  }

  if (controls.isCreditEditorOpen) {
    CreditEditorSheet(
      editingCredit = controls.editingCredit,
      isStatementRefresh = controls.isCreditStatementRefresh,
      defaultYear = controls.selectedYear,
      defaultMonth = controls.selectedMonth,
      isMutating = controls.isMutating,
      onDismiss = viewModel::closeCreditEditor,
      onSave = viewModel::saveCredit,
      onDelete = viewModel::deleteCredit,
    )
  }

  activePlanComparison?.let { planSummary ->
    CreditPlanSheet(
      summary = planSummary,
      isMutating = controls.isMutating,
      onDismiss = viewModel::closeCreditPlan,
      onToggleInstallmentPaid = viewModel::toggleCreditInstallmentPaid,
      onRecordRealExtra = viewModel::recordRealExtraPayment,
    )
  }
}

@Composable
private fun BluePlusFloatingButton(
  contentDescription: String,
  testTag: String,
  onClick: () -> Unit,
) {
  val plusColor = MaterialTheme.colorScheme.primary
  Box(
    contentAlignment = Alignment.Center,
    modifier = Modifier
      .size(54.dp)
      .minimumInteractiveComponentSize()
      .clickable(
        interactionSource = remember { MutableInteractionSource() },
        indication = ripple(bounded = false, radius = 26.dp),
        onClick = onClick,
      )
      .testTag(testTag),
  ) {
    Canvas(
      modifier = Modifier
        .size(34.dp)
        .semantics { this.contentDescription = contentDescription },
    ) {
      val cx = size.width / 2f
      val cy = size.height / 2f
      val stroke = size.minDimension * 0.17f
      val halfArm = size.minDimension * 0.40f
      val shadowOffset = 2f

      drawLine(
        color = Color.Black.copy(alpha = 0.16f),
        start = Offset(cx, cy - halfArm + shadowOffset),
        end = Offset(cx, cy + halfArm + shadowOffset),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = Color.Black.copy(alpha = 0.16f),
        start = Offset(cx - halfArm, cy + shadowOffset),
        end = Offset(cx + halfArm, cy + shadowOffset),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )

      drawLine(
        color = plusColor,
        start = Offset(cx, cy - halfArm),
        end = Offset(cx, cy + halfArm),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )
      drawLine(
        color = plusColor,
        start = Offset(cx - halfArm, cy),
        end = Offset(cx + halfArm, cy),
        strokeWidth = stroke,
        cap = StrokeCap.Round,
      )
    }
  }
}

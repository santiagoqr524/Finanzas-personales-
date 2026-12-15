package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CATEGORY_COLOR_SWATCHES
import com.example.model.CreditAccount
import com.example.model.CustomCategory
import com.example.model.DEFAULT_CATEGORY_SEEDS
import com.example.model.FinanceEntry
import com.example.model.Household
import com.example.model.MAX_CREDIT_INSTALLMENTS
import com.example.model.MovementType
import com.example.model.ParsedCsvImportResult
import com.example.model.RecurringTemplate
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FinanceRepository(
  private val db: FirebaseFirestore,
  private val auth: FirebaseAuth = Firebase.auth,
) {
  constructor(context: Context) : this(
    FirebaseFirestore.getInstance(
      context.applicationContext.getString(R.string.firestore_database_id)
    )
  )

  private fun requireUser(): Pair<String, String> {
    val user = auth.currentUser
      ?: throw IllegalStateException("Debes iniciar sesión con Google primero.")
    val email = user.email?.trim()?.lowercase()
      ?: throw IllegalStateException("La cuenta de Google no tiene un correo verificado.")
    return user.uid to email
  }

  private fun householdsCol() = db.collection("households")
  private fun householdDoc(householdId: String) = householdsCol().document(householdId)
  private fun categoriesCol(householdId: String) = householdDoc(householdId).collection("categories")
  private fun entriesCol(householdId: String) = householdDoc(householdId).collection("entries")
  private fun templatesCol(householdId: String) = householdDoc(householdId).collection("templates")
  private fun creditsCol(householdId: String) = householdDoc(householdId).collection("credits")

  fun observeAccessibleHouseholds(userEmail: String): Flow<List<Household>> = flow {
    val (uid, email) = requireUser()
    val cleanEmail = userEmail.trim().lowercase()
    check(email == cleanEmail) { "La sesión cambió." }
    emitAll(
      householdsCol()
        .whereArrayContains("memberEmails", cleanEmail)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            Household::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedByDescending { it.ownerId == uid }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, "households")
          }
          throw error
        }
    )
  }

  fun observeCategories(householdId: String, userEmail: String): Flow<List<CustomCategory>> = flow {
    val (uid, email) = requireUser()
    val cleanEmail = userEmail.trim().lowercase()
    check(email == cleanEmail) { "La sesión cambió." }
    val path = "households/$householdId/categories"
    emitAll(
      categoriesCol(householdId)
        .whereArrayContains("memberEmails", cleanEmail)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            CustomCategory::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          ).sortedBy { it.name.lowercase() }
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeEntries(householdId: String, userEmail: String): Flow<List<FinanceEntry>> = flow {
    val (uid, email) = requireUser()
    val cleanEmail = userEmail.trim().lowercase()
    check(email == cleanEmail) { "La sesión cambió." }
    val path = "households/$householdId/entries"
    emitAll(
      entriesCol(householdId)
        .whereArrayContains("memberEmails", cleanEmail)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            FinanceEntry::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeTemplates(householdId: String, userEmail: String): Flow<List<RecurringTemplate>> = flow {
    val (uid, email) = requireUser()
    val cleanEmail = userEmail.trim().lowercase()
    check(email == cleanEmail) { "La sesión cambió." }
    val path = "households/$householdId/templates"
    emitAll(
      templatesCol(householdId)
        .whereArrayContains("memberEmails", cleanEmail)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            RecurringTemplate::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  fun observeCredits(householdId: String, userEmail: String): Flow<List<CreditAccount>> = flow {
    val (uid, email) = requireUser()
    val cleanEmail = userEmail.trim().lowercase()
    check(email == cleanEmail) { "La sesión cambió." }
    val path = "households/$householdId/credits"
    emitAll(
      creditsCol(householdId)
        .whereArrayContains("memberEmails", cleanEmail)
        .snapshots()
        .map { snap ->
          snap.toObjects(
            CreditAccount::class.java,
            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE,
          )
        }
        .catch { error ->
          val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
          if (firestoreError == null && error is CancellationException) throw error
          val exceptionToLog = firestoreError ?: (error as? Exception)
          if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, OperationType.LIST, path)
          }
          throw error
        }
    )
  }

  suspend fun ensurePersonalHouseholdAndDefaults(year: Int, month: Int): Result<String> {
    return try {
      val (uid, email) = requireUser()
      val hhRef = householdDoc(uid)
      val snap = hhRef.get().await()

      if (!snap.exists()) {
        // Step 1: Create personal household doc first so subcollection security rules can evaluate get(household)
        hhRef.set(
          mapOf(
            "ownerId" to uid,
            "ownerEmail" to email,
            "name" to "Mi Nido Financiero",
            "memberUids" to listOf(uid),
            "memberEmails" to listOf(email),
            "payDaysCount" to 2L,
            "payDays" to listOf(1L, 15L),
            "initialized" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()

        // Step 2: Seed default categories + initial starter movements
        val batch = db.batch()
        val categoryIds = mutableMapOf<String, String>()
        DEFAULT_CATEGORY_SEEDS.forEach { seed ->
          val catRef = categoriesCol(uid).document()
          categoryIds[seed.name] = catRef.id
          batch.set(
            catRef,
            mapOf(
              "householdId" to uid,
              "memberEmails" to listOf(email),
              "name" to seed.name,
              "colorHex" to seed.colorHex,
              "type" to seed.type.name,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }

        val starters = listOf(
          Triple("Ingreso Quincena 1", 3_400_000L, Triple(MovementType.INGRESO, "Ingresos", 1L)),
          Triple("Arriendo / Vivienda", 1_450_000L, Triple(MovementType.GASTO, "Casa", 1L)),
          Triple("Mercado Principal", 650_000L, Triple(MovementType.GASTO, "Mercado", 1L)),
          Triple("Fondo de Emergencia", 350_000L, Triple(MovementType.GASTO, "Ahorro", 1L)),
          Triple("Ingreso Quincena 2", 3_400_000L, Triple(MovementType.INGRESO, "Ingresos", 15L)),
          Triple("Tarjeta de Crédito", 590_000L, Triple(MovementType.GASTO, "Crédito", 15L)),
          Triple("Servicios Públicos", 340_000L, Triple(MovementType.GASTO, "Casa", 15L)),
        )

        starters.forEach { (concept, amount, meta) ->
          val (type, catName, payDay) = meta
          val catSeed = DEFAULT_CATEGORY_SEEDS.first { it.name == catName }
          val catId = categoryIds[catName] ?: "default"
          val tplRef = templatesCol(uid).document()
          batch.set(
            tplRef,
            mapOf(
              "householdId" to uid,
              "memberEmails" to listOf(email),
              "concept" to concept,
              "amountCop" to amount,
              "type" to type.name,
              "categoryId" to catId,
              "categoryName" to catSeed.name,
              "categoryColorHex" to catSeed.colorHex,
              "payDay" to payDay,
              "notes" to "",
              "active" to true,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )

          val entryRef = entriesCol(uid).document()
          batch.set(
            entryRef,
            mapOf(
              "householdId" to uid,
              "memberEmails" to listOf(email),
              "createdByUid" to uid,
              "concept" to concept,
              "amountCop" to amount,
              "type" to type.name,
              "categoryId" to catId,
              "categoryName" to catSeed.name,
              "categoryColorHex" to catSeed.colorHex,
              "payDay" to payDay,
              "year" to year.toLong(),
              "month" to month.toLong(),
              "completed" to false,
              "recurring" to true,
              "notes" to "",
              "templateId" to tplRef.id,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }

        batch.commit().await()
      }
      Result.success(uid)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, "households")
      Result.failure(e)
    }
  }

  suspend fun createCategory(
    household: Household,
    name: String,
    colorHex: String,
    type: MovementType,
  ): Result<Unit> {
    val cleanName = name.trim()
    val cleanHex = colorHex.trim().uppercase()
    val path = "households/${household.id}/categories"
    return try {
      requireUser()
      require(cleanName.length in 1..40) { "El nombre debe tener entre 1 y 40 caracteres." }
      require(Regex("^#[0-9A-F]{6}$").matches(cleanHex)) { "Color hexadecimal inválido." }

      val docRef = categoriesCol(household.id).document()
      docRef.set(
        mapOf(
          "householdId" to household.id,
          "memberEmails" to household.memberEmails,
          "name" to cleanName,
          "colorHex" to cleanHex,
          "type" to type.name,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteCategory(householdId: String, categoryId: String): Result<Unit> {
    val path = "households/$householdId/categories/$categoryId"
    return try {
      requireUser()
      require(categoryId.isNotBlank()) { "Categoría inválida." }
      categoriesCol(householdId).document(categoryId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun updatePayDays(
    householdId: String,
    payDaysCount: Int,
    payDays: List<Int>,
  ): Result<Unit> {
    val path = "households/$householdId"
    return try {
      requireUser()
      require(payDaysCount in listOf(1, 2, 4)) { "Elige 1, 2 o 4 días de pago al mes." }
      val distinctDays = payDays.distinct().sorted()
      require(distinctDays.size == payDaysCount) { "Selecciona $payDaysCount días diferentes del mes." }
      require(distinctDays.all { it in 1..31 }) { "Cada día debe estar entre 1 y 31." }

      householdDoc(householdId).update(
        mapOf(
          "payDaysCount" to payDaysCount.toLong(),
          "payDays" to distinctDays.map { it.toLong() },
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateHouseholdName(householdId: String, newName: String): Result<Unit> {
    val clean = newName.trim()
    val path = "households/$householdId"
    return try {
      requireUser()
      require(clean.length in 1..60) { "Nombre inválido." }
      householdDoc(householdId).update(
        mapOf(
          "name" to clean,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun updateCollaborators(
    household: Household,
    updatedEmails: List<String>,
  ): Result<Unit> {
    val path = "households/${household.id}"
    return try {
      val (uid, email) = requireUser()
      check(household.ownerId == uid) { "Solo el propietario puede administrar los correos compartidos." }

      val normalized = (listOf(household.ownerEmail.lowercase()) + updatedEmails.map { it.trim().lowercase() })
        .filter { it.isNotBlank() && it.contains("@") }
        .distinct()
      require(normalized.size in 1..10) { "Puedes compartir con hasta 9 correos adicionales." }

      // Fetch current subcollection docs so historical items also reflect the updated memberEmails
      val catsSnap = categoriesCol(household.id).whereArrayContains("memberEmails", email).get().await()
      val entriesSnap = entriesCol(household.id).whereArrayContains("memberEmails", email).get().await()
      val tplsSnap = templatesCol(household.id).whereArrayContains("memberEmails", email).get().await()
      val creditsSnap = creditsCol(household.id).whereArrayContains("memberEmails", email).get().await()

      val allRefs = buildList {
        catsSnap.documents.forEach { add(it.reference) }
        entriesSnap.documents.forEach { add(it.reference) }
        tplsSnap.documents.forEach { add(it.reference) }
        creditsSnap.documents.forEach { add(it.reference) }
      }

      householdDoc(household.id).update(
        mapOf(
          "memberEmails" to normalized,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()

      allRefs.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { ref ->
          batch.update(
            ref,
            mapOf(
              "memberEmails" to normalized,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()
      }

      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun saveEntry(
    household: Household,
    existingEntry: FinanceEntry?,
    concept: String,
    amountCop: Long,
    type: MovementType,
    category: CustomCategory,
    payDay: Int,
    year: Int,
    month: Int,
    recurring: Boolean,
    notes: String,
    syncTemplate: Boolean,
  ): Result<Unit> {
    val cleanConcept = concept.trim()
    val cleanNotes = notes.trim()
    var targetPath = "households/${household.id}/entries"

    return try {
      val (uid, _) = requireUser()
      require(cleanConcept.length in 1..80) { "El concepto debe tener entre 1 y 80 caracteres." }
      require(amountCop in 1L..100_000_000_000L) { "El monto debe ser mayor a $0." }
      require(payDay in 1..31) { "El día de pago debe estar entre 1 y 31." }
      require(year in 2000..2100 && month in 1..12) { "Período inválido." }
      require(cleanNotes.length <= 300) { "Las notas no pueden superar 300 caracteres." }

      val batch = db.batch()
      var linkedTemplateId = existingEntry?.templateId ?: ""

      if (recurring && linkedTemplateId.isBlank()) {
        val tplRef = templatesCol(household.id).document()
        linkedTemplateId = tplRef.id
        batch.set(
          tplRef,
          mapOf(
            "householdId" to household.id,
            "memberEmails" to household.memberEmails,
            "concept" to cleanConcept,
            "amountCop" to amountCop,
            "type" to type.name,
            "categoryId" to category.id.ifBlank { "custom" },
            "categoryName" to category.name,
            "categoryColorHex" to category.colorHex,
            "payDay" to payDay.toLong(),
            "notes" to cleanNotes,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else if (recurring && syncTemplate && linkedTemplateId.isNotBlank()) {
        val tplRef = templatesCol(household.id).document(linkedTemplateId)
        val tplSnap = tplRef.get().await()
        if (tplSnap.exists()) {
          batch.update(
            tplRef,
            mapOf(
              "concept" to cleanConcept,
              "amountCop" to amountCop,
              "type" to type.name,
              "categoryId" to category.id.ifBlank { "custom" },
              "categoryName" to category.name,
              "categoryColorHex" to category.colorHex,
              "payDay" to payDay.toLong(),
              "notes" to cleanNotes,
              "active" to true,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }

      if (existingEntry == null) {
        val docRef = entriesCol(household.id).document()
        targetPath = docRef.path
        batch.set(
          docRef,
          mapOf(
            "householdId" to household.id,
            "memberEmails" to household.memberEmails,
            "createdByUid" to uid,
            "concept" to cleanConcept,
            "amountCop" to amountCop,
            "type" to type.name,
            "categoryId" to category.id.ifBlank { "custom" },
            "categoryName" to category.name,
            "categoryColorHex" to category.colorHex,
            "payDay" to payDay.toLong(),
            "year" to year.toLong(),
            "month" to month.toLong(),
            "completed" to false,
            "recurring" to recurring,
            "notes" to cleanNotes,
            "templateId" to linkedTemplateId,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else {
        require(existingEntry.id.isNotBlank()) { "ID inválido." }
        val docRef = entriesCol(household.id).document(existingEntry.id)
        targetPath = docRef.path
        batch.update(
          docRef,
          mapOf(
            "concept" to cleanConcept,
            "amountCop" to amountCop,
            "type" to type.name,
            "categoryId" to category.id.ifBlank { "custom" },
            "categoryName" to category.name,
            "categoryColorHex" to category.colorHex,
            "payDay" to payDay.toLong(),
            "recurring" to recurring,
            "notes" to cleanNotes,
            "templateId" to linkedTemplateId,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(
        e,
        if (existingEntry == null) OperationType.CREATE else OperationType.UPDATE,
        targetPath,
      )
      Result.failure(e)
    }
  }

  private fun matchesCreditConcept(entryConcept: String, creditName: String): Boolean {
    val normEntry = entryConcept.trim().lowercase()
    val normCredit = creditName.trim().lowercase()
    if (normCredit.isBlank()) return false
    return normEntry == "cuota: $normCredit" ||
      normEntry == normCredit ||
      (normEntry.startsWith("cuota #") && normEntry.endsWith(": $normCredit"))
  }

  suspend fun toggleEntryCompleted(
    householdId: String,
    entry: FinanceEntry,
    completed: Boolean,
    credits: List<CreditAccount>,
  ): Result<Pair<String, Int>?> {
    val path = "households/$householdId/entries/${entry.id}"
    return try {
      requireUser()
      require(entry.id.isNotBlank()) { "ID inválido." }

      var matchedCredit: CreditAccount? = null
      var targetInstallment = 0

      if (entry.creditId.isNotBlank() && entry.creditInstallmentNumber > 0L) {
        val candidate = credits.firstOrNull { it.id == entry.creditId && it.linkToMonthlyLists }
        if (candidate != null) {
          matchedCredit = candidate
          targetInstallment = entry.creditInstallmentNumber.toInt()
        }
      } else {
        val candidate = credits.firstOrNull { it.linkToMonthlyLists && matchesCreditConcept(entry.concept, it.name) }
        if (candidate != null) {
          matchedCredit = candidate
          val rows = com.example.model.simulateCreditSchedule(candidate, includeExtras = true).rows
          val matchingMonthRow = rows.firstOrNull {
            it.dueYear == entry.year.toInt() && it.dueMonth == entry.month.toInt()
          }
          targetInstallment = matchingMonthRow?.installmentNumber
            ?: if (completed) {
              rows.firstOrNull { !it.paid }?.installmentNumber ?: 0
            } else {
              rows.lastOrNull { it.paid }?.installmentNumber ?: 0
            }
        }
      }

      val batch = db.batch()
      val entryUpdates = mutableMapOf<String, Any>(
        "completed" to completed,
        "updatedAt" to FieldValue.serverTimestamp(),
      )
      if (matchedCredit != null && targetInstallment in 1..MAX_CREDIT_INSTALLMENTS && entry.creditId.isBlank()) {
        entryUpdates["creditId"] = matchedCredit.id
        entryUpdates["creditInstallmentNumber"] = targetInstallment.toLong()
      }
      batch.update(entriesCol(householdId).document(entry.id), entryUpdates)

      var syncedResult: Pair<String, Int>? = null
      if (matchedCredit != null && targetInstallment in 1..MAX_CREDIT_INSTALLMENTS) {
        val nextPaid = matchedCredit.paidInstallments.toMutableMap()
        if (completed) {
          nextPaid[targetInstallment.toString()] = true
        } else {
          nextPaid.remove(targetInstallment.toString())
        }
        batch.update(
          creditsCol(householdId).document(matchedCredit.id),
          mapOf(
            "paidInstallments" to nextPaid,
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        syncedResult = matchedCredit.name to targetInstallment
      }

      batch.commit().await()
      Result.success(syncedResult)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteEntry(householdId: String, entryId: String): Result<Unit> {
    val path = "households/$householdId/entries/$entryId"
    return try {
      requireUser()
      require(entryId.isNotBlank()) { "ID inválido." }
      entriesCol(householdId).document(entryId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun generateRecurringForMonth(
    household: Household,
    year: Int,
    month: Int,
    templates: List<RecurringTemplate>,
    existingEntriesInMonth: List<FinanceEntry>,
  ): Result<Int> {
    val path = "households/${household.id}/entries"
    return try {
      val (uid, _) = requireUser()
      val existingTemplateIds = existingEntriesInMonth.mapNotNull {
        it.templateId.takeIf(String::isNotBlank)
      }.toSet()
      val existingKeys = existingEntriesInMonth.map {
        "${it.concept.lowercase()}|${it.payDay}"
      }.toSet()

      val toCreate = templates.filter { tpl ->
        tpl.active &&
          tpl.id !in existingTemplateIds &&
          "${tpl.concept.lowercase()}|${tpl.payDay}" !in existingKeys
      }

      if (toCreate.isEmpty()) return Result.success(0)

      toCreate.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { tpl ->
          val docRef = entriesCol(household.id).document()
          batch.set(
            docRef,
            mapOf(
              "householdId" to household.id,
              "memberEmails" to household.memberEmails,
              "createdByUid" to uid,
              "concept" to tpl.concept,
              "amountCop" to tpl.amountCop,
              "type" to tpl.type,
              "categoryId" to tpl.categoryId,
              "categoryName" to tpl.categoryName,
              "categoryColorHex" to tpl.categoryColorHex,
              "payDay" to tpl.payDay,
              "year" to year.toLong(),
              "month" to month.toLong(),
              "completed" to false,
              "recurring" to true,
              "notes" to tpl.notes,
              "templateId" to tpl.id,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
        batch.commit().await()
      }

      Result.success(toCreate.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun clearEntriesForMonth(
    householdId: String,
    entriesInMonth: List<FinanceEntry>,
  ): Result<Unit> {
    val path = "households/$householdId/entries"
    return try {
      requireUser()
      entriesInMonth.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { entry ->
          if (entry.id.isNotBlank()) {
            batch.delete(entriesCol(householdId).document(entry.id))
          }
        }
        batch.commit().await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun restoreEntriesForMonth(
    household: Household,
    entriesToRestore: List<FinanceEntry>,
  ): Result<Int> {
    val path = "households/${household.id}/entries"
    return try {
      val (uid, _) = requireUser()
      if (entriesToRestore.isEmpty()) return Result.success(0)
      entriesToRestore.chunked(350).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { entry ->
          val docRef = entriesCol(household.id).document()
            val entryMap = mutableMapOf<String, Any>(
              "householdId" to household.id,
              "memberEmails" to household.memberEmails,
              "createdByUid" to uid,
              "concept" to entry.concept,
              "amountCop" to entry.amountCop.coerceAtLeast(1L),
              "type" to entry.type.ifBlank { MovementType.GASTO.name },
              "categoryId" to entry.categoryId.ifBlank { "custom" },
              "categoryName" to entry.categoryName.ifBlank { "Casa" },
              "categoryColorHex" to entry.categoryColorHex.ifBlank { "#F28C28" },
              "payDay" to entry.payDay.coerceIn(1L, 31L),
              "year" to entry.year,
              "month" to entry.month.coerceIn(1L, 12L),
              "completed" to entry.completed,
              "recurring" to entry.recurring,
              "notes" to entry.notes,
              "templateId" to entry.templateId,
              "createdAt" to FieldValue.serverTimestamp(),
              "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (entry.creditId.isNotBlank()) {
              entryMap["creditId"] = entry.creditId
              entryMap["creditInstallmentNumber"] = entry.creditInstallmentNumber.coerceIn(0L, MAX_CREDIT_INSTALLMENTS.toLong())
            }
            batch.set(docRef, entryMap)
        }
        batch.commit().await()
      }
      Result.success(entriesToRestore.size)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleTemplateActive(
    householdId: String,
    templateId: String,
    active: Boolean,
  ): Result<Unit> {
    val path = "households/$householdId/templates/$templateId"
    return try {
      requireUser()
      templatesCol(householdId).document(templateId).update(
        mapOf("active" to active, "updatedAt" to FieldValue.serverTimestamp())
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun deleteTemplate(householdId: String, templateId: String): Result<Unit> {
    val path = "households/$householdId/templates/$templateId"
    return try {
      requireUser()
      templatesCol(householdId).document(templateId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun saveCredit(
    household: Household,
    existingCredit: CreditAccount?,
    name: String,
    principalBalanceCop: Long,
    originalPrincipalCop: Long,
    eaRatePercent: Double,
    totalInstallmentCop: Long,
    insuranceCop: Long,
    knownTermInstallments: Int = 0,
    nextDueYear: Int,
    nextDueMonth: Int,
    nextDueDay: Int,
    simExtraSingleCop: Long,
    simExtraSingleInstallment: Int,
    simExtraMonthlyCop: Long,
    linkToMonthlyLists: Boolean,
    notes: String,
    clearRealExtraPayments: Boolean = false,
  ): Result<Unit> {
    val cleanName = name.trim()
    val cleanNotes = notes.trim()
    var targetPath = "households/${household.id}/credits"

    return try {
      val (uid, _) = requireUser()
      require(cleanName.length in 1..80) { "El nombre debe tener entre 1 y 80 caracteres." }
      require(principalBalanceCop in 0L..100_000_000_000L) { "Saldo de capital inválido." }
      val safeOriginal = originalPrincipalCop.coerceAtLeast(principalBalanceCop).coerceAtLeast(1L)
      require(safeOriginal in 1L..100_000_000_000L) { "Monto original inválido." }
      require(eaRatePercent in 0.0..200.0) { "La tasa EA debe estar entre 0% y 200%." }
      require(totalInstallmentCop in 1L..100_000_000_000L) { "La cuota total debe ser mayor a $0." }
      require(insuranceCop in 0L..100_000_000_000L) { "Valor de seguros inválido." }
      require(knownTermInstallments in 0..MAX_CREDIT_INSTALLMENTS) {
        "El plazo indicado debe estar entre 0 y $MAX_CREDIT_INSTALLMENTS cuotas."
      }
      require(nextDueYear in 2000..2100 && nextDueMonth in 1..12 && nextDueDay in 1..31) {
        "Fecha de próxima cuota inválida."
      }
      require(simExtraSingleCop in 0L..100_000_000_000L) { "Abono extra único inválido." }
      require(simExtraSingleInstallment in 1..MAX_CREDIT_INSTALLMENTS) {
        "La cuota de aplicación debe estar entre 1 y $MAX_CREDIT_INSTALLMENTS."
      }
      require(simExtraMonthlyCop in 0L..100_000_000_000L) { "Abono extra mensual inválido." }
      require(cleanNotes.length <= 300) { "Las notas no pueden superar 300 caracteres." }

      if (existingCredit == null) {
        val docRef = creditsCol(household.id).document()
        targetPath = docRef.path
        docRef.set(
          mapOf(
            "householdId" to household.id,
            "memberEmails" to household.memberEmails,
            "createdByUid" to uid,
            "name" to cleanName,
            "principalBalanceCop" to principalBalanceCop,
            "originalPrincipalCop" to safeOriginal,
            "eaRatePercent" to eaRatePercent,
            "totalInstallmentCop" to totalInstallmentCop,
            "insuranceCop" to insuranceCop,
            "knownTermInstallments" to knownTermInstallments.toLong(),
            "nextDueYear" to nextDueYear.toLong(),
            "nextDueMonth" to nextDueMonth.toLong(),
            "nextDueDay" to nextDueDay.toLong(),
            "simExtraSingleCop" to simExtraSingleCop,
            "simExtraSingleInstallment" to simExtraSingleInstallment.toLong(),
            "simExtraMonthlyCop" to simExtraMonthlyCop,
            "realExtraPayments" to emptyMap<String, Long>(),
            "paidInstallments" to emptyMap<String, Boolean>(),
            "linkToMonthlyLists" to linkToMonthlyLists,
            "notes" to cleanNotes,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      } else {
        require(existingCredit.id.isNotBlank()) { "Crédito inválido." }
        val docRef = creditsCol(household.id).document(existingCredit.id)
        targetPath = docRef.path
        val updatedRealExtras = if (clearRealExtraPayments) emptyMap() else existingCredit.realExtraPayments
        val updatedPaidInstallments = if (clearRealExtraPayments) emptyMap() else existingCredit.paidInstallments
        docRef.update(
          mapOf(
            "name" to cleanName,
            "principalBalanceCop" to principalBalanceCop,
            "originalPrincipalCop" to safeOriginal,
            "eaRatePercent" to eaRatePercent,
            "totalInstallmentCop" to totalInstallmentCop,
            "insuranceCop" to insuranceCop,
            "knownTermInstallments" to knownTermInstallments.toLong(),
            "nextDueYear" to nextDueYear.toLong(),
            "nextDueMonth" to nextDueMonth.toLong(),
            "nextDueDay" to nextDueDay.toLong(),
            "simExtraSingleCop" to simExtraSingleCop,
            "simExtraSingleInstallment" to simExtraSingleInstallment.toLong(),
            "simExtraMonthlyCop" to simExtraMonthlyCop,
            "realExtraPayments" to updatedRealExtras,
            "paidInstallments" to updatedPaidInstallments,
            "linkToMonthlyLists" to linkToMonthlyLists,
            "notes" to cleanNotes,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        ).await()
      }
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(
        e,
        if (existingCredit == null) OperationType.CREATE else OperationType.UPDATE,
        targetPath,
      )
      Result.failure(e)
    }
  }

  suspend fun deleteCredit(householdId: String, creditId: String): Result<Unit> {
    val path = "households/$householdId/credits/$creditId"
    return try {
      requireUser()
      require(creditId.isNotBlank()) { "Crédito inválido." }
      creditsCol(householdId).document(creditId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleCreditLinkToMonthlyLists(
    householdId: String,
    creditId: String,
    enabled: Boolean,
  ): Result<Unit> {
    val path = "households/$householdId/credits/$creditId"
    return try {
      requireUser()
      require(creditId.isNotBlank()) { "Crédito inválido." }
      creditsCol(householdId).document(creditId).update(
        mapOf(
          "linkToMonthlyLists" to enabled,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleCreditInstallmentPaid(
    householdId: String,
    credit: CreditAccount,
    installmentNumber: Int,
    paid: Boolean,
  ): Result<Unit> {
    val path = "households/$householdId/credits/${credit.id}"
    return try {
      requireUser()
      require(credit.id.isNotBlank()) { "Crédito inválido." }
      require(installmentNumber in 1..MAX_CREDIT_INSTALLMENTS) { "Número de cuota inválido." }
      val nextMap = credit.paidInstallments.toMutableMap()
      if (paid) {
        nextMap[installmentNumber.toString()] = true
      } else {
        nextMap.remove(installmentNumber.toString())
      }
      creditsCol(householdId).document(credit.id).update(
        mapOf(
          "paidInstallments" to nextMap,
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      ).await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun recordRealExtraPayment(
    household: Household,
    credit: CreditAccount,
    installmentNumber: Int,
    amountCop: Long,
    targetYear: Int,
    targetMonth: Int,
    categories: List<CustomCategory>,
  ): Result<Boolean> {
    val path = "households/${household.id}/credits/${credit.id}"
    return try {
      val (uid, _) = requireUser()
      require(credit.id.isNotBlank()) { "Crédito inválido." }
      require(installmentNumber in 1..MAX_CREDIT_INSTALLMENTS) { "Número de cuota inválido." }
      require(amountCop in 0L..100_000_000_000L) { "Monto inválido." }

      val nextMap = credit.realExtraPayments.toMutableMap()
      if (amountCop == 0L) {
        nextMap.remove(installmentNumber.toString())
      } else {
        nextMap[installmentNumber.toString()] = amountCop
      }

      val batch = db.batch()
      batch.update(
        creditsCol(household.id).document(credit.id),
        mapOf(
          "realExtraPayments" to nextMap,
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      var createdMonthlyEntry = false
      if (credit.linkToMonthlyLists && amountCop > 0L) {
        val abonoCat = categories.firstOrNull {
          it.movementTypeEnum == MovementType.GASTO &&
            it.name.contains("abono", ignoreCase = true)
        } ?: CustomCategory(
          id = "abonos_capital",
          name = "Abonos a Capital",
          colorHex = "#8B5A2B",
          type = MovementType.GASTO.name,
        )
        val entryRef = entriesCol(household.id).document()
        val concept = "Abono a capital: ${credit.name} (Cuota #$installmentNumber)".take(80)
        batch.set(
          entryRef,
          mapOf(
            "householdId" to household.id,
            "memberEmails" to household.memberEmails,
            "createdByUid" to uid,
            "concept" to concept,
            "amountCop" to amountCop,
            "type" to MovementType.GASTO.name,
            "categoryId" to abonoCat.id.ifBlank { "abonos_capital" },
            "categoryName" to abonoCat.name,
            "categoryColorHex" to abonoCat.colorHex,
            "payDay" to credit.nextDueDay.coerceIn(1L, 31L),
            "year" to targetYear.toLong(),
            "month" to targetMonth.toLong(),
            "completed" to true,
            "recurring" to false,
            "notes" to "Registrado desde Créditos (Columna N)",
            "templateId" to "",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
        createdMonthlyEntry = true
      }

      batch.commit().await()
      Result.success(createdMonthlyEntry)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, path)
      Result.failure(e)
    }
  }

  suspend fun syncCreditInstallmentToMonth(
    household: Household,
    credit: CreditAccount,
    year: Int,
    month: Int,
    categories: List<CustomCategory>,
    existingMonthEntries: List<FinanceEntry>,
  ): Result<Int> {
    val path = "households/${household.id}/entries"
    return try {
      val (uid, _) = requireUser()
      val schedule = com.example.model.simulateCreditSchedule(credit, includeExtras = true)
      val targetRow = schedule.rows.firstOrNull { it.dueYear == year && it.dueMonth == month && !it.paid }
        ?: schedule.rows.firstOrNull { it.dueYear == year && it.dueMonth == month }
        ?: schedule.rows.firstOrNull { !it.paid }
        ?: schedule.rows.lastOrNull()
      val installmentNumber = targetRow?.installmentNumber ?: 1
      val targetDueDay = (targetRow?.dueDay ?: credit.nextDueDay.toInt()).coerceIn(1, 31)
      val concept = "Cuota #$installmentNumber: ${credit.name}".take(80)
      val legacyConcept = "Cuota: ${credit.name}".take(80)

      val alreadyExists = existingMonthEntries.any {
        (it.creditId == credit.id && it.creditInstallmentNumber == installmentNumber.toLong()) ||
          it.concept.equals(concept, ignoreCase = true) ||
          it.concept.equals(legacyConcept, ignoreCase = true) ||
          (it.concept.equals(credit.name, ignoreCase = true) && it.amountCop == credit.totalInstallmentCop)
      }
      if (alreadyExists) return Result.success(0)

      val creditCat = categories.firstOrNull {
        it.movementTypeEnum == MovementType.GASTO &&
          (it.name.equals("Crédito", ignoreCase = true) || it.name.equals("Credito", ignoreCase = true))
      } ?: CustomCategory(
        id = "credito",
        name = "Crédito",
        colorHex = "#9B72CF",
        type = MovementType.GASTO.name,
      )

      val entryRef = entriesCol(household.id).document()
      entryRef.set(
        mapOf(
          "householdId" to household.id,
          "memberEmails" to household.memberEmails,
          "createdByUid" to uid,
          "concept" to concept,
          "amountCop" to credit.totalInstallmentCop.coerceAtLeast(1L),
          "type" to MovementType.GASTO.name,
          "categoryId" to creditCat.id.ifBlank { "credito" },
          "categoryName" to creditCat.name,
          "categoryColorHex" to creditCat.colorHex,
          "payDay" to targetDueDay.toLong(),
          "year" to year.toLong(),
          "month" to month.toLong(),
          "completed" to false,
          "recurring" to false,
          "notes" to "Cuota #$installmentNumber vinculada desde Créditos",
          "templateId" to "",
          "creditId" to credit.id,
          "creditInstallmentNumber" to installmentNumber.toLong(),
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      ).await()
      Result.success(installmentNumber)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }

  suspend fun importCsvData(
    household: Household,
    parsed: ParsedCsvImportResult,
    existingCategories: List<CustomCategory>,
  ): Result<Pair<Int, Int>> {
    val path = "households/${household.id}/entries"
    return try {
      val (uid, _) = requireUser()
      if (parsed.credits.isNotEmpty()) {
        parsed.credits.chunked(350).forEach { chunk ->
          val batch = db.batch()
          chunk.forEach { cr ->
            val ref = creditsCol(household.id).document()
            batch.set(
              ref,
              mapOf(
                "householdId" to household.id,
                "memberEmails" to household.memberEmails,
                "createdByUid" to uid,
                "name" to cr.name,
                "principalBalanceCop" to cr.principalBalanceCop,
                "originalPrincipalCop" to cr.principalBalanceCop.coerceAtLeast(1L),
                "eaRatePercent" to cr.eaRatePercent,
                "totalInstallmentCop" to cr.totalInstallmentCop,
                "insuranceCop" to cr.insuranceCop,
                "knownTermInstallments" to 0L,
                "nextDueYear" to cr.nextDueYear.toLong(),
                "nextDueMonth" to cr.nextDueMonth.toLong(),
                "nextDueDay" to cr.nextDueDay.toLong(),
                "simExtraSingleCop" to 0L,
                "simExtraSingleInstallment" to 1L,
                "simExtraMonthlyCop" to 0L,
                "realExtraPayments" to emptyMap<String, Long>(),
                "paidInstallments" to emptyMap<String, Boolean>(),
                "linkToMonthlyLists" to cr.linkToMonthlyLists,
                "notes" to "Importado desde CSV",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
              ),
            )
          }
          batch.commit().await()
        }
        return Result.success(0 to parsed.credits.size)
      }

      if (parsed.entries.isEmpty()) return Result.success(0 to 0)

      fun normName(s: String): String =
        java.text.Normalizer.normalize(s.trim().lowercase(), java.text.Normalizer.Form.NFD)
          .replace(Regex("\\p{InCombiningDiacriticalMarks}+"), "")

      val catLookup = existingCategories.associateBy { "${it.type}|${normName(it.name)}" }.toMutableMap()
      val newCategoryWrites = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()
      val pendingOps = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

      parsed.entries.forEach { item ->
        val key = "${item.type.name}|${normName(item.categoryName)}"
        var cat = catLookup[key]
          ?: existingCategories.firstOrNull { normName(it.name) == normName(item.categoryName) }
        if (cat == null) {
          val seedMatch = DEFAULT_CATEGORY_SEEDS.firstOrNull { normName(it.name) == normName(item.categoryName) }
          val colorHex = seedMatch?.colorHex
            ?: if (item.type == MovementType.INGRESO) "#2EA874"
            else CATEGORY_COLOR_SWATCHES[(catLookup.size) % CATEGORY_COLOR_SWATCHES.size]
          val catRef = categoriesCol(household.id).document()
          cat = CustomCategory(
            id = catRef.id,
            householdId = household.id,
            memberEmails = household.memberEmails,
            name = item.categoryName,
            colorHex = colorHex,
            type = item.type.name,
          )
          catLookup[key] = cat
          newCategoryWrites += catRef to mapOf(
            "householdId" to household.id,
            "memberEmails" to household.memberEmails,
            "name" to cat.name,
            "colorHex" to cat.colorHex,
            "type" to cat.type,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        }

        val entryRef = entriesCol(household.id).document()
        pendingOps += entryRef to mapOf(
          "householdId" to household.id,
          "memberEmails" to household.memberEmails,
          "createdByUid" to uid,
          "concept" to item.concept,
          "amountCop" to item.amountCop,
          "type" to item.type.name,
          "categoryId" to cat.id.ifBlank { "custom" },
          "categoryName" to cat.name,
          "categoryColorHex" to cat.colorHex,
          "payDay" to item.payDay.toLong(),
          "year" to item.year.toLong(),
          "month" to item.month.toLong(),
          "completed" to item.completed,
          "recurring" to item.recurring,
          "notes" to item.notes,
          "templateId" to "",
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        )
      }

      (newCategoryWrites + pendingOps).chunked(350).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { (ref, payload) -> batch.set(ref, payload) }
        batch.commit().await()
      }

      Result.success(parsed.entries.size to 0)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.CREATE, path)
      Result.failure(e)
    }
  }
}

package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CustomCategory
import com.example.model.DEFAULT_CATEGORY_SEEDS
import com.example.model.FinanceEntry
import com.example.model.Household
import com.example.model.MovementType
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

      val allRefs = buildList {
        catsSnap.documents.forEach { add(it.reference) }
        entriesSnap.documents.forEach { add(it.reference) }
        tplsSnap.documents.forEach { add(it.reference) }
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

  suspend fun toggleEntryCompleted(
    householdId: String,
    entryId: String,
    completed: Boolean,
  ): Result<Unit> {
    val path = "households/$householdId/entries/$entryId"
    return try {
      requireUser()
      require(entryId.isNotBlank()) { "ID inválido." }
      entriesCol(householdId).document(entryId).update(
        mapOf(
          "completed" to completed,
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
}

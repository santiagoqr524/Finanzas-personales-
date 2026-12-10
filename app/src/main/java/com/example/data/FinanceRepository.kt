package com.example.data

import android.content.Context
import com.example.R
import com.example.model.FinanceCategory
import com.example.model.FinanceEntry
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

  private fun requireUserId(): String =
    auth.currentUser?.uid
      ?: throw IllegalStateException("Debes iniciar sesión con Google antes de guardar cambios.")

  private fun entriesCollection(userId: String) =
    db.collection("users").document(userId).collection("entries")

  private fun templatesCollection(userId: String) =
    db.collection("users").document(userId).collection("templates")

  fun observeEntries(userId: String): Flow<List<FinanceEntry>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "La sesión activa cambió; se cancela la consulta." }
    val path = "users/$uid/entries"
    emitAll(
      entriesCollection(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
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

  fun observeTemplates(userId: String): Flow<List<RecurringTemplate>> = flow {
    val uid = requireUserId()
    check(uid == userId) { "La sesión activa cambió; se cancela la consulta." }
    val path = "users/$uid/templates"
    emitAll(
      templatesCollection(uid)
        .snapshots()
        .map { snapshot ->
          snapshot.toObjects(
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

  suspend fun ensureInitialSampleData(userId: String, year: Int, month: Int): Result<Boolean> {
    val userPath = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }

      val userDocRef = db.collection("users").document(uid)
      val userSnap = userDocRef.get().await()
      if (userSnap.exists()) {
        return Result.success(false)
      }

      val batch = db.batch()
      batch.set(
        userDocRef,
        mapOf(
          "userId" to uid,
          "initialized" to true,
          "createdAt" to FieldValue.serverTimestamp(),
          "updatedAt" to FieldValue.serverTimestamp(),
        ),
      )

      val samples = buildSampleSeedItems()
      samples.forEach { sample ->
        val tplRef = templatesCollection(uid).document()
        batch.set(
          tplRef,
          mapOf(
            "userId" to uid,
            "concept" to sample.concept,
            "amountCop" to sample.amountCop,
            "type" to sample.type.name,
            "category" to sample.category.name,
            "payDay" to sample.payDay,
            "notes" to sample.notes,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )

        val entryRef = entriesCollection(uid).document()
        batch.set(
          entryRef,
          mapOf(
            "userId" to uid,
            "concept" to sample.concept,
            "amountCop" to sample.amountCop,
            "type" to sample.type.name,
            "category" to sample.category.name,
            "payDay" to sample.payDay,
            "year" to year.toLong(),
            "month" to month.toLong(),
            "completed" to sample.completedInitially,
            "recurring" to true,
            "notes" to sample.notes,
            "templateId" to tplRef.id,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }

      batch.commit().await()
      Result.success(true)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, userPath)
      Result.failure(e)
    }
  }

  suspend fun saveEntry(
    userId: String,
    existingEntry: FinanceEntry?,
    concept: String,
    amountCop: Long,
    type: MovementType,
    category: FinanceCategory,
    payDay: Long,
    year: Int,
    month: Int,
    recurring: Boolean,
    notes: String,
    syncTemplate: Boolean = true,
  ): Result<Unit> {
    val cleanConcept = concept.trim()
    val cleanNotes = notes.trim()
    val effectiveCategory = if (type == MovementType.INGRESO) FinanceCategory.INGRESOS else category
    var targetPath = "users/$userId/entries"

    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }
      require(cleanConcept.length in 1..80) { "El concepto debe tener entre 1 y 80 caracteres." }
      require(amountCop in 1L..100_000_000_000L) { "El monto debe ser mayor a $0." }
      require(payDay in listOf(1L, 15L, 30L)) { "El día de pago debe ser 1, 15 o 30." }
      require(year in 2000..2100 && month in 1..12) { "Período inválido." }
      require(cleanNotes.length <= 300) { "Las notas no pueden superar 300 caracteres." }

      val batch = db.batch()
      var linkedTemplateId = existingEntry?.templateId ?: ""

      if (recurring && linkedTemplateId.isBlank()) {
        val tplRef = templatesCollection(uid).document()
        linkedTemplateId = tplRef.id
        batch.set(
          tplRef,
          mapOf(
            "userId" to uid,
            "concept" to cleanConcept,
            "amountCop" to amountCop,
            "type" to type.name,
            "category" to effectiveCategory.name,
            "payDay" to payDay,
            "notes" to cleanNotes,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      } else if (recurring && syncTemplate && linkedTemplateId.isNotBlank()) {
        val tplRef = templatesCollection(uid).document(linkedTemplateId)
        val tplSnap = tplRef.get().await()
        if (tplSnap.exists()) {
          batch.update(
            tplRef,
            mapOf(
              "concept" to cleanConcept,
              "amountCop" to amountCop,
              "type" to type.name,
              "category" to effectiveCategory.name,
              "payDay" to payDay,
              "notes" to cleanNotes,
              "active" to true,
              "updatedAt" to FieldValue.serverTimestamp(),
            ),
          )
        }
      }

      if (existingEntry == null) {
        val docRef = entriesCollection(uid).document()
        targetPath = docRef.path
        batch.set(
          docRef,
          mapOf(
            "userId" to uid,
            "concept" to cleanConcept,
            "amountCop" to amountCop,
            "type" to type.name,
            "category" to effectiveCategory.name,
            "payDay" to payDay,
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
        require(existingEntry.id.isNotBlank()) { "Identificador del movimiento vacío." }
        val docRef = entriesCollection(uid).document(existingEntry.id)
        targetPath = docRef.path
        batch.update(
          docRef,
          mapOf(
            "concept" to cleanConcept,
            "amountCop" to amountCop,
            "type" to type.name,
            "category" to effectiveCategory.name,
            "payDay" to payDay,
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
    userId: String,
    entryId: String,
    completed: Boolean,
  ): Result<Unit> {
    val docPath = "users/$userId/entries/$entryId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }
      require(entryId.isNotBlank()) { "ID inválido." }
      entriesCollection(uid)
        .document(entryId)
        .update(
          mapOf(
            "completed" to completed,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteEntry(userId: String, entryId: String): Result<Unit> {
    val docPath = "users/$userId/entries/$entryId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }
      require(entryId.isNotBlank()) { "ID inválido." }
      entriesCollection(uid).document(entryId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  suspend fun generateRecurringForMonth(
    userId: String,
    year: Int,
    month: Int,
    templates: List<RecurringTemplate>,
    existingEntriesInMonth: List<FinanceEntry>,
  ): Result<Int> {
    val path = "users/$userId/entries"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }
      require(year in 2000..2100 && month in 1..12) { "Período inválido." }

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

      if (toCreate.isEmpty()) {
        return Result.success(0)
      }

      toCreate.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { tpl ->
          val docRef = entriesCollection(uid).document()
          batch.set(
            docRef,
            mapOf(
              "userId" to uid,
              "concept" to tpl.concept,
              "amountCop" to tpl.amountCop,
              "type" to tpl.type,
              "category" to tpl.category,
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
    userId: String,
    entriesInMonth: List<FinanceEntry>,
  ): Result<Unit> {
    val path = "users/$userId/entries"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }
      entriesInMonth.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { entry ->
          if (entry.id.isNotBlank()) {
            batch.delete(entriesCollection(uid).document(entry.id))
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

  suspend fun clearAllEntriesAndTemplates(
    userId: String,
    entries: List<FinanceEntry>,
    templates: List<RecurringTemplate>,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }

      val refs = buildList {
        entries.filter { it.id.isNotBlank() }.forEach { add(entriesCollection(uid).document(it.id)) }
        templates.filter { it.id.isNotBlank() }.forEach { add(templatesCollection(uid).document(it.id)) }
      }
      refs.chunked(400).forEach { chunk ->
        val batch = db.batch()
        chunk.forEach { batch.delete(it) }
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

  suspend fun reloadSampleTemplateData(
    userId: String,
    year: Int,
    month: Int,
    currentEntries: List<FinanceEntry>,
    currentTemplates: List<RecurringTemplate>,
  ): Result<Unit> {
    val path = "users/$userId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }

      clearAllEntriesAndTemplates(uid, currentEntries, currentTemplates).getOrThrow()

      val batch = db.batch()
      val samples = buildSampleSeedItems()
      samples.forEach { sample ->
        val tplRef = templatesCollection(uid).document()
        batch.set(
          tplRef,
          mapOf(
            "userId" to uid,
            "concept" to sample.concept,
            "amountCop" to sample.amountCop,
            "type" to sample.type.name,
            "category" to sample.category.name,
            "payDay" to sample.payDay,
            "notes" to sample.notes,
            "active" to true,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )

        val entryRef = entriesCollection(uid).document()
        batch.set(
          entryRef,
          mapOf(
            "userId" to uid,
            "concept" to sample.concept,
            "amountCop" to sample.amountCop,
            "type" to sample.type.name,
            "category" to sample.category.name,
            "payDay" to sample.payDay,
            "year" to year.toLong(),
            "month" to month.toLong(),
            "completed" to sample.completedInitially,
            "recurring" to true,
            "notes" to sample.notes,
            "templateId" to tplRef.id,
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp(),
          ),
        )
      }
      batch.commit().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.WRITE, path)
      Result.failure(e)
    }
  }

  suspend fun toggleTemplateActive(
    userId: String,
    templateId: String,
    active: Boolean,
  ): Result<Unit> {
    val docPath = "users/$userId/templates/$templateId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }
      require(templateId.isNotBlank()) { "ID inválido." }
      templatesCollection(uid)
        .document(templateId)
        .update(
          mapOf(
            "active" to active,
            "updatedAt" to FieldValue.serverTimestamp(),
          )
        )
        .await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.UPDATE, docPath)
      Result.failure(e)
    }
  }

  suspend fun deleteTemplate(userId: String, templateId: String): Result<Unit> {
    val docPath = "users/$userId/templates/$templateId"
    return try {
      val uid = requireUserId()
      check(uid == userId) { "La sesión activa cambió." }
      require(templateId.isNotBlank()) { "ID inválido." }
      templatesCollection(uid).document(templateId).delete().await()
      Result.success(Unit)
    } catch (e: CancellationException) {
      throw e
    } catch (e: Exception) {
      handleFirestoreError(e, OperationType.DELETE, docPath)
      Result.failure(e)
    }
  }

  private data class SampleSeedItem(
    val concept: String,
    val amountCop: Long,
    val type: MovementType,
    val category: FinanceCategory,
    val payDay: Long,
    val notes: String,
    val completedInitially: Boolean,
  )

  private fun buildSampleSeedItems(): List<SampleSeedItem> = listOf(
    // Pago Día 1
    SampleSeedItem(
      concept = "Ingreso Quincena 1 (Hogar)",
      amountCop = 3_400_000L,
      type = MovementType.INGRESO,
      category = FinanceCategory.INGRESOS,
      payDay = 1L,
      notes = "Nómina principal inicio de mes",
      completedInitially = true,
    ),
    SampleSeedItem(
      concept = "Arriendo / Cuota Vivienda",
      amountCop = 1_450_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.CASA,
      payDay = 1L,
      notes = "Transferencia fija mensual",
      completedInitially = true,
    ),
    SampleSeedItem(
      concept = "Mercado Principal",
      amountCop = 650_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.MERCADO,
      payDay = 1L,
      notes = "Canasta familiar y despensa",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Fondo de Emergencia",
      amountCop = 350_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.AHORRO,
      payDay = 1L,
      notes = "Cuenta de ahorro programado",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Cuota Crédito Bancario",
      amountCop = 480_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.CREDITO,
      payDay = 1L,
      notes = "Cuota fija mensual",
      completedInitially = false,
    ),

    // Pago Día 15 (includes day 15 and day 30 grouped cleanly in Día 15)
    SampleSeedItem(
      concept = "Ingreso Quincena 2 (Hogar)",
      amountCop = 3_400_000L,
      type = MovementType.INGRESO,
      category = FinanceCategory.INGRESOS,
      payDay = 15L,
      notes = "Nómina segunda quincena",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Tarjeta de Crédito (Variable)",
      amountCop = 590_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.CREDITO,
      payDay = 15L,
      notes = "Ajustar valor según extracto del mes",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Servicios Públicos e Internet",
      amountCop = 340_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.CASA,
      payDay = 15L,
      notes = "Energía, agua, gas y fibra",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Reposición Mercado Fresco",
      amountCop = 280_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.MERCADO,
      payDay = 15L,
      notes = "Frutas, verduras y proteínas",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Abono Extra a Capital",
      amountCop = 400_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.ABONOS_CAPITAL,
      payDay = 30L,
      notes = "Reducción directa de deuda",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Aporte Cartera Inversión",
      amountCop = 450_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.INVERSIONES,
      payDay = 30L,
      notes = "CDT / Fondo indexado familiar",
      completedInitially = false,
    ),
    SampleSeedItem(
      concept = "Gastos Hormiga y Varios",
      amountCop = 180_000L,
      type = MovementType.GASTO,
      category = FinanceCategory.AJUSTE_GASTOS,
      payDay = 30L,
      notes = "Transporte, imprevistos y cafés",
      completedInitially = false,
    ),
  )
}

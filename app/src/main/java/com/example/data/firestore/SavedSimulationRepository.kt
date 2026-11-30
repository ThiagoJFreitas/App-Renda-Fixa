package com.example.data.firestore

import android.content.Context
import com.example.R
import com.example.domain.model.SimulationComparison
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SavedSimulationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário precisa estar autenticado com Google.")
    }

    fun observeSimulations(userId: String): Flow<List<SavedSimulation>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "users/$userId/simulations"
        emitAll(
            db.collection("users")
                .document(userId)
                .collection("simulations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SavedSimulation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun saveSimulation(
        userId: String,
        title: String,
        notes: String?,
        comparison: SimulationComparison
    ): Result<String> {
        var docPath = "users/$userId/simulations"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sessão alterada; escrita bloqueada." }

            val cleanTitle = title.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "Informe um título para a simulação." }
            val cleanNotes = notes?.trim()?.take(300)?.takeIf { it.isNotEmpty() }

            val input = comparison.input
            val docRef = db.collection("users")
                .document(uid)
                .collection("simulations")
                .document()
            docPath = docRef.path

            val rawPayload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to cleanTitle,
                "notes" to cleanNotes,
                "initialAmount" to input.initialAmount.coerceIn(0.0, 1_000_000_000.0),
                "monthlyContribution" to input.monthlyContribution.coerceIn(0.0, 100_000_000.0),
                "termValue" to input.termValue.toLong().coerceIn(1L, 36500L),
                "termUnit" to input.termUnit.name,
                "selicRate" to input.selicRate.coerceIn(0.0, 100.0),
                "cdiRate" to input.cdiRate.coerceIn(0.0, 100.0),
                "ipcaRate" to input.ipcaRate.coerceIn(-20.0, 100.0),
                "trRate" to input.trRate.coerceIn(0.0, 50.0),
                "cdbCdiPercent" to input.cdbCdiPercent.coerceIn(1.0, 500.0),
                "cdbPrefixedRate" to input.cdbPrefixedRate.coerceIn(0.0, 100.0),
                "cdbIpcaSpread" to input.cdbIpcaSpread.coerceIn(0.0, 50.0),
                "lciLcaCdiPercent" to input.lciLcaCdiPercent.coerceIn(1.0, 500.0),
                "criCraIpcaSpread" to input.criCraIpcaSpread.coerceIn(0.0, 50.0),
                "tesouroSelicSpread" to input.tesouroSelicSpread.coerceIn(-5.0, 20.0),
                "tesouroPrefixedRate" to input.tesouroPrefixedRate.coerceIn(0.0, 100.0),
                "tesouroIpcaSpread" to input.tesouroIpcaSpread.coerceIn(0.0, 50.0),
                "fundoDiAdminFee" to input.fundoDiAdminFee.coerceIn(0.0, 15.0),
                "b3CustodyFee" to input.b3CustodyFee.coerceIn(0.0, 5.0),
                "bestAssetName" to comparison.winner.name.take(80).ifBlank { "Renda Fixa" },
                "bestNetAmount" to comparison.winner.netAmount.coerceIn(0.0, 100_000_000_000.0),
                "totalInvested" to comparison.totalInvested.coerceIn(0.0, 100_000_000_000.0),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )

            @Suppress("UNCHECKED_CAST")
            val payload = rawPayload.filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun renameSimulation(
        userId: String,
        simulationId: String,
        newTitle: String,
        newNotes: String?
    ): Result<Unit> {
        val docPath = "users/$userId/simulations/$simulationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sessão alterada; atualização bloqueada." }
            require(simulationId.isNotBlank()) { "ID da simulação inválido." }

            val cleanTitle = newTitle.trim().take(80)
            require(cleanTitle.isNotEmpty()) { "O título não pode ficar vazio." }
            val cleanNotes = newNotes?.trim()?.take(300)

            val updates = mutableMapOf<String, Any?>(
                "title" to cleanTitle,
                "notes" to (cleanNotes ?: ""),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            @Suppress("UNCHECKED_CAST")
            val payload = updates.filterValues { it != null } as Map<String, Any>

            db.collection("users")
                .document(uid)
                .collection("simulations")
                .document(simulationId)
                .update(payload)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteSimulation(userId: String, simulationId: String): Result<Unit> {
        val docPath = "users/$userId/simulations/$simulationId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Sessão alterada; exclusão bloqueada." }
            require(simulationId.isNotBlank()) { "ID da simulação inválido." }

            db.collection("users")
                .document(uid)
                .collection("simulations")
                .document(simulationId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }
}

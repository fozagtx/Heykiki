package com.heykiki.data

import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.firestore
import kotlinx.coroutines.tasks.await

/**
 * Task telemetry to Firestore: every agent step logged with which tier ran it
 * (on-device vs cloud). Gives the demo a visible "hybrid ledger" and the
 * judging story a data trail.
 */
object Telemetry {

    suspend fun ensureSignedIn() {
        val auth = Firebase.auth
        if (auth.currentUser == null) {
            runCatching { auth.signInAnonymously().await() }
        }
    }

    fun newRunId(): String = Firebase.firestore.collection("runs").document().id

    /** Never let telemetry block the agent: a missing or slow Firestore must not stall a task. */
    suspend fun logStep(
        runId: String,
        index: Int,
        action: String,
        tier: String,
        detail: String,
        ms: Long,
    ) {
        runCatching {
            kotlinx.coroutines.withTimeout(2500) {
            Firebase.firestore.collection("runs").document(runId)
                .collection("steps").document(index.toString())
                .set(
                    mapOf(
                        "action" to action,
                        "tier" to tier,
                        "detail" to detail.take(300),
                        "ms" to ms,
                        "ts" to System.currentTimeMillis(),
                    ),
                ).await()
            }
        }
    }
}

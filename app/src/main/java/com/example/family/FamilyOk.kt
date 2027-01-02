package com.example.family

import android.content.Context
import android.util.Log
import androidx.work.CoroutineWorker
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.withTimeout

/** What the "I'm fine" button shows, in the app and on its widget. */
data class OkState(
    val hasFamily: Boolean = false,
    /** When the family was last told. */
    val okAt: Long? = null,
    val step: Step = Step.READY
) {
    enum class Step { READY, SENDING, FAILED }
}

/** One tap tells the family that everything is all right. */
object FamilyOk {
    internal const val PREFS = "family_ok"
    private const val WORK = "family_ok"

    /** The server takes one a minute; a second tap by accident changes nothing. */
    internal const val MIN_GAP_MS = 60_000L

    /** After that "I'm fine" is no news any more, and the owner is asked to tap again. */
    internal const val MAX_AGE_MS = 10 * 60_000L

    private val states = MutableStateFlow<OkState?>(null)

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun state(context: Context): OkState = prefs(context).run {
        OkState(
            hasFamily = getBoolean("family", false),
            okAt = getLong("at", -1L).takeIf { it >= 0 },
            step = OkState.Step.entries.firstOrNull { it.name == getString("step", null) } ?: OkState.Step.READY
        )
    }

    fun observe(context: Context): StateFlow<OkState?> {
        if (states.value == null) states.value = state(context)
        return states.asStateFlow()
    }

    @Synchronized
    internal fun change(context: Context, change: (OkState) -> OkState) {
        val before = state(context)
        val after = change(before)
        if (after != before) {
            prefs(context).edit()
                .putBoolean("family", after.hasFamily)
                .putLong("at", after.okAt ?: -1L)
                .putString("step", after.step.name)
                .apply()
            FamilyOkWidget.refresh(context, after)
        }
        states.value = after
    }

    /** What the server knows. */
    fun sync(context: Context, hasFamily: Boolean, okAt: Long?) = change(context) {
        // The list can be older than the answer to the last tap
        val latest = listOfNotNull(okAt, it.okAt.takeIf { _ -> hasFamily }).maxOrNull()
        it.copy(hasFamily = hasFamily, okAt = latest, step = if (latest != it.okAt) OkState.Step.READY else it.step)
    }

    fun forget(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK)
        change(context) { OkState() }
    }

    /** Runs at once, also without a connection: then the button says so instead of waiting for hours. */
    fun send(context: Context, now: Long = System.currentTimeMillis()) {
        val state = state(context)
        if (state.okAt?.let { now - it in 0 until MIN_GAP_MS } == true && state.step != OkState.Step.FAILED) return
        change(context) { it.copy(step = OkState.Step.SENDING) }
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<FamilyOkWorker>().setInputData(workDataOf(FamilyOkWorker.TAPPED_AT to now)).build()
        )
    }
}

class FamilyOkWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val context = applicationContext
        // Whatever goes wrong, the button must not go on saying that it is being sent
        val told = try {
            val uid = Firebase.auth.currentUser?.uid
            when {
                uid == null -> kotlin.Result.success(null)
                // The phone was switched off in between
                System.currentTimeMillis() - inputData.getLong(TAPPED_AT, 0L) > FamilyOk.MAX_AGE_MS ->
                    kotlin.Result.failure(IllegalStateException("Too old"))
                else -> {
                    val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
                    withTimeout(TIMEOUT_MS) { FamilyRepository(db).sayOk(uid) }
                }
            }
        } catch (e: TimeoutCancellationException) {
            kotlin.Result.failure(e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            kotlin.Result.failure(e)
        }
        told.onSuccess { at ->
            FamilyOk.change(context) { OkState(hasFamily = at != null, okAt = at) }
        }.onFailure { error ->
            Log.w("FamilyOk", "The family was not told", error)
            FamilyOk.change(context) { it.copy(step = OkState.Step.FAILED) }
        }
        return Result.success()
    }

    internal companion object {
        const val TAPPED_AT = "tappedAt"
        const val TIMEOUT_MS = 20_000L
    }
}

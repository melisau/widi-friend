package com.example.visits

import android.content.Context
import android.os.SystemClock
import android.util.Log
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.R
import com.example.data.OwnHome
import com.example.data.PetRepository
import com.example.model.PetInteraction
import com.example.notifications.VisitNotificationHelper
import com.example.weather.LocalWeather
import com.example.widget.PawsyWidgetState
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit

/** Looks for new visits while the app is closed and brings them to the widget. */
class VisitCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val userId = Firebase.auth.currentUser?.uid
        if (userId == null) {
            // Signed out: nothing to look for until somebody opens the app and signs in.
            VisitChecks.stop(applicationContext)
            return Result.success()
        }
        LocalWeather.refreshIfDue(applicationContext)
        return try {
            val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
            val repository = PetRepository(db)
            val unseen = withTimeout(TIMEOUT_MS) { repository.unseenVisits(userId) }
            VisitInbox.newest(applicationContext, userId, unseen, System.currentTimeMillis())?.let(::announce)
            // Friends see the night, the morning and the weather change too
            withTimeout(TIMEOUT_MS) {
                OwnHome.shareIfChanged(applicationContext, userId) { repository.shareHome(userId, it) }
            }
            Result.success()
        } catch (e: TimeoutCancellationException) {
            Result.success() // the next check comes soon enough
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w("VisitCheck", "Could not look for visits", e)
            Result.success()
        }
    }

    /** The visit stays unseen on the server, so the app plays it when it is opened. */
    private fun announce(visit: PetInteraction) {
        if (!VisitInbox.claim(applicationContext, visit)) return
        PawsyWidgetState.saveVisit(applicationContext, visit, PawsyWidgetState.home(applicationContext))
        VisitNotificationHelper.showVisitNotification(applicationContext, visit)
    }

    private companion object {
        const val TIMEOUT_MS = 45_000L
    }
}

object VisitChecks {
    private const val REGULAR = "visit_check"
    private const val NOW = "visit_check_now"
    private const val MIN_GAP_MS = 20_000L
    private var lastRequest = -MIN_GAP_MS

    private val online = Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

    /**
     * Without an account nothing may be scheduled: an empty work queue switches a component of the
     * app off, Android then updates the widget, and the widget would schedule again, without an end.
     */
    private fun signedIn(): Boolean = try {
        Firebase.auth.currentUser != null
    } catch (e: IllegalStateException) {
        false // no Firebase configuration in this build
    }

    /** For the widget: goes on after an update of the app that nobody has opened yet. */
    fun startIfSignedIn(context: Context) {
        if (signedIn()) start(context)
    }

    /** Every quarter of an hour, the shortest period that Android allows. Survives a restart of the phone. */
    fun start(context: Context) {
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            REGULAR,
            ExistingPeriodicWorkPolicy.KEEP,
            PeriodicWorkRequestBuilder<VisitCheckWorker>(15, TimeUnit.MINUTES).setConstraints(online).build()
        )
    }

    /** After a tap on the widget. Several quick taps look only once. */
    @Synchronized
    fun checkNow(context: Context) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastRequest < MIN_GAP_MS || !signedIn()) return
        lastRequest = now
        WorkManager.getInstance(context).enqueueUniqueWork(
            NOW,
            ExistingWorkPolicy.KEEP,
            OneTimeWorkRequestBuilder<VisitCheckWorker>().setConstraints(online).build()
        )
    }

    fun stop(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(REGULAR)
    }
}

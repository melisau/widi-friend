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
import com.example.data.DaysTogether
import com.example.data.LovedOnes
import com.example.data.OwnHome
import com.example.data.PetRepository
import com.example.family.FamilyInbox
import com.example.family.FamilyRepository
import com.example.weather.LocalWeather
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.withTimeout
import java.util.concurrent.TimeUnit

/** Looks for new visits and friend requests while the app is closed. */
class VisitCheckWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val userId = Firebase.auth.currentUser?.uid
        if (userId == null) {
            // Signed out: nothing to look for until somebody opens the app and signs in.
            VisitChecks.stop(applicationContext)
            LovedOnes.keepOnlyFor(applicationContext, null)
            return Result.success()
        }
        LocalWeather.refreshIfDue(applicationContext)
        return try {
            val db = FirebaseFirestore.getInstance(applicationContext.getString(R.string.firestore_database_id))
            val repository = PetRepository(db)
            val unseen = withTimeout(TIMEOUT_MS) { repository.unseenVisits(userId) }
            VisitInbox.announceNewest(applicationContext, userId, unseen)
            val requests = withTimeout(TIMEOUT_MS) { repository.friendRequests(userId) }
            RequestInbox.announce(applicationContext, userId, requests)
            // Friends see the night, the morning and the weather change too
            withTimeout(TIMEOUT_MS) {
                OwnHome.shareIfChanged(applicationContext, userId) { repository.shareHome(userId, it) }
            }
            withTimeout(TIMEOUT_MS) { FamilyInbox.check(applicationContext, userId, FamilyRepository(db)) }
            lookAtLovedOne(repository, userId)
            // The widget counts down to a day that a friend has set meanwhile
            withTimeout(TIMEOUT_MS) {
                DaysTogether.refreshIfDue(applicationContext, userId, System.currentTimeMillis()) {
                    repository.sharedDays(userId, it)
                }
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

    private suspend fun lookAtLovedOne(repository: PetRepository, userId: String) {
        LovedOnes.keepOnlyFor(applicationContext, userId)
        val uid = LovedOnes.current(applicationContext)?.uid ?: return
        try {
            withTimeout(TIMEOUT_MS) { repository.homeOf(uid) }?.let { LovedOnes.update(applicationContext, uid, it) }
        } catch (e: FirebaseFirestoreException) {
            if (!repository.isRefused(e)) throw e
            LovedOnes.forget(applicationContext, uid) // not friends any more
        }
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

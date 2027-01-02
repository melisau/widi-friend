package com.example.ui

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.data.NotYetSaved
import com.example.data.answerNow
import com.example.family.Family
import com.example.family.FamilyAsked
import com.example.family.FamilyGroup
import com.example.family.FamilyMember
import com.example.family.FamilyOk
import com.example.family.FamilyRepository
import com.example.model.FriendRequest
import com.example.model.UserProfile
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.retryWhen
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class FamilyViewModel(
    private val repository: FamilyRepository,
    private val currentUserId: String,
    private val appContext: Context
) : ViewModel() {

    /** The families with their members, live. Null until they are known. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val groups: StateFlow<List<FamilyGroup>?> = repository.observeFamilies(currentUserId)
        // Who says "I'm fine" changes the family too; the members need not be loaded again for that
        .map { families -> families.map { it.copy(signAt = null) } }
        .distinctUntilChanged()
        .flatMapLatest { families ->
            if (families.isEmpty()) flowOf(emptyList()) else combine(families.map(::groupOf)) { it.toList() }
        }
        .onEach { groups ->
            val own = groups.flatMap { it.members }.filter { it.uid == currentUserId }
            FamilyOk.sync(appContext, groups.isNotEmpty(), own.mapNotNull { it.okMillis }.maxOrNull())
        }
        .retryLater("Families") { if (groups.value == null) emptyList() else null }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000L), null)

    private fun groupOf(family: Family): Flow<FamilyGroup> {
        val known = groups.value?.firstOrNull { it.family.code == family.code }
        val members = family.memberUids.map { uid ->
            repository.observeMember(family.code, uid)
                .retryLater("Family member") { null }
                .onStart { emit(known?.members?.firstOrNull { it.uid == uid }) }
        }
        val requests = repository.observeRequests(family.code)
            .retryLater("Family requests") { null }
            .onStart { emit(known?.requests.orEmpty()) }
        return combine(combine(members) { it.filterNotNull() }, requests) { some, asked -> FamilyGroup(family, some, asked) }
    }

    /** The server refuses for a moment after joining, and for good where there is a block. */
    private fun <T> Flow<T>.retryLater(what: String, instead: () -> T?): Flow<T> = retryWhen { error, attempt ->
        val firestoreError = generateSequence(error) { it.cause }.filterIsInstance<FirebaseFirestoreException>().firstOrNull()
        if (firestoreError == null) return@retryWhen false
        Log.w("FamilyVM", "$what stream error", firestoreError)
        instead()?.let { emit(it) }
        delay((RETRY_MS shl attempt.coerceAtMost(6).toInt()).coerceAtMost(RETRY_MAX_MS))
        true
    }

    /** Codes of families that have not answered yet. */
    private val _asked = MutableStateFlow(FamilyAsked.of(appContext, currentUserId))
    val asked: StateFlow<Set<String>> = _asked.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            _asked.collectLatest { codes ->
                coroutineScope {
                    codes.forEach { code ->
                        launch {
                            repository.observeOwnRequest(code, currentUserId)
                                .retryLater("Own request") { null }
                                .collect { isWaiting -> if (!isWaiting) setAsked(_asked.value - code) }
                        }
                    }
                }
            }
        }
    }

    private fun setAsked(codes: Set<String>) {
        FamilyAsked.set(appContext, currentUserId, codes)
        _asked.value = codes
    }

    /** The family sees the character as it is today. */
    fun keepLook(profile: UserProfile, members: List<FamilyMember>) {
        members.filter { it.uid == currentUserId && it.isOutdated(profile) }.forEach { card ->
            viewModelScope.launch { answerNow { repository.updateLook(profile, card.familyCode) } }
        }
    }

    fun create(profile: UserProfile, name: String) = act(R.string.family_create_failed, { repository.create(profile, name) }) {
        say(R.string.family_created)
    }

    fun ask(profile: UserProfile, code: String) {
        if (groups.value.orEmpty().isNotEmpty()) return say(R.string.family_one_only)
        viewModelScope.launch {
            busy {
                answerNow { repository.ask(profile, code) }
                    .onSuccess {
                        setAsked(_asked.value + code)
                        say(R.string.family_asked)
                    }
                    .onFailure { if (FamilyRepository.isRefused(it)) say(R.string.family_code_unknown, code) else say(it, R.string.family_ask_failed) }
            }
        }
    }

    fun takeBack(code: String) = act(R.string.friend_action_failed, { repository.dropRequest(currentUserId, code, currentUserId) }) {
        setAsked(_asked.value - code)
    }

    fun letIn(code: String, request: FriendRequest) =
        act(R.string.friend_action_failed, { repository.letIn(currentUserId, code, request) }) {
            say(R.string.family_let_in, request.ownerLabel)
        }

    fun decline(code: String, request: FriendRequest) =
        act(R.string.friend_action_failed, { repository.dropRequest(currentUserId, code, request.fromUid) }) {
            say(R.string.friend_request_declined, request.ownerLabel)
        }

    fun remove(family: Family, member: FamilyMember) =
        act(R.string.friend_action_failed, { repository.letOut(currentUserId, family, member.uid) }) {
            say(R.string.family_removed, member.ownerLabel)
        }

    fun leave(family: Family) = act(R.string.friend_action_failed, { repository.letOut(currentUserId, family, currentUserId) }) {
        say(R.string.family_left, family.name)
    }

    private fun <T> act(@StringRes failed: Int, change: suspend () -> Result<T>, done: () -> Unit) {
        viewModelScope.launch {
            busy { answerNow { change() }.onSuccess { done() }.onFailure { say(it, failed) } }
        }
    }

    private suspend fun busy(block: suspend () -> Unit) {
        _isBusy.value = true
        try {
            block()
        } finally {
            _isBusy.value = false
        }
    }

    private fun say(@StringRes message: Int, vararg args: Any) {
        _events.tryEmit(appContext.getString(message, *args))
    }

    private fun say(error: Throwable, @StringRes fallback: Int) {
        val isOffline = error is NotYetSaved || generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>().firstOrNull()?.code == FirebaseFirestoreException.Code.UNAVAILABLE
        say(if (isOffline) R.string.offline_retry else fallback)
    }

    private companion object {
        const val RETRY_MS = 5_000L
        const val RETRY_MAX_MS = 5 * 60_000L
    }
}

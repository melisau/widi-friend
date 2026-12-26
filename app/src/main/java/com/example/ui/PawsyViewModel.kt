package com.example.ui

import android.content.Context
import android.util.Log
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.KnockSoundPlayer
import com.example.data.FriendCard
import com.example.data.FriendCodeException
import com.example.data.FriendRequestOutcome
import com.example.data.FriendStatus
import com.example.data.OwnHome
import com.example.data.OwnMood
import com.example.data.PetRepository
import com.example.model.AvatarStyle
import com.example.model.BlockedUser
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.FriendRequest
import com.example.model.InteractionStatus
import com.example.model.PetHome
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.example.model.VisitTexts
import com.example.model.labelRes
import com.example.model.noteRes
import com.example.model.status
import com.example.notifications.VisitNotificationHelper
import com.example.visits.VisitInbox
import com.example.widget.PawsyWidgetState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.mapLatest
import kotlinx.coroutines.flow.onStart
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

data class StageAnimationEvent(
    val id: Long,
    val type: ReactionType,
    val displaySpecies: PetSpecies,
    val displayPetName: String,
    val note: String,
    val avatarStyle: AvatarStyle? = null,
    val companionSpecies: PetSpecies? = null,
    val companionAvatarStyle: AvatarStyle? = null,
    val companionName: String? = null,
    val isDualScene: Boolean = false,
    val visitorMood: PetMood? = null,
    val hostMood: PetMood? = null,
    val fromFriendLabel: String? = null,
    val isVisitor: Boolean = false,
    val incomingInteraction: PetInteraction? = null,
    /** Whose home the own character visits. */
    val hostUid: String? = null
) {
    /** The own visit there, or what that friend sends back meanwhile. */
    fun isWith(friendUid: String): Boolean =
        if (isVisitor) incomingInteraction?.senderUid == friendUid else hostUid == friendUid
}

class PawsyViewModel(
    private val repository: PetRepository,
    private val currentUserId: String,
    private val displayNameHint: String?,
    private val appContext: Context
) : ViewModel() {

    private var seenInteractionIds = mutableSetOf<String>()
    private var initialFeedLoaded = false

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(currentUserId)
        .map<UserProfile?, UiState<UserProfile?>> { stored ->
            val profile = stored?.let { OwnMood.applyTo(appContext, it) }
            if (profile != null) {
                if (_activeAnimation.value == null) {
                    // Normally each user sees their OWN customized character on their screen & widget!
                    PawsyWidgetState.saveAndRefresh(
                        context = appContext,
                        title = profile.petName,
                        message = profile.moodEnum.status(appContext, profile.petName),
                        badge = profile.moodEnum.label.uppercase(),
                        species = profile.speciesEnum,
                        avatarStyle = profile.avatarStyleObj,
                        reactionType = null,
                        mood = profile.moodEnum
                    )
                }
            }
            UiState.Success(profile)
        }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Profile stream error", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: appContext.getString(R.string.profile_load_failed)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    /** As they were when they were added. */
    private val savedFriends: StateFlow<UiState<List<FriendLink>>> = repository.observeFriends(currentUserId)
        .map<List<FriendLink>, UiState<List<FriendLink>>> { friends ->
            if (_selectedFriendUid.value != null && friends.none { it.friendUid == _selectedFriendUid.value }) {
                _selectedFriendUid.value = null
            }
            UiState.Success(friends)
        }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Friends stream error", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: appContext.getString(R.string.friends_load_failed)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _justRequested = MutableStateFlow<Set<String>>(emptySet())

    /** By uid: whether the people in the friend list have approved the friendship. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val friendStatuses: StateFlow<Map<String, FriendStatus>> = savedFriends
        .mapLatest { state ->
            val friends = (state as? UiState.Success)?.data.orEmpty()
            coroutineScope {
                friends.map { friend ->
                    async { friend.friendUid to repository.friendStatus(currentUserId, friend.friendUid) }
                }.awaitAll().toMap()
            }
        }
        .combine(_justRequested) { statuses, requested ->
            statuses.mapValues { (uid, status) ->
                if (status == FriendStatus.ONE_SIDED && uid in requested) FriendStatus.REQUEST_SENT else status
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    /** By uid: the homes of approved friends, live. Friends with an older version share none. */
    @OptIn(ExperimentalCoroutinesApi::class)
    val friendHomes: StateFlow<Map<String, PetHome>> = friendStatuses
        .map { statuses -> statuses.filterValues { !it.needsApproval }.keys }
        .distinctUntilChanged()
        .flatMapLatest { uids ->
            if (uids.isEmpty()) flowOf(emptyMap())
            else combine(uids.map { uid -> homeOf(uid) }) { homes ->
                homes.mapNotNull { (uid, home) -> home?.let { uid to it } }.toMap()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

    /** Starts with what is known already, so that nobody waits for the slowest friend. */
    private fun homeOf(uid: String): Flow<Pair<String, PetHome?>> = repository.observeHome(uid)
        .catch { error ->
            Log.w(TAG, "Friend home stream error", error)
            emit(null)
        }
        .onStart { emit(friendHomes.value[uid]) }
        .map { uid to it }

    /** With the character they have today. */
    val friendsState: StateFlow<UiState<List<FriendLink>>> = savedFriends
        .combine(friendHomes) { state, homes ->
            if (state is UiState.Success) {
                UiState.Success(state.data.map { it.lookingLike(homes[it.friendUid]) })
            } else state
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val friendRequests: StateFlow<List<FriendRequest>> =
        repository.observeFriendRequests(currentUserId).orEmptyOnError("Friend requests")

    val blockedUsers: StateFlow<List<BlockedUser>> =
        repository.observeBlocked(currentUserId).orEmptyOnError("Blocked users")

    /** The friend list works without these, so an error only leaves them out. */
    private fun <T> Flow<List<T>>.orEmptyOnError(what: String): StateFlow<List<T>> =
        catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "$what stream error", firestoreError ?: error)
            emit(emptyList())
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyList()
        )

    val interactionsState: StateFlow<UiState<List<PetInteraction>>> = repository.observeInteractions(currentUserId)
        .map<List<PetInteraction>, UiState<List<PetInteraction>>> { items ->
            processIncomingAnimations(items)
            UiState.Success(items)
        }
        .catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Interactions stream error", firestoreError ?: error)
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: appContext.getString(R.string.feed_load_failed)))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    private val _selectedFriendUid = MutableStateFlow<String?>(null)
    val selectedFriendUid: StateFlow<String?> = _selectedFriendUid.asStateFlow()

    private val _activeAnimation = MutableStateFlow<StageAnimationEvent?>(null)
    val activeAnimation: StateFlow<StageAnimationEvent?> = _activeAnimation.asStateFlow()

    private val _lookupPreview = MutableStateFlow<FriendCodeEntry?>(null)
    val lookupPreview: StateFlow<FriendCodeEntry?> = _lookupPreview.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(displayNameHint)
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: appContext.getString(R.string.setup_failed))
                }
        }
    }

    private fun processIncomingAnimations(items: List<PetInteraction>) {
        if (!initialFeedLoaded) {
            initialFeedLoaded = true
            items.forEach { if (it.id.isNotBlank()) seenInteractionIds.add(it.id) }
            // Show the most recent unseen incoming interaction on cold launch
            val latestUnseen = items.firstOrNull {
                it.recipientUid == currentUserId && it.statusEnum == InteractionStatus.SENT
            }
            if (latestUnseen != null) {
                VisitInbox.claim(appContext, latestUnseen)
                VisitNotificationHelper.cancel(appContext, latestUnseen.id)
                triggerIncomingAnimation(latestUnseen)
                // Older ones are in the feed; left unseen they would come up at every later start.
                val older = items.filter {
                    it !== latestUnseen && it.recipientUid == currentUserId && it.statusEnum == InteractionStatus.SENT
                }
                viewModelScope.launch {
                    older.forEach { repository.markInteractionStatus(it, InteractionStatus.SEEN) }
                }
            }
            return
        }

        val allFresh = items.filter {
            it.id.isNotBlank() &&
                it.id !in seenInteractionIds &&
                it.recipientUid == currentUserId
        }
        val freshIncoming = allFresh.firstOrNull()
        items.forEach { if (it.id.isNotBlank()) seenInteractionIds.add(it.id) }

        if (freshIncoming != null) {
            val hasKnocked = VisitInbox.claim(appContext, freshIncoming) &&
                VisitNotificationHelper.showVisitNotification(appContext, freshIncoming)
            triggerIncomingAnimation(freshIncoming, knock = !hasKnocked)
            // The others arrived together with it and are in the feed: their senders know it too
            viewModelScope.launch {
                allFresh.drop(1).filter { it.statusEnum == InteractionStatus.SENT }
                    .forEach { repository.markInteractionStatus(it, InteractionStatus.SEEN) }
            }
        }
    }

    /** Lets friends see the character, the mood and the weather of [profile]. */
    fun shareHome(profile: UserProfile) {
        OwnHome.remember(appContext, profile)
        viewModelScope.launch {
            OwnHome.shareIfChanged(appContext, currentUserId) { repository.shareHome(currentUserId, it) }
        }
    }

    private fun triggerIncomingAnimation(ix: PetInteraction, knock: Boolean = true) {
        val type = ix.typeEnum
        val profile = (profileState.value as? UiState.Success)?.data
        if (knock) KnockSoundPlayer.playKnock(if (type == ReactionType.VISIT) 3 else 2)
        val visitorStyle = ix.senderAvatarStyleObj
        val event = StageAnimationEvent(
            id = System.nanoTime(),
            type = type,
            displaySpecies = ix.senderSpeciesEnum,
            displayPetName = ix.senderPetName,
            note = VisitTexts.shown(appContext, type, ix.note),
            avatarStyle = visitorStyle,
            companionSpecies = profile?.speciesEnum,
            companionAvatarStyle = profile?.avatarStyleObj,
            companionName = profile?.petName,
            isDualScene = profile != null,
            visitorMood = ix.senderMoodEnum,
            hostMood = profile?.moodEnum,
            fromFriendLabel = "${ix.senderPetName} (${ix.senderOwnerLabel})",
            isVisitor = true,
            incomingInteraction = ix
        )
        _activeAnimation.value = event
        PawsyWidgetState.saveVisit(
            context = appContext,
            visit = ix,
            host = profile?.let { PawsyWidgetState.Home(it.petName, it.speciesEnum, it.avatarStyleObj, it.moodEnum) }
        )
        viewModelScope.launch {
            repository.markInteractionStatus(ix, InteractionStatus.SEEN)
        }
    }

    fun selectFriendTarget(friendUid: String?) {
        _selectedFriendUid.value = friendUid
    }

    fun clearActiveAnimation() {
        _activeAnimation.value = null
        // Return the transparent widget cleanly back to the owner's own character!
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        PawsyWidgetState.saveAndRefresh(
            context = appContext,
            title = profile.petName,
            message = profile.moodEnum.status(appContext, profile.petName),
            badge = profile.moodEnum.label.uppercase(),
            species = profile.speciesEnum,
            avatarStyle = profile.avatarStyleObj,
            reactionType = null,
            mood = profile.moodEnum
        )
    }

    fun setMyMood(mood: PetMood) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        OwnMood.save(appContext, mood)
        // The new mood shows at once: a finished reaction makes room for it, a visitor may stay.
        _activeAnimation.value = _activeAnimation.value?.takeIf { it.isVisitor }?.copy(hostMood = mood)
        // Immediately reflect mood on the transparent home screen widget!
        PawsyWidgetState.saveAndRefresh(
            context = appContext,
            title = profile.petName,
            message = mood.status(appContext, profile.petName),
            badge = mood.label.uppercase(),
            species = profile.speciesEnum,
            avatarStyle = profile.avatarStyleObj,
            reactionType = null,
            mood = mood,
            chosenNow = true
        )
        viewModelScope.launch {
            repository.updateMood(currentUserId, mood)
                .onSuccess {
                    say(R.string.mood_set, appContext.getString(mood.labelRes))
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: appContext.getString(R.string.mood_failed))
                }
        }
    }

    fun triggerReaction(
        type: ReactionType,
        customNote: String = ""
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val note = VisitTexts.sent(appContext, type, customNote).take(100)
        val shownNote = VisitTexts.shown(appContext, type, note)
        val friends = (friendsState.value as? UiState.Success)?.data.orEmpty()
        val targetFriend = _selectedFriendUid.value?.let { uid -> friends.firstOrNull { it.friendUid == uid } }

        if (type == ReactionType.VISIT) {
            KnockSoundPlayer.playKnock(3)
        }

        // Always animate immediately on our own screen for snappy delight!
        _activeAnimation.value = StageAnimationEvent(
            id = System.nanoTime(),
            type = type,
            displaySpecies = profile.speciesEnum,
            displayPetName = profile.petName,
            note = if (targetFriend != null) {
                if (type == ReactionType.VISIT) appContext.getString(R.string.send_knocked, targetFriend.petName)
                else appContext.getString(R.string.send_bubble, targetFriend.petName, shownNote)
            } else shownNote,
            avatarStyle = profile.avatarStyleObj,
            visitorMood = profile.moodEnum,
            fromFriendLabel = if (targetFriend != null) "To ${targetFriend.petName}" else null,
            isVisitor = false
        )

        PawsyWidgetState.saveAndRefresh(
            context = appContext,
            title = profile.petName,
            message = shownNote,
            badge = type.label.uppercase(),
            species = profile.speciesEnum,
            avatarStyle = profile.avatarStyleObj,
            reactionType = type,
            mood = profile.moodEnum
        )

        viewModelScope.launch {
            repository.recordLocalReaction(
                userId = currentUserId,
                reactionType = type,
                visitorName = null,
                visitorSpecies = null,
                note = note
            )
            if (targetFriend != null) {
                repository.sendReaction(
                    myProfile = profile,
                    recipientUid = targetFriend.friendUid,
                    recipientPetName = targetFriend.petName,
                    type = type,
                    note = note,
                    senderMood = profile.moodEnum
                ).onSuccess {
                    say(R.string.send_done, appContext.getString(type.labelRes), targetFriend.petName)
                }.onFailure { err ->
                    _events.tryEmit(sendError(err, appContext.getString(R.string.send_failed)))
                }
            }
        }
    }

    fun sendDualVisit(
        friend: FriendLink,
        attitude: ReactionType,
        customNote: String,
        keepMoodWhenVisiting: Boolean = true,
        /** What the friend sent, if this visit answers it. */
        replyTo: PetInteraction? = null
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val note = VisitTexts.sent(appContext, attitude, customNote).take(100)
        val shownNote = VisitTexts.shown(appContext, attitude, note)
        val carriedMood = if (keepMoodWhenVisiting) profile.moodEnum else null
        _selectedFriendUid.value = friend.friendUid
        if (attitude == ReactionType.VISIT) {
            KnockSoundPlayer.playKnock(3)
        }
        // Immediately preview the two-character visit scene on the sender's own screen!
        _activeAnimation.value = StageAnimationEvent(
            id = System.nanoTime(),
            type = attitude,
            displaySpecies = profile.speciesEnum,
            displayPetName = profile.petName,
            note = shownNote,
            avatarStyle = profile.avatarStyleObj,
            companionSpecies = friend.speciesEnum,
            companionAvatarStyle = friend.avatarStyleObj,
            companionName = friend.petName,
            isDualScene = true,
            visitorMood = carriedMood,
            hostMood = friendHomes.value[friend.friendUid]?.moodEnum,
            fromFriendLabel = "Visiting ${friend.petName}",
            isVisitor = false,
            hostUid = friend.friendUid
        )
        PawsyWidgetState.saveAndRefresh(
            context = appContext,
            title = "${profile.petName} → ${friend.petName}",
            message = shownNote,
            badge = attitude.label.uppercase(),
            species = profile.speciesEnum,
            avatarStyle = profile.avatarStyleObj,
            reactionType = attitude,
            isDualScene = true,
            companionSpecies = friend.speciesEnum,
            companionStyle = friend.avatarStyleObj,
            mood = null, // the widget keeps only the owner's mood here
            ownIsVisitor = true,
            visitorMood = carriedMood
        )
        viewModelScope.launch {
            repository.sendReaction(
                myProfile = profile,
                recipientUid = friend.friendUid,
                recipientPetName = friend.petName,
                type = attitude,
                note = note,
                senderMood = carriedMood
            ).onSuccess {
                val how = listOfNotNull(attitude.labelRes, carriedMood?.labelRes).joinToString(" • ") { appContext.getString(it) }
                say(R.string.send_visited, profile.petName, friend.petName, how)
                if (replyTo != null) repository.markInteractionStatus(replyTo, InteractionStatus.REPLIED)
            }.onFailure { err ->
                _events.tryEmit(sendError(err, appContext.getString(R.string.send_visit_failed)))
            }
        }
    }

    fun triggerExternalWidgetReaction(rawType: String) {
        val type = ReactionType.fromRaw(rawType)
        if ((profileState.value as? UiState.Success)?.data != null) {
            triggerReaction(type)
        }
    }

    fun replyToInteraction(
        interaction: PetInteraction,
        replyType: ReactionType
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val replyTargetUid = if (interaction.senderUid == currentUserId) interaction.recipientUid else interaction.senderUid
        val replyTargetName = if (interaction.senderUid == currentUserId) interaction.recipientPetName else interaction.senderPetName

        _activeAnimation.value = StageAnimationEvent(
            id = System.nanoTime(),
            type = replyType,
            displaySpecies = profile.speciesEnum,
            displayPetName = profile.petName,
            note = appContext.getString(R.string.send_reply_bubble, replyTargetName, appContext.getString(replyType.noteRes)),
            avatarStyle = profile.avatarStyleObj,
            visitorMood = profile.moodEnum,
            fromFriendLabel = "To $replyTargetName",
            isVisitor = false
        )

        viewModelScope.launch {
            repository.sendReaction(
                myProfile = profile,
                recipientUid = replyTargetUid,
                recipientPetName = replyTargetName,
                type = replyType,
                note = replyType.defaultNote,
                senderMood = profile.moodEnum
            ).onSuccess {
                say(R.string.send_reply_done, appContext.getString(replyType.labelRes), replyTargetName)
                if (interaction.recipientUid == currentUserId) {
                    repository.markInteractionStatus(interaction, InteractionStatus.REPLIED)
                }
            }.onFailure { err ->
                _events.tryEmit(sendError(err, appContext.getString(R.string.send_reply_failed)))
            }
        }
    }

    fun lookupFriend(code: String) {
        viewModelScope.launch {
            _isBusy.value = true
            _lookupPreview.value = null
            repository.lookupFriendByCode(code)
                .onSuccess { entry ->
                    _lookupPreview.value = entry
                }
                .onFailure { err ->
                    if (err is FriendCodeException) say(err.messageRes, *err.args)
                    else _events.tryEmit(err.localizedMessage ?: appContext.getString(R.string.code_failed))
                }
            _isBusy.value = false
        }
    }

    fun dismissLookupPreview() {
        _lookupPreview.value = null
    }

    fun confirmAddFriend(entry: FriendCodeEntry) = askToBeFriends(FriendCard.of(entry))

    fun addFriendFromIncoming(interaction: PetInteraction) = askToBeFriends(FriendCard.ofSender(interaction))

    /** For friends that an older version saved on this side only. */
    fun requestApproval(friend: FriendLink) = askToBeFriends(FriendCard.of(friend))

    private fun askToBeFriends(target: FriendCard) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.requestFriend(profile, target)
                .onSuccess { outcome ->
                    _lookupPreview.value = null
                    when (outcome) {
                        FriendRequestOutcome.SENT -> {
                            _justRequested.value += target.uid
                            say(R.string.friend_request_sent, target.petName)
                        }
                        FriendRequestOutcome.CONNECTED -> {
                            _selectedFriendUid.value = target.uid
                            say(R.string.friend_connected, target.petName)
                        }
                        FriendRequestOutcome.ALREADY_FRIENDS -> say(R.string.friend_already, target.petName)
                        FriendRequestOutcome.BLOCKED_BY_ME -> say(R.string.friend_blocked_by_me, target.petName)
                    }
                }
                .onFailure { say(R.string.friend_request_failed) }
            _isBusy.value = false
        }
    }

    fun acceptFriendRequest(request: FriendRequest) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.acceptFriendRequest(profile, request)
                .onSuccess {
                    _selectedFriendUid.value = request.fromUid
                    say(R.string.friend_connected, request.petName)
                }
                .onFailure { say(R.string.friend_action_failed) }
            _isBusy.value = false
        }
    }

    fun declineFriendRequest(request: FriendRequest) {
        viewModelScope.launch {
            repository.declineFriendRequest(currentUserId, request.fromUid)
                .onSuccess { say(R.string.friend_request_declined, request.petName) }
                .onFailure { say(R.string.friend_action_failed) }
        }
    }

    fun removeFriend(friendUid: String, friendPetName: String) {
        viewModelScope.launch {
            repository.removeFriend(currentUserId, friendUid)
                .onSuccess {
                    forgetFriend(friendUid)
                    say(R.string.friend_removed, friendPetName)
                }
                .onFailure { say(R.string.friend_action_failed) }
        }
    }

    fun blockFriend(friend: FriendLink) = block(FriendCard.of(friend))

    fun blockRequester(request: FriendRequest) = block(FriendCard.of(request))

    private fun block(person: FriendCard) {
        viewModelScope.launch {
            repository.blockUser(currentUserId, person)
                .onSuccess {
                    forgetFriend(person.uid)
                    say(R.string.friend_blocked, person.petName)
                }
                .onFailure { say(R.string.friend_action_failed) }
        }
    }

    fun unblock(person: BlockedUser) {
        viewModelScope.launch {
            repository.unblockUser(currentUserId, person.blockedUid)
                .onSuccess { say(R.string.friend_unblocked, person.petName) }
                .onFailure { say(R.string.friend_action_failed) }
        }
    }

    private fun forgetFriend(uid: String) {
        _justRequested.value -= uid
        if (_selectedFriendUid.value == uid) _selectedFriendUid.value = null
    }

    private fun say(@StringRes message: Int, vararg args: Any) {
        _events.tryEmit(appContext.getString(message, *args))
    }

    /** The server refuses visits between people who are not friends on both sides. */
    private fun sendError(error: Throwable, fallback: String): String =
        if (unwrapFirestoreError(error)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED) {
            appContext.getString(R.string.visit_needs_friendship)
        } else {
            error.localizedMessage ?: fallback
        }

    fun updateMyPet(
        newDisplayName: String,
        newPetName: String,
        newSpecies: PetSpecies,
        newAvatarStyle: AvatarStyle
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.updatePetProfile(profile, newDisplayName, newPetName, newSpecies, newAvatarStyle)
                .onSuccess {
                    PawsyWidgetState.saveAndRefresh(
                        context = appContext,
                        title = newPetName.trim().ifBlank { newSpecies.defaultName },
                        message = appContext.getString(R.string.profile_ready),
                        badge = profile.moodEnum.label.uppercase(),
                        species = newSpecies,
                        avatarStyle = newAvatarStyle,
                        reactionType = null,
                        mood = profile.moodEnum
                    )
                    say(R.string.profile_saved)
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: appContext.getString(R.string.profile_save_failed))
                }
            _isBusy.value = false
        }
    }

    fun onPetTapped() {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val currentEvent = _activeAnimation.value
        val nextReaction = if (currentEvent?.type == ReactionType.SPARKLE) {
            ReactionType.HUG
        } else {
            ReactionType.SPARKLE
        }
        val isVisitorEvent = currentEvent != null && currentEvent.isVisitor
        _activeAnimation.value = StageAnimationEvent(
            id = System.nanoTime(),
            type = nextReaction,
            displaySpecies = if (isVisitorEvent) currentEvent!!.displaySpecies else profile.speciesEnum,
            displayPetName = if (isVisitorEvent) currentEvent!!.displayPetName else profile.petName,
            note = if (nextReaction == ReactionType.HUG) appContext.getString(R.string.pet_tap_hug) else appContext.getString(R.string.pet_tap_sparkle),
            avatarStyle = if (isVisitorEvent) currentEvent!!.avatarStyle else profile.avatarStyleObj,
            isVisitor = isVisitorEvent,
            incomingInteraction = currentEvent?.incomingInteraction
        )
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private companion object {
        const val TAG = "PawsyVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}

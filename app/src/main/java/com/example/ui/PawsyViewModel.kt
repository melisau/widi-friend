package com.example.ui

import android.content.Context
import android.util.Log
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.audio.KnockSoundPlayer
import com.example.data.Birthdays
import com.example.data.FriendCard
import com.example.data.FriendCodeException
import com.example.data.FriendRequestOutcome
import com.example.data.FriendStatus
import com.example.data.Intro
import com.example.data.LocalData
import com.example.data.LovedOnes
import com.example.data.NotYetSaved
import com.example.data.OwnHome
import com.example.data.OwnMood
import com.example.data.PetRepository
import com.example.data.SentRequests
import com.example.data.answerNow
import com.example.data.answerSoon
import com.example.data.isOnItsWay
import com.example.family.FamilyAsked
import com.example.model.AvatarStyle
import com.example.model.Birthday
import com.example.model.BlockedUser
import com.example.model.CalendarDay
import com.example.model.DayKind
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.FriendRequest
import com.example.model.InteractionStatus
import com.example.model.PetHome
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.QuickWish
import com.example.model.ReactionType
import com.example.model.SharedDays
import com.example.model.UserProfile
import com.example.model.VisitTexts
import com.example.model.labelRes
import com.example.model.noteRes
import com.example.model.status
import com.example.notifications.VisitNotificationHelper
import com.example.visits.VisitChecks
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
import kotlinx.coroutines.flow.onEach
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

    /** Counts up to start the streams again that ended with an error. */
    private val retries = MutableStateFlow(0)

    /** The profile of a new account could not be created. */
    private val _setupFailed = MutableStateFlow(false)
    val setupFailed: StateFlow<Boolean> = _setupFailed.asStateFlow()

    private val _introPending = MutableStateFlow(Intro.isPending(appContext, currentUserId))
    val introPending: StateFlow<Boolean> = _introPending.asStateFlow()

    private val _isDeleting = MutableStateFlow(false)
    val isDeleting: StateFlow<Boolean> = _isDeleting.asStateFlow()

    @OptIn(ExperimentalCoroutinesApi::class)
    val profileState: StateFlow<UiState<UserProfile?>> = retries.flatMapLatest {
        repository.observeProfile(currentUserId)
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
            .orError(R.string.profile_load_failed) { profileState.value }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    /** As they were when they were added. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private val savedFriends: StateFlow<UiState<List<FriendLink>>> = retries.flatMapLatest {
        repository.observeFriends(currentUserId)
            .map<List<FriendLink>, UiState<List<FriendLink>>> { friends ->
                if (_selectedFriendUid.value != null && friends.none { it.friendUid == _selectedFriendUid.value }) {
                    _selectedFriendUid.value = null
                }
                UiState.Success(friends)
            }
            .orError(R.string.friends_load_failed) { savedFriends.value }
    }.stateIn(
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
    val friendHomes: StateFlow<Map<String, PetHome>> =
        ofEachFriend("Friend home", { friendHomes.value }) { uid ->
            repository.observeHome(uid).onEach { home -> if (home != null) LovedOnes.update(appContext, uid, home) }
        }

    /** By uid: the days shared with approved friends, live, once they are loaded. */
    val sharedDays: StateFlow<Map<String, SharedDays>> =
        ofEachFriend("Shared days", { sharedDays.value }) { repository.observeSharedDays(currentUserId, it) }

    /** Starts with what is [known] already, so that nobody waits for the slowest friend. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun <T : Any> ofEachFriend(
        what: String,
        known: () -> Map<String, T>,
        observe: (uid: String) -> Flow<T?>
    ): StateFlow<Map<String, T>> = friendStatuses
        .map { statuses -> statuses.filterValues { !it.needsApproval }.keys }
        .distinctUntilChanged()
        .flatMapLatest { uids ->
            if (uids.isEmpty()) flowOf(emptyMap())
            else combine(uids.map { uid ->
                observe(uid)
                    .catch { error ->
                        Log.w(TAG, "$what stream error", error)
                        emit(null)
                    }
                    .onStart { emit(known()[uid]) }
                    .map { uid to it }
            }) { found ->
                found.mapNotNull { (uid, it) -> it?.let { uid to it } }.toMap()
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = emptyMap()
        )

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

    @OptIn(ExperimentalCoroutinesApi::class)
    val interactionsState: StateFlow<UiState<List<PetInteraction>>> = retries.flatMapLatest {
        repository.observeInteractions(currentUserId)
            .map<List<PetInteraction>, UiState<List<PetInteraction>>> { items ->
                processIncomingAnimations(items)
                UiState.Success(items)
            }
            .orError(R.string.feed_load_failed) { interactionsState.value }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
        initialValue = UiState.Loading
    )

    private val _selectedFriendUid = MutableStateFlow<String?>(null)
    val selectedFriendUid: StateFlow<String?> = _selectedFriendUid.asStateFlow()

    private val _activeAnimation = MutableStateFlow<StageAnimationEvent?>(null)
    val activeAnimation: StateFlow<StageAnimationEvent?> = _activeAnimation.asStateFlow()

    /** Whose birthday is being celebrated on the screen, by name. */
    private val _celebration = MutableStateFlow<String?>(null)
    val celebration: StateFlow<String?> = _celebration.asStateFlow()

    private val _lookupPreview = MutableStateFlow<FriendCodeEntry?>(null)
    val lookupPreview: StateFlow<FriendCodeEntry?> = _lookupPreview.asStateFlow()

    private val _isBusy = MutableStateFlow(false)
    val isBusy: StateFlow<Boolean> = _isBusy.asStateFlow()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events: SharedFlow<String> = _events.asSharedFlow()

    init {
        LovedOnes.keepOnlyFor(appContext, currentUserId)
        setUpProfile()
    }

    private fun setUpProfile() {
        viewModelScope.launch {
            _setupFailed.value = false
            repository.ensureUserProfile(displayNameHint, onNew = { showIntro(true) })
                .onFailure { _setupFailed.value = true }
        }
    }

    private fun showIntro(isPending: Boolean) {
        Intro.setPending(appContext, currentUserId, isPending)
        _introPending.value = isPending
    }

    fun finishIntro() = showIntro(false)

    /** After something could not be loaded. */
    fun retry() {
        retries.value++
        setUpProfile()
    }

    /** Ends with an error that people can read; [retry] starts again, first with a sign that it loads. */
    private fun <T> Flow<UiState<T>>.orError(@StringRes fallback: Int, current: () -> UiState<T>): Flow<UiState<T>> =
        catch { error ->
            val firestoreError = unwrapFirestoreError(error)
            if (firestoreError == null && error is CancellationException) throw error
            Log.w(TAG, "Stream error", firestoreError ?: error)
            emit(UiState.Error(errorText(error, fallback)))
        }.onStart { if (current() is UiState.Error) emit(UiState.Loading) }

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
            // The push may have been faster and has shown it already
            val hasKnocked = if (VisitInbox.claim(appContext, freshIncoming)) {
                VisitNotificationHelper.showVisitNotification(appContext, freshIncoming)
            } else VisitNotificationHelper.isAudible(appContext)
            triggerIncomingAnimation(freshIncoming, knock = !hasKnocked)
            // The others arrived together with it and are in the feed: their senders know it too
            viewModelScope.launch {
                allFresh.drop(1).filter { it.statusEnum == InteractionStatus.SENT }
                    .forEach { repository.markInteractionStatus(it, InteractionStatus.SEEN) }
            }
        }
    }

    fun celebrate(name: String) {
        // One that is running goes on: the own one and a friend's wish can come together
        if (_celebration.value == null) _celebration.value = name
    }

    /** By itself only once on that [day]. */
    fun celebrateOnce(uid: String, name: String, day: Long) {
        if (Birthdays.claim(appContext, uid, day)) celebrate(name)
    }

    fun endCelebration() {
        _celebration.value = null
    }

    /** A visit with the wish; the celebration plays here now and there on arrival. */
    fun wishHappyBirthday(friend: FriendLink) =
        sendDualVisit(friend, QuickWish.BIRTHDAY.suggestedReaction, QuickWish.BIRTHDAY.message)

    fun setBirthday(birthday: Birthday?) {
        viewModelScope.launch {
            answerSoon { repository.updateBirthday(currentUserId, birthday) }
                .onSuccess { say(if (birthday != null) R.string.birthday_saved else R.string.birthday_removed) }
                .onFailure { say(it, R.string.birthday_failed) }
        }
    }

    /** Null takes the day away. It changes for the friend too. */
    fun setSharedDay(friend: FriendLink, kind: DayKind, day: CalendarDay?) {
        viewModelScope.launch {
            answerSoon { repository.setSharedDay(currentUserId, friend.friendUid, kind, day) }
                .onSuccess {
                    if (day != null) say(R.string.days_saved, friend.petName) else say(R.string.days_removed)
                }
                .onFailure { say(it, R.string.days_failed) }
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
        if (profile != null && ix.note == QuickWish.BIRTHDAY.message) celebrate(profile.petName)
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
            answerSoon { repository.updateMood(currentUserId, mood) }
                .onSuccess {
                    say(R.string.mood_set, appContext.getString(mood.labelRes))
                }
                .onFailure { say(it, R.string.mood_failed) }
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

        if (note == QuickWish.BIRTHDAY.message) celebrate(targetFriend?.petName ?: profile.petName)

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
            // On its own: without a connection it takes as long as it takes, and the friend must not wait for it
            launch {
                repository.recordLocalReaction(
                    userId = currentUserId,
                    reactionType = type,
                    visitorName = null,
                    visitorSpecies = null,
                    note = note
                )
            }
            if (targetFriend != null) {
                answerSoon {
                    repository.sendReaction(
                        myProfile = profile,
                        recipientUid = targetFriend.friendUid,
                        recipientPetName = targetFriend.petName,
                        type = type,
                        note = note,
                        senderMood = profile.moodEnum
                    )
                }.onSuccess {
                    say(R.string.send_done, appContext.getString(type.labelRes), targetFriend.petName)
                }.onFailure { sayNotSent(it, R.string.send_failed) }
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
        if (note == QuickWish.BIRTHDAY.message) celebrate(friend.petName)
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
            answerSoon {
                repository.sendReaction(
                    myProfile = profile,
                    recipientUid = friend.friendUid,
                    recipientPetName = friend.petName,
                    type = attitude,
                    note = note,
                    senderMood = carriedMood
                )
            }.onSuccess {
                val how = listOfNotNull(attitude.labelRes, carriedMood?.labelRes).joinToString(" • ") { appContext.getString(it) }
                say(R.string.send_visited, profile.petName, friend.petName, how)
            }.onFailure { sayNotSent(it, R.string.send_visit_failed) }
                .let { if (replyTo != null && it.isOnItsWay) repository.markInteractionStatus(replyTo, InteractionStatus.REPLIED) }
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
            answerSoon {
                repository.sendReaction(
                    myProfile = profile,
                    recipientUid = replyTargetUid,
                    recipientPetName = replyTargetName,
                    type = replyType,
                    note = replyType.defaultNote,
                    senderMood = profile.moodEnum
                )
            }.onSuccess {
                say(R.string.send_reply_done, appContext.getString(replyType.labelRes), replyTargetName)
            }.onFailure { sayNotSent(it, R.string.send_reply_failed) }
                .let { if (it.isOnItsWay) repository.markInteractionStatus(interaction, InteractionStatus.REPLIED) }
        }
    }

    fun lookupFriend(code: String) {
        viewModelScope.launch {
            busy {
                _lookupPreview.value = null
                answerNow { repository.lookupFriendByCode(code) }
                    .onSuccess { entry ->
                        _lookupPreview.value = entry
                    }
                    .onFailure { err ->
                        if (err is FriendCodeException) say(err.messageRes, *err.args)
                        else say(err, R.string.code_search_failed)
                    }
            }
        }
    }

    fun dismissLookupPreview() {
        _lookupPreview.value = null
    }

    fun confirmAddFriend(entry: FriendCodeEntry) = askToBeFriends(FriendCard.of(entry))

    fun addFriendFromIncoming(interaction: PetInteraction) = askToBeFriends(FriendCard.ofSender(interaction))

    /** For friends that an older version saved on this side only. */
    fun requestApproval(friend: FriendLink) = askToBeFriends(FriendCard.of(friend))

    /** Somebody from the family group. */
    fun addPerson(person: FriendCard) = askToBeFriends(person)

    fun blockPerson(person: FriendCard) = block(person)

    private fun askToBeFriends(target: FriendCard) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            busy {
                answerNow { repository.requestFriend(profile, target) }
                    .onSuccess { outcome ->
                        _lookupPreview.value = null
                        when (outcome) {
                            FriendRequestOutcome.SENT -> {
                                _justRequested.value += target.uid
                                SentRequests.remember(appContext, currentUserId, target.uid)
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
                    .onFailure { say(it, R.string.friend_request_failed) }
            }
        }
    }

    fun acceptFriendRequest(request: FriendRequest) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            busy {
                answerNow { repository.acceptFriendRequest(profile, request) }
                    .onSuccess {
                        _selectedFriendUid.value = request.fromUid
                        say(R.string.friend_connected, request.petName)
                    }
                    .onFailure { say(it, R.string.friend_action_failed) }
            }
        }
    }

    fun declineFriendRequest(request: FriendRequest) {
        viewModelScope.launch {
            answerSoon { repository.declineFriendRequest(currentUserId, request.fromUid) }
                .onSuccess { say(R.string.friend_request_declined, request.petName) }
                .onFailure { say(it, R.string.friend_action_failed) }
        }
    }

    fun removeFriend(friendUid: String, friendPetName: String) {
        viewModelScope.launch {
            answerSoon { repository.removeFriend(currentUserId, friendUid) }
                .onSuccess {
                    forgetFriend(friendUid)
                    say(R.string.friend_removed, friendPetName)
                }
                .onFailure { say(it, R.string.friend_action_failed) }
        }
    }

    fun blockFriend(friend: FriendLink) = block(FriendCard.of(friend))

    fun blockRequester(request: FriendRequest) = block(FriendCard.of(request))

    private fun block(person: FriendCard) {
        viewModelScope.launch {
            answerSoon { repository.blockUser(currentUserId, person) }
                .onSuccess {
                    forgetFriend(person.uid)
                    say(R.string.friend_blocked, person.petName)
                }
                .onFailure { say(it, R.string.friend_action_failed) }
        }
    }

    fun unblock(person: BlockedUser) {
        viewModelScope.launch {
            answerSoon { repository.unblockUser(currentUserId, person.blockedUid) }
                .onSuccess { say(R.string.friend_unblocked, person.petName) }
                .onFailure { say(it, R.string.friend_action_failed) }
        }
    }

    private fun forgetFriend(uid: String) {
        _justRequested.value -= uid
        if (_selectedFriendUid.value == uid) _selectedFriendUid.value = null
        LovedOnes.forget(appContext, uid)
    }

    /** Always on the widget from now on; null for nobody. */
    fun chooseLovedOne(friend: FriendLink?) {
        if (friend == null) LovedOnes.forget(appContext)
        else LovedOnes.choose(appContext, currentUserId, friend, friendHomes.value[friend.friendUid])
    }

    private fun say(@StringRes message: Int, vararg args: Any) {
        _events.tryEmit(appContext.getString(message, *args))
    }

    private fun say(error: Throwable, @StringRes fallback: Int) {
        _events.tryEmit(errorText(error, fallback))
    }

    /** What the server says itself is English and technical. */
    private fun errorText(error: Throwable, @StringRes fallback: Int): String = appContext.getString(
        when {
            error is NotYetSaved -> R.string.offline_later
            unwrapFirestoreError(error)?.code == FirebaseFirestoreException.Code.UNAVAILABLE -> R.string.offline_retry
            else -> fallback
        }
    )

    /** The server refuses visits between people who are not friends on both sides. */
    private fun sayNotSent(error: Throwable, @StringRes fallback: Int) {
        val isRefused = unwrapFirestoreError(error)?.code == FirebaseFirestoreException.Code.PERMISSION_DENIED
        say(error, if (isRefused) R.string.visit_needs_friendship else fallback)
    }

    private suspend fun busy(block: suspend () -> Unit) {
        _isBusy.value = true
        try {
            block()
        } finally {
            _isBusy.value = false
        }
    }

    fun updateMyPet(
        newDisplayName: String,
        newPetName: String,
        newSpecies: PetSpecies,
        newAvatarStyle: AvatarStyle
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            busy {
                answerSoon { repository.updatePetProfile(profile, newDisplayName, newPetName, newSpecies, newAvatarStyle) }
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
                    .onFailure { say(it, R.string.profile_save_failed) }
            }
        }
    }

    /**
     * Deletes the account with everything that belongs to it, here and on the server. The owner has just
     * signed in again, see [com.example.ui.auth.confirmIdentity]. [deleteSignIn] is the last step, and
     * false if it did not work.
     */
    fun deleteAccount(deleteSignIn: suspend () -> Boolean) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        if (_isDeleting.value) return
        _isDeleting.value = true
        viewModelScope.launch {
            VisitChecks.stop(appContext)
            OwnHome.forget(appContext) // or a check in the background would share the home again
            val asked = SentRequests.of(appContext, currentUserId)
            answerNow(DELETE_TIMEOUT_MS) { repository.deleteAllData(profile, asked, FamilyAsked.of(appContext, currentUserId)) }
                .onSuccess {
                    LocalData.forget(appContext)
                    val isComplete = deleteSignIn()
                    // The screen with the messages of the app is gone by now
                    Toast.makeText(
                        appContext, if (isComplete) R.string.delete_done else R.string.delete_half, Toast.LENGTH_LONG
                    ).show()
                    // If the same account comes back, it needs a new profile first
                    _setupFailed.value = true
                }
                .onFailure {
                    VisitChecks.start(appContext)
                    say(it, R.string.delete_failed)
                }
            _isDeleting.value = false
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
        const val DELETE_TIMEOUT_MS = 60_000L
    }
}

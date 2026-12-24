package com.example.ui

import android.content.Context
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.audio.KnockSoundPlayer
import com.example.data.OwnMood
import com.example.data.PetRepository
import com.example.model.AvatarStyle
import com.example.model.FriendCodeEntry
import com.example.model.FriendLink
import com.example.model.InteractionStatus
import com.example.model.PetInteraction
import com.example.model.PetMood
import com.example.model.PetSpecies
import com.example.model.ReactionType
import com.example.model.UserProfile
import com.example.notifications.VisitNotificationHelper
import com.example.visits.VisitInbox
import com.example.widget.PawsyWidgetState
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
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
    val incomingInteraction: PetInteraction? = null
)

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
                        message = "${profile.petName} ${profile.moodEnum.status}",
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
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load pet profile"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val friendsState: StateFlow<UiState<List<FriendLink>>> = repository.observeFriends(currentUserId)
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
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load friends"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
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
            emit(UiState.Error((firestoreError ?: error).localizedMessage ?: "Failed to load live feed"))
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
                    _events.tryEmit(err.localizedMessage ?: "Couldn't finish setting up your pet.")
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

        val freshIncoming = items.firstOrNull {
            it.id.isNotBlank() &&
                it.id !in seenInteractionIds &&
                it.recipientUid == currentUserId
        }
        items.forEach { if (it.id.isNotBlank()) seenInteractionIds.add(it.id) }

        if (freshIncoming != null) {
            if (VisitInbox.claim(appContext, freshIncoming)) {
                VisitNotificationHelper.showVisitNotification(appContext, freshIncoming)
            }
            triggerIncomingAnimation(freshIncoming)
        }
    }

    private fun triggerIncomingAnimation(ix: PetInteraction) {
        val type = ix.typeEnum
        val profile = (profileState.value as? UiState.Success)?.data
        if (type == ReactionType.VISIT) {
            KnockSoundPlayer.playKnock(3)
        } else {
            KnockSoundPlayer.playKnock(2)
        }
        val visitorStyle = ix.senderAvatarStyleObj
        val event = StageAnimationEvent(
            id = System.nanoTime(),
            type = type,
            displaySpecies = ix.senderSpeciesEnum,
            displayPetName = ix.senderPetName,
            note = ix.note.ifBlank { type.defaultNote },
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
            message = "${profile.petName} ${profile.moodEnum.status}",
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
            message = "${profile.petName} ${mood.status}",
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
                    _events.tryEmit("Mood set to ${mood.label}!")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn't update mood.")
                }
        }
    }

    fun triggerReaction(
        type: ReactionType,
        customNote: String = ""
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val note = customNote.trim().ifBlank { type.defaultNote }.take(100)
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
                if (type == ReactionType.VISIT) "Knocked on ${targetFriend.petName}'s screen!" else "Sent to ${targetFriend.petName}: $note"
            } else note,
            avatarStyle = profile.avatarStyleObj,
            visitorMood = profile.moodEnum,
            fromFriendLabel = if (targetFriend != null) "To ${targetFriend.petName}" else null,
            isVisitor = false
        )

        PawsyWidgetState.saveAndRefresh(
            context = appContext,
            title = profile.petName,
            message = note,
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
                    _events.tryEmit("Sent ${type.label} to ${targetFriend.petName}!")
                }.onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn't send reaction.")
                }
            }
        }
    }

    fun sendDualVisit(
        friend: FriendLink,
        attitude: ReactionType,
        customNote: String,
        keepMoodWhenVisiting: Boolean = true
    ) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        val note = customNote.trim().ifBlank { attitude.defaultNote }.take(100)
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
            note = note,
            avatarStyle = profile.avatarStyleObj,
            companionSpecies = friend.speciesEnum,
            companionAvatarStyle = friend.avatarStyleObj,
            companionName = friend.petName,
            isDualScene = true,
            visitorMood = carriedMood,
            hostMood = null,
            fromFriendLabel = "Visiting ${friend.petName}",
            isVisitor = false
        )
        PawsyWidgetState.saveAndRefresh(
            context = appContext,
            title = "${profile.petName} → ${friend.petName}",
            message = note,
            badge = attitude.label.uppercase(),
            species = profile.speciesEnum,
            avatarStyle = profile.avatarStyleObj,
            reactionType = attitude,
            isDualScene = true,
            companionSpecies = friend.speciesEnum,
            companionStyle = friend.avatarStyleObj,
            mood = null, // the friend's own mood is not known here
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
                val moodTag = if (carriedMood != null) " • ${carriedMood.label}" else ""
                _events.tryEmit("${profile.petName} visited ${friend.petName} (${attitude.label}$moodTag)!")
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Couldn't send visit.")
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
            note = "Replied to $replyTargetName: ${replyType.defaultNote}",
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
                _events.tryEmit("Sent ${replyType.label} back to $replyTargetName!")
                if (interaction.recipientUid == currentUserId) {
                    repository.markInteractionStatus(interaction, InteractionStatus.REPLIED)
                }
            }.onFailure { err ->
                _events.tryEmit(err.localizedMessage ?: "Couldn't send reply.")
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
                    _events.tryEmit(err.localizedMessage ?: "Friend code not found.")
                }
            _isBusy.value = false
        }
    }

    fun dismissLookupPreview() {
        _lookupPreview.value = null
    }

    fun confirmAddFriend(entry: FriendCodeEntry) {
        val profile = (profileState.value as? UiState.Success)?.data ?: return
        viewModelScope.launch {
            _isBusy.value = true
            repository.addFriendAndVisit(profile, entry, sendVisit = true)
                .onSuccess {
                    _lookupPreview.value = null
                    _selectedFriendUid.value = entry.ownerUid
                    _events.tryEmit("Connected! ${profile.petName} visited ${entry.petName}.")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn't connect friend.")
                }
            _isBusy.value = false
        }
    }

    fun addFriendFromIncoming(interaction: PetInteraction) {
        viewModelScope.launch {
            repository.addFriendFromInteraction(interaction)
                .onSuccess {
                    _selectedFriendUid.value = interaction.senderUid
                    _events.tryEmit("${interaction.senderPetName} is now your friend!")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn't add friend back.")
                }
        }
    }

    fun removeFriend(friendUid: String, friendPetName: String) {
        viewModelScope.launch {
            repository.removeFriend(currentUserId, friendUid)
                .onSuccess {
                    if (_selectedFriendUid.value == friendUid) {
                        _selectedFriendUid.value = null
                    }
                    _events.tryEmit("Removed $friendPetName from friends.")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn't remove friend.")
                }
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
            _isBusy.value = true
            repository.updatePetProfile(profile, newDisplayName, newPetName, newSpecies, newAvatarStyle)
                .onSuccess {
                    PawsyWidgetState.saveAndRefresh(
                        context = appContext,
                        title = newPetName.trim().ifBlank { newSpecies.defaultName },
                        message = "Updated and ready for visits!",
                        badge = profile.moodEnum.label.uppercase(),
                        species = newSpecies,
                        avatarStyle = newAvatarStyle,
                        reactionType = null,
                        mood = profile.moodEnum
                    )
                    _events.tryEmit("Saved your character profile!")
                }
                .onFailure { err ->
                    _events.tryEmit(err.localizedMessage ?: "Couldn't save character changes.")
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
            note = if (nextReaction == ReactionType.HUG) "Purrr... love those pets!" else "Yay! Tickles!",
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

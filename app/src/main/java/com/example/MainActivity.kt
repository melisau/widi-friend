package com.example

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.EmojiEmotions
import androidx.compose.material.icons.outlined.Group
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.EmojiEmotions
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.credentials.CredentialManager
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.DaysTogether
import com.example.data.PetRepository
import com.example.family.FamilyInbox
import com.example.family.FamilyOk
import com.example.family.FamilyRepository
import com.example.model.Countdown
import com.example.model.DayKind
import com.example.model.DayRhythm
import com.example.model.FriendStreak
import com.example.model.QuickWish
import com.example.model.UserProfile
import com.example.model.dayNumber
import com.example.model.sentOnDay
import com.example.pomodoro.Pomodoro
import com.example.reminders.ReminderVoice
import com.example.reminders.Reminders
import com.example.ui.FamilyViewModel
import com.example.ui.PawsyViewModel
import com.example.ui.UiState
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.Identity
import com.example.ui.auth.confirmIdentity
import com.example.ui.auth.deleteSignIn
import com.example.ui.auth.signOut
import com.example.ui.components.BirthdayCelebration
import com.example.ui.components.FamilyOkButton
import com.example.ui.components.LoadFailed
import com.example.ui.components.OfflineBanner
import com.example.ui.components.VisitPickerSheet
import com.example.ui.components.rememberIsOnline
import com.example.ui.components.pageGlow
import com.example.ui.components.rememberNow
import com.example.ui.components.rememberWidgetState
import com.example.ui.screens.FamilyScreen
import com.example.ui.screens.FriendHomeScreen
import com.example.ui.screens.FriendsScreen
import com.example.ui.screens.HomePetScreen
import com.example.ui.screens.IntroScreen
import com.example.ui.screens.LiveFeedScreen
import com.example.ui.screens.PrivacyScreen
import com.example.ui.screens.ProfileWidgetScreen
import com.example.ui.screens.familySection
import com.example.ui.theme.PawsyTheme
import com.example.visits.RequestInbox
import com.example.visits.VisitChecks
import com.example.visits.VisitPush
import com.example.weather.LocalWeather
import com.example.widget.PawsyWidgetState
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import java.util.TimeZone

private enum class PawsyTab(
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    PET(R.string.nav_pet, Icons.Rounded.EmojiEmotions, Icons.Outlined.EmojiEmotions, "nav_tab_pet"),
    FRIENDS(R.string.nav_friends, Icons.Rounded.Group, Icons.Outlined.Group, "nav_tab_friends"),
    FEED(R.string.nav_feed, Icons.Rounded.Bolt, Icons.Outlined.Bolt, "nav_tab_feed"),
    WIDGET(R.string.nav_profile, Icons.Rounded.Widgets, Icons.Outlined.Widgets, "nav_tab_widget")
}

class MainActivity : ComponentActivity() {

    private var pendingWidgetReaction by mutableStateOf<String?>(null)
    private var friendsAsked by mutableStateOf(false)
    private var homeAsked by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        pendingWidgetReaction = intent?.getStringExtra(PawsyWidgetState.EXTRA_REACTION_TYPE)
        // Not again after a turn of the phone
        friendsAsked = savedInstanceState == null && intent?.getBooleanExtra(EXTRA_OPEN_FRIENDS, false) == true
        homeAsked = intent?.getStringExtra(EXTRA_OPEN_HOME)?.takeIf { savedInstanceState == null }

        setContent {
            PawsyTheme {
                AppNavigation(
                    pendingWidgetReaction = pendingWidgetReaction,
                    onConsumeWidgetReaction = { pendingWidgetReaction = null },
                    friendsAsked = friendsAsked,
                    onFriendsOpened = { friendsAsked = false },
                    homeAsked = homeAsked,
                    onHomeOpened = { homeAsked = null }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingWidgetReaction = intent.getStringExtra(PawsyWidgetState.EXTRA_REACTION_TYPE)
        if (intent.getBooleanExtra(EXTRA_OPEN_FRIENDS, false)) friendsAsked = true
        intent.getStringExtra(EXTRA_OPEN_HOME)?.let { homeAsked = it }
    }

    companion object {
        /** Opens the friend list, for the notification about a friend request. */
        const val EXTRA_OPEN_FRIENDS = "com.example.extra.OPEN_FRIENDS"

        /** Opens the home of the friend with this uid, for the loved one on the widget. */
        const val EXTRA_OPEN_HOME = "com.example.extra.OPEN_HOME"
    }
}

@Composable
fun AppNavigation(
    pendingWidgetReaction: String?,
    onConsumeWidgetReaction: () -> Unit,
    friendsAsked: Boolean,
    onFriendsOpened: () -> Unit,
    homeAsked: String?,
    onHomeOpened: () -> Unit
) {
    val auth = remember { Firebase.auth }
    var currentUser by remember { mutableStateOf(auth.currentUser) }

    DisposableEffect(auth) {
        val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
            currentUser = firebaseAuth.currentUser
        }
        auth.addAuthStateListener(listener)
        onDispose { auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(onAuthSuccess = { currentUser = auth.currentUser })
    } else {
        val uid = user.uid
        val displayNameHint = user.displayName ?: "Friend"
        key(uid) {
            PawsyAppContent(
                currentUserId = uid,
                displayNameHint = displayNameHint,
                pendingWidgetReaction = pendingWidgetReaction,
                onConsumeWidgetReaction = onConsumeWidgetReaction,
                friendsAsked = friendsAsked,
                onFriendsOpened = onFriendsOpened,
                homeAsked = homeAsked,
                onHomeOpened = onHomeOpened
            )
        }
    }
}

@Composable
private fun PawsyAppContent(
    currentUserId: String,
    displayNameHint: String,
    pendingWidgetReaction: String?,
    onConsumeWidgetReaction: () -> Unit,
    friendsAsked: Boolean,
    onFriendsOpened: () -> Unit,
    homeAsked: String?,
    onHomeOpened: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: PawsyViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val dbId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(dbId)
                PawsyViewModel(
                    repository = PetRepository(db),
                    currentUserId = currentUserId,
                    displayNameHint = displayNameHint,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val familyViewModel: FamilyViewModel = viewModel(
        key = "family_$currentUserId",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) { "APPLICATION_KEY missing from CreationExtras" }
                val db = FirebaseFirestore.getInstance(app.getString(R.string.firestore_database_id))
                FamilyViewModel(FamilyRepository(db), currentUserId, app.applicationContext)
            }
        }
    )

    val profileState by viewModel.profileState.collectAsStateWithLifecycle()
    val friendsState by viewModel.friendsState.collectAsStateWithLifecycle()
    val friendStatuses by viewModel.friendStatuses.collectAsStateWithLifecycle()
    val friendHomes by viewModel.friendHomes.collectAsStateWithLifecycle()
    val sharedDays by viewModel.sharedDays.collectAsStateWithLifecycle()
    val friendRequests by viewModel.friendRequests.collectAsStateWithLifecycle()
    val blockedUsers by viewModel.blockedUsers.collectAsStateWithLifecycle()
    val interactionsState by viewModel.interactionsState.collectAsStateWithLifecycle()
    val selectedFriendUid by viewModel.selectedFriendUid.collectAsStateWithLifecycle()
    val activeAnimation by viewModel.activeAnimation.collectAsStateWithLifecycle()
    val lookupPreview by viewModel.lookupPreview.collectAsStateWithLifecycle()
    val setupFailed by viewModel.setupFailed.collectAsStateWithLifecycle()
    val introPending by viewModel.introPending.collectAsStateWithLifecycle()
    val isDeleting by viewModel.isDeleting.collectAsStateWithLifecycle()
    val celebration by viewModel.celebration.collectAsStateWithLifecycle()
    val isBusy by viewModel.isBusy.collectAsStateWithLifecycle()

    val allFamilies by familyViewModel.groups.collectAsStateWithLifecycle()
    val askedFamilies by familyViewModel.asked.collectAsStateWithLifecycle()
    val isFamilyBusy by familyViewModel.isBusy.collectAsStateWithLifecycle()
    val familyOk by remember { FamilyOk.observe(context.applicationContext) }.collectAsStateWithLifecycle()
    val families = remember(allFamilies, blockedUsers) {
        allFamilies?.map { group -> group.without(blockedUsers.map { it.blockedUid }.toSet()) }
    }

    var currentTab by rememberSaveable { mutableStateOf(PawsyTab.PET) }
    var openHomeUid by rememberSaveable { mutableStateOf<String?>(null) }
    var openFamilyCode by rememberSaveable { mutableStateOf<String?>(null) }
    var showPrivacy by rememberSaveable { mutableStateOf(false) }
    var showVisitSheet by rememberSaveable { mutableStateOf(false) }
    var visitInitialFriendUid by rememberSaveable { mutableStateOf<String?>(null) }
    // What was typed or opened on a tab is still there when coming back to it
    val tabStates = rememberSaveableStateHolder()
    val isOnline by rememberIsOnline()
    val snackbarHostState = remember { SnackbarHostState() }

    // Request POST_NOTIFICATIONS permission once on Android 13+ so "I'm here!" arrival alerts work
    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { /* Gracefully continue whether granted or declined */ }

    LaunchedEffect(Unit) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    LaunchedEffect(currentUserId) {
        VisitChecks.start(context.applicationContext)
        VisitPush.start(context.applicationContext, currentUserId)
    }

    val lifecycle = LocalLifecycleOwner.current.lifecycle
    LaunchedEffect(lifecycle) {
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            Reminders.deliver(context.applicationContext) // sets the alarm again if the phone had stopped the app
            Pomodoro.deliver(context.applicationContext)
            ReminderVoice.prepare(context.applicationContext) // the language or the character may be another one
            LocalWeather.followPhone(context.applicationContext)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.events.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    LaunchedEffect(familyViewModel) {
        familyViewModel.events.collect { message -> snackbarHostState.showSnackbar(message) }
    }

    LaunchedEffect(pendingWidgetReaction, profileState) {
        if (!pendingWidgetReaction.isNullOrBlank() && profileState is UiState.Success) {
            currentTab = PawsyTab.PET
            viewModel.triggerExternalWidgetReaction(pendingWidgetReaction)
            onConsumeWidgetReaction()
        }
    }

    BackHandler(enabled = currentTab != PawsyTab.PET) {
        currentTab = PawsyTab.PET
    }

    val profile: UserProfile? = (profileState as? UiState.Success)?.data
    val friends = (friendsState as? UiState.Success)?.data.orEmpty()
    // Visits only reach friends who approved the friendship
    val visitableFriends = friends.filter { friendStatuses[it.friendUid]?.needsApproval != true }
    val interactions = (interactionsState as? UiState.Success)?.data.orEmpty()
    val now by rememberNow()
    val today = dayNumber(now)
    val streaks = remember(interactions, today) {
        FriendStreak.of(interactions, currentUserId, today) { it.sentOnDay(now) }
    }
    // Closes by itself when the friendship ends
    val openHome = visitableFriends.firstOrNull { it.friendUid == openHomeUid }?.takeIf { currentTab == PawsyTab.FRIENDS }

    val openFamily = families?.firstOrNull { it.family.code == openFamilyCode }?.takeIf { currentTab == PawsyTab.FRIENDS }
    val waiting = friendRequests.size + families.orEmpty().sumOf { it.requests.size }
    val daysTogether = remember(visitableFriends, friendHomes, sharedDays) {
        DaysTogether.merge(DaysTogether.of(context, currentUserId), visitableFriends, friendHomes, sharedDays)
    }
    if (friendsState is UiState.Success && !isDeleting) LaunchedEffect(daysTogether) {
        DaysTogether.save(context.applicationContext, currentUserId, daysTogether)
    }

    val isOwnBirthday = profile?.birthdayDate?.isOn(now) == true
    val birthdayFriends = visitableFriends.filter { friendHomes[it.friendUid]?.birthdayDate?.isOn(now) == true }
    val wished = remember(interactions, today) {
        interactions.filter {
            it.senderUid == currentUserId && it.note == QuickWish.BIRTHDAY.message && it.sentOnDay(now) == today
        }.map { it.recipientUid }.toSet()
    }
    // By itself once: the own one when the app is opened, a friend's in their home
    if (profile != null && isOwnBirthday && !introPending && !isDeleting) LaunchedEffect(today) {
        viewModel.celebrateOnce(currentUserId, profile.petName, today)
    }
    openHome?.takeIf { it in birthdayFriends }?.let { friend ->
        LaunchedEffect(friend.friendUid, today) { viewModel.celebrateOnce(friend.friendUid, friend.petName, today) }
    }

    fun openTab(tab: PawsyTab) {
        currentTab = tab
        openHomeUid = null
        openFamilyCode = null
        showPrivacy = false
    }

    LaunchedEffect(friendsAsked) {
        if (friendsAsked) {
            openTab(PawsyTab.FRIENDS)
            showVisitSheet = false
            onFriendsOpened()
        }
    }

    LaunchedEffect(homeAsked) {
        if (homeAsked != null) {
            openTab(PawsyTab.FRIENDS)
            openHomeUid = homeAsked
            showVisitSheet = false
            onHomeOpened()
        }
    }

    // Requests on the screen need no notification any more
    val requestsShown = currentTab == PawsyTab.FRIENDS && openHome == null && openFamily == null
    LaunchedEffect(lifecycle, friendRequests, requestsShown) {
        if (requestsShown) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            RequestInbox.seen(context.applicationContext, currentUserId, friendRequests)
        }
    }

    val familyShown = requestsShown || openFamily != null
    LaunchedEffect(lifecycle, families, familyShown) {
        if (familyShown) lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            FamilyInbox.seen(context.applicationContext, currentUserId, families.orEmpty())
        }
    }

    BackHandler(enabled = openHome != null) { openHomeUid = null }
    BackHandler(enabled = openFamily != null) { openFamilyCode = null }

    if (profile != null && !isDeleting) {
        KeepHomeShared(profile, viewModel::shareHome)
        LaunchedEffect(profile, families) {
            familyViewModel.keepLook(profile, families.orEmpty().flatMap { it.members })
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val showsTabs = !isDeleting && !(introPending && profile != null)
        val useRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (showsTabs && !useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest
                    ) {
                        PawsyTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { openTab(tab) },
                                icon = {
                                    TabIcon(tab, selected, if (tab == PawsyTab.FRIENDS) waiting else 0)
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = NavigationBarItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .pageGlow()
                    .padding(innerPadding)
            ) {
                if (showsTabs && useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        PawsyTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { openTab(tab) },
                                icon = {
                                    TabIcon(tab, selected, if (tab == PawsyTab.FRIENDS) waiting else 0)
                                },
                                label = { Text(stringResource(tab.labelRes)) },
                                colors = NavigationRailItemDefaults.colors(
                                    indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                    selectedTextColor = MaterialTheme.colorScheme.onSurface
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Column(modifier = Modifier.weight(1f).fillMaxSize()) {
                    OfflineBanner(isOnline)
                    when {
                        isDeleting -> Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically)
                        ) {
                            CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                            Text(stringResource(R.string.delete_running), color = MaterialTheme.colorScheme.onBackground)
                        }
                        profile == null -> Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            val error = profileState as? UiState.Error
                            if (error != null || setupFailed) {
                                LoadFailed(error?.message ?: stringResource(R.string.setup_failed), viewModel::retry)
                            } else CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                        }
                        introPending -> IntroScreen(profile, viewModel::updateMyPet, viewModel::finishIntro)
                        else -> {
                            tabStates.SaveableStateProvider(currentTab.name) { when (currentTab) {
                                PawsyTab.PET -> HomePetScreen(
                                    profile = profile,
                                    friends = visitableFriends,
                                    selectedFriendUid = selectedFriendUid,
                                    activeEvent = activeAnimation,
                                    onSelectFriend = viewModel::selectFriendTarget,
                                    onSelectMood = viewModel::setMyMood,
                                    onTriggerReaction = { type, note ->
                                        viewModel.triggerReaction(type, note)
                                    },
                                    onPetTapped = viewModel::onPetTapped,
                                    onDismissVisitor = viewModel::clearActiveAnimation,
                                    onAddVisitorAsFriend = {
                                        activeAnimation?.incomingInteraction?.let { ix ->
                                            viewModel.addFriendFromIncoming(ix)
                                        }
                                    },
                                    onReplyVisitor = { type ->
                                        activeAnimation?.incomingInteraction?.let { ix ->
                                            viewModel.replyToInteraction(ix, type)
                                        }
                                    },
                                    onOpenVisitPicker = {
                                        visitInitialFriendUid = selectedFriendUid ?: visitableFriends.firstOrNull()?.friendUid
                                        showVisitSheet = true
                                    },
                                    onGoToFriends = { currentTab = PawsyTab.FRIENDS },
                                    friendsLoaded = friendsState is UiState.Success,
                                    streaks = streaks,
                                    onKeepStreak = { friend ->
                                        visitInitialFriendUid = friend.friendUid
                                        showVisitSheet = true
                                    },
                                    isOwnBirthday = isOwnBirthday,
                                    birthdayFriends = birthdayFriends,
                                    wishedFriends = wished,
                                    onWish = viewModel::wishHappyBirthday,
                                    onCelebrate = viewModel::celebrate,
                                    familyOk = familyOk?.takeIf { it.hasFamily }?.let { state ->
                                        { FamilyOkButton(state, onClick = { FamilyOk.send(context.applicationContext) }) }
                                    },
                                    // A birthday has its own card on the day itself
                                    countdowns = Countdown.upcoming(daysTogether, today)
                                        .filterNot { it.kind == DayKind.BIRTHDAY && it.isToday },
                                    onOpenFriend = { uid ->
                                        currentTab = PawsyTab.FRIENDS
                                        openHomeUid = uid
                                    }
                                )
                                PawsyTab.FRIENDS -> if (openHome != null) FriendHomeScreen(
                                    friend = openHome,
                                    home = friendHomes[openHome.friendUid],
                                    activeEvent = activeAnimation?.takeIf { it.isWith(openHome.friendUid) },
                                    onBack = { openHomeUid = null },
                                    onSend = { type -> viewModel.sendDualVisit(openHome, type, "") },
                                    onOpenVisitPicker = {
                                        visitInitialFriendUid = openHome.friendUid
                                        showVisitSheet = true
                                    },
                                    onDismissEvent = viewModel::clearActiveAnimation,
                                    onReplyVisitor = { type ->
                                        viewModel.sendDualVisit(
                                            openHome, type, "", replyTo = activeAnimation?.incomingInteraction
                                        )
                                    },
                                    streak = streaks[openHome.friendUid],
                                    isBirthday = openHome in birthdayFriends,
                                    isWished = openHome.friendUid in wished,
                                    onWish = { viewModel.wishHappyBirthday(openHome) },
                                    onCelebrate = { viewModel.celebrate(openHome.petName) },
                                    days = daysTogether.firstOrNull { it.uid == openHome.friendUid },
                                    onSetDay = { kind, day -> viewModel.setSharedDay(openHome, kind, day) }
                                ) else if (openFamily != null) FamilyScreen(
                                    group = openFamily,
                                    ownUid = currentUserId,
                                    friendUids = friends.map { it.friendUid }.toSet(),
                                    ok = familyOk,
                                    isBusy = isFamilyBusy,
                                    onBack = { openFamilyCode = null },
                                    onOk = { FamilyOk.send(context.applicationContext) },
                                    onOpenHome = { uid ->
                                        openFamilyCode = null
                                        openHomeUid = uid
                                    },
                                    onAddFriend = { viewModel.addPerson(it.asPerson()) },
                                    onBlock = { viewModel.blockPerson(it.asPerson()) },
                                    onRemove = { familyViewModel.remove(openFamily.family, it) },
                                    onLeave = { familyViewModel.leave(openFamily.family) }
                                ) else FriendsScreen(
                                    profile = profile,
                                    friends = friends,
                                    friendStatuses = friendStatuses,
                                    requests = friendRequests,
                                    blocked = blockedUsers,
                                    lookupPreview = lookupPreview,
                                    isBusy = isBusy,
                                    onLookupCode = viewModel::lookupFriend,
                                    onConfirmAddFriend = viewModel::confirmAddFriend,
                                    onDismissPreview = viewModel::dismissLookupPreview,
                                    onOpenHome = { friend -> openHomeUid = friend.friendUid },
                                    onOpenVisitForFriend = { friend ->
                                        visitInitialFriendUid = friend.friendUid
                                        showVisitSheet = true
                                    },
                                    onSendToFriend = { friend, reaction ->
                                        viewModel.selectFriendTarget(friend.friendUid)
                                        viewModel.triggerReaction(reaction)
                                        currentTab = PawsyTab.PET
                                    },
                                    onRemoveFriend = { friend ->
                                        viewModel.removeFriend(friend.friendUid, friend.petName)
                                    },
                                    onRequestApproval = viewModel::requestApproval,
                                    onAcceptRequest = viewModel::acceptFriendRequest,
                                    onDeclineRequest = viewModel::declineFriendRequest,
                                    onBlockFriend = viewModel::blockFriend,
                                    onBlockRequester = viewModel::blockRequester,
                                    onUnblock = viewModel::unblock,
                                    loadState = friendsState,
                                    onRetry = viewModel::retry,
                                    streaks = streaks,
                                    onJoinFamily = { code -> familyViewModel.ask(profile, code) },
                                    family = {
                                        familySection(
                                            groups = families,
                                            asked = askedFamilies,
                                            isBusy = isFamilyBusy,
                                            onCreate = { name -> familyViewModel.create(profile, name) },
                                            onOpen = { openFamilyCode = it.code },
                                            onTakeBack = familyViewModel::takeBack,
                                            onLetIn = { family, request -> familyViewModel.letIn(family.code, request) },
                                            onDecline = { family, request -> familyViewModel.decline(family.code, request) }
                                        )
                                    }
                                )
                                PawsyTab.FEED -> LiveFeedScreen(
                                    currentUserId = currentUserId,
                                    interactions = interactions,
                                    onReply = { ix, reaction ->
                                        viewModel.replyToInteraction(ix, reaction)
                                        currentTab = PawsyTab.PET
                                    },
                                    loadState = interactionsState,
                                    onRetry = viewModel::retry
                                )
                                PawsyTab.WIDGET -> if (showPrivacy) PrivacyScreen(onBack = { showPrivacy = false }) else ProfileWidgetScreen(
                                    profile = profile,
                                    isBusy = isBusy,
                                    onSaveProfile = viewModel::updateMyPet,
                                    onSetBirthday = viewModel::setBirthday,
                                    friends = visitableFriends,
                                    onChooseLovedOne = viewModel::chooseLovedOne,
                                    onSignOut = {
                                        VisitChecks.stop(context.applicationContext)
                                        FamilyOk.forget(context.applicationContext)
                                        signOut(
                                            credentialManager, scope,
                                            beforeSignOut = { VisitPush.stop(context.applicationContext, currentUserId) }
                                        )
                                    },
                                    onOpenPrivacy = { showPrivacy = true },
                                    onDeleteAccount = {
                                        scope.launch {
                                            when (confirmIdentity(context, credentialManager)) {
                                                Identity.CONFIRMED -> viewModel.deleteAccount { deleteSignIn(context.applicationContext) }
                                                Identity.CANCELLED -> Unit
                                                Identity.FAILED ->
                                                    snackbarHostState.showSnackbar(context.getString(R.string.delete_not_confirmed))
                                            }
                                        }
                                    }
                                )
                            } }
                        }
                    }
                }
            }
        }

        if (showVisitSheet && profile != null) {
            VisitPickerSheet(
                profile = profile,
                friends = visitableFriends,
                initialFriendUid = visitInitialFriendUid,
                onDismiss = { showVisitSheet = false },
                onConfirmVisit = { friend, attitude, note, keepMood ->
                    showVisitSheet = false
                    viewModel.sendDualVisit(friend, attitude, note, keepMood)
                    // In the friend's home the visit plays right there
                    if (openHome?.friendUid != friend.friendUid) currentTab = PawsyTab.PET
                }
            )
        }

        celebration?.let { name -> BirthdayCelebration(name, onDone = viewModel::endCelebration) }
    }
}

/** With the number of things that wait for an answer there. */
@Composable
private fun TabIcon(tab: PawsyTab, selected: Boolean, waiting: Int) {
    val waitingText = if (waiting > 0) stringResource(R.string.friend_requests_title, waiting) else null
    BadgedBox(
        badge = {
            if (waitingText != null) Badge(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary,
                modifier = Modifier.clearAndSetSemantics { contentDescription = waitingText }.testTag("${tab.testTag}_badge")
            ) { Text("$waiting") }
        }
    ) {
        Icon(
            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
            contentDescription = stringResource(tab.labelRes)
        )
    }
}

/** Shares the home whenever friends would see something else: character, birthday, mood, hour, clock or weather. */
@Composable
private fun KeepHomeShared(profile: UserProfile, onShare: (UserProfile) -> Unit) {
    val widget by rememberWidgetState()
    val now by rememberNow()
    val mood = DayRhythm.shownMood(profile.moodEnum, widget.moodAt, now)
    val utcOffset = TimeZone.getDefault().getOffset(now) // after a flight, or when summer time begins
    LaunchedEffect(profile.petName, profile.petSpecies, profile.avatarStyle, profile.birthday, mood, widget.weatherEffect, utcOffset) {
        onShare(profile)
    }
}

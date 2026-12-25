package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Settings
import com.example.ui.icons.AppIcons
import com.example.ui.icons.AppOutlinedIcons
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.audio.TtsPlaybackController
import com.example.auth.signOutUser
import com.example.data.local.LocalLibraryManager
import com.example.data.local.PreferencesRepository
import com.example.data.local.ReaderDatabase
import com.example.data.local.ReaderPreferences
import com.example.data.remote.CloudLibraryRepository
import com.example.model.NightModePreference
import com.example.model.UiState
import com.example.ui.components.FloatingVinylOrb
import com.example.ui.components.PaperTextureBackground
import com.example.ui.components.VinylOrbTheme
import com.example.ui.screens.BookshelfScreen
import com.example.ui.screens.NotebookScreen
import com.example.ui.screens.ReaderScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.theme.EchoReaderTheme
import com.example.viewmodel.LibraryViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val prefsRepo = remember { PreferencesRepository(applicationContext) }
            val prefs by prefsRepo.preferences.collectAsStateWithLifecycle(
                initialValue = ReaderPreferences()
            )
            EchoReaderTheme(nightModePreference = prefs.nightMode) {
                AppNavigation(prefsRepo = prefsRepo)
            }
        }
    }
}

@Composable
private fun AppNavigation(
    prefsRepo: PreferencesRepository
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val uid = currentUser?.uid
    key(uid ?: "guest") {
        EchoReaderApp(
            currentUserId = uid,
            userEmail = currentUser?.email,
            prefsRepo = prefsRepo,
            onRefreshAuth = { currentUser = Firebase.auth.currentUser }
        )
    }
}

@Composable
private fun EchoReaderApp(
    currentUserId: String?,
    userEmail: String?,
    prefsRepo: PreferencesRepository,
    onRefreshAuth: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModelKey = currentUserId ?: "guest"
    val viewModel: LibraryViewModel = viewModel(
        key = viewModelKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                val cloudRepo = CloudLibraryRepository(db)
                val dao = ReaderDatabase.getInstance(app).localBookDao()
                val localManager = LocalLibraryManager(app, dao)

                lateinit var vmRef: LibraryViewModel
                val ttsController = TtsPlaybackController(app) { bookId, chIdx, paraIdx, chTitle, totalCh ->
                    vmRef.syncProgressFromTts(bookId, chIdx, paraIdx, chTitle, totalCh)
                }
                vmRef = LibraryViewModel(
                    cloudRepo = cloudRepo,
                    localManager = localManager,
                    prefsRepo = prefsRepo,
                    ttsController = ttsController,
                    currentUserId = currentUserId
                )
                vmRef
            }
        }
    )

    val booksState by viewModel.booksState.collectAsStateWithLifecycle()
    val bookmarksState by viewModel.bookmarksState.collectAsStateWithLifecycle()
    val notesState by viewModel.notesState.collectAsStateWithLifecycle()
    val prefs by viewModel.prefsState.collectAsStateWithLifecycle()
    val ttsState by viewModel.ttsState.collectAsStateWithLifecycle()
    val activeReader by viewModel.activeReader.collectAsStateWithLifecycle()
    val isImporting by viewModel.isImporting.collectAsStateWithLifecycle()
    val statusMessage by viewModel.statusMessage.collectAsStateWithLifecycle()
    val showMiniPlayerOnHome by viewModel.showMiniPlayerOnHome.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(statusMessage) {
        statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.dismissStatusMessage()
        }
    }
    LaunchedEffect(ttsState.errorMessage) {
        ttsState.errorMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val openDocumentLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        if (uri != null) {
            viewModel.importBookFromUri(uri)
        }
    }
    val launchImportPicker = {
        openDocumentLauncher.launch(
            arrayOf(
                "application/epub+zip",
                "application/pdf",
                "application/msword",
                "application/vnd.openxmlformats-officedocument.wordprocessingml.document",
                "text/plain",
                "text/markdown",
                "text/x-markdown",
                "application/octet-stream",
                "*/*"
            )
        )
    }

    val readerSession = activeReader
    if (readerSession != null) {
        val allBookmarks = (bookmarksState as? UiState.Success)?.data.orEmpty()
        val allNotes = (notesState as? UiState.Success)?.data.orEmpty()
        val bookBookmarks = remember(allBookmarks, readerSession.bookId) {
            allBookmarks.filter { it.bookId == readerSession.bookId }
        }
        val bookNotes = remember(allNotes, readerSession.bookId) {
            allNotes.filter { it.bookId == readerSession.bookId }
        }

        ReaderScreen(
            session = readerSession,
            prefs = prefs,
            ttsState = ttsState,
            bookBookmarks = bookBookmarks,
            bookNotes = bookNotes,
            onClose = { viewModel.closeReader() },
            onSelectChapter = { viewModel.selectChapter(it) },
            onStartFromBeginning = { viewModel.startListeningFromBeginning() },
            onJumpToPosition = { ch, para, playAudio ->
                viewModel.jumpToPosition(ch, para, playAudio)
            },
            onUpdatePosition = { ch, para -> viewModel.updateCurrentReadingPosition(ch, para) },
            onTogglePlayPause = { viewModel.toggleTtsPlayPause() },
            onPlayFromParagraph = { ch, para -> viewModel.playFromParagraph(ch, para) },
            onPreviousChapter = { viewModel.previousChapter() },
            onNextChapter = { viewModel.nextChapter() },
            onToggleBookmark = { ch, para -> viewModel.toggleBookmark(ch, para) },
            onDeleteBookmark = { viewModel.deleteBookmark(it) },
            onSaveNote = { ch, para, text, content, color ->
                viewModel.saveHighlightNote(ch, para, text, content, color)
            },
            onDeleteNote = { viewModel.deleteHighlightNote(it) },
            onSetTheme = { viewModel.setReaderTheme(it) },
            onSetFontSize = { viewModel.setFontSize(it) },
            onSetLineHeight = { viewModel.setLineHeight(it) },
            onSetSpeechRate = { viewModel.setSpeechRate(it) },
            onSetSleepTimer = { viewModel.setSleepTimer(it) },
            onSetDisplayMode = { viewModel.setDisplayMode(it) },
            onSetAutoScrollSpeed = { viewModel.setAutoScrollSpeed(it) },
            onSetAutoTurnSeconds = { viewModel.setAutoTurnSeconds(it) },
            onSetListeningMode = { viewModel.setListeningMode(it) }
        )
        return
    }

    var selectedTab by remember { mutableIntStateOf(0) }
    val systemDark = isSystemInDarkTheme()
    val isDarkTheme = when (prefs.nightMode) {
        NightModePreference.SYSTEM -> systemDark
        NightModePreference.DAY -> false
        NightModePreference.NIGHT -> true
    }
    val navBarBgColor = if (isDarkTheme) {
        Color(0xFF121110).copy(alpha = 0.82f)
    } else {
        Color(0xFFF5F0E6).copy(alpha = 0.82f)
    }
    val navDividerColor = if (isDarkTheme) {
        Color.White.copy(alpha = 0.08f)
    } else {
        Color(0xFF78716C).copy(alpha = 0.14f)
    }
    val navSelectedIconColor = if (isDarkTheme) Color(0xFFF5F0E6) else Color(0xFF1C1917)
    val navUnselectedIconColor = Color(0xFF78716C)

    PaperTextureBackground(isDarkTheme = isDarkTheme) {
        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useNavRail = maxWidth >= 720.dp

            Scaffold(
                containerColor = Color.Transparent,
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets(0, 0, 0, 0),
            bottomBar = {
                if (!useNavRail) {
                    Column {
                        HorizontalDivider(
                            thickness = 0.5.dp,
                            color = navDividerColor
                        )
                        NavigationBar(
                            containerColor = navBarBgColor,
                            tonalElevation = 0.dp
                        ) {
                            val navItemColors = NavigationBarItemDefaults.colors(
                                selectedIconColor = navSelectedIconColor,
                                unselectedIconColor = navUnselectedIconColor,
                                indicatorColor = Color.Transparent
                            )
                            NavigationBarItem(
                                selected = selectedTab == 0,
                                onClick = { selectedTab = 0 },
                                icon = {
                                    Icon(
                                        if (selectedTab == 0) AppIcons.Book else AppOutlinedIcons.BookOutlined,
                                        contentDescription = stringResource(R.string.nav_bookshelf)
                                    )
                                },
                                alwaysShowLabel = false,
                                colors = navItemColors,
                                modifier = Modifier.testTag("nav_bookshelf")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 1,
                                onClick = { selectedTab = 1 },
                                icon = {
                                    Icon(
                                        if (selectedTab == 1) AppIcons.EditNote else AppOutlinedIcons.EditNoteOutlined,
                                        contentDescription = stringResource(R.string.nav_notebook)
                                    )
                                },
                                alwaysShowLabel = false,
                                colors = navItemColors,
                                modifier = Modifier.testTag("nav_notebook")
                            )
                            NavigationBarItem(
                                selected = selectedTab == 2,
                                onClick = { selectedTab = 2 },
                                icon = {
                                    Icon(
                                        if (selectedTab == 2) Icons.Filled.Settings else Icons.Outlined.Settings,
                                        contentDescription = stringResource(R.string.nav_settings)
                                    )
                                },
                                alwaysShowLabel = false,
                                colors = navItemColors,
                                modifier = Modifier.testTag("nav_settings")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    val railColors = NavigationRailItemDefaults.colors(
                        selectedIconColor = navSelectedIconColor,
                        unselectedIconColor = navUnselectedIconColor,
                        indicatorColor = Color.Transparent
                    )
                    NavigationRail(
                        containerColor = navBarBgColor,
                        modifier = Modifier.fillMaxHeight()
                    ) {
                        NavigationRailItem(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            icon = {
                                Icon(
                                    if (selectedTab == 0) AppIcons.Book else AppOutlinedIcons.BookOutlined,
                                    contentDescription = stringResource(R.string.nav_bookshelf)
                                )
                            },
                            alwaysShowLabel = false,
                            colors = railColors
                        )
                        NavigationRailItem(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            icon = {
                                Icon(
                                    if (selectedTab == 1) AppIcons.EditNote else AppOutlinedIcons.EditNoteOutlined,
                                    contentDescription = stringResource(R.string.nav_notebook)
                                )
                            },
                            alwaysShowLabel = false,
                            colors = railColors
                        )
                        NavigationRailItem(
                            selected = selectedTab == 2,
                            onClick = { selectedTab = 2 },
                            icon = {
                                Icon(
                                    if (selectedTab == 2) Icons.Filled.Settings else Icons.Outlined.Settings,
                                    contentDescription = stringResource(R.string.nav_settings)
                                )
                            },
                            alwaysShowLabel = false,
                            colors = railColors
                        )
                    }
                }

                Box(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Column(
                        modifier = Modifier
                            .widthIn(max = 960.dp)
                            .fillMaxSize()
                    ) {
                        Box(modifier = Modifier.weight(1f)) {
                            when (selectedTab) {
                                0 -> BookshelfScreen(
                                    booksState = booksState,
                                    isImporting = isImporting,
                                    onImportLocalBook = launchImportPicker,
                                    onOpenBook = { item, autoPlay ->
                                        viewModel.openBook(item, autoPlayTts = autoPlay)
                                    },
                                    onDeleteBook = { viewModel.deleteBook(it) },
                                    isDarkTheme = isDarkTheme,
                                    isPlayingAudio = ttsState.isPlaying
                                )
                                1 -> NotebookScreen(
                                    booksState = booksState,
                                    notesState = notesState,
                                    bookmarksState = bookmarksState,
                                    onJumpToBookPosition = { bookId, ch, para ->
                                        viewModel.openBookById(
                                            bookId = bookId,
                                            targetChapterIndex = ch,
                                            targetParagraphIndex = para
                                        )
                                    },
                                    onListenFromBookPosition = { bookId, ch, para ->
                                        viewModel.openBookById(
                                            bookId = bookId,
                                            targetChapterIndex = ch,
                                            targetParagraphIndex = para,
                                            autoPlayTts = true,
                                            listeningMode = true
                                        )
                                    },
                                    onCreatePersonalNote = { title, content ->
                                        viewModel.createPersonalNote(title, content)
                                    },
                                    onUpdateNote = { note, content, color, newTitle ->
                                        viewModel.updateExistingNote(note, content, color, newTitle)
                                    },
                                    onDeleteNote = { viewModel.deleteHighlightNote(it) },
                                    onDeleteBookmark = { viewModel.deleteBookmark(it) }
                                )
                                2 -> SettingsScreen(
                                    isSignedIn = currentUserId != null,
                                    userEmail = userEmail,
                                    prefs = prefs,
                                    onSetNightMode = { viewModel.setNightMode(it) },
                                    onSetReaderTheme = { viewModel.setReaderTheme(it) },
                                    onSetSpeechRate = { viewModel.setSpeechRate(it) },
                                    onSetDisplayMode = { viewModel.setDisplayMode(it) },
                                    onClearLocalCache = { viewModel.clearLocalCache() },
                                    onDeleteAllUserData = { viewModel.deleteAllUserData() },
                                    onSignInSuccess = onRefreshAuth,
                                    onSignOut = {
                                        viewModel.closeReader()
                                        signOutUser(credentialManager, scope, onSignOutComplete = onRefreshAuth)
                                    }
                                )
                            }
                        }
                    }

                    val activeAudioBookId = ttsState.activeBookId
                    if (showMiniPlayerOnHome && activeAudioBookId != null) {
                        val activeAudioBook = remember(booksState, activeAudioBookId) {
                            (booksState as? UiState.Success)?.data?.firstOrNull {
                                it.sync.id == activeAudioBookId
                            }
                        }
                        FloatingVinylOrb(
                            isPlaying = ttsState.isPlaying,
                            progress = ttsState.progressPercent.coerceIn(0f, 1f),
                            playbackRate = ttsState.speechRate,
                            theme = if (isDarkTheme) VinylOrbTheme.NIGHT else VinylOrbTheme.PAPER,
                            coverUrl = activeAudioBook?.localCoverPath,
                            bookTitle = ttsState.activeBookTitle,
                            onTogglePlay = { viewModel.toggleTtsPlayPause() },
                            onLongPressOpenReader = {
                                viewModel.openBookById(
                                    bookId = activeAudioBookId,
                                    targetChapterIndex = ttsState.currentChapterIndex,
                                    targetParagraphIndex = ttsState.currentParagraphIndex,
                                    autoPlayTts = ttsState.isPlaying,
                                    listeningMode = true
                                )
                            },
                            anchorHorizontalMargin = 18.dp,
                            anchorBottomPadding = 20.dp,
                            anchorTopPadding = 16.dp,
                            testTag = "home_floating_vinyl_orb",
                            modifier = Modifier.statusBarsPadding()
                        )
                    }
                }
            }
        }
    }
    }
}

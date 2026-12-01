package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Bookmarks
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material3.CenterAlignedTopAppBar
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.auth.authStateFlow
import com.example.auth.onGoogleSignInClicked
import com.example.auth.signOutUser
import com.example.data.AiQuizRepository
import com.example.data.OfflineQuizStore
import com.example.data.QuizRepository
import com.example.firebase.configureAppCheck
import com.example.ui.screens.CreateQuizScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.ProgressScreen
import com.example.ui.screens.QuizPlayerScreen
import com.example.ui.screens.QuizResultScreen
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.EkhtiberniTheme
import com.example.util.ArabicTextUtils
import com.example.util.VoiceQuizManager
import com.example.viewmodel.QuizViewModel
import com.example.viewmodel.ShareEvent
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private enum class BottomTab(
    val labelAr: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
) {
    CREATE("إنشاء", Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    LIBRARY("مكتبتي", Icons.Rounded.Bookmarks, Icons.Outlined.Bookmarks),
    PROGRESS("تقدمي", Icons.Rounded.Insights, Icons.Outlined.Insights),
}

class MainActivity : ComponentActivity() {
    private val pendingDeepLinkCode = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Mandatory Step 1: Configure App Check with launch intent before any UI or Firebase ops
        configureAppCheck(this, intent)
        extractDeepLinkShareCode(intent)?.let { pendingDeepLinkCode.value = it }

        enableEdgeToEdge()
        setContent {
            AppNavigation(
                pendingShareCode = pendingDeepLinkCode.value,
                onConsumeShareCode = { pendingDeepLinkCode.value = null },
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        extractDeepLinkShareCode(intent)?.let { pendingDeepLinkCode.value = it }
    }

    private fun extractDeepLinkShareCode(intent: Intent?): String? {
        val data = intent?.data ?: return null
        val code = ArabicTextUtils.extractShareCode(data.toString())
        return code.takeIf { it.isNotBlank() && it != "quiz" }
    }
}

@Composable
fun AppNavigation(
    pendingShareCode: String?,
    onConsumeShareCode: () -> Unit,
) {
    val context = LocalContext.current
    val auth = Firebase.auth
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val offlineStore = remember(context) { OfflineQuizStore(context) }
    val voiceManager = remember(context) { VoiceQuizManager(context) }

    DisposableEffect(voiceManager) {
        onDispose { voiceManager.shutdown() }
    }

    val user = currentUser
    key(user?.uid ?: "local_guest") {
        MainAppRoot(
            currentUserId = user?.uid,
            userName = user?.displayName.orEmpty().ifBlank { "متعلم اختبرني" },
            userEmail = user?.email.orEmpty(),
            offlineStore = offlineStore,
            voiceManager = voiceManager,
            pendingShareCode = pendingShareCode,
            onConsumeShareCode = onConsumeShareCode,
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun MainAppRoot(
    currentUserId: String?,
    userName: String,
    userEmail: String,
    offlineStore: OfflineQuizStore,
    voiceManager: VoiceQuizManager,
    pendingShareCode: String?,
    onConsumeShareCode: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: QuizViewModel = viewModel(
        key = currentUserId ?: "local_guest",
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY])
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                QuizViewModel(
                    quizRepository = QuizRepository(db),
                    aiRepository = AiQuizRepository(),
                    offlineStore = offlineStore,
                    currentUserId = currentUserId,
                    currentUserDisplayName = userName,
                )
            }
        },
    )

    val userProfile by viewModel.userProfile.collectAsStateWithLifecycle()
    val quizzesState by viewModel.quizzesState.collectAsStateWithLifecycle()
    val attemptsState by viewModel.attemptsState.collectAsStateWithLifecycle()
    val generationState by viewModel.generationState.collectAsStateWithLifecycle()
    val remediationState by viewModel.remediationState.collectAsStateWithLifecycle()
    val activeSession by viewModel.activeSession.collectAsStateWithLifecycle()
    val importState by viewModel.importState.collectAsStateWithLifecycle()
    val explainState by viewModel.explainState.collectAsStateWithLifecycle()
    val shareEvent by viewModel.shareEvent.collectAsStateWithLifecycle()
    val bannerMessage by viewModel.bannerMessage.collectAsStateWithLifecycle()
    val offlineQuizzes by viewModel.offlineQuizzes.collectAsStateWithLifecycle()
    val downloadedQuizIds by viewModel.downloadedQuizIds.collectAsStateWithLifecycle()
    val challengeLeaderboard by viewModel.challengeLeaderboard.collectAsStateWithLifecycle()

    val isListening by voiceManager.isListening.collectAsStateWithLifecycle()
    val voiceError by voiceManager.voiceError.collectAsStateWithLifecycle()

    val snackbarHostState = remember { SnackbarHostState() }
    var currentTab by remember { mutableStateOf(BottomTab.CREATE) }

    LaunchedEffect(pendingShareCode, currentUserId) {
        if (!pendingShareCode.isNullOrBlank()) {
            viewModel.importAndOpenSharedQuiz(pendingShareCode)
            onConsumeShareCode()
        }
    }

    LaunchedEffect(shareEvent) {
        val event = shareEvent ?: return@LaunchedEffect
        when (event) {
            is ShareEvent.Link -> ArabicTextUtils.shareQuizIntent(context, event.title, event.shareCode)
            is ShareEvent.Text -> ArabicTextUtils.shareQuizTextIntent(context, event.title, event.questions)
        }
        viewModel.consumeShareEvent()
    }

    LaunchedEffect(bannerMessage) {
        val msg = bannerMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        viewModel.clearBannerMessage()
    }

    val activeTheme = AppThemeStyle.fromId(userProfile.activeTheme)

    EkhtiberniTheme(themeStyle = activeTheme) {
        val session = activeSession
        if (session != null) {
            val summary = session.completedSummary
            if (summary != null) {
                QuizResultScreen(
                    quiz = session.quiz,
                    playMode = session.playMode,
                    summary = summary,
                    currentUserId = currentUserId.orEmpty(),
                    remediationState = remediationState,
                    challengeLeaderboard = challengeLeaderboard,
                    onStartRemediation = { viewModel.generateRemediationQuiz() },
                    onRetry = { mode ->
                        voiceManager.stopSpeaking()
                        viewModel.startQuizSession(session.quiz, mode)
                    },
                    onShareQuiz = { viewModel.shareQuiz(session.quiz) },
                    onDone = {
                        voiceManager.stopSpeaking()
                        viewModel.exitQuizSession()
                    },
                )
            } else {
                QuizPlayerScreen(
                    session = session,
                    isListening = isListening,
                    voiceError = voiceError,
                    explainState = explainState,
                    onSelectIndex = { idx -> viewModel.selectQuestionIndex(idx) },
                    onUpdateAnswer = { qId, ans -> viewModel.updateAnswer(qId, ans) },
                    onCheckStudyQuestion = { q -> viewModel.checkStudyQuestion(q) },
                    onToggleVoiceMode = {
                        voiceManager.stopSpeaking()
                        viewModel.toggleVoiceMode()
                    },
                    onSpeakQuestion = { q -> voiceManager.speakQuestion(q) },
                    onStartVoiceAnswer = { q ->
                        voiceManager.startListening { spoken ->
                            VoiceQuizManager.mapSpokenTextToAnswer(q, spoken)?.let { mapped ->
                                viewModel.updateAnswer(q.id, mapped)
                            }
                        }
                    },
                    onStopVoiceAnswer = { voiceManager.stopListening() },
                    onClearVoiceError = { voiceManager.clearError() },
                    onRequestExplain = { q -> viewModel.requestSimpleExplanation(q) },
                    onDismissExplain = { viewModel.dismissExplanation() },
                    onFinishQuiz = {
                        voiceManager.stopSpeaking()
                        viewModel.finishQuiz(timedOut = false)
                    },
                    onExitSession = {
                        voiceManager.stopSpeaking()
                        viewModel.exitQuizSession()
                    },
                )
            }
            return@EkhtiberniTheme
        }

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val isCompactWidth = maxWidth < 600.dp

            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                topBar = {
                    CenterAlignedTopAppBar(
                        title = {
                            Text(
                                text = when (currentTab) {
                                    BottomTab.CREATE -> "اختبرني"
                                    BottomTab.LIBRARY -> "مكتبة الاختبارات"
                                    BottomTab.PROGRESS -> "تقدمي وجوائزي"
                                },
                                style = MaterialTheme.typography.titleLarge,
                            )
                        },
                        colors = TopAppBarDefaults.centerAlignedTopAppBarColors(
                            containerColor = MaterialTheme.colorScheme.background,
                        ),
                    )
                },
                bottomBar = {
                    if (isCompactWidth) {
                        NavigationBar(containerColor = MaterialTheme.colorScheme.surface) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelAr,
                                        )
                                    },
                                    label = { Text(tab.labelAr) },
                                )
                            }
                        }
                    }
                },
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding),
                ) {
                    if (!isCompactWidth) {
                        NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                            BottomTab.entries.forEach { tab ->
                                val selected = currentTab == tab
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { currentTab = tab },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.labelAr,
                                        )
                                    },
                                    label = { Text(tab.labelAr) },
                                )
                            }
                        }
                    }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        contentAlignment = Alignment.TopCenter,
                    ) {
                        Box(modifier = Modifier.widthIn(max = 680.dp)) {
                            AnimatedContent(targetState = currentTab, label = "tab_transition") { tab ->
                                when (tab) {
                                    BottomTab.CREATE -> CreateQuizScreen(
                                        generationState = generationState,
                                        userProfile = userProfile,
                                        onClearError = { viewModel.clearGenerationError() },
                                        onGenerateQuiz = { text, imgs, pdfBytes, srcType, count, diff, types, mode, timer, tashkeel ->
                                            viewModel.generateAndStartQuiz(
                                                sourceText = text,
                                                images = imgs,
                                                pdfBytes = pdfBytes,
                                                sourceType = srcType,
                                                questionCount = count,
                                                difficulty = diff,
                                                selectedTypes = types,
                                                playMode = mode,
                                                timerMinutes = timer,
                                                tashkeelEnabled = tashkeel,
                                            )
                                        },
                                    )

                                    BottomTab.LIBRARY -> LibraryScreen(
                                        quizzesState = quizzesState,
                                        offlineQuizzes = offlineQuizzes,
                                        downloadedQuizIds = downloadedQuizIds,
                                        importState = importState,
                                        onClearImportState = { viewModel.clearImportState() },
                                        onStartQuiz = { quiz, mode -> viewModel.startQuizSession(quiz, mode) },
                                        onToggleOfflineDownload = { quiz -> viewModel.toggleOfflineDownload(quiz) },
                                        onShareQuiz = { quiz -> viewModel.shareQuiz(quiz) },
                                        onDeleteQuiz = { id -> viewModel.deleteQuiz(id) },
                                        onImportSharedQuiz = { raw -> viewModel.importAndOpenSharedQuiz(raw) },
                                    )

                                    BottomTab.PROGRESS -> ProgressScreen(
                                        userName = userName,
                                        userEmail = userEmail,
                                        isSignedIn = currentUserId != null,
                                        userProfile = userProfile,
                                        quizzesState = quizzesState,
                                        attemptsState = attemptsState,
                                        onUnlockOrEquipTheme = { theme -> viewModel.unlockOrEquipTheme(theme) },
                                        onUnlockOrEquipAvatar = { avatar -> viewModel.unlockOrEquipAvatar(avatar) },
                                        onOptionalSignIn = {
                                            onGoogleSignInClicked(
                                                context = context,
                                                credentialManager = credentialManager,
                                                onAuthSuccess = {
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar("تم ربط حساب Google بنجاح!")
                                                    }
                                                },
                                                onAuthError = { msg ->
                                                    scope.launch {
                                                        snackbarHostState.showSnackbar(msg)
                                                    }
                                                },
                                                scope = scope,
                                            )
                                        },
                                        onSignOut = {
                                            signOutUser(
                                                credentialManager = credentialManager,
                                                scope = scope,
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

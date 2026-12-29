package com.example.ui.screens

import android.app.Activity
import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BusinessCenter
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PictureAsPdf
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.assistant.AssistantActionStatus
import com.example.assistant.AssistantChartBar
import com.example.assistant.AssistantMessage
import com.example.assistant.AssistantPdfExporter
import com.example.assistant.AssistantSuggestedQuestions
import com.example.assistant.AssistantTone
import com.example.ui.components.GlassCard
import com.example.ui.theme.LocalFinanceColors
import kotlinx.coroutines.delay

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SmartAssistantScreen(
    messages: List<AssistantMessage>,
    isUrdu: Boolean,
    onAskQuestion: (String) -> Unit,
    onClearConversation: () -> Unit,
    onViewAllTransactions: () -> Unit,
    onBack: () -> Unit,
    isProcessing: Boolean = false,
    profileBadge: String = "Personal Finance",
    isBusinessMode: Boolean = false,
    useCloudAi: Boolean = false,
    onToggleCloudAi: (Boolean) -> Unit = {},
    onAskGemini: (String) -> Unit = {},
    onToggleBookmark: (Long) -> Unit = {},
    onConfirmAction: (Long) -> Unit = {},
    onCancelAction: (Long) -> Unit = {},
    errorMessage: String? = null,
    onRetryLastQuery: (() -> Unit)? = null,
    onDismissError: () -> Unit = {},
    modifier: Modifier = Modifier,
) {
    BackHandler { onBack() }

    val fin = LocalFinanceColors.current
    val context = LocalContext.current
    var inputText by remember { mutableStateOf("") }
    var voiceHint by remember { mutableStateOf<String?>(null) }
    var showSavedOnly by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val savedCount = remember(messages) { messages.count { it.isBookmarked } }
    LaunchedEffect(savedCount) {
        if (savedCount == 0 && showSavedOnly) showSavedOnly = false
    }
    val displayedMessages = remember(messages, showSavedOnly) {
        if (showSavedOnly) messages.filter { it.isBookmarked } else messages
    }

    val suggestions = remember(isUrdu, isBusinessMode) {
        when {
            isBusinessMode && isUrdu -> AssistantSuggestedQuestions.businessRomanUrdu
            isBusinessMode -> AssistantSuggestedQuestions.businessEnglish
            isUrdu -> AssistantSuggestedQuestions.romanUrdu
            else -> AssistantSuggestedQuestions.english
        }
    }

    LaunchedEffect(displayedMessages.size, isProcessing, showSavedOnly) {
        val total = displayedMessages.size + (if (isProcessing && !showSavedOnly) 1 else 0)
        if (total > 0 && !showSavedOnly) {
            runCatching {
                listState.animateScrollToItem((total - 1).coerceAtLeast(0))
            }
        }
    }

    LaunchedEffect(voiceHint) {
        if (voiceHint != null) {
            delay(3500L)
            voiceHint = null
        }
    }

    fun submitQuery(q: String) {
        val clean = q.trim()
        if (clean.isNotEmpty()) {
            onAskQuestion(clean)
            inputText = ""
            voiceHint = null
        }
    }

    val speechLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val matches = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
            val spoken = matches?.firstOrNull()?.trim().orEmpty()
            if (spoken.isNotEmpty()) {
                inputText = spoken
                submitQuery(spoken)
            }
        }
    }

    fun launchVoiceInput() {
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, if (isUrdu) "ur-PK" else "en-US")
            putExtra(
                RecognizerIntent.EXTRA_PROMPT,
                if (isBusinessMode) "Business sawal bolein..." else "Apna sawal bolein..."
            )
        }
        try {
            speechLauncher.launch(intent)
        } catch (_: ActivityNotFoundException) {
            voiceHint = "Is device par voice typing service available nahi hai."
        } catch (_: Exception) {
            voiceHint = "Voice input is waqt available nahi hai. Kripya type karke poochhein."
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .navigationBarsPadding()
            .imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
        ) {
            // Branded Header with Active Profile Badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.testTag("assistant_back_button")
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                        contentDescription = "Back",
                    )
                }
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(Brush.linearGradient(listOf(MaterialTheme.colorScheme.primary, fin.deepBlue))),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Filled.AutoAwesome,
                        contentDescription = null,
                        tint = Color.White,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (useCloudAi) "BATVIO AI Assistant" else "BATVIO Assistant",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (useCloudAi) Icons.Filled.AutoAwesome else Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (useCloudAi) MaterialTheme.colorScheme.primary else fin.income,
                            modifier = Modifier.size(12.dp)
                        )
                        Text(
                            text = if (useCloudAi) "Hybrid • Gemini AI" else "Offline • Local",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                        )
                        Surface(
                            shape = RoundedCornerShape(999.dp),
                            color = if (isBusinessMode) MaterialTheme.colorScheme.secondaryContainer else MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.testTag("assistant_profile_badge")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp),
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                            ) {
                                Icon(
                                    imageVector = if (isBusinessMode) Icons.Filled.BusinessCenter else Icons.Filled.Person,
                                    contentDescription = null,
                                    tint = if (isBusinessMode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(11.dp)
                                )
                                Text(
                                    text = profileBadge,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = if (isBusinessMode) MaterialTheme.colorScheme.onSecondaryContainer else MaterialTheme.colorScheme.onPrimaryContainer,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = onClearConversation,
                        modifier = Modifier.testTag("assistant_clear_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteSweep,
                            contentDescription = "Clear conversation",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            // Mode Toggle (Offline vs Gemini AI) & Saved Bookmarks Filter
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 2.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (!useCloudAi) MaterialTheme.colorScheme.primary else fin.glassSurface,
                    border = BorderStroke(1.dp, if (!useCloudAi) MaterialTheme.colorScheme.primary else fin.glassBorder),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clickable { onToggleCloudAi(false) }
                        .testTag("assistant_mode_offline")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Lock,
                            contentDescription = null,
                            tint = if (!useCloudAi) MaterialTheme.colorScheme.onPrimary else fin.income,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Offline",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (!useCloudAi) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (useCloudAi) MaterialTheme.colorScheme.primary else fin.glassSurface,
                    border = BorderStroke(1.dp, if (useCloudAi) MaterialTheme.colorScheme.primary else fin.glassBorder),
                    modifier = Modifier
                        .heightIn(min = 40.dp)
                        .clickable { onToggleCloudAi(true) }
                        .testTag("assistant_mode_gemini")
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = null,
                            tint = if (useCloudAi) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = "Gemini AI",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (useCloudAi) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
                if (savedCount > 0) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = if (showSavedOnly) MaterialTheme.colorScheme.secondaryContainer else fin.glassSurface,
                        border = BorderStroke(1.dp, if (showSavedOnly) MaterialTheme.colorScheme.secondary else fin.glassBorder),
                        modifier = Modifier
                            .heightIn(min = 40.dp)
                            .clickable { showSavedOnly = !showSavedOnly }
                            .testTag("assistant_filter_saved")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Bookmark,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Saved ($savedCount)",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            // Optional Quick Questions Strip
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp, vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                suggestions.forEachIndexed { idx, q ->
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = fin.glassSurface,
                        border = BorderStroke(1.dp, fin.glassBorder),
                        modifier = Modifier
                            .heightIn(min = 38.dp)
                            .clickable { submitQuery(q) }
                            .testTag("assistant_suggestion_chip_$idx")
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text(
                                text = q,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            // Conversation List
            LazyColumn(
                state = listState,
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .testTag("assistant_messages_list"),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (displayedMessages.isEmpty() && !showSavedOnly) {
                    item {
                        GlassCard(cornerRadius = 22.dp) {
                            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                Text(
                                    text = if (isBusinessMode) {
                                        "Apne $profileBadge records se kuch bhi poochhein"
                                    } else {
                                        "Apne actual financial data se kuch bhi poochhein"
                                    },
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = if (isBusinessMode) {
                                        "Offline mode mein sales, purchases, dues aur keywords turant milte hain. Complex business advice ke liye upar Gemini AI toggle on karein — PDF export, bookmarks aur context save sab shamil hai."
                                    } else {
                                        "Reason keywords (\"chai\", \"wifi\"), multi-account queries, forecasts, aur direct commands (\"500 rupay food add kar do\" with Confirm/Cancel) support karta hai. Complex sawalon ke liye Gemini AI switch karein!"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                Text(
                                    text = "Quick Questions (optional):",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.SemiBold,
                                    color = MaterialTheme.colorScheme.primary
                                )
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    suggestions.forEach { q ->
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f),
                                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.25f)),
                                            modifier = Modifier.clickable { submitQuery(q) }
                                        ) {
                                            Text(
                                                text = q,
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                itemsIndexed(
                    items = displayedMessages,
                    key = { index, msg -> "msg_${index}_${msg.id}" },
                ) { _, msg ->
                    AssistantMessageBubble(
                        message = msg,
                        onSuggestionClick = { submitQuery(it) },
                        onViewAll = onViewAllTransactions,
                        onAskGemini = onAskGemini,
                        onToggleBookmark = { onToggleBookmark(msg.id) },
                        onConfirmAction = { onConfirmAction(msg.id) },
                        onCancelAction = { onCancelAction(msg.id) },
                        onExportPdf = {
                            val res = AssistantPdfExporter.exportAndShare(context, msg)
                            if (res.isFailure) {
                                voiceHint = "PDF export failed: ${res.exceptionOrNull()?.message ?: "unknown error"}"
                            }
                        },
                    )
                }

                if (isProcessing && !showSavedOnly) {
                    item(key = "assistant_thinking") {
                        AnimatedVisibility(visible = true) {
                            GlassCard(
                                cornerRadius = 18.dp,
                                contentPadding = 12.dp,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("assistant_thinking_indicator")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    CircularProgressIndicator(
                                        strokeWidth = 2.dp,
                                        modifier = Modifier.size(18.dp),
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                    Text(
                                        text = if (useCloudAi) "Jawab tayyar ho raha hai..." else "Aapke local database se hisab check ho raha hai...",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
                if (!errorMessage.isNullOrBlank() && !showSavedOnly) {
                    item(key = "assistant_error_banner") {
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = fin.expense.copy(alpha = 0.12f),
                            border = BorderStroke(1.dp, fin.expense.copy(alpha = 0.38f)),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("assistant_error_banner"),
                        ) {
                            Column(
                                modifier = Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                Text(
                                    text = errorMessage,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = fin.expense,
                                )
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    if (onRetryLastQuery != null) {
                                        Button(
                                            onClick = onRetryLastQuery,
                                            enabled = !isProcessing,
                                            modifier = Modifier
                                                .heightIn(min = 48.dp)
                                                .testTag("assistant_retry_button"),
                                        ) {
                                            Text("Retry")
                                        }
                                    }
                                    TextButton(
                                        onClick = onDismissError,
                                        modifier = Modifier
                                            .heightIn(min = 48.dp)
                                            .testTag("assistant_dismiss_error_button"),
                                    ) {
                                        Text("Dismiss")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Conversational Input Bar (multi-line friendly + zero-permission voice mic)
            Surface(
                color = fin.navSurface,
                border = BorderStroke(1.dp, fin.glassBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.fillMaxWidth()) {
                    AnimatedVisibility(visible = voiceHint != null) {
                        Text(
                            text = voiceHint.orEmpty(),
                            style = MaterialTheme.typography.labelSmall,
                            color = fin.warning,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)
                        )
                    }
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.Bottom,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        OutlinedTextField(
                            value = inputText,
                            onValueChange = { inputText = it },
                            placeholder = {
                                Text(
                                    text = if (isBusinessMode) {
                                        "Sawal ya keyword likhein..."
                                    } else {
                                        "Sawal ya reason keyword (e.g. chai, wifi)..."
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            },
                            maxLines = 3,
                            shape = RoundedCornerShape(24.dp),
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                            keyboardActions = KeyboardActions(onSend = { submitQuery(inputText) }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("assistant_input_field")
                        )
                        IconButton(
                            onClick = { launchVoiceInput() },
                            enabled = !isProcessing,
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .background(fin.glassSurfaceSecondary)
                                .testTag("assistant_mic_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Mic,
                                contentDescription = "Voice input",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp)
                            )
                        }
                        Surface(
                            shape = CircleShape,
                            color = if (inputText.isNotBlank() && !isProcessing) fin.buttonColor else fin.buttonColor.copy(alpha = 0.5f),
                            modifier = Modifier
                                .size(48.dp)
                                .clip(CircleShape)
                                .clickable(enabled = inputText.isNotBlank() && !isProcessing) { submitQuery(inputText) }
                                .testTag("assistant_send_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = "Send",
                                    tint = MaterialTheme.colorScheme.onPrimary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AssistantMessageBubble(
    message: AssistantMessage,
    onSuggestionClick: (String) -> Unit,
    onViewAll: () -> Unit,
    onAskGemini: (String) -> Unit = {},
    onToggleBookmark: () -> Unit = {},
    onConfirmAction: () -> Unit = {},
    onCancelAction: () -> Unit = {},
    onExportPdf: () -> Unit = {},
) {
    val fin = LocalFinanceColors.current
    val context = LocalContext.current
    var copied by remember(message.id) { mutableStateOf(false) }
    LaunchedEffect(copied) {
        if (copied) {
            delay(1800L)
            copied = false
        }
    }
    if (message.isUser) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.End
        ) {
            Surface(
                shape = RoundedCornerShape(18.dp, 18.dp, 4.dp, 18.dp),
                color = MaterialTheme.colorScheme.primary,
                modifier = Modifier.widthIn(max = 310.dp)
            ) {
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                )
            }
        }
    } else {
        GlassCard(
            cornerRadius = 18.dp,
            contentPadding = 14.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (message.title.isNotBlank()) {
                        Text(
                            text = message.title,
                            style = MaterialTheme.typography.titleSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (message.isCloudAi) {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier.testTag("assistant_cloud_badge_${message.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                                    modifier = Modifier.padding(horizontal = 7.dp, vertical = 2.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.AutoAwesome,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.size(11.dp)
                                    )
                                    Text(
                                        text = "Gemini AI",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                        if (message.profileBadge.isNotBlank()) {
                            Text(
                                text = message.profileBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Structured Summary Lines
                if (message.summaryLines.isNotEmpty()) {
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = fin.glassSurfaceSecondary,
                        border = BorderStroke(1.dp, fin.glassBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(7.dp)
                        ) {
                            message.summaryLines.forEachIndexed { idx, line ->
                                val valColor = when (line.tone) {
                                    AssistantTone.INCOME -> fin.income
                                    AssistantTone.EXPENSE -> fin.expense
                                    AssistantTone.TRANSFER -> fin.transfer
                                    AssistantTone.BALANCE -> MaterialTheme.colorScheme.primary
                                    AssistantTone.WARNING -> fin.warning
                                    AssistantTone.NEUTRAL -> MaterialTheme.colorScheme.onSurface
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = line.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text(
                                        text = line.valueText,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Bold,
                                        color = valColor
                                    )
                                }
                                if (idx < message.summaryLines.lastIndex) {
                                    HorizontalDivider(color = fin.glassBorder.copy(alpha = 0.5f))
                                }
                            }
                        }
                    }
                }

                // Visual Mini Horizontal Bars (breakdowns, comparisons, budgets, goals, forecast)
                if (message.chartBars.isNotEmpty()) {
                    AssistantChartBarsSection(bars = message.chartBars)
                }

                if (message.note.isNotBlank()) {
                    Text(
                        text = message.note,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                // Actionable Command Confirm / Cancel Card
                if (message.pendingAction != null) {
                    when (message.actionStatus) {
                        AssistantActionStatus.PENDING -> {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 4.dp),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = onCancelAction,
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("assistant_action_cancel_${message.id}")
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Cancel")
                                }
                                Button(
                                    onClick = onConfirmAction,
                                    colors = ButtonDefaults.buttonColors(containerColor = fin.income),
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag("assistant_action_confirm_${message.id}")
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Confirm & Save")
                                }
                            }
                        }
                        AssistantActionStatus.CONFIRMED -> {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = fin.income.copy(alpha = 0.16f),
                                modifier = Modifier.testTag("assistant_action_saved_${message.id}")
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, tint = fin.income, modifier = Modifier.size(14.dp))
                                    Text(
                                        text = "Saved to database",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.SemiBold,
                                        color = fin.income
                                    )
                                }
                            }
                        }
                        AssistantActionStatus.CANCELLED -> {
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = fin.glassSurfaceSecondary,
                                modifier = Modifier.testTag("assistant_action_cancelled_${message.id}")
                            ) {
                                Text(
                                    text = "Cancelled — nothing saved",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                                )
                            }
                        }
                    }
                }

                // One-Tap Open-Ended Gemini AI Escalation CTA
                val cloudPrompt = message.offerCloudAiPrompt
                if (!cloudPrompt.isNullOrBlank()) {
                    Button(
                        onClick = { onAskGemini(cloudPrompt) },
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("assistant_ask_gemini_button_${message.id}")
                    ) {
                        Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Ask Gemini AI for Detailed Advice")
                    }
                }

                // Clarification Options
                if (message.clarificationOptions.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        message.clarificationOptions.forEach { opt ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = MaterialTheme.colorScheme.primaryContainer,
                                modifier = Modifier
                                    .heightIn(min = 38.dp)
                                    .clickable { onSuggestionClick(opt) }
                            ) {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)) {
                                    Text(
                                        text = opt,
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer
                                    )
                                }
                            }
                        }
                    }
                }

                // Related Transactions
                if (message.relatedTransactions.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Related Transactions (${message.relatedTransactions.size})",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                        )
                        if (message.showViewAllAction) {
                            TextButton(
                                onClick = onViewAll,
                                modifier = Modifier.testTag("assistant_view_all_button")
                            ) {
                                Text("View All")
                            }
                        }
                    }
                    message.relatedTransactions.forEach { row ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .background(fin.glassSurfaceSecondary.copy(alpha = 0.7f))
                                .padding(horizontal = 10.dp, vertical = 7.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = row.description,
                                    style = MaterialTheme.typography.bodySmall,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOf(row.dateLabel, row.accountName, row.categoryName)
                                        .filter { it.isNotBlank() }
                                        .joinToString(" • "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = (if (row.isTransfer) "" else if (row.isIncome) "+ " else "- ") + row.amountFormatted,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                color = when {
                                    row.isTransfer -> fin.transfer
                                    row.isIncome -> fin.income
                                    else -> fin.expense
                                }
                            )
                        }
                    }
                }

                // Follow-up Conversation Chips
                if (message.followUpSuggestions.isNotEmpty()) {
                    Spacer(Modifier.height(2.dp))
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        message.followUpSuggestions.forEachIndexed { idx, followUp ->
                            Surface(
                                shape = RoundedCornerShape(999.dp),
                                color = fin.glassSurface,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .heightIn(min = 36.dp)
                                    .clickable { onSuggestionClick(followUp) }
                                    .testTag("assistant_followup_chip_$idx")
                            ) {
                                Box(
                                    contentAlignment = Alignment.Center,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                ) {
                                    Text(
                                        text = followUp,
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Medium,
                                        color = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }

                // One-Tap Bookmark / Copy / PDF / Share Footer (48.dp touch targets)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    val shareText = remember(message) { formatMessageForShare(message) }
                    IconButton(
                        onClick = onToggleBookmark,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_bookmark_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = if (message.isBookmarked) Icons.Filled.Bookmark else Icons.Outlined.BookmarkBorder,
                            contentDescription = if (message.isBookmarked) "Remove bookmark" else "Save bookmark",
                            tint = if (message.isBookmarked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            runCatching {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                                cm?.setPrimaryClip(ClipData.newPlainText("BATVIO Assistant", shareText))
                                copied = true
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_copy_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = if (copied) Icons.Filled.Check else Icons.Filled.ContentCopy,
                            contentDescription = if (copied) "Copied" else "Copy answer",
                            tint = if (copied) fin.income else MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = onExportPdf,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_pdf_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PictureAsPdf,
                            contentDescription = "Export PDF",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    IconButton(
                        onClick = {
                            val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                type = "text/plain"
                                putExtra(Intent.EXTRA_TEXT, shareText)
                            }
                            runCatching {
                                val chooser = Intent.createChooser(sendIntent, "Share summary").apply {
                                    if (context !is Activity) addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                context.startActivity(chooser)
                            }
                        },
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("assistant_share_button_${message.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Share,
                            contentDescription = "Share answer",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantChartBarsSection(bars: List<AssistantChartBar>) {
    val fin = LocalFinanceColors.current
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = fin.glassSurfaceSecondary.copy(alpha = 0.85f),
        border = BorderStroke(1.dp, fin.glassBorder),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("assistant_chart_bars")
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            bars.forEach { bar ->
                val barColor = when (bar.tone) {
                    AssistantTone.INCOME -> fin.income
                    AssistantTone.EXPENSE -> fin.expense
                    AssistantTone.TRANSFER -> fin.transfer
                    AssistantTone.BALANCE -> MaterialTheme.colorScheme.primary
                    AssistantTone.WARNING -> fin.warning
                    AssistantTone.NEUTRAL -> MaterialTheme.colorScheme.onSurfaceVariant
                }
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = bar.label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text(
                            text = bar.valueText,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = barColor
                        )
                    }
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(RoundedCornerShape(999.dp))
                            .background(fin.glassBorder.copy(alpha = 0.45f))
                    ) {
                        val safeFrac = if (bar.fraction.isFinite()) bar.fraction.coerceIn(0f, 1f) else 0f
                        if (safeFrac > 0f) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(safeFrac.coerceAtLeast(0.03f))
                                    .height(8.dp)
                                    .clip(RoundedCornerShape(999.dp))
                                    .background(barColor)
                            )
                        }
                    }
                }
            }
        }
    }
}

private fun formatMessageForShare(message: AssistantMessage): String = buildString {
    if (message.title.isNotBlank()) {
        append(message.title)
        append("\n")
    }
    if (message.text.isNotBlank()) {
        append(message.text)
    }
    if (message.summaryLines.isNotEmpty()) {
        append("\n\n")
        message.summaryLines.forEach { line ->
            append("- ${line.label}: ${line.valueText}\n")
        }
    }
    if (message.note.isNotBlank()) {
        append("\n${message.note}")
    }
}.trim()

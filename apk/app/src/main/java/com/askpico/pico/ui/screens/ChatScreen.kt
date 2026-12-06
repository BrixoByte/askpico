package com.askpico.pico.ui.screens
import android.content.res.Configuration

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDirection
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import coil.compose.AsyncImage
import com.askpico.pico.data.ChatDirection
import com.askpico.pico.data.ChatGroup
import com.askpico.pico.data.Conversation
import com.askpico.pico.data.Message
import com.askpico.pico.data.MockRepository
import com.askpico.pico.di.AppContainer
import com.askpico.pico.data.RichSection
import com.askpico.pico.ui.designsystem.AccentCircleButton
import com.askpico.pico.ui.designsystem.PicoIconButton
import com.askpico.pico.ui.designsystem.Mascot
import com.askpico.pico.ui.designsystem.PicoIcons
import com.askpico.pico.ui.designsystem.PicoSearchField
import com.askpico.pico.ui.designsystem.SectionHeader
import com.askpico.pico.ui.designsystem.pressClickable
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.PicoTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.text.DateFormat
import java.text.SimpleDateFormat
import java.util.Locale
import com.askpico.pico.ui.designsystem.PicoColors

/** Chat tab: grouped history and a read-only transcript. */
@Composable
fun ChatScreen(openId: String? = null, onOpenIdChange: (String?) -> Unit = { }, onSearchClick: () -> Unit = { }, searchOpen: Boolean = false) {
    val conversations by MockRepository.conversations.collectAsState()
    val offline by AppContainer.instance.chatRepository.offline.collectAsState()
    val open = conversations.firstOrNull { it.id == openId }

    // Opening a transcript clears its unread state (the tab badge counts the rest).
    LaunchedEffect(openId) {
        if (openId != null) {
            MockRepository.markConversationRead(openId)
            AppContainer.instance.chatRepository.loadMessages(openId)
        }
    }

    if (open != null) {
        Transcript(
            conversation = open,
            onBack = { onOpenIdChange(null) },
            onDelete = {
                MockRepository.deleteConversation(open.id)
                onOpenIdChange(null)
            },
        )
    } else {
        HistoryList(conversations = conversations, offline = offline, onOpen = { onOpenIdChange(it.id) }, onSearchClick = onSearchClick, searchOpen = searchOpen)
    }
}

@Composable
private fun HistoryList(conversations: List<Conversation>, offline: Boolean, onOpen: (Conversation) -> Unit, onSearchClick: () -> Unit, searchOpen: Boolean) {
    val groups = conversations.groupBy { it.group }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = AppDimens.ScreenHorizontal),
    ) {
        Spacer(Modifier.height(AppDimens.ScreenTop))
        Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(text = stringResource(R.string.chat), style = AppTypography.ScreenTitle, modifier = Modifier.weight(1f))
            if (!searchOpen) AccentCircleButton(PicoIcons.Search, stringResource(R.string.search_chats), onClick = onSearchClick)
        }
        Spacer(Modifier.height(AppDimens.Space16))

        if (offline) {
            Text(
                text = stringResource(R.string.offline_old_chats),
                style = AppTypography.Caption,
                color = PicoColors.current.TextSecondary,
                modifier = Modifier.fillMaxWidth().padding(bottom = AppDimens.Space8),
            )
        }
        if (conversations.isEmpty()) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Text(
                    text = stringResource(R.string.no_chats_yet_go_to_home_and_speak_to_pico),
                    style = AppTypography.Body,
                    color = PicoColors.current.TextSecondary,
                    textAlign = TextAlign.Center,
                )
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(AppDimens.Space10),
                contentPadding = PaddingValues(bottom = AppDimens.ScreenBottomClearance),
                modifier = Modifier.fillMaxSize(),
            ) {
                groups.forEach { (group, items) ->
                    item(key = "header-$group") {
                        Column {
                            Spacer(Modifier.height(AppDimens.Space12))
                            SectionHeader(stringResource(when (group) {
                                ChatGroup.TODAY -> R.string.today
                                ChatGroup.YESTERDAY -> R.string.yesterday
                                ChatGroup.MONDAY -> R.string.monday
                            }))
                            Spacer(Modifier.height(AppDimens.Space8))
                        }
                    }
                    items(items, key = { it.id }) { chat -> ChatRow(chat = chat, onClick = { onOpen(chat) }) }
                }
            }
        }
    }
}

@Composable
fun ChatSearchPopup(
    conversations: List<Conversation>,
    solidScrim: Boolean,
    onClose: () -> Unit,
    onOpen: (Conversation) -> Unit,
) {
    var query by remember { mutableStateOf("") }
    var debouncedQuery by remember { mutableStateOf("") }
    var visible by remember { mutableStateOf(false) }
    val focusRequester = remember { FocusRequester() }
    val keyboard = LocalSoftwareKeyboardController.current

    var focusRequested by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) { visible = true }
    BackHandler(onBack = onClose)
    LaunchedEffect(query) {
        delay(200)
        debouncedQuery = query
    }

    val results = if (debouncedQuery.isBlank()) {
        emptyList()
    } else {
        conversations.filter { chat ->
            chat.title.contains(debouncedQuery, ignoreCase = true) ||
                chat.preview.contains(debouncedQuery, ignoreCase = true) ||
                chat.messages.any { message ->
                    message.text.contains(debouncedQuery, ignoreCase = true) ||
                        message.sections.any { section ->
                            section.title.contains(debouncedQuery, ignoreCase = true) ||
                                section.items.any { it.contains(debouncedQuery, ignoreCase = true) }
                        }
                }
        }
    }

        Box(modifier = Modifier.fillMaxSize()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(if (solidScrim) PicoColors.current.Background.copy(alpha = 0.94f) else PicoColors.current.PopupScrim)
                    .pressClickable(RectangleShape, pressedScale = 1f, onClick = onClose),
            )
            AnimatedVisibility(
                visible = visible,
                enter = fadeIn(animationSpec = tween(160)) + slideInVertically(animationSpec = tween(220)) { -it / 5 },
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .padding(horizontal = AppDimens.ScreenHorizontal),
                ) {
                    Spacer(Modifier.height(AppDimens.SearchPopupTop))
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        PicoSearchField(
                            value = query,
                            onValueChange = { query = it },
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { keyboard?.hide() }),
                            modifier = Modifier
                                .weight(1f)
                                .focusRequester(focusRequester)
                                .onGloballyPositioned {
                                    if (!focusRequested) {
                                        focusRequested = true
                                        focusRequester.requestFocus()
                                        keyboard?.show()
                                    }
                                },
                        )
                        Spacer(Modifier.width(AppDimens.Space12))
                        PicoIconButton(PicoIcons.Close, stringResource(R.string.cancel), onClick = onClose)
                    }
                    Spacer(Modifier.height(AppDimens.Space16))

                    if (debouncedQuery.isBlank()) {
                        Text(
                            text = stringResource(R.string.search_your_chats),
                            style = AppTypography.Body,
                            color = PicoColors.current.TextSecondary,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Spacer(Modifier.height(AppDimens.SectionSpacing))
                        SectionHeader(stringResource(R.string.recent))
                        Spacer(Modifier.height(AppDimens.Space8))
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(AppDimens.Space10)) {
                            items(conversations.take(3), key = { "recent-${it.id}" }) { chat ->
                                ChatRow(chat = chat, onClick = { onOpen(chat) })
                            }
                        }
                    } else if (results.isEmpty()) {
                        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                Mascot(size = AppDimens.OnboardingMascot)
                                Spacer(Modifier.height(AppDimens.Space12))
                                Text(text = stringResource(R.string.no_chats_found), style = AppTypography.Heading)
                                Spacer(Modifier.height(AppDimens.Space6))
                                Text(text = stringResource(R.string.try_a_different_word), style = AppTypography.Label, color = PicoColors.current.TextSecondary)
                            }
                        }
                    } else {
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(AppDimens.Space10),
                            contentPadding = PaddingValues(bottom = AppDimens.ScreenBottomClearance),
                        ) {
                            items(results, key = { "result-${it.id}" }) { chat ->
                                ChatRow(chat = chat, query = debouncedQuery, onClick = { onOpen(chat) })
                            }
                        }
                    }
                }
            }
        }
}

@Composable
private fun ChatRow(chat: Conversation, query: String = "", onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AppShapes.ChatCard)
            .background(PicoColors.current.Surface, AppShapes.ChatCard)
            .pressClickable(AppShapes.ChatCard, onClick = onClick),
    ) {
        Row(
            modifier = Modifier.padding(AppDimens.CardPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Mascot(size = AppDimens.ChatAvatar)
            Spacer(Modifier.width(AppDimens.Space14))
            Column(modifier = Modifier.weight(1f)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        text = highlightedMatch(chat.title, query),
                        style = AppTypography.BodyMedium.copy(textDirection = TextDirection.Content),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = contentTextAlign(chat.title),
                        modifier = Modifier.weight(1f),
                    )
                    if (chat.unread) {
                        Spacer(Modifier.width(AppDimens.Space8))
                        Box(
                            modifier = Modifier
                                .size(AppDimens.UnreadDot)
                                .clip(CircleShape)
                                .background(PicoColors.current.Primary),
                        )
                    }
                }
                Spacer(Modifier.height(AppDimens.Space4))
                Text(
                    text = highlightedMatch(chat.preview, query),
                    style = AppTypography.Label.copy(textDirection = TextDirection.Content),
                    color = PicoColors.current.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    textAlign = contentTextAlign(chat.preview),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Spacer(Modifier.width(AppDimens.Space8))
            Text(
                text = isolatedTime(chat.time, LocalConfiguration.current.locales[0] ?: Locale.ENGLISH),
                style = AppTypography.Caption.copy(textDirection = TextDirection.Content),
                color = PicoColors.current.TextTertiary,
            )
        }
    }
}

@Composable
private fun Transcript(conversation: Conversation, onBack: () -> Unit, onDelete: () -> Unit) {
    // Chat display language (spec 3.9): visual-only translation; stored text never changes.
    val transcriptSettings by rememberSettingsViewModel().settings.collectAsState()
    val displayTag = transcriptSettings.displayLanguage
    var menuOpen by remember { mutableStateOf(false) }
    var renameOpen by remember { mutableStateOf(false) }
    var renameText by remember(conversation.id) { mutableStateOf(conversation.title) }
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .statusBarsPadding()
            .padding(horizontal = AppDimens.ScreenHorizontal),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = AppDimens.ScreenVertical)
                .heightIn(min = AppDimens.CircleButton),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            PicoIconButton(PicoIcons.Back, stringResource(R.string.back), onClick = onBack)
            Text(
                text = conversation.title,
                modifier = Modifier.weight(1f),
                textAlign = TextAlign.Center,
                style = AppTypography.BodyMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Box {
                PicoIconButton(PicoIcons.More, stringResource(R.string.more), onClick = { menuOpen = true })
                DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.rename), style = AppTypography.Body) },
                        leadingIcon = {
                            Icon(
                                painterResource(PicoIcons.Edit),
                                contentDescription = null,
                                tint = PicoColors.current.TextPrimary,
                                modifier = Modifier.size(AppDimens.Icon),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            renameOpen = true
                        },
                    )
                    DropdownMenuItem(
                        text = { Text(stringResource(R.string.delete), style = AppTypography.Body, color = PicoColors.current.Error) },
                        leadingIcon = {
                            Icon(
                                painterResource(PicoIcons.Delete),
                                contentDescription = null,
                                tint = PicoColors.current.Error,
                                modifier = Modifier.size(AppDimens.Icon),
                            )
                        },
                        onClick = {
                            menuOpen = false
                            onDelete()
                        },
                    )
                }
            }
        }

        CompositionLocalProvider(
            LocalLayoutDirection provides if (conversation.direction == ChatDirection.RTL) LayoutDirection.Rtl else LayoutDirection.Ltr,
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(AppDimens.Space22),
                contentPadding = PaddingValues(top = AppDimens.Space12, bottom = AppDimens.ScreenBottomClearance),
            ) {
                items(conversation.messages) { message -> TranscriptMessage(message, conversation.direction, displayTag) }
            }
        }
    }

    if (renameOpen) {
        RenameSheet(
            value = renameText,
            onValueChange = { renameText = it },
            onConfirm = {
                renameOpen = false
                val title = renameText.trim()
                if (title.isNotEmpty() && title != conversation.title) {
                    scope.launch { AppContainer.instance.chatRepository.renameConversation(conversation.id, title) }
                }
            },
            onDismiss = { renameOpen = false },
        )
    }
}

/** Simple rename sheet: one field + confirm. */
@Composable
private fun RenameSheet(value: String, onValueChange: (String) -> Unit, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    com.askpico.pico.ui.designsystem.PicoSheet(onDismiss = onDismiss, fullHeight = false) {
        Column {
            Text(text = stringResource(R.string.rename), style = AppTypography.Heading)
            Spacer(Modifier.height(AppDimens.Space14))
            com.askpico.pico.ui.designsystem.PicoTextField(
                value = value,
                onValueChange = onValueChange,
                placeholder = stringResource(R.string.rename),
            )
            Spacer(Modifier.height(AppDimens.Space16))
            com.askpico.pico.ui.designsystem.PicoPrimaryButton(text = stringResource(R.string.rename), onClick = onConfirm)
            Spacer(Modifier.height(AppDimens.Space16))
        }
    }
}

@Composable
private fun TranscriptMessage(message: Message, direction: ChatDirection, displayTag: String = "en") {
    // Visual-only translation (spec 3.9): source text shows immediately, the translation
    // swaps in when ready; failure or a missing model keeps the source text. Never empty.
    val displayText = rememberTranslatedText(com.askpico.pico.voice.speech.VoiceMarkup.strip(message.text), displayTag)
    if (message.fromUser) {
        Column(modifier = Modifier.fillMaxWidth(), horizontalAlignment = Alignment.End) {
            Surface(shape = AppShapes.ChatBubble, color = PicoColors.current.SurfaceHigh) {
                Text(
                    text = displayText,
                    style = AppTypography.Body.copy(textDirection = TextDirection.Content),
                    color = PicoColors.current.TextPrimary,
                    modifier = Modifier.padding(horizontal = AppDimens.Space18, vertical = AppDimens.Space14),
                )
            }
            Spacer(Modifier.height(AppDimens.TimeGap))
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                        text = isolatedTime(message.time, if (direction == ChatDirection.RTL) Locale.forLanguageTag("ur-PK") else Locale.ENGLISH),
                        style = AppTypography.Caption.copy(textDirection = TextDirection.Content),
                        color = PicoColors.current.TextTertiary,
                    )
                Spacer(Modifier.width(AppDimens.Space4))
                Icon(
                    painterResource(PicoIcons.DoneAll),
                    contentDescription = stringResource(R.string.read),
                    tint = PicoColors.current.TextTertiary,
                    modifier = Modifier.size(AppDimens.CheckIcon),
                )
                if (message.fromVoice) {
                    Spacer(Modifier.width(AppDimens.Space6))
                    Icon(
                        painterResource(PicoIcons.Mic),
                        contentDescription = stringResource(R.string.voice),
                        tint = PicoColors.current.TextTertiary,
                        modifier = Modifier.size(AppDimens.CheckIcon),
                    )
                }
            }
        }
    } else {
        Row(modifier = Modifier.fillMaxWidth()) {
            Mascot(size = AppDimens.ChatAvatar)
            Spacer(Modifier.width(AppDimens.Space12))
            Column(modifier = Modifier.weight(1f)) {
                Text(text = displayText, style = AppTypography.ChatHeading.copy(textDirection = TextDirection.Content))
                message.imageUri?.let { uri ->
                    Spacer(Modifier.height(AppDimens.Space12))
                    ToolImageBlock(uri)
                }
                message.sections.forEach { section ->
                    Spacer(Modifier.height(AppDimens.Space16))
                    RichSectionRow(section, displayTag)
                }
                message.tip?.let { tip ->
                    val displayTip = rememberTranslatedText(tip, displayTag)
                    Spacer(Modifier.height(AppDimens.Space18))
                    Row(modifier = Modifier.fillMaxWidth()) {
                        Box(
                            modifier = Modifier
                                .width(AppDimens.TipBarWidth)
                                .height(AppDimens.TipBarHeight)
                                .clip(AppShapes.Pill)
                                .background(PicoColors.current.Primary),
                        )
                        Spacer(Modifier.width(AppDimens.Space12))
                        Text(text = displayTip, style = AppTypography.Label.copy(textDirection = TextDirection.Content), color = PicoColors.current.TextSecondary)
                    }
                }
                Spacer(Modifier.height(AppDimens.Space10))
                Text(
                        text = isolatedTime(message.time, if (direction == ChatDirection.RTL) Locale.forLanguageTag("ur-PK") else Locale.ENGLISH),
                        style = AppTypography.Caption.copy(textDirection = TextDirection.Content),
                        color = PicoColors.current.TextTertiary,
                    )
            }
        }
    }
}

private fun contentTextAlign(text: String): TextAlign {
    val firstStrong = text.firstOrNull { char ->
        Character.UnicodeScript.of(char.code) == Character.UnicodeScript.LATIN ||
            Character.UnicodeScript.of(char.code) == Character.UnicodeScript.ARABIC ||
            Character.UnicodeScript.of(char.code) == Character.UnicodeScript.DEVANAGARI
    }
    return if (firstStrong != null && Character.UnicodeScript.of(firstStrong.code) == Character.UnicodeScript.LATIN) TextAlign.Left else TextAlign.Right
}

private fun isolatedTime(raw: String, locale: Locale): String = "⁦${formatStoredTime(raw, locale)}⁩"

private fun formatStoredTime(raw: String, locale: Locale): String = try {
    val parsed = SimpleDateFormat("h:mm a", Locale.US).parse(raw)
    if (parsed == null) raw else DateFormat.getTimeInstance(DateFormat.SHORT, locale).format(parsed)
} catch (_: Exception) {
    raw
}

@Composable
private fun highlightedMatch(text: String, query: String): AnnotatedString {
    if (query.isBlank()) return AnnotatedString(text)
    return buildAnnotatedString {
        append(text)
        var index = text.indexOf(query, startIndex = 0, ignoreCase = true)
        while (index >= 0) {
            addStyle(
                style = SpanStyle(color = PicoColors.current.PrimaryOnLight),
                start = index,
                end = (index + query.length).coerceAtMost(text.length),
            )
            index = text.indexOf(query, startIndex = index + query.length, ignoreCase = true)
        }
    }
}

/** Rich reply section: rounded thumbnail, bold title, and lime-bulleted muted items. */
@Composable
private fun RichSectionRow(section: RichSection, displayTag: String) {
    val displayTitle = rememberTranslatedText(section.title, displayTag)
    Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.Top) {
        Box(
            modifier = Modifier
                .width(AppDimens.ChatImageWidth)
                .height(AppDimens.ChatImageHeight)
                .clip(AppShapes.Image)
                .background(PicoColors.current.SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            section.imageUrl?.let { url ->
                AsyncImage(
                    model = url,
                    contentDescription = section.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }
        }
        Spacer(Modifier.width(AppDimens.Space14))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = displayTitle, style = AppTypography.BodyMedium.copy(textDirection = TextDirection.Content))
            Spacer(Modifier.height(AppDimens.Space6))
            for (item in section.items) {
                val displayItem = rememberTranslatedText(item, displayTag)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(AppDimens.Bullet)
                            .clip(CircleShape)
                            .background(PicoColors.current.Primary),
                    )
                    Spacer(Modifier.width(AppDimens.Space8))
                    Text(text = displayItem, style = AppTypography.Label.copy(textDirection = TextDirection.Content), color = PicoColors.current.TextSecondary)
                }
                Spacer(Modifier.height(AppDimens.Space3))
            }
        }
    }
}

/** Tool result image (QR code, compressed photo) with save/share actions (spec 3.8).
 *  Gallery write happens only when the user taps save — scoped storage, no broad permission. */
@Composable
private fun ToolImageBlock(uri: String) {
    val context = androidx.compose.ui.platform.LocalContext.current
    Column {
        Box(
            modifier = Modifier
                .width(AppDimens.ChatImageWidth * 1.6f)
                .height(AppDimens.ChatImageWidth * 1.6f)
                .clip(AppShapes.Image)
                .background(PicoColors.current.SurfaceHigh),
            contentAlignment = Alignment.Center,
        ) {
            AsyncImage(
                model = uri,
                contentDescription = stringResource(R.string.qr_image),
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize(),
            )
        }
        Spacer(Modifier.height(AppDimens.Space8))
        Row(horizontalArrangement = Arrangement.spacedBy(AppDimens.Space14)) {
            Text(
                text = stringResource(R.string.save),
                style = AppTypography.Label,
                color = PicoColors.current.PrimaryOnLight,
                modifier = Modifier.pressClickable(AppShapes.Pill) {
                    saveToolImage(context, uri)
                }.padding(horizontal = AppDimens.Space12, vertical = AppDimens.Space8),
            )
            Text(
                text = stringResource(R.string.share),
                style = AppTypography.Label,
                color = PicoColors.current.PrimaryOnLight,
                modifier = Modifier.pressClickable(AppShapes.Pill) {
                    shareToolImage(context, uri)
                }.padding(horizontal = AppDimens.Space12, vertical = AppDimens.Space8),
            )
        }
    }
}

/** Save into the gallery via MediaStore — only ever called from the save button. */
private fun saveToolImage(context: android.content.Context, uri: String) {
    runCatching {
        val source = android.net.Uri.parse(uri)
        val bytes = context.contentResolver.openInputStream(source)?.readBytes() ?: return@runCatching
        val values = android.content.ContentValues().apply {
            put(android.provider.MediaStore.Images.Media.DISPLAY_NAME, "pico-${System.currentTimeMillis()}.png")
            put(android.provider.MediaStore.Images.Media.MIME_TYPE, "image/png")
            put(android.provider.MediaStore.Images.Media.RELATIVE_PATH, "Pictures/Pico")
        }
        val target = context.contentResolver.insert(android.provider.MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values)
        target?.let { context.contentResolver.openOutputStream(it)?.use { out -> out.write(bytes) } }
    }
}

private fun shareToolImage(context: android.content.Context, uri: String) {
    runCatching {
        val share = android.content.Intent(android.content.Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(android.content.Intent.EXTRA_STREAM, android.net.Uri.parse(uri))
            addFlags(android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(android.content.Intent.createChooser(share, null))
    }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 360, heightDp = 800)
@Composable
private fun ChatListPreview360() {
    PicoTheme { ChatScreen() }
}

@Preview(uiMode = Configuration.UI_MODE_NIGHT_YES, showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Preview(showBackground = true, backgroundColor = 0xFF0A0C0A, widthDp = 412, heightDp = 900)
@Composable
private fun ChatListPreview412() {
    PicoTheme { ChatScreen() }
}

/** Translates [text] for display when the chat display language differs; source text until ready. */
@Composable
private fun rememberTranslatedText(text: String, displayTag: String): String {
    var result by androidx.compose.runtime.remember(text, displayTag) { androidx.compose.runtime.mutableStateOf(text) }
    androidx.compose.runtime.LaunchedEffect(text, displayTag) {
        if (text.isNotBlank()) {
            val source = com.askpico.pico.translate.MessageTranslation.identifySourceTag(text)
            if (source != displayTag.take(2)) {
                val translated = AppContainer.instance.translationManager.translate(text, source, displayTag)
                if (!translated.isNullOrBlank()) result = translated
            }
        }
    }
    return result
}

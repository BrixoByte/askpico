package com.askpico.pico.ui.designsystem

import androidx.compose.ui.res.stringResource
import com.askpico.pico.R
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.askpico.pico.ui.theme.AppDimens
import com.askpico.pico.ui.theme.AppShapes
import com.askpico.pico.ui.theme.AppTypography
import com.askpico.pico.ui.theme.picoSettingsRowMinHeight
import com.askpico.pico.ui.theme.picoButtonHeight

/** Circular outline-icon button: Surface fill, one-pixel border, 44dp touch target. */
@Composable
fun PicoIconButton(
    icon: Int,
    description: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tint: Color = PicoColors.current.TextPrimary,
) {
    Box(
        modifier = modifier
            .size(AppDimens.CircleButton)
            .clip(AppShapes.IconButton)
            .background(PicoColors.current.Surface)
            .border(AppDimens.StrokeThin, PicoColors.current.Border, AppShapes.IconButton)
            .pressClickable(AppShapes.IconButton, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = description, tint = tint, modifier = Modifier.size(AppDimens.CircleButtonIcon))
    }
}

/** Lime circular action button used for primary round actions. */
@Composable
fun AccentCircleButton(icon: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier
            .size(AppDimens.AccentButton)
            .clip(CircleShape)
            .background(PicoColors.current.Primary)
            .pressClickable(CircleShape, pressedScale = 0.88f, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        Icon(painterResource(icon), contentDescription = description, tint = PicoColors.current.OnPrimary, modifier = Modifier.size(AppDimens.Icon))
    }
}

/** Compact pill used for the Pico logo chip and tinted plan chip. */
@Composable
fun PicoChip(
    text: String,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    accent: Boolean = false,
) {
    Row(
        modifier = modifier
            .clip(AppShapes.Pill)
            .background(if (accent) PicoColors.current.PrimaryTint else PicoColors.current.Surface)
            .then(
                if (accent) Modifier else Modifier.border(AppDimens.StrokeThin, PicoColors.current.Border, AppShapes.Pill),
            )
            .padding(horizontal = AppDimens.PillHorizontalPadding, vertical = AppDimens.PillVerticalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        leading?.invoke()
        if (leading != null) Spacer(Modifier.width(AppDimens.Space6))
        PicoAutoSizeText(
            text = text,
            style = AppTypography.Label,
            color = if (accent) PicoColors.current.PrimaryOnLight else PicoColors.current.TextPrimary,
        )
    }
}

/** Full-width lime call-to-action button. */
@Composable
fun PicoPrimaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = AppShapes.Pill
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = picoButtonHeight())
            .clip(shape)
            .background(if (enabled) PicoColors.current.Primary else PicoColors.current.SurfaceHigh, shape)
            .pressClickable(shape, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PicoAutoSizeText(
            text = text,
            style = AppTypography.Button,
            color = if (enabled) PicoColors.current.OnPrimary else PicoColors.current.TextTertiary,
        )
    }
}

/** Full-width dark secondary pill button. */
@Composable
fun PicoSecondaryButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true) {
    val shape = AppShapes.Pill
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = picoButtonHeight())
            .clip(shape)
            .background(if (enabled) PicoColors.current.Surface else PicoColors.current.SurfaceHigh, shape)
            .border(AppDimens.StrokeThin, PicoColors.current.Border, shape)
            .pressClickable(shape, enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        PicoAutoSizeText(
            text = text,
            style = AppTypography.Button,
            color = if (enabled) PicoColors.current.TextPrimary else PicoColors.current.TextTertiary,
        )
    }
}

/** Dark rounded input used instead of default Material text fields. */
@Composable
fun PicoTextField(
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    leadingIcon: Int? = null,
    visualTransformation: VisualTransformation = VisualTransformation.None,
    isError: Boolean = false,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    trailingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    minLines: Int = 1,
) {
    val shape = AppShapes.Field
    Box(
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = AppDimens.FieldHeight)
            .clip(shape)
            .background(PicoColors.current.Surface, shape)
            .border(AppDimens.StrokeThin, if (isError) PicoColors.current.Error else PicoColors.current.Border, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = AppDimens.Space16, vertical = AppDimens.Space14),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            leadingIcon?.let { icon ->
                Icon(painterResource(icon), contentDescription = null, tint = PicoColors.current.TextSecondary, modifier = Modifier.size(AppDimens.Icon))
                Spacer(Modifier.width(AppDimens.Space12))
            }
            Box(modifier = Modifier.weight(1f)) {
                if (value.isEmpty()) {
                    Text(
                        text = placeholder,
                        style = AppTypography.Body,
                        color = PicoColors.current.TextTertiary,
                        maxLines = 1,
                        overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis,
                    )
                }
                BasicTextField(
                    value = value,
                    onValueChange = onValueChange,
                    textStyle = AppTypography.Body.copy(color = PicoColors.current.TextPrimary),
                    singleLine = singleLine,
                    minLines = minLines,
                    visualTransformation = visualTransformation,
                    keyboardOptions = keyboardOptions,
                    keyboardActions = keyboardActions,
                    cursorBrush = SolidColor(PicoColors.current.PrimaryOnLight),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            trailingIcon?.let {
                Spacer(Modifier.width(AppDimens.Space12))
                it()
            }
        }
    }
}

/** Fully rounded dark search field used by Chat history. */
@Composable
fun PicoSearchField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        placeholder = { Text(stringResource(R.string.search_chats), style = AppTypography.Body, color = PicoColors.current.TextTertiary) },
        leadingIcon = {
            Icon(
                painterResource(PicoIcons.Search),
                contentDescription = null,
                tint = PicoColors.current.TextSecondary,
                modifier = Modifier.size(AppDimens.Icon),
            )
        },
        trailingIcon = if (value.isEmpty()) null else {
            {
                Icon(
                    painterResource(PicoIcons.Close),
                    contentDescription = stringResource(R.string.clear_search),
                    tint = PicoColors.current.TextSecondary,
                    modifier = Modifier
                        .size(AppDimens.Icon)
                        .pressClickable(CircleShape) { onValueChange("") },
                )
            }
        },
        singleLine = true,
        textStyle = AppTypography.Body,
        shape = AppShapes.Pill,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        colors = OutlinedTextFieldDefaults.colors(
            focusedContainerColor = PicoColors.current.Surface,
            unfocusedContainerColor = PicoColors.current.Surface,
            disabledContainerColor = PicoColors.current.Surface,
            focusedBorderColor = PicoColors.current.Border,
            unfocusedBorderColor = PicoColors.current.Border,
            cursorColor = PicoColors.current.PrimaryOnLight,
            focusedTextColor = PicoColors.current.TextPrimary,
            unfocusedTextColor = PicoColors.current.TextPrimary,
        ),
        modifier = modifier.fillMaxWidth().heightIn(min = AppDimens.FieldHeight),
    )
}

/** Equal-sized selectable card with lime selected border and a top-right check badge. */
@Composable
fun PicoSelectableCard(
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    minHeight: Dp = 0.dp,
    content: @Composable () -> Unit,
) {
    val shape = AppShapes.Card
    Box(modifier = modifier, contentAlignment = Alignment.Center) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = minHeight)
                .clip(shape)
                .background(PicoColors.current.Surface, shape)
                .border(
                    width = if (selected) AppDimens.StrokeSelected else AppDimens.StrokeThin,
                    color = if (selected) PicoColors.current.Primary else PicoColors.current.Border,
                    shape = shape,
                )
                .pressClickable(shape, onClick = onClick),
            contentAlignment = Alignment.Center,
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = AppDimens.SelectableHorizontalPadding, vertical = AppDimens.SelectableVerticalPadding),
                contentAlignment = Alignment.Center,
            ) {
                content()
            }
        }
        if (selected) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(AppDimens.CheckInset)
                    .size(AppDimens.CheckBadge)
                    .clip(CircleShape)
                    .background(PicoColors.current.Primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    painterResource(PicoIcons.Check),
                    contentDescription = stringResource(R.string.selected),
                    tint = PicoColors.current.OnPrimary,
                    modifier = Modifier.size(AppDimens.CheckIcon),
                )
            }
        }
    }
}

/** Centered onboarding progress dots. */
@Composable
fun PicoDotsIndicator(count: Int, current: Int, modifier: Modifier = Modifier) {
    Row(
        modifier = modifier,
        horizontalArrangement = Arrangement.spacedBy(AppDimens.DotGap),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            Box(
                modifier = Modifier
                    .size(if (index == current) AppDimens.DotActive else AppDimens.DotInactive)
                    .clip(CircleShape)
                    .background(if (index == current) PicoColors.current.Primary else PicoColors.current.Border),
            )
        }
    }
}

/** Small muted section label such as Today or Yesterday. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) {
    Text(text = text, style = AppTypography.Label, color = PicoColors.current.TextTertiary, modifier = modifier)
}

/** Centered mascot identity artwork without a circular background or ring. */
@Composable
fun MascotAvatar(outerSize: Dp, mascotSize: Dp, modifier: Modifier = Modifier) {
    Box(modifier = modifier.size(outerSize), contentAlignment = Alignment.Center) {
        Mascot(size = mascotSize)
    }
}

/** Rounded settings group with shared border and inset dividers. */
@Composable
fun PicoGroupCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    val shape = AppShapes.Card
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(shape)
            .background(PicoColors.current.Surface, shape)
            .border(AppDimens.StrokeThin, PicoColors.current.Border, shape),
        content = content,
    )
}

/** One row in a settings group. */
@Composable
fun PicoListRow(
    icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    trailing: String? = null,
    destructive: Boolean = false,
    showDivider: Boolean = true,
    onLongClick: (() -> Unit)? = null,
) {
    val tint = if (destructive) PicoColors.current.Error else PicoColors.current.TextPrimary
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = picoSettingsRowMinHeight())
                .pressClickable(AppShapes.Card, onLongClick = onLongClick, onClick = onClick)
                .padding(horizontal = AppDimens.SettingsHorizontalPadding, vertical = AppDimens.SettingsVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = tint, modifier = Modifier.size(AppDimens.SettingsIcon))
            Spacer(Modifier.width(AppDimens.Space16))
            Text(text = label, style = AppTypography.Body, color = tint, maxLines = 2, overflow = androidx.compose.ui.text.style.TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            if (trailing != null) {
                Text(text = trailing, style = AppTypography.Label, color = PicoColors.current.TextSecondary)
                Spacer(Modifier.width(AppDimens.Space6))
            }
            if (!destructive) {
                Icon(
                    painterResource(PicoIcons.Chevron),
                    contentDescription = null,
                    tint = PicoColors.current.TextTertiary,
                    modifier = Modifier.size(AppDimens.SettingsChevron),
                )
            }
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = AppDimens.SettingsDividerInset)
                    .height(AppDimens.StrokeThin)
                    .background(PicoColors.current.Border),
            )
        }
    }
}

/** Custom compact settings switch with lime-on and dark-gray-off states. */
@Composable
fun PicoSwitch(checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier) {
    val fraction by animateFloatAsState(targetValue = if (checked) 1f else 0f, label = "switchThumb")
    BoxWithConstraints(
        modifier = modifier
            .size(width = AppDimens.SwitchTrackWidth, height = AppDimens.SwitchTrackHeight)
            .clip(AppShapes.Pill)
            .background(if (checked) PicoColors.current.Primary else PicoColors.current.SurfaceHigh, AppShapes.Pill)
            .border(AppDimens.StrokeThin, if (checked) PicoColors.current.Primary else PicoColors.current.Border, AppShapes.Pill)
            .pressClickable(AppShapes.Pill) { onCheckedChange(!checked) },
    ) {
        val travel = maxWidth - AppDimens.SwitchThumb - (AppDimens.SwitchPadding * 2)
        Box(
            modifier = Modifier
                .offset(x = AppDimens.SwitchPadding + (travel * fraction), y = AppDimens.SwitchPadding)
                .size(AppDimens.SwitchThumb)
                .clip(CircleShape)
                .background(if (checked) PicoColors.current.OnPrimary else PicoColors.current.TextTertiary, CircleShape),
        )
    }
}

/** Settings row whose trailing control is a custom switch; tapping the row toggles it too. */
@Composable
fun SettingsToggleRow(
    icon: Int,
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    showDivider: Boolean = true,
) {
    Column(modifier = modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = picoSettingsRowMinHeight())
                .pressClickable(AppShapes.Card) { onCheckedChange(!checked) }
                .padding(horizontal = AppDimens.SettingsHorizontalPadding, vertical = AppDimens.SettingsVerticalPadding),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(painterResource(icon), contentDescription = null, tint = PicoColors.current.TextPrimary, modifier = Modifier.size(AppDimens.SettingsIcon))
            Spacer(Modifier.width(AppDimens.Space16))
            Text(text = label, style = AppTypography.Body, color = PicoColors.current.TextPrimary, modifier = Modifier.weight(1f))
            PicoSwitch(checked = checked, onCheckedChange = onCheckedChange)
        }
        if (showDivider) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = AppDimens.SettingsDividerInset)
                    .height(AppDimens.StrokeThin)
                    .background(PicoColors.current.Border),
            )
        }
    }
}

enum class BottomTabKind(val labelRes: Int) {
    HOME(R.string.home),
    CHAT(R.string.chat),
    PROFILE(R.string.profile),
}

data class BottomTab(val kind: BottomTabKind, val badge: Int = 0)

/** Floating rounded navigation bar, detached from the screen edges. */
@Composable
fun FloatingBottomBar(tabs: List<BottomTab>, selectedIndex: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val shape = AppShapes.Pill
    Box(
        modifier = modifier
            .navigationBarsPadding()
            .padding(
                start = AppDimens.BottomBarHorizontalMargin,
                end = AppDimens.BottomBarHorizontalMargin,
                bottom = AppDimens.BottomBarBottomMargin,
            )
            .fillMaxWidth()
            .heightIn(min = AppDimens.BottomBarHeight)
            .clip(shape)
            .background(PicoColors.current.Surface, shape)
            .border(AppDimens.StrokeThin, PicoColors.current.Border, shape),
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = AppDimens.BottomBarHeight)
                .padding(horizontal = AppDimens.Space8),
            horizontalArrangement = Arrangement.SpaceAround,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            tabs.forEachIndexed { index, tab ->
                val selected = index == selectedIndex
                val tint by animateColorAsState(
                    targetValue = if (selected) PicoColors.current.PrimaryOnLight else PicoColors.current.TextSecondary,
                    label = "navIconTint",
                )
                Column(
                    modifier = Modifier
                        .weight(1f)
                        .pressClickable(AppShapes.Pill, pressedScale = 0.88f) { onSelect(index) },
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center,
                ) {
                    Box(modifier = Modifier.size(AppDimens.BottomBarIconBox), contentAlignment = Alignment.Center) {
                        Icon(
                            painter = painterResource(bottomNavIcon(tab.kind, selected)),
                            contentDescription = stringResource(tab.kind.labelRes),
                            tint = tint,
                            modifier = Modifier.size(AppDimens.BottomBarIcon),
                        )
                        if (tab.badge > 0) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.TopEnd)
                                    .offset(x = AppDimens.BottomBarBadgeOffset)
                                    .sizeIn(minWidth = AppDimens.BottomBarBadge, minHeight = AppDimens.BottomBarBadge)
                                    .clip(CircleShape)
                                    .background(PicoColors.current.Badge),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    text = tab.badge.toString(),
                                    style = AppTypography.Caption.copy(fontSize = 10.sp, lineHeight = 10.sp),
                                    color = PicoColors.current.OnBadge,
                                    fontWeight = FontWeight.Bold,
                                )
                            }
                        }
                    }
                    Spacer(Modifier.height(AppDimens.Space4))
                    Box(
                        modifier = Modifier
                            .size(width = AppDimens.BottomBarUnderlineWidth, height = AppDimens.BottomBarUnderlineHeight)
                            .clip(AppShapes.Pill)
                            .background(if (selected) PicoColors.current.Primary else Color.Transparent),
                    )
                }
            }
        }
    }
}

private fun bottomNavIcon(kind: BottomTabKind, selected: Boolean): Int = when (kind) {
    BottomTabKind.HOME -> if (selected) PicoIcons.HomeFill else PicoIcons.HomeOutline
    BottomTabKind.CHAT -> if (selected) PicoIcons.ChatFill else PicoIcons.ChatOutline
    BottomTabKind.PROFILE -> if (selected) PicoIcons.PersonFill else PicoIcons.PersonOutline
}

/** Default tab set used by the root. */
fun defaultTabs(chatBadge: Int): List<BottomTab> = listOf(
    BottomTab(BottomTabKind.HOME),
    BottomTab(BottomTabKind.CHAT, badge = chatBadge),
    BottomTab(BottomTabKind.PROFILE),
)

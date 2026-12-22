package dev.personalspace.launcher.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.material3.ripple
import androidx.compose.ui.draw.clip
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.takeOrElse
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import dev.personalspace.launcher.UndoAction
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlinx.coroutines.delay

/** Tap target: native Material ripple in Expressive, unified opacity press in Editorial/Warm. */
@OptIn(ExperimentalFoundationApi::class)
fun Modifier.tap(
    enabled: Boolean = true,
    onLongClick: (() -> Unit)? = null,
    onClick: () -> Unit,
): Modifier = composed {
    val source = remember { MutableInteractionSource() }
    val pressed by source.collectIsPressedAsState()
    val reduced = LocalReducedMotion.current
    val design = LocalDesign.current
    val alpha by animateFloatAsState(
        targetValue = if (!design.useRipple && pressed) 0.6f else 1f,
        animationSpec = if (pressed) Motion.press(reduced) else Motion.quick(reduced),
        label = "tapAlpha",
    )
    this
        .graphicsLayer { this.alpha = alpha }
        .combinedClickable(
            interactionSource = source,
            indication = if (design.useRipple) ripple() else null,
            enabled = enabled,
            role = Role.Button,
            onLongClick = onLongClick,
            onClick = onClick,
        )
}

/** A rule along the top edge, in the mode's hairline colour unless [color] is given. */
fun Modifier.topBorder(color: Color = Color.Unspecified, width: Dp = 1.dp) = this then EdgeRule(color, width, top = true)

/** A rule along the bottom edge, in the mode's hairline colour unless [color] is given. */
fun Modifier.bottomBorder(color: Color = Color.Unspecified, width: Dp = 1.dp) = this then EdgeRule(color, width, top = false)

private data class EdgeRule(val color: Color, val width: Dp, val top: Boolean) : ModifierNodeElement<EdgeRuleNode>() {
    override fun create() = EdgeRuleNode(color, width, top)
    override fun update(node: EdgeRuleNode) {
        node.color = color
        node.width = width
        node.top = top
        node.invalidateDraw()
    }
}

private class EdgeRuleNode(var color: Color, var width: Dp, var top: Boolean) :
    Modifier.Node(), DrawModifierNode, CompositionLocalConsumerModifierNode {
    override fun ContentDrawScope.draw() {
        val stroke = width.toPx()
        drawRect(
            color.takeOrElse { currentValueOf(LocalPalette).hairline },
            topLeft = Offset(0f, if (top) 0f else size.height - stroke),
            size = size.copy(height = stroke),
        )
        drawContent()
    }
}

@Composable
fun Divider(modifier: Modifier = Modifier, color: Color = Hairline) {
    Box(modifier.fillMaxWidth().height(1.dp).background(color))
}

@Composable
fun Dot(color: Color, size: Dp = 8.dp, modifier: Modifier = Modifier) {
    Box(modifier.size(size).background(color, CircleShape))
}

/** Action button: adapts shape, fill, and border across Editorial, Expressive, and Warm themes. */
@Composable
fun SpaceButton(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    solid: Boolean = false,
    enabled: Boolean = true,
    height: Dp = 44.dp,
    style: TextStyle = Type.label,
    paddingH: Dp = 16.dp,
    textColor: Color? = null,
    dimWhenDisabled: Boolean = true,
) {
    val design = LocalDesign.current
    val fill = when {
        solid -> Accent
        design.useTonalCards -> SurfaceStrong
        else -> Paper
    }
    val content = textColor ?: when {
        solid -> OnAccent
        else -> Ink
    }
    val borderColor = when {
        !design.showBorderOnButtons -> Color.Transparent
        solid -> Accent
        else -> Hairline
    }
    Box(
        modifier
            .heightIn(min = height)
            .clip(design.buttonShape)
            .background(fill)
            .then(if (design.showBorderOnButtons) Modifier.border(1.dp, borderColor, design.buttonShape) else Modifier)
            .tap(enabled = enabled, onClick = onClick)
            .alpha(if (enabled || !dimWhenDisabled) 1f else 0.45f)
            .padding(horizontal = paddingH),
        contentAlignment = Alignment.Center,
    ) {
        Text(label, style = style.copy(color = content), maxLines = 1, overflow = TextOverflow.Ellipsis)
    }
}

@Composable
fun BackButton(onClick: () -> Unit, label: String = "Back") {
    val design = LocalDesign.current
    Box(
        Modifier.heightIn(min = 44.dp).clip(design.buttonShape).tap(onClick = onClick),
        contentAlignment = Alignment.CenterStart,
    ) {
        Box(
            Modifier
                .heightIn(min = 36.dp)
                .clip(design.buttonShape)
                .background(if (design.useTonalCards) SurfaceStrong else Paper)
                .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Hairline, design.buttonShape) else Modifier)
                .padding(horizontal = if (design.isExpressive) 16.dp else 12.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(label, style = ts(12f, if (design.isExpressive) 400 else 300, Ink), maxLines = 1)
        }
    }
}

/** Choice control: equal buttons in a row, the selected one solid. */
@Composable
fun Choices(options: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        options.forEachIndexed { index, option ->
            SpaceButton(option, { onSelect(index) }, Modifier.weight(1f), solid = index == selected, paddingH = 8.dp)
        }
    }
}

/** Compact choice buttons that hug their labels (Launcher settings and Preferences). */
@Composable
fun HugChoices(options: List<String>, selected: Int, onSelect: (Int) -> Unit, mutedUnselected: Boolean = false) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        options.forEachIndexed { index, option ->
            SpaceButton(
                option, { onSelect(index) }, height = 40.dp, solid = index == selected, paddingH = 16.dp,
                textColor = if (index != selected && mutedUnselected) Muted else null,
            )
        }
    }
}

/**
 * Row with a label and a muted value, divided below. The design draws rows that are buttons
 * 12 taller, the extra below the text, with the label and value inset 6 from each edge; [button] follows that.
 */
@Composable
fun ListRow(
    label: String,
    value: String? = null,
    onClick: (() -> Unit)? = null,
    onLongClick: (() -> Unit)? = null,
    labelStyle: TextStyle = Type.body,
    button: Boolean = onClick != null,
) {
    Column(Modifier.fillMaxWidth()) {
        Row(
            Modifier
                .fillMaxWidth()
                .then(if (onClick != null) Modifier.tap(onLongClick = onLongClick, onClick = onClick) else Modifier)
                .padding(start = if (button) 6.dp else 0.dp, end = if (button) 6.dp else 0.dp, top = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(label, style = labelStyle, modifier = Modifier.weight(1f), maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (value != null) Text(value, style = Type.labelMuted, maxLines = 1)
        }
        Divider()
    }
}

/** Labelled field with an underline: the design's text input. */
@Composable
fun FieldInput(
    label: String,
    value: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = true,
    minHeight: Dp = 0.dp,
    keyboardType: KeyboardType = KeyboardType.Text,
    imeAction: ImeAction = ImeAction.Done,
    onDone: () -> Unit = {},
) {
    val design = LocalDesign.current
    Column(modifier.fillMaxWidth().padding(top = 4.dp, bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = ts(12f, if (design.isExpressive) 400 else 300, Muted))
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            singleLine = singleLine,
            textStyle = Type.body,
            cursorBrush = SolidColor(Accent),
            keyboardOptions = KeyboardOptions(
                capitalization = if (keyboardType == KeyboardType.Text) KeyboardCapitalization.Sentences else KeyboardCapitalization.None,
                keyboardType = keyboardType,
                imeAction = imeAction,
            ),
            keyboardActions = KeyboardActions(onDone = { onDone() }, onSearch = { onDone() }, onGo = { onDone() }),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = maxOf(minHeight, if (design.useTonalCards) 48.dp else 24.dp))
                .then(
                    if (design.useTonalCards) Modifier.clip(design.inputShape).background(SurfaceCard).padding(horizontal = 16.dp, vertical = 12.dp)
                    else Modifier,
                ),
            decorationBox = { inner ->
                Box {
                    if (value.isEmpty()) Text(placeholder, style = ts(17f, 300, Placeholder))
                    inner()
                }
            },
        )
        if (!design.useTonalCards) Divider()
    }
}

/** Labelled field whose value is picked elsewhere (date, time). */
@Composable
fun FieldValue(label: String, value: String, onClick: () -> Unit, isPlaceholder: Boolean = false) {
    val design = LocalDesign.current
    Column(
        Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(top = 4.dp, bottom = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(label, style = ts(12f, if (design.isExpressive) 400 else 300, Muted))
        Box(
            Modifier
                .fillMaxWidth()
                .heightIn(min = if (design.useTonalCards) 48.dp else 28.dp)
                .then(
                    if (design.useTonalCards) Modifier.clip(design.inputShape).background(SurfaceCard).tap(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)
                    else Modifier.tap(onClick = onClick),
                ),
            contentAlignment = Alignment.CenterStart,
        ) {
            Text(value, style = if (isPlaceholder) ts(17f, 300, Placeholder) else Type.body)
        }
        if (!design.useTonalCards) Divider()
    }
}

/** Gentle left-swipe to remove row with unified snapback and Undo handled by the caller. */
@Composable
fun SwipeRemoveRow(
    onRemove: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    content: @Composable RowScope.() -> Unit,
) {
    val thresholdPx = with(LocalDensity.current) { 88.dp.toPx() }
    var offsetX by remember { mutableFloatStateOf(0f) }
    val reduced = LocalReducedMotion.current
    val animatedOffset by animateFloatAsState(
        targetValue = offsetX,
        animationSpec = Motion.base(reduced),
        label = "swipeOffset",
    )
    Box(modifier.fillMaxWidth()) {
        val reveal = (-animatedOffset / thresholdPx).coerceIn(0f, 1f)
        if (reveal > 0.02f) {
            Box(
                Modifier.matchParentSize().background(Paper).topBorder().padding(end = 16.dp)
                    .graphicsLayer { alpha = reveal },
                contentAlignment = Alignment.CenterEnd,
            ) {
                Text(
                    if (abs(offsetX) >= thresholdPx) "Release to remove" else "Remove",
                    style = ts(12f, 400, if (abs(offsetX) >= thresholdPx) Danger else Muted),
                )
            }
        }
        Row(
            Modifier
                .fillMaxWidth()
                .offset { IntOffset(animatedOffset.roundToInt(), 0) }
                .background(Paper)
                .then(
                    if (enabled) Modifier.draggable(
                        orientation = Orientation.Horizontal,
                        state = rememberDraggableState { delta ->
                            offsetX = (offsetX + delta).coerceIn(-thresholdPx * 1.4f, 0f)
                        },
                        onDragStopped = {
                            if (abs(offsetX) >= thresholdPx) {
                                offsetX = 0f
                                onRemove()
                            } else {
                                offsetX = 0f
                            }
                        },
                    ) else Modifier,
                ),
            verticalAlignment = Alignment.CenterVertically,
            content = content,
        )
    }
}

/** Calm paper/ink inline undo bar for reversible deletions. */
@Composable
fun UndoBar(action: UndoAction?, onUndo: () -> Unit, onDismiss: () -> Unit, modifier: Modifier = Modifier) {
    LaunchedEffect(action) {
        if (action != null) {
            delay(4_500)
            onDismiss()
        }
    }
    val reduced = LocalReducedMotion.current
    AnimatedVisibility(
        visible = action != null,
        modifier = modifier.navigationBarsPadding().padding(horizontal = 20.dp, vertical = 16.dp),
        enter = if (reduced) fadeIn(Motion.base(reduced = true))
        else fadeIn(Motion.base(reduced = false)) + slideInVertically(Motion.base(reduced = false)) { it / 2 },
        exit = if (reduced) fadeOut(Motion.quick(reduced = true))
        else fadeOut(Motion.quick(reduced = false)) + slideOutVertically(Motion.quick(reduced = false)) { it / 2 },
    ) {
        val current = action ?: return@AnimatedVisibility
        val design = LocalDesign.current
        Row(
            Modifier
                .fillMaxWidth()
                .clip(design.cardShape)
                .background(Ink)
                .then(if (design.showBorderOnButtons) Modifier.border(1.dp, Ink, design.cardShape) else Modifier)
                .padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                current.message, style = ts(14f, 300, Paper),
                modifier = Modifier.weight(1f), maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Box(
                Modifier.heightIn(min = 44.dp).clip(design.buttonShape).tap(onClick = onUndo).padding(horizontal = 12.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text("Undo", style = ts(14f, 400, if (design.isExpressive) Accent else Paper))
            }
        }
    }
}

@Composable
fun CapsLabel(text: String, modifier: Modifier = Modifier) {
    Text(text.uppercase(), style = Type.caps, modifier = modifier)
}

/**
 * The phase 1 screen template: Back, heading, content and actions,
 * padded 16/20/20/20 between the system bars.
 */
@Composable
fun P1Screen(
    title: String,
    subtitle: String? = null,
    onBack: (() -> Unit)?,
    titleStyle: TextStyle = Type.screenTitle,
    scroll: Boolean = true,
    actions: (@Composable ColumnScope.() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(Modifier.fillMaxSize().background(Paper).statusBarsPadding().navigationBarsPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 20.dp),
            verticalArrangement = Arrangement.spacedBy(20.dp),
        ) {
            if (onBack != null) BackButton(onBack)
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(title, style = titleStyle)
                if (subtitle != null) Text(subtitle, style = Type.labelMuted)
            }
            Column(
                Modifier.weight(1f).fillMaxWidth().then(if (scroll) Modifier.verticalScroll(rememberScrollState()) else Modifier),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                content = content,
            )
            if (actions != null) Column(verticalArrangement = Arrangement.spacedBy(8.dp), content = actions)
        }
    }
}

/** Bottom sheet adapting shape, tonal fill, and drag handle across themes. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlatSheet(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val design = LocalDesign.current
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        shape = design.sheetShape,
        containerColor = if (design.useTonalCards) SurfaceCard else Paper,
        contentColor = Ink,
        tonalElevation = 0.dp,
        dragHandle = if (design.showSheetHandle) {
            {
                Box(Modifier.padding(top = 12.dp, bottom = 4.dp).size(width = 32.dp, height = 4.dp).clip(CircleShape).background(Faint))
            }
        } else null,
        scrimColor = Scrim,
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .then(if (design.useTonalCards) Modifier else Modifier.topBorder())
                .navigationBarsPadding()
                .padding(start = 20.dp, end = 20.dp, top = if (design.showSheetHandle) 12.dp else 21.dp),
            content = content,
        )
    }
}

/** Sheet footer: hairline (in Editorial/Warm), then right-aligned actions. */
@Composable
fun SheetFooter(content: @Composable () -> Unit) {
    val design = LocalDesign.current
    Row(
        Modifier.fillMaxWidth().then(if (design.useTonalCards) Modifier else Modifier.topBorder()).padding(top = 16.dp, bottom = 20.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
    ) { content() }
}

@Composable
fun SheetRow(label: String, value: String? = null, onClick: () -> Unit) {
    val design = LocalDesign.current
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 52.dp)
            .then(if (design.useTonalCards) Modifier.clip(design.inputShape) else Modifier.topBorder())
            .tap(onClick = onClick)
            .then(if (design.useTonalCards) Modifier.padding(horizontal = 8.dp) else Modifier),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(label, style = ts(17f, 300, lh = 1.4118f), modifier = Modifier.weight(1f))
        if (value != null) Text(value, style = ts(14f, 300, Muted, lh = 1.4286f, tnum = true))
    }
}

@Composable
fun Gap(height: Dp) = Spacer(Modifier.height(height))

val NoPadding = PaddingValues(0.dp)

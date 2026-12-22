package dev.personalspace.launcher.ui

import androidx.compose.material3.LocalTextStyle
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import kotlin.math.roundToInt

/** Inter Tight's ascent plus descent, in ems (hhea 1984 + 494 over 2048). */
private const val FONT_HEIGHT = 1.2099609f

/**
 * Lays text out in CSS line boxes. When the line height is tighter than the font, Compose keeps the
 * font's full height above the first line and below the last, where CSS trims that overflow; the
 * design is measured in CSS. Trimming it the same way puts clocks and titles where the design has them.
 */
fun Modifier.cssLineBox(fontSize: TextUnit, lineHeight: TextUnit): Modifier =
    if (!fontSize.isSp || !lineHeight.isSp || lineHeight.value >= fontSize.value * FONT_HEIGHT) this
    else layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        val trim = ((FONT_HEIGHT * fontSize.toPx() - lineHeight.toPx()) / 2f).roundToInt().coerceAtLeast(0)
        layout(placeable.width, (placeable.height - 2 * trim).coerceAtLeast(0)) { placeable.place(0, -trim) }
    }

/** Material's Text, in CSS line boxes (see [cssLineBox]). */
@Composable
fun Text(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontStyle: FontStyle? = null,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    letterSpacing: TextUnit = TextUnit.Unspecified,
    textDecoration: TextDecoration? = null,
    textAlign: TextAlign? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    softWrap: Boolean = true,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    onTextLayout: ((TextLayoutResult) -> Unit)? = null,
    style: TextStyle = LocalTextStyle.current,
) {
    val size = if (fontSize != TextUnit.Unspecified) fontSize else style.fontSize
    val height = if (lineHeight != TextUnit.Unspecified) lineHeight else style.lineHeight
    androidx.compose.material3.Text(
        text = text,
        modifier = modifier.cssLineBox(size, height),
        color = color,
        fontSize = fontSize,
        fontStyle = fontStyle,
        fontWeight = fontWeight,
        fontFamily = fontFamily,
        letterSpacing = letterSpacing,
        textDecoration = textDecoration,
        textAlign = textAlign,
        lineHeight = lineHeight,
        overflow = overflow,
        softWrap = softWrap,
        maxLines = maxLines,
        minLines = minLines,
        onTextLayout = onTextLayout,
        style = style,
    )
}

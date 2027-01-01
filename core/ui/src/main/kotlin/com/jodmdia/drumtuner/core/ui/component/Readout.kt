package com.jodmdia.drumtuner.core.ui.component

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.BaselineShift
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.em
import com.jodmdia.drumtuner.core.ui.theme.LocalStageColors
import com.jodmdia.drumtuner.core.ui.theme.NumeralFont
import com.jodmdia.drumtuner.core.ui.theme.TABULAR

/** Type sized from the space it stands in, so it is always as large as the layout allows. */
@Composable
fun StageNumeral(
    text: String,
    height: Dp,
    modifier: Modifier = Modifier,
    color: Color = MaterialTheme.colorScheme.onSurface,
    weight: FontWeight = FontWeight.SemiBold,
) {
    val size = with(LocalDensity.current) { height.toSp() }
    Text(
        text = withRaisedSharp(text),
        modifier = modifier,
        color = color,
        maxLines = 1,
        softWrap = false,
        textAlign = TextAlign.Center,
        style = TextStyle(
            fontFamily = NumeralFont,
            fontWeight = weight,
            fontSize = size,
            lineHeight = size,
            fontFeatureSettings = TABULAR,
        ),
    )
}

/** The font has no sharp sign, and the one that the system lends is too large and too low. */
private fun withRaisedSharp(text: String): AnnotatedString = buildAnnotatedString {
    for (char in text) {
        if (char == '♯') withStyle(SpanStyle(fontSize = 0.62.em, baselineShift = BaselineShift(0.5f))) { append(char) } else append(char)
    }
}

/** Three bars of rising height plus a word, so the level never depends on colour alone. */
@Composable
fun ConfidenceMeter(bars: Int, label: String, modifier: Modifier = Modifier) {
    val light = LocalStageColors.current.light
    Row(
        modifier.clearAndSetSemantics { contentDescription = label },
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp), verticalAlignment = Alignment.Bottom) {
            for (bar in 1..3) {
                Box(
                    Modifier
                        .width(5.dp)
                        .height((5 + bar * 4).dp)
                        .background(
                            if (bar <= bars) light else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(2.dp),
                        ),
                )
            }
        }
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

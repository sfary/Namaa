package com.sfary.namaa.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.sfary.namaa.domain.text.Markdown
import com.sfary.namaa.ui.theme.Spacing

@Composable
private fun spans(spans: List<Markdown.Span>): AnnotatedString {
    val codeBg = MaterialTheme.colorScheme.surfaceVariant
    return buildAnnotatedString {
        spans.forEach { s ->
            withStyle(
                SpanStyle(
                    fontWeight = if (s.bold) FontWeight.Bold else null,
                    fontStyle = if (s.italic) FontStyle.Italic else null,
                    textDecoration = if (s.strike) TextDecoration.LineThrough else null,
                    fontFamily = if (s.code) FontFamily.Monospace else null,
                    background = if (s.code) codeBg else androidx.compose.ui.graphics.Color.Unspecified,
                ),
            ) { append(s.text) }
        }
    }
}

/** Renders the notes Markdown subset. Checklist items can be toggled through [onToggleCheck]. */
@Composable
fun MarkdownText(text: String, modifier: Modifier = Modifier, onToggleCheck: ((line: Int) -> Unit)? = null) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Markdown.parse(text).forEach { b ->
            when (b) {
                is Markdown.Heading -> Text(
                    spans(b.spans),
                    style = when (b.level) { 1 -> MaterialTheme.typography.headlineSmall; 2 -> MaterialTheme.typography.titleLarge; else -> MaterialTheme.typography.titleMedium },
                    fontWeight = FontWeight.SemiBold,
                )
                is Markdown.Bullet -> Row { Text("•  "); Text(spans(b.spans)) }
                is Markdown.Numbered -> Row { Text("${b.number}.  "); Text(spans(b.spans)) }
                is Markdown.Check -> Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(checked = b.checked, onCheckedChange = onToggleCheck?.let { { _: Boolean -> it(b.line) } })
                    Text(spans(b.spans), textDecoration = if (b.checked) TextDecoration.LineThrough else null,
                        color = if (b.checked) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface)
                }
                is Markdown.Quote -> Row {
                    Spacer(Modifier.width(3.dp).height(20.dp).padding(end = 0.dp))
                    androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.primary, modifier = Modifier.width(3.dp).height(22.dp)) {}
                    Spacer(Modifier.width(Spacing.sm))
                    Text(spans(b.spans), fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                is Markdown.Paragraph -> Text(spans(b.spans), style = MaterialTheme.typography.bodyLarge)
                is Markdown.Blank -> Spacer(Modifier.height(Spacing.xs))
            }
        }
    }
}

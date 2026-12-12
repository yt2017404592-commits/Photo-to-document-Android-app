package com.photodocpro.app.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.photodocpro.app.format.BlockType
import com.photodocpro.app.format.DocumentContent

private val PaperInk = Color(0xFF1B1F23)
private val PaperMuted = Color(0xFF64748B)
private val PaperAccent = Color(0xFF0F766E)

/**
 * Renders a [DocumentContent] like a sheet of paper: title, date line, headings, paragraphs,
 * bullets and numbered items. Used for the live preview in the editor and for DOCX / TXT previews.
 */
@Composable
fun DocumentPaper(content: DocumentContent, modifier: Modifier = Modifier) {
    val blocks = content.blocks()
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        color = Color.White,
        shadowElevation = 3.dp
    ) {
        Column(modifier = Modifier.padding(horizontal = 22.dp, vertical = 26.dp)) {
            if (content.title.isNotBlank()) {
                Text(
                    text = content.title.trim(),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = PaperInk
                )
            }
            if (content.date.isNotBlank()) {
                Spacer(Modifier.height(4.dp))
                Text(
                    text = content.date.trim(),
                    style = MaterialTheme.typography.bodySmall,
                    color = PaperMuted
                )
            }
            if (content.title.isNotBlank() || content.date.isNotBlank()) {
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Color(0xFFCBD5E1))
                Spacer(Modifier.height(14.dp))
            }

            if (blocks.isEmpty()) {
                Text(
                    text = "Nothing to show yet. Type some text in the Edit tab.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = PaperMuted
                )
            }

            blocks.forEachIndexed { index, block ->
                val next = blocks.getOrNull(index + 1)
                val inList = block.type == BlockType.BULLET || block.type == BlockType.NUMBERED
                val bottomGap = if (inList && next?.type == block.type) 4.dp else 12.dp
                when (block.type) {
                    BlockType.HEADING -> {
                        Text(
                            text = block.text,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = PaperAccent,
                            modifier = Modifier.padding(top = if (index == 0) 0.dp else 6.dp)
                        )
                        Spacer(Modifier.height(6.dp))
                    }
                    BlockType.PARAGRAPH -> {
                        Text(
                            text = block.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = PaperInk
                        )
                        Spacer(Modifier.height(bottomGap))
                    }
                    BlockType.BULLET -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                            Text(
                                text = "•",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PaperInk,
                                modifier = Modifier.width(22.dp)
                            )
                            Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PaperInk
                            )
                        }
                        Spacer(Modifier.height(bottomGap))
                    }
                    BlockType.NUMBERED -> {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
                            Text(
                                text = "${block.number}.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = PaperInk,
                                modifier = Modifier.width(28.dp)
                            )
                            Text(
                                text = block.text,
                                style = MaterialTheme.typography.bodyMedium,
                                color = PaperInk
                            )
                        }
                        Spacer(Modifier.height(bottomGap))
                    }
                }
            }
        }
    }
}

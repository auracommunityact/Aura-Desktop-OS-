package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteSweep
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Public
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.repository.AiAssistantMode
import com.example.ui.components.AuraGlassCard
import com.example.ui.components.AuraStatusPill
import com.example.ui.components.StatusTone
import com.example.ui.theme.AuraCyan
import com.example.ui.theme.AuraError
import com.example.ui.theme.AuraViolet
import com.example.ui.viewmodel.AssistantMessage
import com.example.ui.viewmodel.AssistantUiState
import com.example.ui.viewmodel.AssistantViewModel

private val QUICK_PROMPTS = listOf(
    "Latest Ubuntu 24.04 TigerVNC + noVNC systemd setup",
    "Diagnose WebSocket 1006 disconnect behind Nginx proxy",
    "Secure per-user XFCE4 sandbox without Docker socket",
    "Optimize noVNC compression for mobile LTE"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun AssistantScreen(
    viewModel: AssistantViewModel
) {
    val selectedMode by viewModel.selectedMode.collectAsStateWithLifecycle()
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val messages by viewModel.messages.collectAsStateWithLifecycle()

    var inputText by remember { mutableStateOf("") }
    val clipboard = LocalClipboardManager.current
    val uriHandler = LocalUriHandler.current

    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 840.dp)
                .padding(horizontal = 20.dp, vertical = 14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text("Aura AI Linux Ops", style = MaterialTheme.typography.headlineMedium)
                    Text(
                        text = selectedMode.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (messages.isNotEmpty()) {
                    IconButton(onClick = { viewModel.clearConversation() }) {
                        Icon(Icons.Filled.DeleteSweep, contentDescription = "Clear chat")
                    }
                }
            }

            Spacer(Modifier.height(10.dp))

            // Mode selector: Search-Grounded (gemini-4-hydrogen + Google Search) vs Deep Think (gemini-4-carbon + HIGH)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = selectedMode == AiAssistantMode.SEARCH_GROUNDED,
                    onClick = { viewModel.selectMode(AiAssistantMode.SEARCH_GROUNDED) },
                    leadingIcon = { Icon(Icons.Filled.Public, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Search Grounded") },
                    modifier = Modifier.weight(1f).testTag("ai_mode_search")
                )
                FilterChip(
                    selected = selectedMode == AiAssistantMode.DEEP_THINKING,
                    onClick = { viewModel.selectMode(AiAssistantMode.DEEP_THINKING) },
                    leadingIcon = { Icon(Icons.Filled.Psychology, contentDescription = null, modifier = Modifier.size(16.dp)) },
                    label = { Text("Deep Think") },
                    modifier = Modifier.weight(1f).testTag("ai_mode_deep_think")
                )
            }

            Spacer(Modifier.height(10.dp))

            LazyColumn(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                contentPadding = PaddingValues(vertical = 8.dp)
            ) {
                if (messages.isEmpty() && uiState is AssistantUiState.Idle) {
                    item {
                        AuraGlassCard(highlighted = true) {
                            AuraStatusPill(
                                label = if (selectedMode == AiAssistantMode.SEARCH_GROUNDED) "LIVE SEARCH GROUNDING" else "HIGH-REASONING ARCHITECT",
                                tone = StatusTone.INFO
                            )
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = "Ask anything about Ubuntu 24.04 LTS, XFCE4, TigerVNC, noVNC WebSockets, or shell automation.",
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Spacer(Modifier.height(12.dp))
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                QUICK_PROMPTS.forEach { suggestion ->
                                    AssistChip(
                                        onClick = { viewModel.sendQuery(suggestion) },
                                        label = { Text(suggestion, maxLines = 1, overflow = TextOverflow.Ellipsis) }
                                    )
                                }
                            }
                        }
                    }
                }

                items(messages, key = { it.id }) { msg ->
                    AssistantMessageBubble(
                        message = msg,
                        onCopy = { clipboard.setText(AnnotatedString(msg.text)) },
                        onOpenSource = { url -> uriHandler.openUri(url) }
                    )
                }

                when (val state = uiState) {
                    AssistantUiState.Loading -> {
                        item {
                            AuraGlassCard {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = AuraViolet)
                                    Spacer(Modifier.width(12.dp))
                                    Text(
                                        text = if (selectedMode == AiAssistantMode.DEEP_THINKING) {
                                            "Deep reasoning in progress..."
                                        } else {
                                            "Searching live docs & synthesizing..."
                                        },
                                        style = MaterialTheme.typography.bodyMedium
                                    )
                                }
                            }
                        }
                    }
                    is AssistantUiState.Streaming -> {
                        item {
                            AssistantMessageBubble(
                                message = AssistantMessage(
                                    id = "streaming",
                                    isUser = false,
                                    text = state.partialText,
                                    mode = selectedMode,
                                    sources = state.sources
                                ),
                                onCopy = { clipboard.setText(AnnotatedString(state.partialText)) },
                                onOpenSource = { url -> uriHandler.openUri(url) }
                            )
                        }
                    }
                    is AssistantUiState.Error -> {
                        item {
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = MaterialTheme.colorScheme.errorContainer,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = state.message,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = AuraError,
                                    modifier = Modifier.padding(14.dp)
                                )
                            }
                        }
                    }
                    AssistantUiState.Idle -> Unit
                }
            }

            Spacer(Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = inputText,
                    onValueChange = {
                        inputText = it
                        viewModel.clearError()
                    },
                    placeholder = { Text("Ask Linux / noVNC / Ubuntu question...") },
                    modifier = Modifier
                        .weight(1f)
                        .testTag("ai_prompt_input"),
                    maxLines = 3,
                    shape = RoundedCornerShape(14.dp)
                )
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = AuraViolet,
                    modifier = Modifier
                        .size(54.dp)
                        .clickable(enabled = inputText.isNotBlank() && uiState !is AssistantUiState.Loading) {
                            val prompt = inputText
                            inputText = ""
                            viewModel.sendQuery(prompt)
                        }
                        .testTag("ai_send_button")
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = "Send prompt",
                            tint = androidx.compose.ui.graphics.Color.White
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AssistantMessageBubble(
    message: AssistantMessage,
    onCopy: () -> Unit,
    onOpenSource: (String) -> Unit
) {
    val borderColor = if (message.isUser) {
        AuraCyan.copy(alpha = 0.45f)
    } else {
        AuraViolet.copy(alpha = 0.45f)
    }
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (message.isUser) {
            MaterialTheme.colorScheme.surfaceVariant
        } else {
            MaterialTheme.colorScheme.surface
        },
        modifier = Modifier
            .fillMaxWidth()
            .border(1.dp, borderColor, RoundedCornerShape(18.dp))
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = if (message.isUser) "OPERATOR" else "AURA AI OPS • ${message.mode.label}",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (message.isUser) AuraCyan else AuraViolet
                )
                if (!message.isUser) {
                    IconButton(onClick = onCopy, modifier = Modifier.size(32.dp)) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy response", modifier = Modifier.size(16.dp))
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            Text(
                text = message.text,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            if (message.sources.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    message.sources.forEach { (title, url) ->
                        AssistChip(
                            onClick = { onOpenSource(url) },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            },
                            label = {
                                Text(
                                    text = title,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.widthIn(max = 180.dp)
                                )
                            }
                        )
                    }
                }
            }
        }
    }
}

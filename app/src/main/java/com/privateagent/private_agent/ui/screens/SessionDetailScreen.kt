package com.privateagent.private_agent.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.privateagent.private_agent.data.model.ChatMessage
import com.privateagent.private_agent.data.model.ChatRole
import com.privateagent.private_agent.data.model.TaskHistoryEntry
import com.privateagent.private_agent.data.model.TaskStatus
import com.privateagent.private_agent.ui.components.ChatBubble
import com.privateagent.private_agent.ui.components.GlassCard
import com.privateagent.private_agent.ui.components.LiquidGlassScaffold
import com.privateagent.private_agent.ui.components.StatusChip
import com.privateagent.private_agent.ui.theme.JarvisColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SessionDetailScreen(
    entry: TaskHistoryEntry?,
    onBack: () -> Unit
) {
    LiquidGlassScaffold {
        Column(modifier = Modifier.fillMaxSize().statusBarsPadding().navigationBarsPadding()) {
            TopAppBar(
                title = { Text("Session Replay") },
                navigationIcon = {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color.Transparent)
            )
            if (entry == null) {
                Column(
                    modifier = Modifier.fillMaxSize().padding(24.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text("Session not found.", style = MaterialTheme.typography.bodyLarge)
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    item {
                        GlassCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(entry.mode.label.uppercase(), style = MaterialTheme.typography.labelMedium, color = JarvisColors.ArcCyan)
                                StatusChip(
                                    label = entry.status.label,
                                    color = if (entry.status == TaskStatus.COMPLETED) JarvisColors.Emerald else JarvisColors.Danger
                                )
                            }
                            Spacer(Modifier.height(8.dp))
                            Text(entry.prompt, style = MaterialTheme.typography.titleMedium)
                        }
                    }
                    items(entry.logs) { line ->
                        val role = when {
                            line.startsWith("User:") -> ChatRole.USER
                            line.startsWith("Action:") -> ChatRole.ACTION
                            line.startsWith("System:") || line.startsWith("Error:") -> ChatRole.SYSTEM
                            else -> ChatRole.ASSISTANT
                        }
                        val content = line.substringAfter(":").trim()
                        ChatBubble(ChatMessage(role = role, content = content))
                    }
                    item { Spacer(Modifier.height(24.dp)) }
                }
            }
        }
    }
}

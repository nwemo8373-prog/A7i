package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.model.ConversationMessage
import com.example.ui.theme.NegmBorderSubtle
import com.example.ui.theme.NegmCrimson
import com.example.ui.theme.NegmCyan
import com.example.ui.theme.NegmSapphire
import com.example.ui.theme.NegmSurfaceCard
import com.example.ui.theme.NegmSurfaceElevated
import com.example.ui.theme.NegmTextMuted
import com.example.ui.theme.NegmTextPrimary
import com.example.ui.theme.NegmTextSecondary
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun HistoryScreen(
    messages: List<ConversationMessage>,
    onDeleteMessage: (Long) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var searchQuery by remember { mutableStateOf("") }
    var showClearDialog by remember { mutableStateOf(false) }

    val filtered = remember(messages, searchQuery) {
        if (searchQuery.isBlank()) {
            messages.reversed()
        } else {
            val q = searchQuery.trim().lowercase()
            messages.filter {
                it.content.lowercase().contains(q) ||
                    it.intentType.lowercase().contains(q) ||
                    it.engineUsed.lowercase().contains(q)
            }.reversed()
        }
    }

    val timeFormat = remember { SimpleDateFormat("dd MMM • hh:mm a", Locale("ar", "EG")) }

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column {
                    Text(
                        text = "سجل المحادثات",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NegmTextPrimary,
                    )
                    Text(
                        text = "محفوظ محلياً على هاتفك عبر Room (${messages.size})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NegmTextSecondary,
                    )
                }
                if (messages.isNotEmpty()) {
                    IconButton(
                        onClick = { showClearDialog = true },
                        modifier = Modifier.testTag("clear_history_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DeleteSweep,
                            contentDescription = "مسح السجل بالكامل",
                            tint = NegmCrimson,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text("ابحث داخل المحادثات...", color = NegmTextMuted) },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = null,
                        tint = NegmTextMuted,
                    )
                },
                singleLine = true,
                shape = RoundedCornerShape(18.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedBorderColor = NegmCyan,
                    unfocusedBorderColor = NegmBorderSubtle,
                    focusedContainerColor = NegmSurfaceCard,
                    unfocusedContainerColor = NegmSurfaceCard,
                    focusedTextColor = NegmTextPrimary,
                    unfocusedTextColor = NegmTextPrimary,
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("history_search_input"),
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (filtered.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center,
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.History,
                            contentDescription = null,
                            tint = NegmTextMuted,
                            modifier = Modifier.size(56.dp),
                        )
                        Text(
                            text = if (searchQuery.isBlank()) {
                                "لسه مفيش محادثات محفوظة.\nابدأ بالتحدث مع NEGM AI من الشاشة الرئيسية."
                            } else {
                                "مفيش نتائج مطابقة لبحثك."
                            },
                            style = MaterialTheme.typography.bodyLarge,
                            color = NegmTextSecondary,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 16.dp),
                ) {
                    items(filtered, key = { it.id }) { item ->
                        val isUser = item.role == "user"
                        val isSystem = item.role == "system"
                        val borderColor = when {
                            isSystem -> NegmCrimson.copy(alpha = 0.5f)
                            isUser -> NegmSapphire.copy(alpha = 0.55f)
                            else -> NegmBorderSubtle
                        }
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (isUser) NegmSurfaceElevated else NegmSurfaceCard,
                            border = BorderStroke(1.dp, borderColor),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("history_item_${item.id}"),
                        ) {
                            Column(
                                modifier = Modifier.padding(14.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Row(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Text(
                                            text = when (item.role) {
                                                "user" -> "أنت"
                                                "system" -> "تنبيه"
                                                else -> "NEGM AI"
                                            },
                                            style = MaterialTheme.typography.labelLarge,
                                            color = when (item.role) {
                                                "user" -> NegmCyan
                                                "system" -> NegmCrimson
                                                else -> NegmSapphire
                                            },
                                        )
                                        if (item.engineUsed.isNotBlank()) {
                                            Surface(
                                                shape = RoundedCornerShape(6.dp),
                                                color = NegmVoidBadge(),
                                            ) {
                                                Text(
                                                    text = item.engineUsed,
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = NegmTextSecondary,
                                                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                                                )
                                            }
                                        }
                                    }

                                    IconButton(onClick = { onDeleteMessage(item.id) }) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "حذف الرسالة",
                                            tint = NegmTextMuted,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                }

                                Text(
                                    text = item.content,
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = NegmTextPrimary,
                                )

                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text(
                                        text = listOf(item.intentType, item.actionStatus)
                                            .filter { it.isNotBlank() }
                                            .joinToString(" • "),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NegmTextMuted,
                                    )
                                    Text(
                                        text = timeFormat.format(Date(item.timestamp)),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = NegmTextMuted,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showClearDialog) {
        AlertDialog(
            onDismissRequest = { showClearDialog = false },
            containerColor = NegmSurfaceCard,
            title = { Text("مسح سجل المحادثات؟") },
            text = { Text("سيتم حذف جميع المحادثات المحفوظة محلياً على الهاتف نهائياً.") },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearDialog = false
                        onClearAll()
                    },
                    modifier = Modifier.testTag("confirm_clear_history_button"),
                ) {
                    Text("مسح الكل", color = NegmCrimson)
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearDialog = false }) {
                    Text("إلغاء")
                }
            },
        )
    }
}

@Composable
private fun NegmVoidBadge() = androidx.compose.ui.graphics.Color(0xFF061022)

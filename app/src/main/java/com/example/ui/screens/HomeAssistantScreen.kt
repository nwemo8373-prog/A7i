package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Hearing
import androidx.compose.material.icons.rounded.HearingDisabled
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.manager.AssistantRuntimeState
import com.example.model.AssistantSettings
import com.example.model.AssistantVisualState
import com.example.model.ServerStatus
import com.example.ui.components.NegmOrb
import com.example.ui.theme.NegmBorderSubtle
import com.example.ui.theme.NegmCrimson
import com.example.ui.theme.NegmCyan
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmSapphire
import com.example.ui.theme.NegmSurfaceCard
import com.example.ui.theme.NegmSurfaceElevated
import com.example.ui.theme.NegmTextMuted
import com.example.ui.theme.NegmTextPrimary
import com.example.ui.theme.NegmTextSecondary
import com.example.ui.theme.NegmVoid

private val QUICK_EGYPTIAN_COMMANDS = listOf(
    "الساعة كام",
    "افتح واتساب",
    "افتح يوتيوب",
    "اقرأ الشاشة",
    "افتح الإعدادات",
    "اقرأ الإشعارات",
    "شغل الواي فاي",
    "اشرح لي الذكاء الاصطناعي",
)

@Composable
fun HomeAssistantScreen(
    runtime: AssistantRuntimeState,
    settings: AssistantSettings,
    audioLevel: Float,
    partialTranscript: String,
    isSpeaking: Boolean,
    isWakeServiceRunning: Boolean,
    onOrbClick: () -> Unit,
    onSendCommand: (String) -> Unit,
    onToggleWakeWord: () -> Unit,
    onStopSpeaking: () -> Unit,
    onOpenOverlayPreview: () -> Unit,
    onOpenSettingsTab: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var typedCommand by remember { mutableStateOf("") }
    val scrollState = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        // Subtle ambient OLED background artwork
        Image(
            painter = painterResource(id = R.drawable.negm_ambient_bg),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .alpha(0.65f),
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            NegmVoid.copy(alpha = 0.25f),
                            NegmVoid.copy(alpha = 0.72f),
                            NegmVoid,
                        ),
                    ),
                ),
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scrollState)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            // Top HUD Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Text(
                            text = "NEGM",
                            style = MaterialTheme.typography.headlineLarge,
                            color = NegmTextPrimary,
                        )
                        Text(
                            text = "AI",
                            style = MaterialTheme.typography.headlineLarge,
                            color = NegmCyan,
                        )
                    }
                }

                // Live PocketPal server status pill
                val statusColor = when (runtime.pocketPalStatus) {
                    ServerStatus.ONLINE -> NegmEmerald
                    ServerStatus.CHECKING -> NegmCyan
                    ServerStatus.OFFLINE, ServerStatus.ERROR -> NegmCrimson
                    ServerStatus.UNKNOWN -> NegmTextMuted
                }
                Surface(
                    shape = RoundedCornerShape(50),
                    color = NegmSurfaceCard.copy(alpha = 0.85f),
                    border = BorderStroke(1.dp, statusColor.copy(alpha = 0.5f)),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("server_status_pill")
                        .clickable { onOpenSettingsTab() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .size(8.dp)
                                .clip(CircleShape)
                                .background(statusColor),
                        )
                        Text(
                            text = "PocketPal: ${runtime.pocketPalStatus.labelAr}",
                            style = MaterialTheme.typography.labelSmall,
                            color = NegmTextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Wake Word status row + quick floating overlay launch
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = if (isWakeServiceRunning) {
                        NegmSapphire.copy(alpha = 0.22f)
                    } else {
                        NegmSurfaceCard.copy(alpha = 0.78f)
                    },
                    border = BorderStroke(
                        1.dp,
                        if (isWakeServiceRunning) NegmCyan.copy(alpha = 0.7f) else NegmBorderSubtle,
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .testTag("toggle_wake_word_button")
                        .clickable { onToggleWakeWord() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (isWakeServiceRunning) {
                                Icons.Rounded.Hearing
                            } else {
                                Icons.Rounded.HearingDisabled
                            },
                            contentDescription = "حالة كلمة التنبيه",
                            tint = if (isWakeServiceRunning) NegmCyan else NegmTextSecondary,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = if (isWakeServiceRunning) {
                                "Hey NEGM نشط الآن"
                            } else {
                                "تفعيل Hey NEGM بالخلفية"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = if (isWakeServiceRunning) NegmCyan else NegmTextSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = NegmSurfaceCard.copy(alpha = 0.78f),
                    border = BorderStroke(1.dp, NegmBorderSubtle),
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("open_overlay_button")
                        .clickable { onOpenOverlayPreview() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = "فتح الواجهة العائمة",
                            tint = NegmTextPrimary,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "نافذة عائمة",
                            style = MaterialTheme.typography.labelLarge,
                            color = NegmTextPrimary,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Central Reactive Voice Orb
            NegmOrb(
                state = runtime.visualState,
                audioLevel = audioLevel,
                onClick = onOrbClick,
                orbSize = 216.dp,
            )

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = runtime.visualState.labelAr,
                style = MaterialTheme.typography.headlineMedium,
                color = NegmTextPrimary,
                textAlign = TextAlign.Center,
            )
            Spacer(modifier = Modifier.height(2.dp))
            Text(
                text = runtime.statusDetail.ifBlank { runtime.visualState.subtitleAr },
                style = MaterialTheme.typography.bodyMedium,
                color = NegmTextSecondary,
                textAlign = TextAlign.Center,
            )

            AnimatedVisibility(visible = isSpeaking) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = NegmCrimson.copy(alpha = 0.18f),
                    border = BorderStroke(1.dp, NegmCrimson.copy(alpha = 0.55f)),
                    modifier = Modifier
                        .padding(top = 10.dp)
                        .minimumInteractiveComponentSize()
                        .testTag("stop_speaking_button")
                        .clickable { onStopSpeaking() },
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.StopCircle,
                            contentDescription = "إيقاف الكلام",
                            tint = NegmCrimson,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = "إيقاف الصوت",
                            style = MaterialTheme.typography.labelLarge,
                            color = NegmCrimson,
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(18.dp))

            // Live Transcript / Assistant Response Card
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = NegmSurfaceCard.copy(alpha = 0.86f),
                border = BorderStroke(1.dp, NegmBorderSubtle),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Visibility,
                                contentDescription = null,
                                tint = NegmCyan,
                                modifier = Modifier.size(16.dp),
                            )
                            Text(
                                text = "آخر حوار",
                                style = MaterialTheme.typography.titleSmall,
                                color = NegmCyan,
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = NegmSurfaceElevated,
                        ) {
                            Text(
                                text = runtime.activeEngineBadge,
                                style = MaterialTheme.typography.labelMedium,
                                color = NegmTextSecondary,
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            )
                        }
                    }

                    val shownUser = if (runtime.visualState == AssistantVisualState.LISTENING && partialTranscript.isNotBlank()) {
                        partialTranscript
                    } else {
                        runtime.lastUserUtterance
                    }

                    if (shownUser.isNotBlank()) {
                        Text(
                            text = "أنت: $shownUser",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextSecondary,
                        )
                    }

                    val shownReply = runtime.lastAssistantReply
                    Text(
                        text = if (shownReply.isNotBlank()) {
                            shownReply
                        } else {
                            "أهلاً بيك! أنا NEGM AI. اضغط على الدائرة الزرقاء أو اكتب أي أمر بالمصري زي \"افتح واتساب\" أو \"اقرأ الشاشة\"."
                        },
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (runtime.visualState == AssistantVisualState.ERROR) {
                            NegmCrimson
                        } else {
                            NegmTextPrimary
                        },
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Quick Egyptian Arabic Command Chips
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp),
            ) {
                items(QUICK_EGYPTIAN_COMMANDS) { cmd ->
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = NegmSurfaceElevated.copy(alpha = 0.85f),
                        border = BorderStroke(1.dp, NegmBorderSubtle),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("quick_cmd_${cmd.hashCode()}")
                            .clickable { onSendCommand(cmd) },
                    ) {
                        Text(
                            text = cmd,
                            style = MaterialTheme.typography.labelLarge,
                            color = NegmTextPrimary,
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            // Text fallback input bar (for quiet environments or emulator testing)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OutlinedTextField(
                    value = typedCommand,
                    onValueChange = { typedCommand = it },
                    placeholder = {
                        Text(
                            text = "اكتب أمراً أو سؤالاً لـ NEGM...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextMuted,
                        )
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = NegmCyan,
                        unfocusedBorderColor = NegmBorderSubtle,
                        focusedContainerColor = NegmSurfaceCard,
                        unfocusedContainerColor = NegmSurfaceCard.copy(alpha = 0.85f),
                        focusedTextColor = NegmTextPrimary,
                        unfocusedTextColor = NegmTextPrimary,
                    ),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
                    keyboardActions = KeyboardActions(
                        onSend = {
                            if (typedCommand.isNotBlank()) {
                                onSendCommand(typedCommand)
                                typedCommand = ""
                            }
                        },
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("command_text_input"),
                )

                Surface(
                    shape = CircleShape,
                    color = NegmSapphire,
                    modifier = Modifier
                        .size(50.dp)
                        .testTag("send_command_button")
                        .clickable {
                            if (typedCommand.isNotBlank()) {
                                onSendCommand(typedCommand)
                                typedCommand = ""
                            }
                        },
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "إرسال الأمر",
                            tint = NegmTextPrimary,
                            modifier = Modifier.size(22.dp),
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "المحرك: ${settings.aiEngineMode.labelAr} • صوت: ${settings.speechLocale}",
                style = MaterialTheme.typography.labelSmall,
                color = NegmTextMuted,
            )
            Spacer(modifier = Modifier.height(12.dp))
        }
    }
}

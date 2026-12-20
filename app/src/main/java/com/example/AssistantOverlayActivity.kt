package com.example

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.ai.configureAppCheck
import com.example.manager.ConversationManager
import com.example.ui.components.NegmOrb
import com.example.ui.theme.NegmAITheme
import com.example.ui.theme.NegmBorderGlow
import com.example.ui.theme.NegmCyan
import com.example.ui.theme.NegmObsidian
import com.example.ui.theme.NegmTextPrimary
import com.example.ui.theme.NegmTextSecondary
import com.example.voice.WakeWordService

/**
 * Compact floating bottom-sheet overlay invoked by Assist gesture, Home shortcut,
 * or "Hey NEGM" wake-word trigger without interrupting the currently open app.
 */
class AssistantOverlayActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)

        val manager = ConversationManager.getInstance(this)
        val trailingCommand = intent?.getStringExtra(WakeWordService.EXTRA_TRAILING_COMMAND).orEmpty()
        val fromWake = intent?.action == WakeWordService.ACTION_WAKE_TRIGGERED

        setContent {
            NegmAITheme {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
                    AssistantOverlaySheet(
                        manager = manager,
                        fromWake = fromWake,
                        trailingCommand = trailingCommand,
                        onDismiss = { finish() },
                        onExpandApp = {
                            startActivity(
                                Intent(this, MainActivity::class.java).apply {
                                    flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_NEW_TASK
                                },
                            )
                            finish()
                        },
                    )
                }
            }
        }
    }
}

@Composable
private fun AssistantOverlaySheet(
    manager: ConversationManager,
    fromWake: Boolean,
    trailingCommand: String,
    onDismiss: () -> Unit,
    onExpandApp: () -> Unit,
) {
    val runtime by manager.runtimeState.collectAsStateWithLifecycle()
    val audioLevel by manager.audioLevel.collectAsStateWithLifecycle()
    val partial by manager.partialTranscript.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (fromWake) {
            if (trailingCommand.isNotBlank()) {
                manager.submitUserInput(trailingCommand)
            } else {
                manager.startVoiceTurn(fromContinuation = true)
            }
        } else if (manager.permissionManager.hasMicrophonePermission()) {
            manager.startVoiceTurn(fromContinuation = false)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onDismiss,
            ),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp),
            color = NegmObsidian.copy(alpha = 0.96f),
            border = BorderStroke(1.dp, NegmBorderGlow.copy(alpha = 0.55f)),
            modifier = Modifier
                .fillMaxWidth()
                .clickable(
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null,
                    onClick = {},
                )
                .navigationBarsPadding(),
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    IconButton(
                        onClick = onExpandApp,
                        modifier = Modifier.testTag("overlay_expand_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInFull,
                            contentDescription = "فتح التطبيق الكامل",
                            tint = NegmTextSecondary,
                        )
                    }
                    Text(
                        text = "NEGM AI",
                        style = MaterialTheme.typography.titleLarge,
                        color = NegmCyan,
                    )
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("overlay_close_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "إغلاق النافذة العائمة",
                            tint = NegmTextSecondary,
                        )
                    }
                }

                NegmOrb(
                    state = runtime.visualState,
                    audioLevel = audioLevel,
                    onClick = { manager.toggleListeningOrInterrupt() },
                    orbSize = 148.dp,
                )

                Spacer(modifier = Modifier.height(6.dp))

                Text(
                    text = runtime.visualState.labelAr,
                    style = MaterialTheme.typography.titleMedium,
                    color = NegmTextPrimary,
                )

                val displayText = when {
                    partial.isNotBlank() -> partial
                    runtime.lastAssistantReply.isNotBlank() -> runtime.lastAssistantReply
                    else -> "اتكلم بالمصري أو الإنجليزي... معاك."
                }
                Text(
                    text = displayText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = NegmTextSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 4,
                    modifier = Modifier.padding(top = 6.dp, bottom = 12.dp),
                )
            }
        }
    }
}

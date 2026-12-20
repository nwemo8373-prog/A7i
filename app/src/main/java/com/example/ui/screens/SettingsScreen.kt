package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Memory
import androidx.compose.material.icons.rounded.RecordVoiceOver
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Security
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.manager.AssistantRuntimeState
import com.example.model.AiEngineMode
import com.example.model.AssistantSettings
import com.example.model.ServerStatus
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
import com.example.voice.VoiceOption

@Composable
fun SettingsScreen(
    settings: AssistantSettings,
    runtime: AssistantRuntimeState,
    availableVoices: List<VoiceOption>,
    onSaveSettings: (AssistantSettings) -> Unit,
    onTestPocketPal: (String) -> Unit,
    onTestVoice: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var baseUrlDraft by remember(settings.pocketPalBaseUrl) { mutableStateOf(settings.pocketPalBaseUrl) }
    var modelDraft by remember(settings.pocketPalModel) { mutableStateOf(settings.pocketPalModel) }
    val scroll = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            Text(
                text = "إعدادات الذكاء والصوت",
                style = MaterialTheme.typography.headlineMedium,
                color = NegmTextPrimary,
            )

            // 1. PocketPal Local AI Server Card
            SettingsCard(
                icon = Icons.Rounded.Memory,
                title = "خادم PocketPal المحلي (الأساسي)",
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    OutlinedTextField(
                        value = baseUrlDraft,
                        onValueChange = { baseUrlDraft = it },
                        label = { Text("Base URL") },
                        singleLine = true,
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = NegmCyan,
                            unfocusedBorderColor = NegmBorderSubtle,
                            focusedTextColor = NegmTextPrimary,
                            unfocusedTextColor = NegmTextPrimary,
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("pocketpal_url_input"),
                    )
                }

                Text(
                    text = "مهم: عنوان 127.0.0.1 يعمل فقط على الهاتف الحقيقي الذي يشغّل تطبيق PocketPal على نفس الجهاز. داخل المحاكي لا يشير إلى هاتفك.",
                    style = MaterialTheme.typography.labelSmall,
                    color = NegmTextMuted,
                )

                val statusTint = when (runtime.pocketPalStatus) {
                    ServerStatus.ONLINE -> NegmEmerald
                    ServerStatus.CHECKING -> NegmCyan
                    ServerStatus.OFFLINE, ServerStatus.ERROR -> NegmCrimson
                    ServerStatus.UNKNOWN -> NegmTextSecondary
                }
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = statusTint.copy(alpha = 0.14f),
                    border = BorderStroke(1.dp, statusTint.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(10.dp)) {
                        Text(
                            text = "الحالة: ${runtime.pocketPalStatus.labelAr}",
                            style = MaterialTheme.typography.labelLarge,
                            color = statusTint,
                        )
                        Text(
                            text = runtime.pocketPalStatusMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextPrimary,
                        )
                    }
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            onSaveSettings(settings.copy(pocketPalBaseUrl = baseUrlDraft.trim()))
                            onTestPocketPal(baseUrlDraft.trim())
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = NegmSapphire),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("test_pocketpal_button"),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp),
                        )
                        Spacer(modifier = Modifier.size(6.dp))
                        Text("اختبار واكتشاف النماذج")
                    }
                }

                if (runtime.discoveredModels.isNotEmpty()) {
                    Text(
                        text = "النماذج المكتشفة:",
                        style = MaterialTheme.typography.labelLarge,
                        color = NegmCyan,
                    )
                    runtime.discoveredModels.forEach { id ->
                        val selected = (modelDraft.ifBlank { settings.pocketPalModel }) == id
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NegmSapphire.copy(alpha = 0.25f) else NegmSurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) NegmCyan else NegmBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable {
                                    modelDraft = id
                                    onSaveSettings(settings.copy(pocketPalModel = id))
                                },
                        ) {
                            CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                                Text(
                                    text = if (selected) "✓ $id" else id,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = NegmTextPrimary,
                                    modifier = Modifier.padding(12.dp),
                                )
                            }
                        }
                    }
                } else {
                    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                        OutlinedTextField(
                            value = modelDraft,
                            onValueChange = {
                                modelDraft = it
                                onSaveSettings(settings.copy(pocketPalModel = it.trim()))
                            },
                            label = { Text("Model ID (اختياري)") },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = NegmCyan,
                                unfocusedBorderColor = NegmBorderSubtle,
                                focusedTextColor = NegmTextPrimary,
                                unfocusedTextColor = NegmTextPrimary,
                            ),
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("pocketpal_model_input"),
                        )
                    }
                }
            }

            // 2. AI Engine Mode + Gemini Fallback Status
            SettingsCard(
                icon = Icons.Rounded.Security,
                title = "اختيار محرك الذكاء الاصطناعي",
            ) {
                AiEngineMode.entries.forEach { mode ->
                    val selected = settings.aiEngineMode == mode
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (selected) NegmSapphire.copy(alpha = 0.22f) else NegmSurfaceElevated,
                        border = BorderStroke(1.dp, if (selected) NegmCyan else NegmBorderSubtle),
                        modifier = Modifier
                            .fillMaxWidth()
                            .minimumInteractiveComponentSize()
                            .testTag("engine_mode_${mode.name}")
                            .clickable { onSaveSettings(settings.copy(aiEngineMode = mode)) },
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Text(
                                text = mode.labelAr,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) NegmCyan else NegmTextPrimary,
                            )
                            Text(
                                text = mode.descAr,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NegmTextSecondary,
                            )
                        }
                    }
                }

                Text(
                    text = if (runtime.isFirebaseReady) {
                        "Gemini البديل (Firebase AI Logic): مهيأ وجاهز بدون مفتاح API."
                    } else {
                        "تنبيه: ملف google-services.json غير متوفر في هذه النسخة، لذلك يعمل PocketPal محلياً فقط ولن يتعطل التطبيق."
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (runtime.isFirebaseReady) NegmEmerald else NegmTextMuted,
                )
            }

            // 3. Voice & TTS Settings
            SettingsCard(
                icon = Icons.Rounded.RecordVoiceOver,
                title = "الصوت واللهجة (STT / TTS)",
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("ar-EG" to "عربي مصري", "ar-SA" to "عربي فصحى", "en-US" to "English").forEach { (tag, label) ->
                        FilterChip(
                            selected = settings.speechLocale == tag,
                            onClick = { onSaveSettings(settings.copy(speechLocale = tag)) },
                            label = { Text(label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NegmSapphire.copy(alpha = 0.3f),
                                selectedLabelColor = NegmCyan,
                            ),
                            modifier = Modifier.testTag("locale_chip_$tag"),
                        )
                    }
                }

                SliderSettingRow(
                    label = "سرعة الكلام (${String.format("%.1f", settings.ttsRate)}x)",
                    value = settings.ttsRate,
                    valueRange = 0.7f..1.6f,
                    onValueChange = { onSaveSettings(settings.copy(ttsRate = it)) },
                )
                SliderSettingRow(
                    label = "نبرة الصوت (${String.format("%.1f", settings.ttsPitch)})",
                    value = settings.ttsPitch,
                    valueRange = 0.7f..1.4f,
                    onValueChange = { onSaveSettings(settings.copy(ttsPitch = it)) },
                )
                SliderSettingRow(
                    label = "مستوى صوت المساعد (${(settings.ttsVolume * 100).toInt()}%)",
                    value = settings.ttsVolume,
                    valueRange = 0.2f..1.0f,
                    onValueChange = { onSaveSettings(settings.copy(ttsVolume = it)) },
                )

                if (availableVoices.isNotEmpty()) {
                    Text(
                        text = "اختيار صوت الجهاز:",
                        style = MaterialTheme.typography.labelLarge,
                        color = NegmTextSecondary,
                    )
                    availableVoices.take(5).forEach { voice ->
                        val selected = settings.ttsVoiceName == voice.name
                        Surface(
                            shape = RoundedCornerShape(10.dp),
                            color = if (selected) NegmSapphire.copy(alpha = 0.25f) else NegmSurfaceElevated,
                            border = BorderStroke(1.dp, if (selected) NegmCyan else NegmBorderSubtle),
                            modifier = Modifier
                                .fillMaxWidth()
                                .minimumInteractiveComponentSize()
                                .clickable { onSaveSettings(settings.copy(ttsVoiceName = voice.name)) },
                        ) {
                            Text(
                                text = if (selected) "✓ ${voice.displayLabel}" else voice.displayLabel,
                                style = MaterialTheme.typography.bodyMedium,
                                color = NegmTextPrimary,
                                modifier = Modifier.padding(10.dp),
                            )
                        }
                    }
                }

                OutlinedButton(
                    onClick = onTestVoice,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("test_tts_button"),
                ) {
                    Text("جرّب صوت NEGM AI")
                }

                ToggleRow(
                    title = "الرد الصوتي التلقائي",
                    subtitle = "تشغيل إجابة NEGM بالصوت دون الضغط على زر تشغيل.",
                    checked = settings.autoSpeakReplies,
                    onCheckedChange = { onSaveSettings(settings.copy(autoSpeakReplies = it)) },
                    testTag = "toggle_auto_speak",
                )
                ToggleRow(
                    title = "استمرار المحادثة تلقائياً",
                    subtitle = "العودة للاستماع بعد انتهاء رد المساعد.",
                    checked = settings.continueConversation,
                    onCheckedChange = { onSaveSettings(settings.copy(continueConversation = it)) },
                    testTag = "toggle_continue_conv",
                )
                ToggleRow(
                    title = "نغمة التنبيه الصوتية",
                    subtitle = "تشغيل صوت خفيف عند بدء الاستماع.",
                    checked = settings.playChimeSound,
                    onCheckedChange = { onSaveSettings(settings.copy(playChimeSound = it)) },
                    testTag = "toggle_chime",
                )
                ToggleRow(
                    title = "قراءة الشاشة (عند الطلب)",
                    subtitle = "السماح بتحليل النصوص الظاهرة عبر Accessibility.",
                    checked = settings.screenReadingEnabled,
                    onCheckedChange = { onSaveSettings(settings.copy(screenReadingEnabled = it)) },
                    testTag = "toggle_screen_reading",
                )
                ToggleRow(
                    title = "السماح بالبحث عبر الإنترنت",
                    subtitle = "يفتح المتصفح عند قول \"ابحث عن...\".",
                    checked = settings.allowWebSearch,
                    onCheckedChange = { onSaveSettings(settings.copy(allowWebSearch = it)) },
                    testTag = "toggle_web_search",
                )
            }

            Spacer(modifier = Modifier.height(14.dp))
        }
    }
}

@Composable
private fun SettingsCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = RoundedCornerShape(20.dp),
        color = NegmSurfaceCard,
        border = BorderStroke(1.dp, NegmBorderSubtle),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Icon(imageVector = icon, contentDescription = null, tint = NegmCyan, modifier = Modifier.size(20.dp))
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = NegmTextPrimary)
            }
            content()
        }
    }
}

@Composable
private fun SliderSettingRow(
    label: String,
    value: Float,
    valueRange: ClosedFloatingPointRange<Float>,
    onValueChange: (Float) -> Unit,
) {
    Column {
        Text(text = label, style = MaterialTheme.typography.bodyMedium, color = NegmTextSecondary)
        Slider(
            value = value,
            onValueChange = onValueChange,
            valueRange = valueRange,
            colors = SliderDefaults.colors(
                thumbColor = NegmCyan,
                activeTrackColor = NegmSapphire,
                inactiveTrackColor = NegmSurfaceElevated,
            ),
        )
    }
}

@Composable
private fun ToggleRow(
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    testTag: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
            Text(text = title, style = MaterialTheme.typography.titleSmall, color = NegmTextPrimary)
            Text(text = subtitle, style = MaterialTheme.typography.bodyMedium, color = NegmTextSecondary)
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = NegmVoidColor,
                checkedTrackColor = NegmCyan,
            ),
            modifier = Modifier.testTag(testTag),
        )
    }
}

private val NegmVoidColor = androidx.compose.ui.graphics.Color(0xFF03060E)

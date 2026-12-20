package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.model.PermissionItemStatus
import com.example.system.PermissionManager
import com.example.ui.theme.NegmAmber
import com.example.ui.theme.NegmBorderSubtle
import com.example.ui.theme.NegmCyan
import com.example.ui.theme.NegmEmerald
import com.example.ui.theme.NegmSapphire
import com.example.ui.theme.NegmSurfaceCard
import com.example.ui.theme.NegmTextPrimary
import com.example.ui.theme.NegmTextSecondary

@Composable
fun SystemPermissionsScreen(
    permissions: List<PermissionItemStatus>,
    isWakeServiceRunning: Boolean,
    wakeServiceStatus: String,
    onRequestMic: () -> Unit,
    onRequestNotif: () -> Unit,
    onOpenSetting: (String) -> Unit,
    onRefresh: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val scroll = rememberScrollState()

    Box(modifier = modifier.fillMaxSize()) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .verticalScroll(scroll)
                .padding(horizontal = 20.dp, vertical = 14.dp)
                .widthIn(max = 600.dp)
                .align(Alignment.TopCenter),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "الصلاحيات والنظام",
                        style = MaterialTheme.typography.headlineMedium,
                        color = NegmTextPrimary,
                    )
                    Text(
                        text = "تحكم شفاف باستخدام واجهات Android الرسمية فقط",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NegmTextSecondary,
                    )
                }
                IconButton(
                    onClick = onRefresh,
                    modifier = Modifier.testTag("refresh_permissions_button"),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "تحديث حالة الصلاحيات",
                        tint = NegmCyan,
                    )
                }
            }

            // Honest Android Background Limitations & Wake Word Status card
            Surface(
                shape = RoundedCornerShape(18.dp),
                color = NegmSurfaceCard,
                border = BorderStroke(1.dp, NegmAmber.copy(alpha = 0.45f)),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Info,
                            contentDescription = null,
                            tint = NegmAmber,
                            modifier = Modifier.size(20.dp),
                        )
                        Text(
                            text = "قيود Android الفعلية (شفافية كاملة)",
                            style = MaterialTheme.typography.titleSmall,
                            color = NegmAmber,
                        )
                    }
                    Text(
                        text = "حالة خدمة Hey NEGM: $wakeServiceStatus (${if (isWakeServiceRunning) "نشطة" else "متوقفة"})",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NegmTextPrimary,
                    )
                    Text(
                        text = "• لا يمكن لأي تطبيق عادي تشغيل الميكروفون سراً في الخلفية؛ يعمل Hey NEGM عبر Foreground Service مرئية بإشعار واضح.\n" +
                            "• تغيير الواي فاي مباشرة ممنوع منذ Android 10، لذلك يفتح المساعد لوحة الواي فاي الرسمية.\n" +
                            "• ميزة ROLE_ASSISTANT تعتمد على إصدار Android والشركة المصنّعة.\n" +
                            "• قراءة الشاشة تتجاهل كلمات المرور والتطبيقات البنكية تلقائياً.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = NegmTextSecondary,
                    )
                }
            }

            permissions.forEach { item ->
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = NegmSurfaceCard,
                    border = BorderStroke(
                        1.dp,
                        if (item.isGranted) NegmEmerald.copy(alpha = 0.45f) else NegmBorderSubtle,
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("permission_card_${item.key}"),
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = if (item.isGranted) {
                                    Icons.Rounded.CheckCircle
                                } else {
                                    Icons.Rounded.RadioButtonUnchecked
                                },
                                contentDescription = if (item.isGranted) "مفعّلة" else "غير مفعّلة",
                                tint = if (item.isGranted) NegmEmerald else NegmTextSecondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.titleAr,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = NegmTextPrimary,
                                )
                                Text(
                                    text = if (item.isGranted) "مفعّل ✓" else if (item.isRequired) "مطلوب" else "اختياري",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (item.isGranted) NegmEmerald else NegmCyan,
                                )
                            }
                        }

                        Text(
                            text = item.descriptionAr,
                            style = MaterialTheme.typography.bodyMedium,
                            color = NegmTextSecondary,
                        )
                        if (item.restrictionNoteAr.isNotBlank()) {
                            Text(
                                text = item.restrictionNoteAr,
                                style = MaterialTheme.typography.labelSmall,
                                color = NegmAmber,
                            )
                        }

                        if (!item.isGranted || item.key == PermissionManager.KEY_ASSISTANT_ROLE ||
                            item.key == PermissionManager.KEY_ACCESSIBILITY
                        ) {
                            Button(
                                onClick = {
                                    when (item.key) {
                                        PermissionManager.KEY_MIC -> onRequestMic()
                                        PermissionManager.KEY_NOTIF -> onRequestNotif()
                                        else -> onOpenSetting(item.key)
                                    }
                                },
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (item.isGranted) NegmBorderSubtle else NegmSapphire,
                                ),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("permission_action_${item.key}"),
                            ) {
                                Text(
                                    text = if (item.isGranted) "فتح الإعدادات" else "تفعيل الآن",
                                    style = MaterialTheme.typography.labelLarge,
                                )
                            }
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

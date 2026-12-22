package com.litemark.app.ui

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.VerifiedUser
import androidx.compose.material.icons.outlined.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.litemark.app.data.ImageExporter
import com.litemark.app.model.PrivacyAuditResult
import com.litemark.app.ui.theme.LiteMarkColors

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PrivacyAuditSheet(
    audit: PrivacyAuditResult?,
    onClearCache: () -> Unit,
    onDismiss: () -> Unit
) {
    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 18.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Outlined.VerifiedUser,
                    contentDescription = null,
                    tint = LiteMarkColors.PrivacyGreen,
                    modifier = Modifier.size(28.dp)
                )
                Column {
                    Text("隐私与权限实时自检", style = MaterialTheme.typography.titleLarge)
                    Text(
                        "数据直接读取自 Android PackageManager",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (audit != null) {
                AuditRow(
                    title = "INTERNET 网络访问权限",
                    passed = !audit.hasInternetPermission,
                    detail = if (!audit.hasInternetPermission) "未声明（无法联网）" else "已声明"
                )
                AuditRow(
                    title = "ACCESS_NETWORK_STATE 权限",
                    passed = !audit.hasNetworkStatePermission,
                    detail = if (!audit.hasNetworkStatePermission) "未声明" else "已声明"
                )
                AuditRow(
                    title = "CAMERA 相机权限",
                    passed = !audit.hasCameraPermission,
                    detail = if (!audit.hasCameraPermission) "未声明（仅调系统相机）" else "已声明"
                )

                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                Surface(
                    shape = RoundedCornerShape(14.dp),
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(
                            text = "本地临时缓存占用：${ImageExporter.formatFileSize(audit.tempCacheBytes)}",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                        Text(
                            text = "完整声明权限清单：${
                                if (audit.declaredPermissions.isEmpty()) "无"
                                else audit.declaredPermissions.joinToString(", ")
                            }",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Button(
                onClick = onClearCache,
                colors = ButtonDefaults.buttonColors(containerColor = LiteMarkColors.Celadon),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Outlined.DeleteSweep, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text("立即清空临时缓存目录")
            }

            Spacer(modifier = Modifier.height(4.dp))
        }
    }
}

@Composable
private fun AuditRow(
    title: String,
    passed: Boolean,
    detail: String
) {
    Surface(
        shape = RoundedCornerShape(12.dp),
        color = if (passed) LiteMarkColors.PrivacyGreenSoft.copy(alpha = 0.5f) else LiteMarkColors.WarningAmberSoft,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = if (passed) Icons.Outlined.CheckCircle else Icons.Outlined.WarningAmber,
                    contentDescription = null,
                    tint = if (passed) LiteMarkColors.PrivacyGreen else LiteMarkColors.WarningAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(title, style = MaterialTheme.typography.bodyMedium.copy(fontWeight = FontWeight.Medium))
            }
            Text(
                text = detail,
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = if (passed) Color(0xFF065F46) else Color(0xFF92400E)
            )
        }
    }
}

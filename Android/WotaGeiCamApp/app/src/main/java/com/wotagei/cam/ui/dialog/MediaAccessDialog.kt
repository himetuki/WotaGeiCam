package com.wotagei.cam.ui.dialog

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wotagei.cam.R
import com.wotagei.cam.core.MediaAccessState
import com.wotagei.cam.core.WotaStorage
import com.wotagei.cam.ui.design.WotaGlassDialog
import com.wotagei.cam.ui.openAppSettings

/**
 * 媒体读取权限不足时的运行时提示（统一液态玻璃小弹窗，同步三档动画风格）。
 */
@Composable
fun MediaAccessDialog(state: MediaAccessState, onDismiss: () -> Unit) {
    if (state != MediaAccessState.PARTIAL_READ && state != MediaAccessState.NONE) return
    val context = LocalContext.current
    val partial = state == MediaAccessState.PARTIAL_READ
    WotaGlassDialog(
        onDismiss = onDismiss,
        minWidth = 256.dp,
        maxWidth = 316.dp
    ) {
        Column(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(
                Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = stringResource(
                        if (partial) R.string.perm_media_partial_title else R.string.perm_media_none_title
                    ),
                    style = TextStyle(
                        fontSize = 13.5.sp,
                        lineHeight = 17.sp,
                        fontWeight = FontWeight.SemiBold,
                        letterSpacing = 0.2.sp
                    ),
                    color = Color(0xFFF8FAFC),
                    modifier = Modifier.weight(1f)
                )
                Box(
                    Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.16f), CircleShape)
                        .clickable(onClick = onDismiss),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Outlined.Close,
                        contentDescription = stringResource(R.string.cancel),
                        tint = Color.White.copy(alpha = 0.80f),
                        modifier = Modifier.size(13.dp)
                    )
                }
            }
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier
                    .fillMaxWidth()
                    .height(0.75.dp)
                    .background(
                        Brush.horizontalGradient(
                            0.0f to Color.Transparent,
                            0.12f to Color.White.copy(alpha = 0.26f),
                            0.88f to Color.White.copy(alpha = 0.26f),
                            1.0f to Color.Transparent
                        )
                    )
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = stringResource(
                    if (partial) R.string.perm_media_partial_body else R.string.perm_media_none_body
                ),
                style = TextStyle(fontSize = 11.5.sp, lineHeight = 16.sp),
                color = Color(0xFFCBD5E1)
            )
            if (WotaStorage.supportsAllFilesAccess()) {
                Spacer(Modifier.height(6.dp))
                Text(
                    text = stringResource(R.string.perm_media_all_files_hint),
                    style = TextStyle(fontSize = 10.sp, lineHeight = 14.sp),
                    color = Color(0xFF8B95A5)
                )
            }
            Spacer(Modifier.height(12.dp))
            val btnShape = RoundedCornerShape(9.dp)
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    Modifier
                        .height(30.dp)
                        .clip(btnShape)
                        .background(Color.White.copy(alpha = 0.08f))
                        .border(0.75.dp, Color.White.copy(alpha = 0.18f), btnShape)
                        .clickable(onClick = onDismiss)
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.cancel),
                        style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.Medium),
                        color = Color(0xFFE2E8F0)
                    )
                }
                Box(
                    Modifier
                        .height(30.dp)
                        .clip(btnShape)
                        .background(Color(0xFF2563EB).copy(alpha = 0.90f))
                        .border(0.75.dp, Color(0xFF60A5FA), btnShape)
                        .clickable {
                            onDismiss()
                            context.openAppSettings()
                        }
                        .padding(horizontal = 14.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = stringResource(R.string.perm_open_settings),
                        style = TextStyle(fontSize = 11.5.sp, fontWeight = FontWeight.SemiBold),
                        color = Color.White
                    )
                }
            }
        }
    }
}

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
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.wotagei.cam.R
import com.wotagei.cam.core.MediaAccessState
import com.wotagei.cam.core.WotaStorage
import com.wotagei.cam.ui.design.GlassSurface
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.openAppSettings

/**
 * 媒体读取权限不足时的运行时提示（光学黑玻璃弹窗，统一全应用视觉语言）。
 */
@Composable
fun MediaAccessDialog(state: MediaAccessState, onDismiss: () -> Unit) {
    if (state != MediaAccessState.PARTIAL_READ && state != MediaAccessState.NONE) return
    val context = LocalContext.current
    val partial = state == MediaAccessState.PARTIAL_READ
    val rawDensity = LocalDensity.current
    val dialogDensity = remember(rawDensity) {
        Density(rawDensity.density, rawDensity.fontScale.coerceAtMost(1.05f))
    }
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        CompositionLocalProvider(LocalDensity provides dialogDensity) {
            Box(
                Modifier.fillMaxWidth().padding(horizontal = 24.dp),
                contentAlignment = Alignment.Center
            ) {
                GlassSurface(
                    modifier = Modifier.widthIn(max = 360.dp).fillMaxWidth(),
                    tier = WotaGlass.regular,
                    corner = 20.dp,
                    tint = Color(0xFF131720)
                ) {
                    Box(
                        Modifier
                            .matchParentSize()
                            .background(Color(0xFF0E1118).copy(alpha = 0.80f))
                    )
                    Column(Modifier.fillMaxWidth().padding(20.dp)) {
                        Row(
                            Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = stringResource(
                                    if (partial) R.string.perm_media_partial_title else R.string.perm_media_none_title
                                ),
                                style = TextStyle(
                                    fontSize = 14.5.sp,
                                    lineHeight = 19.sp,
                                    fontWeight = FontWeight.SemiBold,
                                    letterSpacing = 0.2.sp
                                ),
                                color = Color(0xFFF8FAFC),
                                modifier = Modifier.weight(1f)
                            )
                            Box(
                                Modifier
                                    .size(28.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.14f), CircleShape)
                                    .clickable(onClick = onDismiss),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Outlined.Close,
                                    contentDescription = stringResource(R.string.cancel),
                                    tint = Color.White.copy(alpha = 0.78f),
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                        Spacer(Modifier.height(10.dp))
                        Box(Modifier.fillMaxWidth().height(0.5.dp).background(Color.White.copy(alpha = 0.10f)))
                        Spacer(Modifier.height(12.dp))
                        Text(
                            text = stringResource(
                                if (partial) R.string.perm_media_partial_body else R.string.perm_media_none_body
                            ),
                            style = TextStyle(fontSize = 11.5.sp, lineHeight = 17.sp),
                            color = Color(0xFFCBD5E1)
                        )
                        if (WotaStorage.supportsAllFilesAccess()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = stringResource(R.string.perm_media_all_files_hint),
                                style = TextStyle(fontSize = 10.sp, lineHeight = 15.sp),
                                color = Color(0xFF8B95A5)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        val btnShape = RoundedCornerShape(10.dp)
                        Row(
                            Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.End),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(
                                Modifier
                                    .height(34.dp)
                                    .clip(btnShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                                    .border(0.75.dp, Color.White.copy(alpha = 0.16f), btnShape)
                                    .clickable(onClick = onDismiss)
                                    .padding(horizontal = 16.dp),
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
                                    .height(34.dp)
                                    .clip(btnShape)
                                    .background(Color(0xFF2563EB).copy(alpha = 0.88f))
                                    .border(0.75.dp, Color(0xFF60A5FA), btnShape)
                                    .clickable {
                                        onDismiss()
                                        context.openAppSettings()
                                    }
                                    .padding(horizontal = 16.dp),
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
        }
    }
}

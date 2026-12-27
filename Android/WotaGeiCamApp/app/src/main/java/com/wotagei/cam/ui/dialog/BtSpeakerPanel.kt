@file:OptIn(ExperimentalMaterial3Api::class)

package com.wotagei.cam.ui.dialog

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import com.wotagei.cam.diag.Diag as Log
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bluetooth
import androidx.compose.material.icons.automirrored.outlined.BluetoothSearching
import androidx.compose.material.icons.outlined.PlayArrow
import androidx.compose.material.icons.outlined.SkipNext
import androidx.compose.material.icons.outlined.SkipPrevious
import androidx.compose.material.icons.automirrored.outlined.VolumeUp
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wotagei.cam.R
import com.wotagei.cam.bt.BtDevice
import com.wotagei.cam.bt.BtSpeakerController
import com.wotagei.cam.ui.design.WotaColor
import com.wotagei.cam.ui.design.WotaGlass
import com.wotagei.cam.ui.design.WotaShape
import com.wotagei.cam.ui.design.WotaStroke
import com.wotagei.cam.ui.design.WotaType
import com.wotagei.cam.ui.design.wotaGlass
import kotlin.math.roundToInt

/**
 * 蓝牙音箱面板正文（需求五「录制界面小控件 + 对应弹窗」；07 文档 §1.2）。
 *
 * 结构：搜索开关 → 当前输出与电量 → 权限/蓝牙未开提示 → 设备分组列表（已配对 / 附近）
 * → 媒体音量滑杆 → 播放/上一曲/下一曲三键。标题与「收起」由外层 `WotaPillPopup` 给，
 * 所以这里从 2026-09-28 起不再自带标题，也不再是 `ModalBottomSheet`（用户要的是从右侧
 * 「蓝牙」胶囊就近弹出的小弹窗）。
 *
 * 2026-12-21 全界面改造（画布 62/63）：面板本身位于 `WotaPillPopup` 的 `GlassSurface(regular)` 壳内，
 * 不再另起第二层 `GlassSurface`；内部行/按钮/提示卡统一 `wotaGlass(thin)`（选中 brand 18% 洗底 +
 * 55% 描边、常态白 6% + 白 12% 边），文字走 `WotaColor`（主文字 textHi、说明/状态 textMid、
 * 警示 warn），按钮走「主按钮实心 brand + 白字 / 次按钮玻璃表面 + 描边」。原 240dp 封宽放开，
 * 内容随 400dp 弹窗铺满。只换视觉 token 与样式，权限 / 蓝牙状态机 / 扫描 / 连接逻辑零改动。
 *
 * 权限申请在本组件里发起（`RequestMultiplePermissions`），回来后 [BtSpeakerController.refresh] 重算能力；
 * 「去设置」跳系统蓝牙页 —— A2DP 主动连接不可编程，所以列表里的「连接」按钮也走这条路。
 *
 * @param controller 由调用方 `remember { BtSpeakerController(context) }` 持有并在 onDispose 里 close
 * @param editable 录制中只读（A4 白名单不含 BT）：false 时搜索/连接/音量/传输键全部禁用。
 *   无默认值必传——漏传 = 录制中还能调音箱，编译期就该挡。
 */
@Composable
fun BtSpeakerPanel(controller: BtSpeakerController, editable: Boolean) {
    val context = LocalContext.current
    val devices by controller.devices.collectAsState()
    val active by controller.active.collectAsState()
    val volume by controller.mediaVolume.collectAsState()
    val battery by controller.batteryLevel.collectAsState()
    val hasPermission by controller.hasPermission.collectAsState()
    val scanning by controller.isScanning.collectAsState()
    val adapterEnabled by controller.adapterEnabled.collectAsState()
    val openSettings by controller.openSettings.collectAsState()
    val locationOff by controller.locationServiceOff.collectAsState()
    val maxVolume = controller.maxVolume

    val permissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { controller.refresh() }

    LaunchedEffect(Unit) { controller.refresh() }
    LaunchedEffect(openSettings) {
        if (openSettings) {
            controller.consumeSettingsRequest()
            openBluetoothSettings(context)
        }
    }

    Column(
        // 2026-12-21：内容随 400dp 弹窗铺满（原 240dp 封宽解除，弹窗宽度由页签行决定）；
        // 画布 63 的蓝牙页音量行/设备行都是撑满内宽。
        Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 状态与扫描钮合一：省去单独一行 48dp 空白，保证下方说明卡与操作按钮在横屏完整可见
        Row(
            Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (active == null) stringResource(R.string.bt_no_active)
                else stringResource(R.string.bt_active, active?.displayLabel().orEmpty()),
                style = MaterialTheme.typography.bodyMedium,
                color = if (active == null) WotaColor.textMid else WotaColor.textHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.weight(1f)
            )
            val level = battery
            if (level != null) {
                Text(
                    stringResource(R.string.bt_battery, level),
                    style = WotaType.mono.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                    color = WotaColor.textMid
                )
            } else if (active != null) {
                Text(stringResource(R.string.bt_battery_unknown), style = MaterialTheme.typography.labelSmall, color = WotaColor.textMid)
            }
            IconButton(
                // 录制中允许停掉已经在跑的扫描（只是收手，不改任何配置）；起扫仍走 editable 闸
                onClick = { if (scanning) controller.stopScan() else controller.startScan() },
                enabled = editable || scanning,
                modifier = Modifier
                    .size(34.dp)
                    .wotaGlass(
                        tier = WotaGlass.thin,
                        shape = CircleShape,
                        tint = if (scanning) Color(0xFF2563EB) else Color(0xFF1A202D),
                        tintAlpha = if (scanning) 0.26f else 0.78f,
                        borderColor = if (scanning) Color(0xFF60A5FA) else Color.White,
                        borderAlpha = if (scanning) 0.85f else 0.14f,
                    )
                    .alpha(if (editable || scanning) 1f else 0.4f)
            ) {
                Icon(
                    if (scanning) Icons.AutoMirrored.Outlined.BluetoothSearching else Icons.Outlined.Bluetooth,
                    contentDescription = stringResource(
                        if (scanning) R.string.bt_stop_scan else R.string.bt_start_scan
                    ),
                    tint = if (scanning) Color(0xFF93C5FD) else WotaColor.textMid,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        if (!hasPermission) {
            // 文案按 SDK 分档（见 strings.xml 的注释）：≤30 档先讲清「是搜音箱、系统要求、不读位置」，
            // 31+ 档只有一句蓝牙权限——不再把两件权限塞进同一句话。分档字面锚由
            // BtRationaleSplitGuardTest 钉住，删掉分档只留一条会当场红
            val rationaleRes =
                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S) R.string.perm_bluetooth_rationale_low
                else R.string.perm_bluetooth_rationale
            HintCard(stringResource(rationaleRes))
            // 双按钮左右排间距 12vp：主操作实心 brand + 白字，次操作玻璃表面 + 描边（画布按钮口径）
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                BtActionButton(
                    label = stringResource(R.string.bt_grant),
                    primary = true,
                    enabled = editable,
                    onClick = { permissionLauncher.launch(controller.missingPermissions()) }
                )
                BtActionButton(
                    label = stringResource(R.string.perm_open_settings),
                    enabled = editable,
                    onClick = { openBluetoothSettings(context) }
                )
            }
        }
        if (!adapterEnabled) {
            HintCard(stringResource(R.string.bt_adapter_off), warn = true)
        }
        if (locationOff) {
            // S 以下的另一半门槛：位置权限授了、系统定位开关没开时扫描"成功"但结果恒空，
            // 权限引导面发现不了这种"授权了却搜不到"——单独亮"开定位"引导（两条门槛分开展示）
            HintCard(stringResource(R.string.bt_location_off), warn = true)
            BtActionButton(
                label = stringResource(R.string.bt_open_location),
                enabled = editable,
                onClick = { openLocationSettings(context) }
            )
        }

        val paired = devices.filter { it.bonded }
        val nearby = devices.filter { !it.bonded }
        if (paired.isEmpty() && nearby.isEmpty()) {
            // 正文说明走 textMid（textLo 只够非正文 3:1 档）
            Text(stringResource(R.string.bt_no_device), style = MaterialTheme.typography.bodyMedium, color = WotaColor.textMid)
        }
        Column(
            Modifier
                .fillMaxWidth()
                .heightIn(max = 240.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            if (paired.isNotEmpty()) {
                SectionLabel(stringResource(R.string.bt_group_paired))
                paired.forEach { device ->
                    DeviceRow(device, device.address == active?.address, battery, editable) {
                        controller.connect(device)
                    }
                }
            }
            if (nearby.isNotEmpty() || scanning) {
                SectionLabel(
                    if (scanning) stringResource(R.string.bt_group_nearby_scanning)
                    else stringResource(R.string.bt_group_nearby)
                )
                nearby.forEach { device ->
                    DeviceRow(device, device.address == active?.address, battery, editable) {
                        controller.connect(device)
                    }
                }
            }
        }

        Text(stringResource(R.string.bt_tip_settings_only), style = WotaType.caption, color = WotaColor.textMid)

        // 音量：滑杆只吃 0..1，档位换算留在这里，maxVolume 一律运行时取
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Icon(
                Icons.AutoMirrored.Outlined.VolumeUp,
                contentDescription = stringResource(R.string.bt_volume),
                tint = WotaColor.textMid
            )
            val fraction = if (maxVolume <= 0) 0f else (volume.toFloat() / maxVolume).coerceIn(0f, 1f)
            Slider(
                value = fraction,
                onValueChange = { controller.setVolume((it * maxVolume).roundToInt()) },
                enabled = maxVolume > 0 && editable,
                modifier = Modifier.weight(1f),
                colors = SliderDefaults.colors(
                    // 画布 63 滑杆：track #262626 / 激活 brand / 旋钮白
                    thumbColor = WotaColor.textHi,
                    activeTrackColor = WotaColor.accent,
                    inactiveTrackColor = WotaColor.surfaceHigh
                )
            )
            Text(
                stringResource(R.string.bt_volume_value, (fraction * 100f).roundToInt()),
                style = WotaType.mono.copy(fontSize = MaterialTheme.typography.labelMedium.fontSize),
                color = WotaColor.textHi,
                modifier = Modifier.width(46.dp)
            )
        }

        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(28.dp)
            ) {
                IconButton(
                    onClick = { controller.prev() },
                    enabled = editable,
                    modifier = Modifier
                        .wotaGlass(tier = WotaGlass.thin, shape = CircleShape)
                        .alpha(if (editable) 1f else 0.4f)
                ) {
                    Icon(Icons.Outlined.SkipPrevious, contentDescription = stringResource(R.string.bt_prev), tint = WotaColor.textHi)
                }
                IconButton(
                    onClick = { controller.playPause() },
                    enabled = editable,
                    modifier = Modifier
                        .wotaGlass(tier = WotaGlass.thin, shape = CircleShape)
                        .alpha(if (editable) 1f else 0.4f)
                ) {
                    Icon(
                        Icons.Outlined.PlayArrow,
                        contentDescription = stringResource(R.string.bt_play_pause),
                        tint = Color(0xFF93C5FD),
                        modifier = Modifier.size(32.dp)
                    )
                }
                IconButton(
                    onClick = { controller.next() },
                    enabled = editable,
                    modifier = Modifier
                        .wotaGlass(tier = WotaGlass.thin, shape = CircleShape)
                        .alpha(if (editable) 1f else 0.4f)
                ) {
                    Icon(Icons.Outlined.SkipNext, contentDescription = stringResource(R.string.bt_next), tint = WotaColor.textHi)
                }
            }
        }
    }
}

/** 分组小标题（已配对 / 附近设备）：label 档 + textMid（画布 62/63 分组标签口径） */
@Composable
private fun SectionLabel(text: String) {
    Text(
        text,
        style = WotaType.label,
        color = WotaColor.textMid,
        modifier = Modifier.padding(top = 6.dp, bottom = 2.dp)
    )
}

/**
 * 提示卡（权限说明 / 蓝牙未开 / 定位未开）：glassThin r8 行底，常态白 6% + 白 12% 边、textMid 字；
 * [warn] 时换 warn 12% 洗底 + warn 35% 边 + warn 字（保留原有 warn 语义分支，不改文案）。
 */
@Composable
private fun HintCard(text: String, warn: Boolean = false) {
    val shape = RoundedCornerShape(WotaShape.chip)
    Text(
        text,
        style = WotaType.caption,
        color = if (warn) WotaColor.warn else WotaColor.textMid,
        modifier = Modifier
            .fillMaxWidth()
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                tint = if (warn) WotaColor.warn else Color.White,
                tintAlpha = if (warn) 0.12f else 0.06f,
                borderColor = if (warn) WotaColor.warn else Color.White,
                borderAlpha = if (warn) 0.35f else 0.12f,
            )
            .padding(horizontal = 10.dp, vertical = 8.dp)
    )
}

/**
 * 面板动作按钮：主按钮实心 brand + 白字（§0.3 主按钮不上玻璃）；次按钮玻璃表面 + 描边
 *（wotaGlass thin、白 6% 洗底 + 白 12% 边）。最小高 48vp 保住触控命中区；禁用态降透明度 / 退 textLo。
 * 只做外观：点击回调与 [enabled] 门禁仍由调用方传（BtSpeakerPanel 的 `enabled = editable` 原样保留）。
 */
@Composable
private fun BtActionButton(
    label: String,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    primary: Boolean = false,
) {
    val shape = RoundedCornerShape(10.dp)
    val surface = if (primary) {
        Modifier.wotaGlass(
            tier = WotaGlass.thin,
            shape = shape,
            tint = Color(0xFF2563EB),
            tintAlpha = if (enabled) 0.28f else 0.14f,
            borderColor = Color(0xFF60A5FA),
            borderAlpha = if (enabled) 0.85f else 0.30f,
        )
    } else {
        Modifier.wotaGlass(
            tier = WotaGlass.thin,
            shape = shape,
            tint = Color(0xFF1A202D),
            tintAlpha = 0.80f,
            borderColor = Color.White,
            borderAlpha = 0.14f,
        )
    }
    Box(
        modifier
            .heightIn(min = 36.dp)
            .then(surface)
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 6.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = WotaType.chip,
            color = when {
                primary && enabled -> Color(0xFFE0F2FE)
                primary -> Color(0xFFE0F2FE).copy(alpha = 0.45f)
                enabled -> Color(0xFFE2E8F0)
                else -> WotaColor.textLo
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun DeviceRow(
    device: BtDevice,
    isActive: Boolean,
    battery: Int?,
    editable: Boolean,
    onConnect: () -> Unit
) {
    val shape = RoundedCornerShape(WotaShape.chip)
    Row(
        Modifier
            .fillMaxWidth()
            .wotaGlass(
                tier = WotaGlass.thin,
                shape = shape,
                // 当前输出设备行 = 选中分段口径（brand 18% + 55% 边）；其余白 6% + 12% 边
                tint = if (isActive) WotaColor.accent else Color.White,
                tintAlpha = if (isActive) 0.18f else 0.06f,
                borderColor = if (isActive) WotaColor.accent else Color.White,
                borderAlpha = if (isActive) 0.55f else 0.12f,
            )
            .padding(horizontal = 10.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        // 连接态圆点：主色 = A2DP 已连，暗色 = 仅配对未连
        Box(
            Modifier
                .size(9.dp)
                .clip(CircleShape)
                .background(if (device.connected) WotaColor.accent else WotaColor.outline)
        )
        Column(Modifier.weight(1f)) {
            Text(
                device.displayLabel(),
                style = MaterialTheme.typography.bodyMedium,
                color = WotaColor.textHi,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                stringResource(if (device.connected) R.string.bt_connected else R.string.bt_disconnected),
                style = MaterialTheme.typography.labelSmall,
                color = WotaColor.textMid
            )
        }
        if (isActive && battery != null) {
            Text(
                stringResource(R.string.bt_battery, battery),
                style = WotaType.mono.copy(fontSize = MaterialTheme.typography.labelSmall.fontSize),
                color = WotaColor.textMid
            )
        }
        if (!device.connected) {
            BtActionButton(
                label = stringResource(R.string.bt_connect),
                enabled = editable,
                onClick = onConnect
            )
        }
    }
}

/** 无名设备退化成 MAC 地址，避免出现空白行 */
private fun BtDevice.displayLabel(): String = name.ifBlank { address }

private fun openBluetoothSettings(context: Context) {
    val intent = Intent(Settings.ACTION_BLUETOOTH_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Log.w("WotaBt", "start bluetooth settings failed: ${it.message}") }
}

private fun openLocationSettings(context: Context) {
    val intent = Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
        .onFailure { Log.w("WotaBt", "start location settings failed: ${it.message}") }
}

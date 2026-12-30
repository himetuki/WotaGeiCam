# WotaGeiCam for HarmonyOS（鸿蒙端工程）

将 [himetuki/WotaGeiCam](https://github.com/himetuki/WotaGeiCam) 的 WOTA 艺练习相机复现到 **HarmonyOS 6 及以上**（当前 `compatibleSdkVersion: 6.0.0(20)`，`targetSdkVersion: 6.1.1(24)`）。

本目录位于单树 monorepo 的 `HarmonyOS/WotaGeiCamOHOS/` 下，随主分支 `new-gui`（旧界面在 `old-gui`）维护；与 Android 端共用 `.github/workflows/build-hap.yml` 和同一个 `v*` 标签发布流程，产物带 `-ng` 后缀（如 `v0.2.3.01-unsigned-Harmony-ng.hap` / `v0.2.3.01-signed-Harmony-ng.hap`）。

## 目录约定

```
WotaGeiCamOHOS/
├── AppScope/                 # 应用级配置与资源（app.json5：bundleName com.wotagei.camohos）
├── entry/                    # 主模块（EntryAbility、pages/、camera/、core/、ui/、record/、player/、media/、update/、cpp/）
├── hvigor/                   # hvigor 构建配置（modelVersion 6.1.1）
├── hvigorw / hvigorw.bat     # 构建入口（委托 DevEco 自带 wrapper）
├── build-profile.json5       # compatibleSdkVersion 6.0.0(20)，targetSdkVersion 6.1.1(24)
├── docs/
│   ├── UPSTREAM_SYNC.md      # 上游同步流程
│   └── PORT_MAP.md           # Android 模块 → 鸿蒙落点映射表
├── scripts/
│   ├── sync-upstream.sh      # 同步参考脚本
│   ├── pure-test.mjs         # 纯逻辑测试架（test/pure/*.test.ets 的转译执行器）
│   └── local-sign.mjs        # HAP 本地签名探针
├── test/
│   └── pure/                 # 纯逻辑单测（.test.ets；entry 模块外，不进 HAP）
└── AGENT.md                  # 给 AI 代理的工程导览
```

## 构建

前置条件：安装 DevEco Studio 并设置 `DEVECO_HOME`（引擎与 wrapper 在 `%DEVECO_HOME%\tools\hvigor\` 下），`node` 在 PATH 中。命令行可直接使用 DevEco CLI（`devecocli build --build-mode release`）或工程 `hvigorw`：

```bash
cd HarmonyOS/WotaGeiCamOHOS
export DEVECO_SDK_HOME="$DEVECO_HOME/sdk"   # Windows Git Bash 示例
./hvigorw --mode module -p product=default assembleHap -p buildMode=release
```

产物位于 `entry/build/default/outputs/default/` 下（未配置签名时为 `entry-default-unsigned.hap`）。签名可在 `build-profile.json5` 的 `signingConfigs` 中配置，或使用 DevEco Studio 自动签名。

## CI 与发布

单树 monorepo 下，推送 `v*` 标签会同时触发 `.github/workflows/build-apk.yml`（Android）与 `.github/workflows/build-hap.yml`（HarmonyOS），两者并行构建并上传资产到同一个 GitHub Release；也可在 Actions 页手动触发。

- **工具链**：华为 DevEco Linux 命令行工具 `commandline-tools-linux-x64-6.1.1.280.zip`（内置 HarmonyOS 6.1.1 / API 24 SDK、hvigor、ohpm、node、native LLVM/CMake），SHA256 固定校验，可通过仓库变量 `HARMONY_CLI_TOOLS_URL` / `HARMONY_CLI_TOOLS_SHA256` 成对覆盖。
- **JDK**：需要 JDK 17（`PackageHap` 与签名工具依赖 `java`）。
- **版本注入**：tag 是版本单一来源。新格式 `v0.2.3.01` 注入 `versionName=0.2.3`、`versionCode=1020301`；公式 `1000000 + major*1e6 + minor*1e4 + patch*100 + r`（patch<100、r<100），HarmonyOS 的 `versionName` 仅允许三段数字，检查点号折算进 `versionCode`。兼容旧格式 `v0.0.10-r05`。
- **产物**：`<tag>-unsigned-Harmony-ng.hap` + `SHA256SUMS`；配置 `HAP_KEYSTORE_BASE64` / `HAP_APP_CERT_BASE64` / `HAP_PROFILE_BASE64` 及 `HAP_KEY_ALIAS` / `HAP_KEY_PASSWORD` / `HAP_KEYSTORE_PASSWORD` 后额外产出 `<tag>-signed-Harmony-ng.hap` 并回验签名。
- **质量门**：CI 构建前执行纯逻辑单测（`node scripts/pure-test.mjs`）。

## 纯逻辑测试

`test/pure/*.test.ets` 是不依赖真机的纯逻辑单测，由 `scripts/pure-test.mjs` 转译并运行；`@ohos.*` / `@kit.*` 以惰性 Proxy 桩替代，部分用例还会读取工程源码做接线守卫。测试目录在 `entry` 模块外，不进 HAP。

```bash
cd HarmonyOS/WotaGeiCamOHOS
node scripts/pure-test.mjs     # 退出码 0 = 全绿
```

当前规模：**112 文件 / 1,053 用例**（全部通过），覆盖录制健康、光弧/抽帧/离线修复、对比与同步、HUD 布局与几何、参数持久化、诊断、应用内更新（含四段版本与 `-ng` 资产）、无操作低刷策略 `UiIdlePolicy` 与硬件直出健康守卫 `SurfaceDirectPolicy` 等。

## 架构与能力现状

- **预览与渲染**：`entry/src/main/cpp/gl_render.cpp` + `napi_init.cpp` 提供 EGL/GLES 预览、曲线 LUT、斑马纹/峰值、毛玻璃底板、光晕、残影、画面降噪；`Camera.ets` 通过 `SurfaceDirectPolicy` 在 `XComponentType.SURFACE`（硬件直出，默认开启）与 `XComponentType.TEXTURE`（纹理合成）间切换，并按 `getDisplayHealth` 每秒巡检 EGL 建面失败/短窗连续 swap 失败/出帧上屏停滞自动降级（录制中延迟至停录后切换）。
- **无操作省电**：`core/UiIdlePolicy.ets` 实现 3 秒无交互进入低刷新率态，水平仪/俯仰仪按 10Hz 过滤微抖、大幅转动直通，并通过 `setExpectedFps` 下调 XComponent 期望帧率；触摸与弹层实时恢复。
- **录制与工具链**：GPU 录制（3.5GiB 分段、健康重录、AutoStop、长时任务）、媒体库（RDB 索引/收藏/回收站/自定义标签/系列归组/导入/分享/改名）、播放器（AB 循环、倍速、镜像/缩放/旋转、帧步进、A-B 剪辑导出与离线光弧修复）、对比页（双引擎、时间线决策、历史）、蓝牙面板、应用内更新器。
- **更新器**：`UpdateChecker.ets` 支持四段检查点号版本（`v0.2.3.01`）与 `versionCode` 折算，优先挑选 `-signed-Harmony-ng.hap` 并兼容旧无 `-ng` 资产，哈希校验来源限定为同 tag 官方 `SHA256SUMS`。

## 与 Android `new-gui` 的同步状态

Android `new-gui` 的全量改动按 6 个阶段向鸿蒙端同步：

1. **第一阶段（已完成）**：HAP CI 修复、四段版本/`versionCode`/`-ng` 更新器、无操作低刷策略、XComponent 硬件直出与健康自动降级、EGL 上屏脏标记优化、发布说明与 README。
2. **后续阶段（进行中）**：光学黑玻璃设计系统与燃薪滑块/三档动效、逐控件局部明暗自适应、电影机主屏与参数弹窗重塑、全屏细网格 HUD 编辑器、设置页全沉浸重塑与可视化指南、审片级播放器/相册与批量标签管理、「选择技」联网 Wiki 技能库与校验面板。
3. **AI 站位**：鸿蒙端当前遵循 lite 规则，仅保留 UI 占位与说明；后续将在 Windows 11 下针对麒麟芯片新训练一版适配模型后再接入完整能力。

## 已知限制

- **unsigned HAP** 仅用于结构验证，不能安装到零售机；signed HAP 的 profile 必须包含目标设备 UDID。
- 硬件直出/自动降级与低刷策略尚未在本次同步中完成真机走查，需安装到真机进一步验证。
- 鸿蒙端与 Android 端当前尚未完全等价，功能以 Android `new-gui` 为准。

## 许可

本工程以 [GNU GPL v3](../LICENSE)（SPDX: `GPL-3.0-only`）发布。

Copyright © 2026 himetuki

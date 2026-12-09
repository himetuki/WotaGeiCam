# 方案 36 进度快照（挂起）

- 日期：2026-12-08
- 状态：**代码收口，L3-C 相机 A/B 未完成；等待实机拍摄环境**
- 最新代码提交：`70eff97a`（r 包打包强制要求 r 号）
- 最新 APK：`70eff97-20261209-113653`（r23，versionName `0.0.12-r23`，Full/Lite）
- 门禁：Full 3,257 / Lite 3,078 单测，0 失败

## 已完成

- 真实速度 / 去 NOMINAL；不补虚拟帧、不造速度。
- MEND v3：next-only，丢帧只并入下一张保留帧；尾部丢帧补 1 帧，输出延长 `1/dstFps`，音频保持原长。
- 标准取亮 / Max 取亮（整像素整块，不做逐通道 max）。
- 音频 `AudioPtsClock`：累计采样数 PTS，墙钟只做漂移诊断。
- L3-A 模型、L3-B1 GPU 焊缝（默认关，高级→实验→L3 三段门控）。
- L3 现场可调三项：
  - g：0.5~3.0px，默认 1.5；
  - 高光阈值：0.30~0.80，默认 0.55；
  - 运动门限：0.02~0.15，默认 0.06。
- L3-B1 同位置前后帧差门控：压掉静态路灯/亮边，真实弧离线模拟静态区域改动中位 666→0。
- 高级总开关关态：effective 恒等/OFF、HAL 降噪 OFF、GL 离屏 RT 与 glow/echo program 缓存硬释放。
- 实验门控：分屏、30→24/25 导出、L5 合成弧帧导出。
- L5 24.000 / 23.976 CPU 合成导出；文件名含“含合成弧帧”；结果横幅显示实际合成帧数。
- L5 1080p：5s / 60s / 10min 真机验证；10min 为 14262 真实 + 138 合成 → 14400 帧/24fps/600.000s，约 218.6s，电量/温度/内存正常。
- 离线真实弧 A/B：`deliverable/v0.0.12/l3c-real-arc-offline/`（左原片/右处理视频、单帧、README）。

## 未完成 / 阻塞

**L3-C 相机开/关 A/B**。要求：

- 暗环境、固定机位、真实 WOTA 弧；
- L3 关/开各录 10 秒；
- 帧数/PTS/时长/音频零变化；
- 弧外像素零变化；
- 无双弧/亮块；
- 10 分钟稳定。

主上提供的是一段真实弧视频文件，已用于 shader 等价离线验证；它不能驱动手机相机，不能替代相机 A/B。当前没有实机拍摄环境，因此不判定 L3-C 通过。

## 恢复步骤

1. 准备相机条件，任选：
   - 把 `deliverable/v0.0.12/l3c-real-arc-offline/l3c-side-motion.mp4` 或原视频全屏放在电脑/电视上，手机固定、相机对着屏幕；或
   - 暗环境、三脚架、真实 WOTA 光弧。
2. 安装 `deliverable/v0.0.12/final/` 最新 Full 包。
3. 按 [36-L3-C-device-protocol.md](36-L3-C-device-protocol.md) 采集 L3 关/开各 10 秒，记录帧账、PTS、音频、像素对比和 10 分钟稳定性。
4. 通过后更新 `docs/plan/36-release-readiness.md` 与 `docs/plan/36-CLCA-ASW-真实速度与L3.md`，再重打最终包。
5. 若现场需要微调，直接调设置页三个 L3 滑杆；仍不通过再考虑 L3-B2/GPU 合成，不要改默认行为掩盖问题。

## 包与证据

- 最终候选：`deliverable/v0.0.12/final/`（构建 `70eff97-20261209-113653`，versionName `0.0.12-r23`）
- r23 发布包：`deliverable/v0.0.12/r23/`（构建 `70eff97-20261209-113653`）
- 离线真实弧证据：`deliverable/v0.0.12/l3c-real-arc-offline/`
- 历史 r36 内部包：`deliverable/v0.0.12/r36-*`

## 注意

- `docs/` 与 `deliverable/` 被 gitignore；本文件是提交到 git 的进度快照。
- `packageReleaseWithBuildId` 必须带 `-Prbuild=NN`；首版 r23 漏传导致 versionName 无 r 号、更新器误报 r14，已修正为 `0.0.12-r23` 并真机验证“已是最新版本”。
- 工作区 `ui-design-review-20261207-192142/` 是无关改动，不要提交。
- 提交 = 仅本地 commit，不 push。

# REBUILD_MAP：安卓 Kotlin/Compose ↔ 鸿蒙 ArkTS 逐文件比对台账

2026-11-02 起的「逐个比对重建」工作底账。与 PORT_MAP（按上游提交追踪）互补：本表按
**源文件**对拍，verdict 分四档——
`✅对齐`（功能与交互语义在册）/ `🔶形态偏离`（功能在册、交互形态有意不同，带裁定）/
`❌缺失`（功能缺口，待重建）/ `🔍待比对`（尚未逐段对拍）。
每完成一个文件的逐段比对，更新本行并挂重建提交号。

## 一、UI / Compose 面

| 安卓文件 | 行数 | 鸿蒙对应 | verdict | 备注/缺口 |
|---|---|---|---|---|
| ui/CameraScreen.kt | 4294 | pages/Camera.ets | 🔶→推进中 | 深区对拍两批完成：**站位线族 ✅ 全量重建（9eb441c）** + **分屏对比 ✅ 重建（本批）**——分屏圆钮（录制锁）+ 左半压缩=纯变换（transformOrigin 左缘中点，上游 graphicsLayer 同式）+ 右侧面板两态（模式列表：另镜头录制占位[可用态=双摄并发探测**已实现**：getCameraConcurrentInfos，API18+，不支持时灰置+说明]/实时对比播放/退出；对比态：内嵌 PlayerEngine 参考片循环+自动开播+内嵌选片列表）+ ComparePractice 动线接通（对比页「对着练」→ 录制页首次组合取半屏）+ 录完弹回对比页填右片（3b09320 已闭环） |
| ui/CameraPills.kt | 1744 | ui/ParamPills.ets + Camera.ets 弹层面 + GlowPanel/TonePanel | ✅ | 19 颗胶囊对齐收口：Bitrate 弹层 ✅、**Flash 四模式摊开弹层 ✅（本批——Dock 点按循环保留历史、弹层为上游同构主入口；MANUAL 档禁自动预闪与下发侧 flashPlan 同口径）**、Size/Fps/Zoom=Dock 循环（🔶 形态裁定在册）、RefLine=设置页+快切钮、Monitor=设置页；GlowColorWheel ✅（c972228） |
| ui/HudLayer.kt | 2155 | pages/Camera.ets HUD 区 + 读数条 + HudLayout/HudMetrics/HudPageGrid/HudDragOrder | ✅ | 组件族对齐：HudEntryItem/ZoneBox/Grid/Dock/Readout/TopChrome/BottomZone/RecordButton/VolumeLeds/warnRows 逐项有对应（J1-J3+wx 三行批）；纯层 hudGridGap/hudGridRowPitchPx/bandLeftPx/zoneBandHeight 同源在册；形态偏离=T31 固定结构（五容器自由布局待真机，登记） |
| ui/HudLayout.kt | 2274 | core/HudLayout.ets (2787) | ✅ | J1-J3 移植在册；编辑器跨容器自由布局=产品决策待真机（PORT_MAP 登记） |
| ui/HudLayoutEditor.kt | 1353 | pages/HudEditor.ets | ✅ | READOUT 区拖拽 ✅ + **跨五容器换区编辑（2026-11-02 用户裁决实现）**：逐行「⇄」按 hudZoneAll 循环移动容器，全走 `moveEntryTo` 表驱动（归一化/去重/格子书写纯层收口；换区后条目唯一归属有守卫）；完整拖拽手感与真机视觉验收留真机 |
| ui/SettingsScreen.kt | 2113 | pages/Settings.ets | ✅ | 14/14 组对齐：默认/方向/动效(24345d5)/亮度(f6c6ede)/HUD/滑杆吸附/参考线/水平仪/对比/文本/权限/诊断/检查更新+版本/**关于**（包名+数据说明，本批）；STORAGE 组 N/A——MANAGE_ALL_FILES_ACCESS 是 Android 专属，本侧沙箱 MediaRepo 零媒体权限姿态（20aa0e0 同裁定） |
| ui/dialog/CurvePopup.kt | 893 | ui/CurvePopup.ets | ✅ | 含缩放 eb956f5 + 320a956/bda89bb 全量（曲线批C1-C3） |
| ui/dialog/BtSpeakerPanel.kt | 376 | pages/BtPanel.ets | ✅ | 面板在册（设备行/配对/连接；OHOS 化差异=系统蓝牙设置跳转面，登记） |
| ui/dialog/CameraDialogs.kt | 375 | Camera.ets 各弹层 | 🔍 | 待比对 |
| ui/dialog/AudioSourcePanel.kt | 233 | 录制链 MIC 音轨 + 设置页「麦克风录音」开关 | ✅ | 音轨宿主（批11 MIC→AAC→muxer）+ 面板入口（批12 麦克风录音开关默认开、关=纯视频，起录现读门控）；**裁定**：内录=平台能力批次（AVScreenCapture 音视频合流，native 独立批；UI 已如实注明），蓝牙音源=**N/A**（OHOS A2DP 是输出路由，audio.SourceType 无蓝牙输入源，第三方无采集接口） |
| ui/design/PillPopup.kt | 510 | ui/PillPopup.ets | ✅ | 显形动效已重建（本批）：0.94→1 弹簧+淡入（OFFSET 规格），MotionModeStore 直读闸（PLAIN 直达）；PillSlider.readContinuous 同款注入形态免穿参 |
| ui/design/WotaSwitch.kt | 288 | ui/WotaSwitch.ets | ✅ | 速度继承已重建（springCurve(velocity) 初速度入口 + stiffness=(2π/r)²/c=2ζ√(mass·k) 换算面，17da517） |
| ui/design/LikeHeart.kt | 281 | core/LikeBurst.ets + ui/LikeHeart.ets | ✅ | 数学全表+Canvas 宿主（71a74ce）；数字滚动刻意不迁 |
| ui/design/Widgets.kt | 688 | HudTokens/PillPopup/HudPill/HudSpec 散布 | ✅ | 卡片/芯片/圆钮/时长徽标/菜单弹层/霜板登记族全在册（TOK+J1-J3 批）；霜板双路径（卡片/Dock 壳）在册 |
| ui/design/Tokens.kt | 315 | ui/HudTokens.ets | ✅ | 令牌化对齐（TOK 批） |
| ui/anim/LiquidMerge.kt | 981 | Gallery Swiper.curve + CurvePopup 扇面 animateTo | 🔶→推进中 | 三处速度继承：①相册翻页 ✅（Swiper.curve(springMotion FLOAT)，velocity 由手势连续性继承，本批）②曲线扇面 ✅（fanOpen 三处包 animateTo springMotion(FLOAT)，本批）③dockSlide N/A——本侧 Dock 是 T31 固定 2×4 结构，无「换栏滑动」宿主（LAND 批登记） |
| ui/anim/Motion.kt | 264 | Settings.ets motionGroup + 各处 animateTo | 🔶 | 动效档（motion_mode 三档）已重建并接 LikeHeart 消费闸（本批）；全局闸只覆盖红心宿主，其余动效点（弹层/开关）逐个接线=续批；系统减少动效无 ArkUI 读取面（登记） |
| ui/ParamsPersist.kt | 394 | ui/ParamsPersist.ets | ✅ | 键表 26（上游 32 的差集=未移植批键，登记） |
| ui/FrostProbe.kt / FrostSpace.kt | 216/179 | native 霜链（setFrostEnabled 在册） | 🔶 | 霜链本体在册；FrostProbe=Android 专属尺寸探针 UI（开发者页），N/A 登记 |
| ui/MainActivity.kt | 721 | EntryAbility + pages | 🔶 | 导出上收/组合守护/导航留痕=N/A（Android 导航模型）；亮度驱动 ✅（f6c6ede） |
| ui/widget/ParamSlider.kt | 343 | ui/PillPopup.ets PillSlider | ✅ | 吸附开关/梯/连续三态对齐（0dee86d） |
| ui/widget/RefLineOverlay.kt | 243 | ui/RefLineOverlay.ets | ✅ | |
| ui/widget/CameraSurface.kt | 194 | XComponent 面 | ✅ | 平台等价 |

## 二、页面（上表之外的整页）

| 安卓 | 鸿蒙 | verdict | 备注 |
|---|---|---|---|
| player/PlayerScreen.kt (1987) | pages/Player.ets (1771) | ✅ | 深区对拍完成：AB 行/倍速/声音/帧步进/缩放平移/chrome 矩阵/亮度/导出双模/修复面板逐项对齐；**导出配置面板补齐（本批）**——弹层内当场可调光晕开关+阈值(60~100%)/增益/混合+降噪开关，只作用本次导出不反写设置（上游 350c671）；收藏宿主无（3651901 半边 N/A 已登记） |
| player/CompareScreen.kt (1405) | pages/Compare.ets (1846) | ✅ | ABP2/时间线/音轨/练习/双画面 pinchZoom 在册（捏合缩放重建 0a082a8；单指语义 fingers:2 隔离对齐） |
| media/GalleryScreen.kt (1430) | pages/Gallery.ets (1751) | ✅ | 深区对拍完成：三页签+自定义标签页签/系列面板/三列表模式(网格·时间线·全屏)/导入/改名/分享/对比/回收站/红心/空态逐项对齐；网格列数=产品决策不迁（列表架构，登记）；❤ 宿主=全屏查看器（3651901 半边 N/A） |
| pages/Index 路由 | entryability/Index | ✅ | |

## 三、功能/引擎面（非 UI，抽样）

| 安卓 | 鸿蒙 | verdict |
|---|---|---|
| camera/Camera2Engine.kt (1899) | camera/GlCameraEngine.ets + KitAbility | ✅ 等价面（OHOS 会话模型不同，RequestApplier 头注登记） |
| camera/GlRenderEngine.kt (3271) | native gl_render.cpp | ✅ 双 program 槽/降噪/Glow/霜链/**Echo 残影**在册（Echo 预览+成片两槽 2026-11-23 落地，导出链见 scene_exporter） |
| player/SceneExportRunner.kt (453) + SceneExportGl.kt (677) | native scene_exporter.cpp | ✅（GL→CPU 同式偏离登记，ca51f6e） |
| record/CodecRecorder.kt (2790) | native codec_recorder.cpp | ✅ GPU 录制链 |
| player/PlayerEngine.kt (616) | player/PlayerEngine.ets | ✅ |
| 其余 core/record/media/update/diag | 同名 .ets | ✅（历批纯层移植，PORT_MAP 全程登记） |

## 四、重建队列（❌/🔶 中可执行项，按优先级）

1. **WotaSwitch 速度继承**（🔶→✅）：`curves.springCurve(velocity, mass, stiffness, damping)`
   支持初速度——球落位改 springCurve（velocity 取 pan 端速度），stiffness=(2π/response)²、
   damping=2ζ√(mass·stiffness)（LiquidSpring.OFFSET 语义换算）。**本批执行**。
2. **Motion.kt 统一动效闸**（🔶→基本收口）：动效档设置+持久化 ✅；消费闸已接：LikeHeart
   （PLAIN 不播）+ PillPopup 显形（PLAIN 直达，本批）。系统减少动效读取面=平台无 API（登记）。
3. **LiquidMerge 速度继承三处**（❌）：相册 Pager snapAnimation/曲线扇面/dockSlide——
   springCurve 化逐处重建（待批，量大）。
4. **CameraScreen/HudLayer/Settings/Player/Gallery 五大面逐段对拍**（🔍）：
   按 Compare 先例（逐区列清单→判 verdict→补缺）推进。已比对子项登记：
   - 手势族：点按/双击/长按（TAP 仲裁 ✅）、双指捏合（Player/Compare ✅）、Dock 长按换栏
     （🔶=J3b 已登记，编辑器 READOUT 拖拽在册）
   - 标签/文案族：CameraDialogs 的 label 函数族 ✅（ParamFormat.ets 同源）
5. **CameraDialogs.kt**：label 函数族 + PlayerScreen 工厂面——label 族已对齐（ParamFormat），
   rememberPlayerEngine 工厂=N/A（生命周期模型不同，PlayerEngine.ets 直构），✅。

## 五、2026-11-23–25 鸿蒙专工修复轮（本地提交，未推送）

**已根治（逐项带守卫，纯测 1008/1008、clean release ArkTS 0 error/0 warn）**

| 面 | 根因 | 修法 | 提交 |
|---|---|---|---|
| **手动对焦时 AE 下发报错（2026-11-25）** | OHOS 的 `MANUAL` 与 `LOCK` 都映射到 `EXPOSURE_MODE_LOCKED`；能力闸只看 ISO/快门范围，没探测 `isExposureModeSupported(LOCKED)`。ALN-AL00 范围可读但 LOCKED 不支持，于是每次参数下发都抛 `Operation not allowed: Feature or mode unsupported`，被 UI 当「参数下发失败」；手动对焦提示只是同屏文案 | ①会话期探测 `aeLockSupported`（`isExposureModeSupported(LOCKED)`）；②能力闸同时关 MANUAL/LOCK（UI 选项 + 总线回 AUTO）；③下发侧先探测目标档，不支持走 skipped（不是 failed），且绝不写只有 LOCKED 才生效的 SENSOR 三件套；④自动降级回 AUTO 时给可见提示 | `b1ca4de`/`16f5a99` |
| **真机全镜头方向错误（2026-11-23 晚）** | v2–v4 方向常数是模拟器 webcam 标定：上屏角只算 `display + stK`（漏 `cameraOrientation`）、`mirror=!front`（后摄镜像/前摄不镜像，整体反了）；真机竖屏后摄因此少 90° 且多一次水平翻转，用户口述「逆时针90°+水平翻转才正常」逐项吻合 | ①上屏角改鸿蒙官方公式 `cameraOrientation + displayRotation + stK`（恒等族 +180°、不镜像）；②完整移植 `PreviewOrientation` 双族矩阵识别（课本族/恒等族），编码 UV 与容器角同步；③镜像语义改 `front`；④letterbox 净角改纯函数（恒等族 +180°），不再从矩阵反解；⑤点按坐标补「显示→缓冲」反变换（官方 `calCameraPoint` 四例 + 镜像），净角/镜像统一读 native | `8e913d7` |
| 画面压缩/letterbox | ArkTS 用 `sensor−display` 推算旋转，与 native 合成 UV 矩阵的净旋转分叉（前摄/镜像/裁剪组合必错） | native `WotaGlDisplayAxisDeg` 单一真源，letterbox 只读它 | `8dc9f8a` |
| 录制画面漂移 | CodecRecorder 输出 PTS 用墙钟直取，24/25/30 NTSC 步长与帧号不同步 | `GridStepNs`（24/25/30/60 有理步长）+ 自适应接管 + 单调护栏 | `ec30777` |
| 变焦/闪光被打回 | Dock 循环直写 engine，总线仍是旧值；下一次任意下发按总线回写 1x/OFF | 页面动作写总线；engine 下发后读回会话真值回写总线 | `ff13af3` |
| 点按对焦永久改策略 | 上游 4.5s 恢复区域，本侧 focusPoint 永久留总线；锁定/解锁只改总线不 apply；锁定分支仍消费旧 tapPoint | 4.5s 定时回中 + 锁定竞态让位；锁定/解锁即刻 apply；RequestApplier 锁定时跳过 tapPoint；解锁释放区域 | `1678874` |
| 手动白平衡越界 | 产品滑杆域直送 HAL，设备域更窄时抛错/改写，读数与画面分叉 | `getWhiteBalanceRange` 钳制 + 下发后 `getWhiteBalance` 回写（保留产品 range） | `ff59535` |
| 补弧死区无入口 | 总线/持久化键在册但无 UI，用户改不了 D | 设置页补「补弧死区」滑杆（仅 MEND 显示，同键单一真源，回页发布总线） | `e8175f9` |
| 竖屏 Dock 截字 / 竖屏 HUD 抢高 / 弹层吞触摸 | 单行「名:值」挤进 39vp；顶区固定高 + Blank + 底簇固定高；PillPopup 显形前仍吃命中 | 两行胶囊（值+名）；顶部 `layoutWeight(1).clip` 让位录制簇；`hitTestBehavior` 未显形 None + 安全区摆放 | `ec30777`/`5b98ce8` |
| 设置页/对比页不等价 | 斑马阈值/密度、峰值强度/颜色、毛玻璃、补弧死区无入口；对比页无镜像/旋转/倍率角标 | 设置页四参数+毛玻璃+死区；对比页双窗镜/右窗转/倍率角标 | `5b98ce8`/`e8175f9` |
| 平台告警 | 音频 `read()` 已 deprecated；ACCELEROMETER 未声明；两处 may-throw | `readData` 事件（录制/电平表）；补权限；try/catch 收口；clean build 0 ArkTS warn | `ff13af3`/`5b98ce8` |
| **分层图标资源损坏** | `AppScope`/`entry` 的 background/foreground/startIcon.png 被文本编辑写入 UTF-8 BOM 与 U+FFFD 替换字节，restool `ScaleImage failed: IMAGE_ERROR`（启动图标可能空白） | 用 Android 已验证的发射器前景 + 深空蓝渐变重建 1024 分层图标；图标只放 AppScope、entry 只留 startIcon，消除同名重复；restool 不再报 ScaleImage 失败 | 见下方 `8e913d7` |
| 窄屏工具组被裁 | 播放顶栏 5 枚中文钮、媒体库工具组/动作行、对比顶栏与控制条都是固定 Row，360vp 溢出部分直接不可点 | 统一横向 `Scroll`：返回/关闭/标题常驻，其余可滚（上游用 30dp 图标+horizontalScroll 达成同一目的） | `b08f379` |
| Echo 残影缺失 | 鸿蒙零实现 | 完整移植：`core/Echo.ets` 纯逻辑（双模式/倍数衰减/四模式补丁/编解码）+ 原生双 UV 乒乓累积链（每新帧一次、方向/模式变化清面、失败绑黑）+ 主 pass 条件注入（关着源码逐字不变）+ 成片编码槽同源 + 导出 CPU 累积合成 + 竖屏 Dock「残影」胶囊/横屏芯片/面板 + `echo_params` 持久化 | `3f4af53`/`338d50a` |

**本轮提交**：`8e913d7`（方向链/图标/版本 1001218；包已并入 `deliverable/v0.0.12/r16/`）、
`b1ca4de`/`16f5a99`（AE 能力闸+降级提示/1001219；包在 `deliverable/v0.0.12/r18-harmony-aelock/`）。

**仍未完成（不得在本轮宣称 0 bug）**

1. **真机视觉/交互验收**：五容器的逐像素位置（尤其 120% 字体、横屏带高）、毛玻璃底板的圆角/混合、
   音量表 10Hz 刷新开销，需主上真机走查；桌面构建无法替代。
2. **HUD 编辑器未五容器化**：录制页已按真实 `hud_layout` 渲染（默认位置与安卓一致），但
   `pages/HudEditor.ets` 仍只编排 READOUT 顺序/显隐，跨五容器拖拽未落地（上游编辑器同功能）。
3. **音频（BT）面板是独立页**：录制中禁止离开取景页，故音频钮在录制中不打开；上游是同屏 sheet。
4. 编码旋转语义、预览 fps 与录制档一致性、Echo 真机观感、支持 AE LOCKED 的分支仍需真机。
5. Mimosa 扫描不完整，不宣称安全。

## 六、2026-11-25 控制对齐 / 数值即时刷新 / 画面模糊轮

**已根治（纯测 1041/1041、clean release ArkTS 0 error / 0 native warning）**

| 面 | 根因 | 修法 |
|---|---|---|
| 控件功能与位置与安卓不一致 | 录制页还是早期 T31/T32 固定布局（顶栏两行读数 + 右上五个单字圆钮 + 底部两行均分胶囊），安卓早已是五容器可编排 HUD | 新增 `ui/HudZones.ets`（WotaChip/图标钮/快门/顶栏/左右 Dock/读数块/底栏/伴随带，令牌逐值对齐 HudLayer.kt/Widgets.kt）；新增 `ui/HudChipModel.ets`；录制页竖横屏统一按 `hud_layout` 表渲染五容器；右上固定件改为「站位线/分屏/设置」三圆钮；新增镜头/画幅/变焦/防抖/参考线多选/监看四参/空间/音频面板 |
| 控件位掩码缺失 | `CamPill` 只有前 13 颗，`hud_pills` 未落地 | 补齐 `DENOISE/GLOW/TONE/ECHO`（位值与声明序对齐上游），`DEFAULT_MASK` 只隐藏 TONE/ECHO，新增 `MASK_SCHEMA/migrateMask`；`CameraSettings.hudPills/hudPillsSchema` 读写；设置页新增「取景控件」多选；录制页按掩码+运行时条件渲染 |
| 点按后数值不即刻更新 | 两层：`settings` 非 @State（码率/帧率/画幅只写它）；`bindParamsLabels` 只桥接 11 条流（afMode/stabilize/fps/size/lens/bitrate/refLines 直读 `.value`） | 全量流订阅 + 原语镜像（`afModeNow/focusLockedNow/stabilizeNow/fpsNow/fpsExactNow/zoomNow/aeManualNow/bitrateNow/sizeNow/effectNow/curveActiveNow/recordAudioNow`）；所有 settings 写入点统一 `syncParamLabels`；ForEach 键含内容（值变即重建）；`PillNote` 改 @Prop |
| 画面模糊（档位） | 预览档选择「先按 RGBA 过滤档池、再找尺寸、未命中取 pool[0]」，设备 RGBA 只有低清档时静默退档；画幅读数只认 4K/1080p，720p 也谎报 1080p | 抽出 `core/PreviewPick.ets` 纯函数：**尺寸优先、格式跟随**（同尺寸才偏 RGBA；画幅接近度优先、同画幅取更大像素）；页面按实际档读数，降档/升档如实提示并把请求档落成实际档（`requestSize` 单一真源） |
| 画面模糊（喂入面） | YUV 喂入面懒建后**不随尺寸重建**：换镜头/画幅后按新尺寸往旧 geometry 面里写，错行甚至越界 | `EnsureFeedTarget` 记录实际创建尺寸并重建（`DestroyFeedTarget` 单一出口）；写入前校验 `stride × h ≤ handle->size`，不足则中止本帧+拆面重建 |
| 毛玻璃整屏糊 | frost 成功时**直接用 1/4 分辨率（最长边 ≤512）模糊图替换整屏并提前 swap**，清晰主 pass 根本没画 | native 改「主 pass 永远清晰 + 只给左/右 Dock/底栏三块实测矩形叠圆角磨砂底板」；新增 `setFrostBoards(spec)`（像素串）与底板 program；页面 500ms 同步矩形变化，关霜即清空；模糊 RT 只在新相机帧/首帧/尺寸变化时重算（vsync 重画不重复跑高斯） |

**验证**：`node scripts/pure-test.mjs` **1041/1041（108 文件）**；clean release **ArkTS 0 error / 0 ArkTS warn / native 0 warning**；新增守卫：`preview-pick.test.ets`、`hud-refresh-wiring.test.ets`、`hud-zone-parity.test.ets`、`frost-board-guard.test.ets`、`hud-pill-parity.test.ets`，并更新旧 T31/T32 断言到五容器规格。

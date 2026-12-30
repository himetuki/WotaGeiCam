/**
 * 相机默认设置持久化（@ohos.data.preferences）。
 *
 * 键名迁移（本批 I）：与上游 24 键白名单重叠的字段改由上游键名做唯一权威——
 * `fps→default_fps`、`bitrate→default_bitrate`、`sizeW/sizeH→default_size`；
 * `level_enabled`/`default_ref_lines` 本来就同名。**迁移读**：新键在册就用新键，否则回退旧键
 * （旧键保留不删，无害）；下一次 save 起只写新键，旧键从此不再更新。
 * 键常量复用 `ui/ParamsPersist.ets`（纯逻辑单一真源），不在这里另写一份。
 *
 * **行为偏离登记（本批不动）**：`arcMode`（光弧 MEND/DROP）与 `grid`（3×3 开关）留在本 store
 * 原地，不折进 24 键白名单、也不折进 `default_ref_lines` 位掩码。
 *
 * 其余：画幅/帧率/码率/光弧/网格/效果 + 滑杆吸附开关（slider_continuous，对齐上游 0dee86d
 * KEY_SLIDER_CONTINUOUS 语义：存「关掉吸附」的参数 id 集合编码串，缺键/坏串 = 空集 = 全部吸附）
 * + 取景读数条位掩码（hud_items，对齐上游 WotaSettings.KEY_HUD_ITEMS：默认 DEFAULT_MASK=15，
 * 坏值经 HudItems.maskOrDefault 回默认，0 = 合法的「全部取消」）。
 * 读取失败/类型异常回默认值；保存失败记日志不抛。
 */
import { preferences } from '@kit.ArkData';
import { BrightnessRampMath } from '../core/BrightnessRampMath';
import { CurvePanelSize } from '../core/CurvePanelSize';
import { common } from '@kit.AbilityKit';
import { ArcMergeDeadband, CamPills, HudItems, Size, WotaTiers } from '../core/Constants';
import { UIOrientation, UIOrientations } from '../core/UIOrientation';
import { UserSettings } from '../core/UserSettings';
import { Diag } from '../diag/Diag';
import { PARAMS_STORE_NAME } from './ParamsStore';
import {
  KEY_DEFAULT_ARC_MERGE_DEADBAND, KEY_DEFAULT_BITRATE, KEY_DEFAULT_FPS, KEY_DEFAULT_REF_LINES,
  KEY_DEFAULT_SIZE, KEY_LEVEL_ENABLED, ParamsMigrate, formatSize
} from './ParamsPersist';
import { SliderKey, decodeContinuousSliders } from './SliderSnap';

const TAG: string = 'WotaSettings';
/** 滑杆吸附开关的 prefs 键（编码串见 ui/SliderSnap.ets；缺键 = 全部吸附） */
const KEY_SLIDER_CONTINUOUS: string = 'slider_continuous';
/** 取景辅助：水平仪/俯仰仪回正震动（`level_enabled` 已并入上游 24 键，见 ParamsPersist） */
const KEY_LEVEL_BUZZ: string = 'level_buzz_enabled';
/** 取景读数条位掩码（上游 WotaSettings.KEY_HUD_ITEMS，逐字一致；不在 24 键白名单——纯 UI 设置，设置页直读直写） */
const KEY_HUD_ITEMS: string = 'hud_items';
/** 控件胶囊显隐掩码（上游 WotaSettings.KEY_HUD_PILLS，逐字一致；位没置位 = 隐藏） */
const KEY_HUD_PILLS: string = 'hud_pills';
/** 显隐位清单的版本号（上游 KEY_HUD_PILLS_SCHEMA；升级只补「用户不可能关过」的新位） */
const KEY_HUD_PILLS_SCHEMA: string = 'hud_pills_schema';
/** HUD 位置表（上游 WotaSettings.KEY_HUD_LAYOUT，逐字一致；值为 HudLayoutTable.encode 的串） */
const KEY_HUD_LAYOUT: string = 'hud_layout';
/** 界面方向（上游 WotaSettings.KEY_UI_ORIENTATION，逐字一致；'portrait' | 'landscape'） */
const KEY_UI_ORIENTATION: string = 'ui_orientation';
/** 编排节拍（上游 WotaSettings.KEY_COMPARE_TICK_MS，逐字一致） */
const KEY_COMPARE_TICK_MS: string = 'compare_tick_ms';
/** 取景文本缩放（上游 WotaSettings.KEY_TEXT_SCALE_CAMERA，逐字一致；%） */
const KEY_TEXT_SCALE_CAMERA: string = 'text_scale_camera';
/** 诊断总开关（上游 WotaSettings.KEY_DIAG_ENABLED，逐字一致） */
const KEY_DIAG_ENABLED: string = 'diag_enabled';
/** 诊断详细档（上游 WotaSettings.KEY_DIAG_VERBOSE，逐字一致） */
const KEY_DIAG_VERBOSE: string = 'diag_verbose';
/**
 * 曲线面板边长（dp）独立读写（上游 5216e72…错——上游 320a956 WotaSettings 的两个直读写
 * 同构）：纯 UI 设置**不走 CameraSettings 也没有默认值应用链**；弹窗开启时读、把手抬手/重置时写。
 */
/**
 * 动效档直读（PillSlider.readContinuous 同款注入形态：组件 aboutToAppear 现读 prefs，
 * 免逐宿主穿参）。坏串/读失败回 FLUENT。
 */
export class MotionModeStore {
  static read(ctx: common.Context): string {
    try {
      const store: preferences.Preferences = preferences.getPreferencesSync(ctx,
        { name: PARAMS_STORE_NAME });
      const raw: preferences.ValueType = store.getSync(KEY_MOTION, 'FLUENT');
      const v: string = typeof raw === 'string' ? raw as string : '';
      return v === 'PLAIN' || v === 'FLUENT' || v === 'LIQUID' ? v : 'FLUENT';
    } catch (e) {
      return 'FLUENT';
    }
  }
}

/** 录制音轨开关直读（组件/录制器现读 prefs；坏值回默认开） */
export class AudioSourceStore {
  static readEnabled(ctx: common.Context): boolean {
    try {
      const store: preferences.Preferences = preferences.getPreferencesSync(ctx,
        { name: PARAMS_STORE_NAME });
      const raw: preferences.ValueType = store.getSync(KEY_RECORD_AUDIO, true);
      return raw === true;
    } catch (e) {
      return true;
    }
  }
}

/** 播放页顶栏收起态读写（纯 UI 设置：进页读、点按写，冷启保持） */
export class PlayerChromeStore {
  static readCollapsed(ctx: common.Context): boolean {
    try {
      const store: preferences.Preferences = preferences.getPreferencesSync(ctx,
        { name: PARAMS_STORE_NAME });
      const raw: preferences.ValueType = store.getSync(KEY_PLAYER_TOP_BAR_COLLAPSED, false);
      return raw === true;
    } catch (e) {
      Diag.w('WotaStore', `player top bar collapsed read failed: ${e}`);
      return false;
    }
  }

  static writeCollapsed(ctx: common.Context, collapsed: boolean): void {
    try {
      const store: preferences.Preferences = preferences.getPreferencesSync(ctx,
        { name: PARAMS_STORE_NAME });
      store.putSync(KEY_PLAYER_TOP_BAR_COLLAPSED, collapsed);
      store.flush();
    } catch (e) {
      Diag.w('WotaStore', `player top bar collapsed write failed: ${e}`);
    }
  }
}

export class CurvePanelSideStore {
  static read(ctx: common.Context): number {
    try {
      const store: preferences.Preferences = preferences.getPreferencesSync(ctx,
        { name: PARAMS_STORE_NAME });
      const raw: preferences.ValueType = store.getSync(KEY_CURVE_PANEL_SIDE_DP, 200);
      return CurvePanelSize.readSideOf(typeof raw === 'number' ? raw as number : undefined);
    } catch (e) {
      Diag.w('WotaStore', `curve panel side read failed: ${e}`);
      return CurvePanelSize.DEFAULT_SIDE_DP;
    }
  }

  static write(ctx: common.Context, sideDp: number): void {
    try {
      const store: preferences.Preferences = preferences.getPreferencesSync(ctx,
        { name: PARAMS_STORE_NAME });
      store.putSync(KEY_CURVE_PANEL_SIDE_DP, sideDp);
      store.flush();
    } catch (e) {
      Diag.w('WotaStore', `curve panel side write failed: ${e}`);
    }
  }
}

/** RGB 曲线栈持久串（上游 WotaSettings.KEY_CURVE_STACK，逐字一致；CURVE 批） */
const KEY_CURVE_STACK: string = 'curve_stack';
// 曲线面板**实际边长** dp（29 §1.2 F1，上游 curve_panel_side_dp 逐字）：存 dp 不存 scale——
// 跨屏幕/转屏时 baseSide 会变，存 scale 会漂移。缺省 200，读取经 CurvePanelSize 读侧钳
const KEY_CURVE_PANEL_SIDE_DP: string = 'curve_panel_side_dp';
// 播放页顶栏持久收起（29 §6.3，上游 player_top_bar_collapsed 逐字）：进页读、点按写
const KEY_PLAYER_TOP_BAR_COLLAPSED: string = 'player_top_bar_collapsed';
// 动效档（上游 motion_mode 逐字；PLAIN=简洁无动画 / FLUENT=流畅 / LIQUID=液态Q弹）
const KEY_MOTION: string = 'motion_mode';
// 录制音轨麦克风开关（2026-11-02 音轨链批）：默认开；关 = 录纯视频（上游音源面板
// 「环境声」开关的 OHOS 面；内录/蓝牙需 AVScreenCapture 合流，登记待批）
const KEY_RECORD_AUDIO: string = 'record_audio_enabled';
// 「启动后自动亮屏」延迟秒（0–10，0=关闭；上游 camera_brighten_delay_sec，5216e72）
const KEY_CAMERA_BRIGHTEN_DELAY_SEC: string = 'camera_brighten_delay_sec';
// 「起播渐亮」时长十分之一秒（0–30 步 5，0=关闭；上游 player_brighten_ramp_tenths）
const KEY_PLAYER_BRIGHTEN_RAMP_TENTHS: string = 'player_brighten_ramp_tenths';
/**
 * 「用户显式选过镜头」持久化位 + 选中的槽位键（上游 0525fa2 LensPickPreference 语义对齐）：
 * false 期间冷启走能力协商默认（core/LensSlot.pickCapabilityDefault——后摄里最大视频档者，
 * 不认档位标签）；用户在镜头胶囊里切过一次后永久尊重其选择（冷启恢复该槽位键，
 * 设备不在了再回能力默认）。位丢失的最大代价只是退回能力默认（再选一次即恢复），可接受。
 */
const KEY_LENS_USER_PICKED: string = 'lens_user_picked';
const KEY_LENS_KEY: string = 'lens_key';
/** 画面降噪开关（追赶轮；音频降噪在本平台无对应能力，见 core/Denoise.ets 头注 T27-3） */
const KEY_VIDEO_DENOISE: string = 'video_denoise';
/** 毛玻璃背板开关（上游 frost_blur；霜链本体在 native gl_render，生产页此前无入口） */
const KEY_FROST_BLUR: string = 'frost_blur';
/** 监看参数（斑马阈值/密度、峰值强度/颜色）：上游四个可调项在本侧此前硬编码 */
const KEY_ZEBRA_THRESHOLD_PCT: string = 'zebra_threshold_pct';
const KEY_ZEBRA_DENSITY: string = 'zebra_density';
const KEY_PEAKING_STRENGTH_PCT: string = 'peaking_strength_pct';
const KEY_PEAKING_COLOR: string = 'peaking_color';
/** 预览是否优先采用 XComponent SURFACE 硬件直出（默认开；分屏/运行期降级自动回退 TEXTURE） */
const KEY_SURFACE_VIEW_DIRECT: string = 'surface_view_direct';

/** 整数域钳制（监看四参数；坏值不让设置页崩，界面上限即域上限） */
function clampPct(value: number, lo: number, hi: number): number {
  const n: number = Number.isFinite(value) ? Math.round(value) : lo;
  return n < lo ? lo : (n > hi ? hi : n);
}
// ---- 迁移读的旧键名（只在 load 回退路径出现；save 不再写它们）----
const LEGACY_KEY_SIZE_W: string = 'sizeW';
const LEGACY_KEY_SIZE_H: string = 'sizeH';
const LEGACY_KEY_FPS: string = 'fps';
const LEGACY_KEY_BITRATE: string = 'bitrate';

export class CameraSettings {
  sizeW: number = 1920;
  sizeH: number = 1080;
  fps: number = 30;
  /** 0 = 自动（BitratePolicy.resolve） */
  bitrate: number = 0;
  /** 1=MEND / 2=DROP（仅 24/25fps 生效） */
  arcMode: number = 1;
  /**
   * 补弧合并差分死区 D（0..32，默认 12；仅 MEND 生效）。存储键与 ParamsPersist 的
   * `default_arc_merge_deadband` 同键——单一盘上真源，取景页 onPageShow 回读后发布到总线。
   */
  arcMergeDeadband: number = ArcMergeDeadband.DEFAULT;
  grid: boolean = true;
  /** 0直通/1曲线/2斑马/3峰值 */
  effect: number = 0;
  /** 关掉刻度吸附（改连续值）的滑杆集合编码串；空串 = 全部吸附 */
  sliderContinuous: string = '';
  /** 取景辅助：显示水平仪与俯仰仪（上游 level_enabled，默认开） */
  levelEnabled: boolean = true;
  /** 水平仪/俯仰仪过 0° 时震动（上游 level_buzz_enabled，默认开） */
  levelBuzz: boolean = true;
  /** 默认取景参考线位掩码（上游 default_ref_lines，11 档位或；0 = 不开任何参考线） */
  refLines: number = 0;
  /** 取景读数条位掩码（上游 hud_items；默认上屏四档，0 = 读数条整条不渲染） */
  hudItems: number = HudItems.DEFAULT_MASK;
  /**
   * 控件胶囊显隐掩码（上游 hud_pills；默认 = 全开 − TONE − ECHO）。读侧经
   * CamPills.migrateMask 把老版本缺的新位补上（纯读不写回，下一次 save 落盘新掩码与版本号）。
   */
  hudPills: number = CamPills.DEFAULT_MASK;
  /** 掩码对应的清单版本（读时迁移到 CamPills.MASK_SCHEMA） */
  hudPillsSchema: number = 0;
  /** 「启动后自动亮屏」延迟秒（0=关闭；冷启首次进取景页延迟后 7s 渐变到满亮度） */
  cameraBrightenDelaySec: number = 1;
  /** 「起播渐亮」时长十分之一秒（0=关闭；单播放页首次起播从当前亮度渐到满） */
  playerBrightenRampTenths: number = 10;
  /** 动效档（MotionMode 名串：PLAIN/FLUENT/LIQUID；坏串回 FLUENT） */
  motionMode: string = 'FLUENT';
  /** 录制音轨麦克风开关（默认开 = 录环境下声；关 = 纯视频） */
  recordAudioEnabled: boolean = true;
  /**
   * HUD 位置表原文（上游 hud_layout，`HudLayoutTable.encode` 的 v2 串；空串 = 默认表）。
   * 本侧 J3b 只消费 READOUT 容器的条目顺序；容器位置/格子留给后续（编辑器本体见
   * pages/HudEditor.ets，编解码单一真源在 core/HudLayout.ets）。
   */
  hudLayout: string = '';
  /**
   * 界面方向（上游 ui_orientation）。**默认偏离登记**：上游出厂 landscape（横屏优先），
   * 本侧 portrait（竖屏固定）——鸿蒙 HUD 是 T31 竖屏取证设计（core/UIOrientation.ets 头注）。
   */
  uiOrientation: UIOrientation = UIOrientations.DEFAULT;
  /** 对比页编排节拍（上游 compare_tick_ms；缺键 200，钳 100..1000） */
  compareTickMs: number = UserSettings.COMPARE_TICK_DEFAULT_MS;
  /** 取景文本缩放（上游 text_scale_camera；%，默认 100） */
  textScaleCameraPct: number = UserSettings.TEXT_SCALE_DEFAULT_PCT;
  /** 诊断总开关（上游 diag_enabled；默认关——隐私承诺照搬） */
  diagEnabled: boolean = false;
  /** 诊断详细档（上游 diag_verbose；默认关） */
  diagVerbose: boolean = false;
  /** RGB 曲线栈持久串（CurveStack.encode 格式 `x:y,…;×4`；空串 = 恒等。CURVE 批，上游 curve_stack） */
  curveStackRaw: string = '';
  /** 用户显式选过镜头（上游 0525fa2 LensPickPreference.isPicked；false = 冷启走能力协商默认） */
  lensUserPicked: boolean = false;
  /** 显式选中的镜头槽位键（LensSlot.key；仅 lensUserPicked=true 时消费） */
  lensKey: string = '';
  /**
   * 画面降噪开关（追赶轮，键 `video_denoise`）：开 = 按负载分档下 setDenoiseLevel(1/2)，
   * 关 = 0。**只有画面降噪**——音频降噪在本平台无对应能力（core/Denoise.ets 头注，T27-3 登记）。
   */
  videoDenoise: boolean = false;
  /** 毛玻璃背板（上屏专属霜链；关 = 直出清晰画面，不进成片） */
  frostBlur: boolean = false;
  /** 斑马阈值（%，60..100；上游默认 80） */
  zebraThresholdPct: number = 80;
  /** 斑马密度档（1..3；上游默认 2） */
  zebraDensity: number = 2;
  /** 峰值强度（%，5..95；上游默认 60） */
  peakingStrengthPct: number = 60;
  /** 峰值颜色（PeakingColor 序号 0..4；上游默认 RED=4） */
  peakingColor: number = 4;
  /** 预览是否优先采用 XComponent SURFACE 硬件直出（默认开；分屏/运行期降级自动回退 TEXTURE） */
  surfaceViewDirect: boolean = true;
}

function asInt(value: number, fallback: number): number {
  return Number.isFinite(value) ? Math.floor(value) : fallback;
}

/** 新键是否在册才算数（迁移读要靠"缺失"区分新键从没写过；类型不符一律当缺失） */
function readIntIfPresent(store: preferences.Preferences, key: string): number | undefined {
  try {
    if (!store.hasSync(key)) {
      return undefined;
    }
    const raw: preferences.ValueType = store.getSync(key, 0);
    return typeof raw === 'number' && Number.isFinite(raw as number) ? raw as number : undefined;
  } catch (e) {
    return undefined;
  }
}

function readStringIfPresent(store: preferences.Preferences, key: string): string | undefined {
  try {
    if (!store.hasSync(key)) {
      return undefined;
    }
    const raw: preferences.ValueType = store.getSync(key, '');
    return typeof raw === 'string' ? raw as string : undefined;
  } catch (e) {
    return undefined;
  }
}

export class SettingsStore {
  static async load(ctx: common.Context): Promise<CameraSettings> {
    const s: CameraSettings = new CameraSettings();
    try {
      const store: preferences.Preferences = await preferences.getPreferences(ctx, PARAMS_STORE_NAME);
      // 迁移读：新键（上游名）优先，缺失才回退旧键；下一次 save 写新键
      const size: Size = ParamsMigrate.size(
        readStringIfPresent(store, KEY_DEFAULT_SIZE),
        readIntIfPresent(store, LEGACY_KEY_SIZE_W),
        readIntIfPresent(store, LEGACY_KEY_SIZE_H),
        s.sizeW, s.sizeH);
      s.sizeW = size.width;
      s.sizeH = size.height;
      s.fps = ParamsMigrate.int(readIntIfPresent(store, KEY_DEFAULT_FPS),
        readIntIfPresent(store, LEGACY_KEY_FPS), s.fps);
      s.bitrate = ParamsMigrate.int(readIntIfPresent(store, KEY_DEFAULT_BITRATE),
        readIntIfPresent(store, LEGACY_KEY_BITRATE), s.bitrate);
      s.arcMode = asInt(await store.get('arcMode', s.arcMode) as number, s.arcMode);
      s.arcMergeDeadband = ArcMergeDeadband.clamp(
        asInt(await store.get(KEY_DEFAULT_ARC_MERGE_DEADBAND, s.arcMergeDeadband) as number,
          s.arcMergeDeadband));
      const gridRaw: preferences.ValueType = await store.get('grid', s.grid);
      s.grid = typeof gridRaw === 'boolean' ? gridRaw as boolean : s.grid;
      s.effect = asInt(await store.get('effect', s.effect) as number, s.effect);
      // 坏串原样保留，读取口逐次 decode（空/坏 = 空集 = 全部吸附），与上游语义一致
      const sliderRaw: preferences.ValueType = await store.get(KEY_SLIDER_CONTINUOUS, s.sliderContinuous);
      s.sliderContinuous = typeof sliderRaw === 'string' ? sliderRaw as string : '';
      const levelRaw: preferences.ValueType = await store.get(KEY_LEVEL_ENABLED, s.levelEnabled);
      s.levelEnabled = typeof levelRaw === 'boolean' ? levelRaw as boolean : s.levelEnabled;
      const buzzRaw: preferences.ValueType = await store.get(KEY_LEVEL_BUZZ, s.levelBuzz);
      s.levelBuzz = typeof buzzRaw === 'boolean' ? buzzRaw as boolean : s.levelBuzz;
      const refRaw: preferences.ValueType = await store.get(KEY_DEFAULT_REF_LINES, s.refLines);
      s.refLines = typeof refRaw === 'number' && Number.isFinite(refRaw as number)
        ? Math.trunc(refRaw as number) : 0;
      // 坏值（非有限数/负数）收口在 HudItems.maskOrDefault；类型不符（手改 prefs）按缺失回默认
      const hudRaw: preferences.ValueType = await store.get(KEY_HUD_ITEMS, s.hudItems);
      s.hudItems = typeof hudRaw === 'number' ? HudItems.maskOrDefault(hudRaw as number) : s.hudItems;
      // 控件胶囊显隐掩码：坏值回出厂默认；再按清单版本补位（TONE/ECHO 默认关，不在补位表）
      const pillsRaw: preferences.ValueType = await store.get(KEY_HUD_PILLS, s.hudPills);
      const rawMask: number = typeof pillsRaw === 'number' && Number.isFinite(pillsRaw as number) &&
        (pillsRaw as number) >= 0 ? Math.floor(pillsRaw as number) : CamPills.DEFAULT_MASK;
      const schemaRaw: preferences.ValueType = await store.get(KEY_HUD_PILLS_SCHEMA, s.hudPillsSchema);
      const fromSchema: number = typeof schemaRaw === 'number' && Number.isFinite(schemaRaw as number)
        ? Math.trunc(schemaRaw as number) : 0;
      s.hudPills = CamPills.migrateMask(rawMask, fromSchema);
      s.hudPillsSchema = CamPills.MASK_SCHEMA;
      // 亮度两项：读侧钳（坏值/越界回默认，0=关闭是合法档不当坏值兜底）
      const wakeRaw: preferences.ValueType = await store.get(KEY_CAMERA_BRIGHTEN_DELAY_SEC, s.cameraBrightenDelaySec);
      s.cameraBrightenDelaySec =
        BrightnessRampMath.cameraBrightenDelaySec(typeof wakeRaw === 'number' ? wakeRaw as number : undefined);
      const playRaw: preferences.ValueType = await store.get(KEY_PLAYER_BRIGHTEN_RAMP_TENTHS, s.playerBrightenRampTenths);
      s.playerBrightenRampTenths =
        BrightnessRampMath.playerBrightenRampTenths(typeof playRaw === 'number' ? playRaw as number : undefined);
      const raRaw: preferences.ValueType = await store.get(KEY_RECORD_AUDIO, s.recordAudioEnabled);
      s.recordAudioEnabled = typeof raRaw === 'boolean' ? raRaw as boolean : s.recordAudioEnabled;
      const motionRaw: preferences.ValueType = await store.get(KEY_MOTION, s.motionMode);
      const mv: string = typeof motionRaw === 'string' ? motionRaw as string : '';
      s.motionMode = mv === 'PLAIN' || mv === 'FLUENT' || mv === 'LIQUID' ? mv : 'FLUENT';
      // 坏串（类型不符）当缺失 → 默认表；串本身的收口在 HudLayoutTable.decode（坏段丢弃/整表回默认）
      const layoutRaw: preferences.ValueType = await store.get(KEY_HUD_LAYOUT, s.hudLayout);
      s.hudLayout = typeof layoutRaw === 'string' ? layoutRaw as string : '';
      // 坏串由 UIOrientations.fromPersistValue 收口（大小写不敏感回默认）
      const oriRaw: preferences.ValueType = await store.get(KEY_UI_ORIENTATION,
        UIOrientations.persistValue(s.uiOrientation));
      s.uiOrientation = typeof oriRaw === 'string'
        ? UIOrientations.fromPersistValue(oriRaw as string) : s.uiOrientation;
      const tickRaw: preferences.ValueType = await store.get(KEY_COMPARE_TICK_MS, s.compareTickMs);
      s.compareTickMs = typeof tickRaw === 'number'
        ? UserSettings.compareTickMsOf(tickRaw as number) : s.compareTickMs;
      const tsRaw: preferences.ValueType = await store.get(KEY_TEXT_SCALE_CAMERA, s.textScaleCameraPct);
      s.textScaleCameraPct = typeof tsRaw === 'number'
        ? UserSettings.textScalePctOf(tsRaw as number) : s.textScaleCameraPct;
      const deRaw: preferences.ValueType = await store.get(KEY_DIAG_ENABLED, s.diagEnabled);
      s.diagEnabled = typeof deRaw === 'boolean' ? deRaw as boolean : s.diagEnabled;
      const dvRaw: preferences.ValueType = await store.get(KEY_DIAG_VERBOSE, s.diagVerbose);
      s.diagVerbose = typeof dvRaw === 'boolean' ? dvRaw as boolean : s.diagVerbose;
      const csRaw: preferences.ValueType = await store.get(KEY_CURVE_STACK, s.curveStackRaw);
      s.curveStackRaw = typeof csRaw === 'string' ? csRaw as string : s.curveStackRaw;
      const lpRaw: preferences.ValueType = await store.get(KEY_LENS_USER_PICKED, s.lensUserPicked);
      s.lensUserPicked = typeof lpRaw === 'boolean' ? lpRaw as boolean : s.lensUserPicked;
      const lkRaw: preferences.ValueType = await store.get(KEY_LENS_KEY, s.lensKey);
      s.lensKey = typeof lkRaw === 'string' ? lkRaw as string : s.lensKey;
      const vdRaw: preferences.ValueType = await store.get(KEY_VIDEO_DENOISE, s.videoDenoise);
      s.videoDenoise = typeof vdRaw === 'boolean' ? vdRaw as boolean : s.videoDenoise;
      const fbRaw: preferences.ValueType = await store.get(KEY_FROST_BLUR, s.frostBlur);
      s.frostBlur = typeof fbRaw === 'boolean' ? fbRaw as boolean : s.frostBlur;
      const ztRaw: preferences.ValueType = await store.get(KEY_ZEBRA_THRESHOLD_PCT, s.zebraThresholdPct);
      s.zebraThresholdPct = typeof ztRaw === 'number' ? clampPct(ztRaw as number, 60, 100) : s.zebraThresholdPct;
      const zdRaw: preferences.ValueType = await store.get(KEY_ZEBRA_DENSITY, s.zebraDensity);
      s.zebraDensity = typeof zdRaw === 'number' ? clampPct(zdRaw as number, 1, 3) : s.zebraDensity;
      const psRaw: preferences.ValueType = await store.get(KEY_PEAKING_STRENGTH_PCT, s.peakingStrengthPct);
      s.peakingStrengthPct = typeof psRaw === 'number' ? clampPct(psRaw as number, 5, 95) : s.peakingStrengthPct;
      const pcRaw: preferences.ValueType = await store.get(KEY_PEAKING_COLOR, s.peakingColor);
      s.peakingColor = typeof pcRaw === 'number' ? clampPct(pcRaw as number, 0, 4) : s.peakingColor;
      const svdRaw: preferences.ValueType = await store.get(KEY_SURFACE_VIEW_DIRECT, s.surfaceViewDirect);
      s.surfaceViewDirect = typeof svdRaw === 'boolean' ? svdRaw as boolean : s.surfaceViewDirect;
    } catch (e) {
      Diag.w(TAG, `load settings failed, use defaults: ${e}`);
      return new CameraSettings();
    }
    const sizeOk: boolean = (s.sizeW === 1920 && s.sizeH === 1080) ||
      (s.sizeW === 3840 && s.sizeH === 2160);
    if (!sizeOk) {
      s.sizeW = 1920;
      s.sizeH = 1080;
    }
    const bitrateOk: boolean = s.bitrate === 0 || s.bitrate === 5_000_000 || s.bitrate === 10_000_000 ||
      s.bitrate === 20_000_000 || s.bitrate === 35_000_000 || s.bitrate === 50_000_000;
    if (!bitrateOk) {
      s.bitrate = 0;
    }
    // 帧率档位与 WotaTiers.FPS（24/25/30/50/60/120/240）同源：高帧率档也是合法持久值，
    // 旧实现只放行 24/25/30，会把用户选过的高帧率静默洗回 30
    if (WotaTiers.FPS.indexOf(s.fps) < 0) {
      s.fps = 30;
    }
    if (s.arcMode !== 1 && s.arcMode !== 2) {
      s.arcMode = 1;
    }
    if (s.effect < 0 || s.effect > 3) {
      s.effect = 0;
    }
    return s;
  }

  /**
   * 保存串行化（2026-11-28）：快速拖动滑杆/连点 HUD 时多个 save 会交错写同一组键，
   * 最终盘上是不同快照的混合值；入队时先快照，await 期间用户继续改 s 也不会写撕裂状态。
   * 链本身始终保持 resolved（单次失败不阻断后续保存）。
   */
  private static saveChain: Promise<boolean> = Promise.resolve(true);

  static save(ctx: common.Context, s: CameraSettings): Promise<boolean> {
    const snap: CameraSettings = SettingsStore.snapshotSettings(s);
    const run: Promise<boolean> = SettingsStore.saveChain.then((): Promise<boolean> => {
      return SettingsStore.write(ctx, snap);
    });
    SettingsStore.saveChain = run.then((): boolean => true, (): boolean => false);
    return run;
  }

  /** 全字段深拷贝（CameraSettings 目前全为标量/枚举，不共享引用）。 */
  private static snapshotSettings(s: CameraSettings): CameraSettings {
    const c: CameraSettings = new CameraSettings();
    c.sizeW = s.sizeW;
    c.sizeH = s.sizeH;
    c.fps = s.fps;
    c.bitrate = s.bitrate;
    c.arcMode = s.arcMode;
    c.arcMergeDeadband = s.arcMergeDeadband;
    c.grid = s.grid;
    c.effect = s.effect;
    c.sliderContinuous = s.sliderContinuous;
    c.levelEnabled = s.levelEnabled;
    c.levelBuzz = s.levelBuzz;
    c.refLines = s.refLines;
    c.hudItems = s.hudItems;
    c.hudPills = s.hudPills;
    c.hudPillsSchema = s.hudPillsSchema;
    c.cameraBrightenDelaySec = s.cameraBrightenDelaySec;
    c.playerBrightenRampTenths = s.playerBrightenRampTenths;
    c.motionMode = s.motionMode;
    c.recordAudioEnabled = s.recordAudioEnabled;
    c.hudLayout = s.hudLayout;
    c.uiOrientation = s.uiOrientation;
    c.compareTickMs = s.compareTickMs;
    c.textScaleCameraPct = s.textScaleCameraPct;
    c.diagEnabled = s.diagEnabled;
    c.diagVerbose = s.diagVerbose;
    c.curveStackRaw = s.curveStackRaw;
    c.lensUserPicked = s.lensUserPicked;
    c.lensKey = s.lensKey;
    c.videoDenoise = s.videoDenoise;
    c.frostBlur = s.frostBlur;
    c.zebraThresholdPct = s.zebraThresholdPct;
    c.zebraDensity = s.zebraDensity;
    c.peakingStrengthPct = s.peakingStrengthPct;
    c.peakingColor = s.peakingColor;
    c.surfaceViewDirect = s.surfaceViewDirect;
    return c;
  }

  private static async write(ctx: common.Context, s: CameraSettings): Promise<boolean> {
    try {
      const store: preferences.Preferences = await preferences.getPreferences(ctx, PARAMS_STORE_NAME);
      // 白名单重叠字段只写上游键名（旧键 sizeW/sizeH/fps/bitrate 不再更新，保留在盘上无害）
      await store.put(KEY_DEFAULT_FPS, s.fps);
      await store.put(KEY_DEFAULT_BITRATE, s.bitrate);
      await store.put(KEY_DEFAULT_SIZE, formatSize(new Size(s.sizeW, s.sizeH)));
      // 非白名单键原地保留（arcMode/grid 是登记的本侧行为偏离，不折进 24 键）
      await store.put('arcMode', s.arcMode);
      await store.put(KEY_DEFAULT_ARC_MERGE_DEADBAND,
        Math.trunc(ArcMergeDeadband.clamp(s.arcMergeDeadband)));
      await store.put('grid', s.grid);
      await store.put('effect', s.effect);
      await store.put(KEY_SLIDER_CONTINUOUS, s.sliderContinuous);
      await store.put(KEY_LEVEL_ENABLED, s.levelEnabled);
      await store.put(KEY_LEVEL_BUZZ, s.levelBuzz);
      await store.put(KEY_DEFAULT_REF_LINES, s.refLines);
      await store.put(KEY_HUD_ITEMS, s.hudItems);
      await store.put(KEY_HUD_PILLS, s.hudPills);
      await store.put(KEY_HUD_PILLS_SCHEMA, s.hudPillsSchema);
      await store.put(KEY_CAMERA_BRIGHTEN_DELAY_SEC, s.cameraBrightenDelaySec);
      await store.put(KEY_PLAYER_BRIGHTEN_RAMP_TENTHS, s.playerBrightenRampTenths);
      await store.put(KEY_MOTION, s.motionMode);
      await store.put(KEY_RECORD_AUDIO, s.recordAudioEnabled);
      await store.put(KEY_HUD_LAYOUT, s.hudLayout);
      await store.put(KEY_UI_ORIENTATION, UIOrientations.persistValue(s.uiOrientation));
      await store.put(KEY_COMPARE_TICK_MS, s.compareTickMs);
      await store.put(KEY_TEXT_SCALE_CAMERA, s.textScaleCameraPct);
      await store.put(KEY_CURVE_STACK, s.curveStackRaw);
      await store.put(KEY_DIAG_ENABLED, s.diagEnabled);
      await store.put(KEY_DIAG_VERBOSE, s.diagVerbose);
      await store.put(KEY_LENS_USER_PICKED, s.lensUserPicked);
      await store.put(KEY_LENS_KEY, s.lensKey);
      await store.put(KEY_VIDEO_DENOISE, s.videoDenoise);
      await store.put(KEY_FROST_BLUR, s.frostBlur);
      await store.put(KEY_ZEBRA_THRESHOLD_PCT, s.zebraThresholdPct);
      await store.put(KEY_ZEBRA_DENSITY, s.zebraDensity);
      await store.put(KEY_PEAKING_STRENGTH_PCT, s.peakingStrengthPct);
      await store.put(KEY_PEAKING_COLOR, s.peakingColor);
      await store.put(KEY_SURFACE_VIEW_DIRECT, s.surfaceViewDirect);
      await store.flush();
      return true;
    } catch (e) {
      Diag.w(TAG, `save settings failed: ${e}`);
      return false;
    }
  }

  /**
   * 冷启同步读界面方向（EntryAbility 在 loadContent 前落窗口方向；走 getPreferencesSync，
   * 与 sliderContinuousKeys 同款）。坏串/缺键回默认（竖屏固定）。
   */
  /** 冷启同步读编排节拍（Compare 页 aboutToAppear 用） */
  static compareTickMsSync(ctx: common.Context): number {
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      const raw: preferences.ValueType = store.getSync(KEY_COMPARE_TICK_MS, UserSettings.COMPARE_TICK_DEFAULT_MS);
      return typeof raw === 'number'
        ? UserSettings.compareTickMsOf(raw as number) : UserSettings.COMPARE_TICK_DEFAULT_MS;
    } catch (e) {
      Diag.w(TAG, `read compare_tick_ms failed, use default: ${e}`);
      return UserSettings.COMPARE_TICK_DEFAULT_MS;
    }
  }

  /** 冷启同步读取景文本缩放（Camera 页 hudFontScale 用） */
  static textScaleCameraSync(ctx: common.Context): number {
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      const raw: preferences.ValueType = store.getSync(KEY_TEXT_SCALE_CAMERA, UserSettings.TEXT_SCALE_DEFAULT_PCT);
      return typeof raw === 'number'
        ? UserSettings.textScalePctOf(raw as number) : UserSettings.TEXT_SCALE_DEFAULT_PCT;
    } catch (e) {
      Diag.w(TAG, `read text_scale_camera failed, use default: ${e}`);
      return UserSettings.TEXT_SCALE_DEFAULT_PCT;
    }
  }

  /** 冷启同步读诊断两开关（Index 页 install 用） */
  static diagPersistSync(ctx: common.Context): boolean[] {
    const out: boolean[] = [false, false];
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      const en: preferences.ValueType = store.getSync(KEY_DIAG_ENABLED, false);
      const ve: preferences.ValueType = store.getSync(KEY_DIAG_VERBOSE, false);
      out[0] = typeof en === 'boolean' ? en as boolean : false;
      out[1] = typeof ve === 'boolean' ? ve as boolean : false;
    } catch (e) {
      Diag.w(TAG, `read diag persist failed, use default: ${e}`);
    }
    return out;
  }

  /** 诊断两开关持久化（Index 页开关按钮用；与 load/save 同 store 同键） */
  static persistDiagFlags(ctx: common.Context, enabled: boolean, verbose: boolean): void {
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      store.putSync(KEY_DIAG_ENABLED, enabled);
      store.putSync(KEY_DIAG_VERBOSE, verbose);
      store.flushSync();
    } catch (e) {
      Diag.w(TAG, `persist diag flags failed: ${e}`);
    }
  }

  static uiOrientationSync(ctx: common.Context): UIOrientation {
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      const raw: preferences.ValueType = store.getSync(KEY_UI_ORIENTATION, '');
      return typeof raw === 'string'
        ? UIOrientations.fromPersistValue(raw as string) : UIOrientations.DEFAULT;
    } catch (e) {
      Diag.w(TAG, `read ui_orientation failed, use default: ${e}`);
      return UIOrientations.DEFAULT;
    }
  }

  /**
   * 关掉刻度吸附（改连续值）的滑杆集合：弹窗打开时（PillSlider aboutToAppear）同步读，
   * 缺键/坏读 = 空集 = 全部吸附（现行为）。弹窗每次打开重建组件 = 重读，设置页改动
   * 下一次开窗即生效，不需要通知机制（上游 rememberSliderContinuous 同款语义）。
   */
  static sliderContinuousKeys(ctx: common.Context): Set<SliderKey> {
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      return decodeContinuousSliders(store.getSync(KEY_SLIDER_CONTINUOUS, '') as string);
    } catch (e) {
      Diag.w(TAG, `read slider_continuous failed, all snapped: ${e}`);
      return new Set<SliderKey>();
    }
  }
}

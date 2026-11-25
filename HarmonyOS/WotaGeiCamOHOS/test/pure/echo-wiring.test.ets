/**
 * 残影（Echo）三路接线守卫（2026-11-23）。
 *
 * 预览链事实（上游 EchoChain.kt / Shaders.kt）：
 * - 累积趟每帧一次，`acc[1-idx] ← f(OES 帧, k·acc[idx])`，写读不同体（乒乓）；
 * - **两个 UV**：uFrame 乘 uTexMatrix 采相机帧，uEchoPrev 用恒等 vUvEcho 采历史
 *   （r44 真机缺陷：prev 也乘矩阵 ⇒ 拖影转置/对称）；
 * - 主 pass 的 echo 段只在槽键 echo=1 时注入（关着时源码逐字不变 = 零代价）；
 * - 失败语义：连续 8 帧报错/FBO 不完整 ⇒ 停用并绑 1×1 黑（KB: max(c,0)=c；TRAIL: c+0=c）。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/HudSpec.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function codeOnly(src: string): string {
  return src.replace(/\/\*[\s\S]*?\*\//g, ' ').replace(/^[ \t]*\/\/.*$/gm, ' ');
}

function sourceText(rel: string): string {
  return codeOnly(readFileSync(resolve(srcRoot(), rel), 'utf8'));
}

test('Echo累积趟_双UV口径_prev恒等采样', () => {
  const sh: string = sourceText('entry/src/main/cpp/shaders.h');
  assertTrue(sh.indexOf('WOTA_ECHO_ACCUM_VS') >= 0, '累积趟专用 VS 在册');
  assertTrue(sh.indexOf('vUvEcho = aTexCoord;') >= 0, 'vUvEcho 必须恒等（不乘矩阵）');
  assertTrue(sh.indexOf('vec3 prev = texture2D(uEchoPrev, vUvEcho).rgb * uEchoDecay;') >= 0,
    'prev 只能按恒等 UV 采样（乘矩阵 = 拖影转置，r44 实证）');
  assertTrue(sh.indexOf('vec3 c = texture2D(uFrame, vUv).rgb;') >= 0, '相机帧按矩阵 UV 采样');
  assertTrue(sh.indexOf('max(c, prev)') >= 0, 'KB = max（静态背景不动）');
  assertTrue(sh.indexOf('c * t + prev') >= 0, 'TRAIL = 高光门 × cur + prev');
  assertTrue(sh.indexOf('uEchoMask') >= 0 && sh.indexOf('uEchoTol') >= 0, '择/除色度门在册');
});

test('Echo主pass_关着零代价_开着才注入', () => {
  const sh: string = sourceText('entry/src/main/cpp/shaders.h');
  assertTrue(sh.indexOf('WOTA_ECHO_DECL') >= 0, '注入段在册');
  assertTrue(sh.indexOf('applyEcho(applyGlow(') >= 0, '注入点 = Glow 外层（拖影作用于已发光画面）');
  assertTrue(sh.indexOf('if (echoOn) {\n        src += WOTA_ECHO_DECL;') >= 0,
    'echo 段只能条件注入（关着源码逐字不变）');
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  assertTrue(cpp.indexOf('const bool wantEcho = g_echoParams.enabled && !g_echoVariantFailed;') >= 0,
    '槽键读总开关');
  assertTrue(cpp.indexOf('wantDenoise == g_slotDenoise && wantEcho == g_slotEcho') >= 0,
    '上屏槽键含 echo 维（换开关 = 换 program）');
  assertTrue(cpp.indexOf('wantDenoise == g_encSlotDenoise && wantEcho == g_encSlotEcho') >= 0,
    '编码槽键含 echo 维（成片同源）');
  assertTrue(cpp.indexOf('if (target == kEffectNone && !wantCurve && wantDenoise == WOTA_DENOISE_OFF && !wantEcho)') >= 0,
    '全关时走常驻直通（零代价）');
  assertTrue(cpp.indexOf('const bool wantEcho = g_echoParams.enabled && !g_echoVariantFailed;') >= 0 &&
    cpp.indexOf('g_echoVariantFailed = true;') >= 0,
    '变体编译失败后本会话不再逐帧重编（显式 OFF→ON 才重试）');
});

test('Echo链_每帧一次_乒乓_失败绑黑', () => {
  const cpp: string = sourceText('entry/src/main/cpp/gl_render.cpp');
  const render: number = cpp.indexOf('void WotaGlRender(');
  assertTrue(render >= 0 && cpp.substring(render, render + 4000).indexOf('TickEcho();') >= 0,
    '渲染循环每帧调用一次 TickEcho（不放进 DrawScene：一帧多次）');
  assertTrue(cpp.indexOf('if (newFrameConsumed) {\n        TickEcho();') >= 0,
    '只在新相机帧上累积（同帧重跑会把拖影多叠一层）');
  assertTrue(cpp.indexOf('glBindFramebuffer(GL_FRAMEBUFFER, g_echoAccFbo[1 - g_echoAccIdx])') >= 0,
    '写读不同体（乒乓）');
  assertTrue(cpp.indexOf('g_echoAccIdx = 1 - g_echoAccIdx;') >= 0, '绘制成功才交换');
  assertTrue(cpp.indexOf('kEchoMaxErrorStreak') >= 0 && cpp.indexOf('EchoFailChain') >= 0,
    '连续报错停用整链');
  assertTrue(cpp.indexOf('g_echoParams.enabled && g_echoFrameTex != 0)') >= 0 &&
    cpp.indexOf('? g_echoFrameTex : g_glowBlackTex') >= 0,
    '未就绪绑 1×1 黑纹理（两模式恒等）');
  assertTrue(cpp.indexOf('ResetEchoTargets();') >= 0 &&
    cpp.indexOf('if (g_geomKey != g_echoGeomKey)') >= 0,
    '方向变化清面（旧朝向残影不许拖进新画面）');
  assertTrue(cpp.indexOf('const int modeKey = g_echoParams.mode * 16 + g_echoParams.trailColorMode;') >= 0,
    '模式/染色档变化清面；倍数变化不清（自然衰减）');
});

test('Echo参数接线_NAPI与页面下发', () => {
  const dts: string = sourceText('entry/src/main/cpp/types/libentry/index.d.ts');
  assertTrue(dts.indexOf('export const setEchoParams:') >= 0, 'NAPI 声明在册');
  const bridge: string = sourceText('entry/src/main/ets/camera/GlLibBridge.ets');
  assertTrue(bridge.indexOf('glLib.setEchoParams(') >= 0, 'ArkTS 桥接线');
  const cam: string = sourceText('entry/src/main/ets/pages/Camera.ets');
  assertTrue(cam.indexOf('this.applyEchoParams(this.echoParams);') >= 0, '起镜/回页下发');
  assertTrue(cam.indexOf('lib.setEchoParams(s.enabled ? 1 : 0, s.mode, s.multiplier, s.threshold, s.gain,') >= 0,
    '八参顺序与 native 一致');
  // 2026-11-25 五容器对齐：残影不再挂在旧竖横屏固定布局上，而是 CamPill.ECHO 的条目
  // （默认落底栏伴随带：HudLayout.defaultOrderOf(BOTTOM) = ECHO → DENOISE → LENS）
  assertTrue(cam.indexOf("return new HudChipModel(id, '残影', '', this.echoParams.enabled, started);") >= 0,
    '残影条目模型在册（值/选中态随 echoParams）');
  assertTrue(cam.indexOf('CamPill.ECHO') >= 0 &&
    cam.indexOf("this.getUIContext().getComponentUtils().getRectangleById(this.pillIdOf(CamPill.ECHO))") >= 0,
    '残影面板锚点与条目 id 同源（P16）');
  assertTrue(cam.indexOf('if (pill === CamPill.ECHO) {') >= 0, '点按分发到残影面板');
  assertTrue(cam.indexOf('EchoStore.save(ctx, p);') >= 0, '面板提交即落盘');
  const store: string = sourceText('entry/src/main/ets/ui/EchoStore.ets');
  assertTrue(store.indexOf("'echo_params'") >= 0, '持久键与上游 KEY_ECHO 逐字一致');
});

test('Echo导出路_解析/累积/合成/NAPI串', () => {
  const cpp: string = sourceText('entry/src/main/cpp/scene_exporter.cpp');
  assertTrue(cpp.indexOf('SceneEcho ParseEchoSpec(') >= 0, '导出侧单串解析在册');
  assertTrue(cpp.indexOf('void ApplyEchoFrame(') >= 0, '逐帧累积+合成在册');
  assertTrue(cpp.indexOf('if (applyEcho) {\n                    echoOrigin = rgb;') >= 0,
    '累积输入必须是解码原帧（降噪/光晕之前留底）');
  assertTrue(cpp.indexOf('ApplyEchoFrame(echoOrigin, rgb, echoAcc, echo);') >= 0,
    '合成发生在降噪/光晕之后（echo 包在 Glow 外层）');
  assertTrue(cpp.indexOf('if (!applyGlow && !job.denoiseOn && !applyEcho)') >= 0,
    'no-effect 判据含残影');
  const napi: string = sourceText('entry/src/main/cpp/napi_init.cpp');
  assertTrue(napi.indexOf('char echoBuf[512]') >= 0 && napi.indexOf('argv[7]') >= 0,
    'NAPI 第 8 参 = echoSpec');
  const clip: string = sourceText('entry/src/main/ets/player/ClipExporter.ets');
  assertTrue(clip.indexOf('glowSpec, echoSpec, denoiseOn ? 1 : 0') >= 0, '导出调用串参数');
  const player: string = sourceText('entry/src/main/ets/pages/Player.ets');
  assertTrue(player.indexOf('const echoSpec: string = encodeEcho(') >= 0, '播放器编码残影串');
  assertTrue(player.indexOf("Text('残影')") >= 0, '导出面板残影开关在册');
  assertTrue(player.indexOf('sceneExportEffectsOf(glow, this.exportDenoiseOn, echo)') >= 0,
    '特效集含残影');
});

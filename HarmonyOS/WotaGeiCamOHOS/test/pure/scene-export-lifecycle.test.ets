/**
 * 后渲染导出生命周期守卫（r20 审查修复）：
 * - ArkTS 取消必须覆盖 clip/scene 两套独立 native 单例；
 * - 超时挂起的 fd 必须记住来源，回收时查询同一套状态机；
 * - native 所有句柄走 RAII，正常终态发布前完成释放，失败早退也不能漏。
 */
import { existsSync, readFileSync } from 'node:fs';
import { resolve } from 'node:path';

function srcRoot(): string {
  let dir: string = __dirname;
  for (let i: number = 0; i < 6; i++) {
    if (existsSync(resolve(dir, 'entry/src/main/ets/ui/HudSpec.ets'))) {
      return dir;
    }
    dir = resolve(dir, '..');
  }
  throw new Error('source root not found from ' + __dirname);
}

function sourceText(rel: string): string {
  return readFileSync(resolve(srcRoot(), rel), 'utf8');
}

test('取消出口同时覆盖clip与scene_不拿UI模式猜native单例', () => {
  const src: string = sourceText('entry/src/main/ets/player/ClipExporter.ets');
  const start: number = src.indexOf('static cancel(): void');
  const end: number = src.indexOf('private static parkPendingFds', start);
  assertTrue(start >= 0 && end > start, 'cancel 与 park 必须可定位');
  const body: string = src.substring(start, end);
  assertTrue(body.indexOf('lib.cancelClipExport()') >= 0, '无损剪辑取消口');
  assertTrue(body.indexOf('lib.cancelSceneExport()') >= 0, '后渲染取消口（r20 曾漏掉）');
});

test('挂起fd记录scene身份_回收查询同一套native状态', () => {
  const src: string = sourceText('entry/src/main/ets/player/ClipExporter.ets');
  assertTrue(src.indexOf('pendingFds.push(new PendingFd(inFd, outFd, path, Date.now(), scene))') >= 0,
    '挂起记录必须携带模式');
  assertTrue(src.indexOf('parkPendingFds(outFd, inFd, outPath, false)') >= 0,
    'clip 超时挂起必须标 false');
  assertTrue(src.indexOf('parkPendingFds(outFd, inFd, outPath, true)') >= 0,
    'scene 超时挂起必须标 true');
  assertTrue(src.indexOf('p.scene ? lib.getSceneExportStatus() : lib.getClipExportStatus()') >= 0,
    'reap 不得再用 clip=idle 误判 scene 已退场');
});

test('scene_native六类句柄全走RAII_终态发布前释放且demuxer先于source', () => {
  const cpp: string = sourceText('entry/src/main/cpp/scene_exporter.cpp');
  for (const token of [
    'NativeHandle<OH_AVSource> sourceGuard',
    'NativeHandle<OH_AVDemuxer> demuxerGuard',
    'NativeHandle<OH_AVCodec> decoderGuard',
    'NativeHandle<OH_AVCodec> encoderGuard',
    'NativeHandle<OH_AVMuxer> muxerGuard',
    'NativeHandle<OH_AVBuffer> videoBufGuard',
    'NativeHandle<OH_AVBuffer> audioBufGuard'
  ]) {
    assertTrue(cpp.indexOf(token) >= 0, `${token} 必须在 RunJob 持有资源`);
  }
  assertEq(-1, cpp.indexOf('OH_AVSource_Destroy(source);'),
    '早退路径不得再绕过 sourceGuard 手工释放');
  const publish: number = cpp.lastIndexOf('impl.running.store(false);');
  assertTrue(publish > 0, '终态发布点可定位');
  for (const token of ['muxerGuard.reset();', 'encoderGuard.reset();', 'decoderGuard.reset();',
    'demuxerGuard.reset();', 'sourceGuard.reset();']) {
    const at: number = cpp.indexOf(token);
    assertTrue(at >= 0 && at < publish, `${token} 必须先于终态发布`);
  }
  assertTrue(cpp.indexOf('demuxerGuard.reset();') < cpp.indexOf('sourceGuard.reset();'),
    'demuxer 持有 source 语义，必须先销毁 demuxer');
});

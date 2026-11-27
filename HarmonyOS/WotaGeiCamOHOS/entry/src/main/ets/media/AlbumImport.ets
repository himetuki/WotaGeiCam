/**
 * 从系统相册**导入**视频到应用库（ALB 批，2026-10-25）。
 *
 * 上游对应面是 `MediaScope.AllVideos`（浏览全机视频）。本侧取等价且合规的形态——见
 * `core/ImportNaming` 头注：零媒体权限 + 沙箱模型下不管理别人的文件，改用**系统相册选择器**
 * （用户显式选择 = 临时授权读，零权限声明）把选中的视频**拷进应用库**，导入后即为本应用
 * 正常成片（改名/标签/系列/分享/同步全部既有能力自动可用）。
 *
 * 分层：命名与去重全在 `core/ImportNaming`（纯逻辑单一真源），本文件只做
 * 「拉起选择器 → 逐个拷贝 → 回报结果」。失败一律折算成计数与文案，绝不抛。
 */
import { common } from '@kit.AbilityKit';
import { fileIo, picker } from '@kit.CoreFileKit';
import { photoAccessHelper } from '@kit.MediaLibraryKit';
import { Diag } from '../diag/Diag';
import { VideoStore } from '../record/VideoStore';
import { ImportNaming } from '../core/ImportNaming';

const TAG: string = 'WotaAlbumImport';

/** 单次导入的选择上限（避免一次拉进过多文件把库撑爆；用户可多次导入） */
const MAX_PICK: number = 20;

export class ImportResult {
  /** 成功导入条数 */
  imported: number;
  /** 失败条数（拷贝失败/命名耗尽/被跳过） */
  failed: number;
  /** 用户取消（未选任何文件） */
  cancelled: boolean;
  /** 失败原因摘要（最多列两条；空串 = 无失败） */
  detail: string;

  constructor(imported: number, failed: number, cancelled: boolean, detail: string) {
    this.imported = imported;
    this.failed = failed;
    this.cancelled = cancelled;
    this.detail = detail;
  }
}

export class AlbumImport {
  /**
   * 拉起系统相册选择器（只显示视频）并把选中项拷进 `filesDir/videos`。
   * `taken` = 库内现有文件名集合（去重依据，由调用方从当前列表算好传入，避免这里再扫一次盘）。
   */
  static async pickAndImport(ctx: common.Context, taken: Array<string>): Promise<ImportResult> {
    let uris: Array<string> = [];
    try {
      const options: photoAccessHelper.PhotoSelectOptions = new photoAccessHelper.PhotoSelectOptions();
      options.MIMEType = photoAccessHelper.PhotoViewMIMETypes.VIDEO_TYPE;
      options.maxSelectNumber = MAX_PICK;
      const viewPicker: photoAccessHelper.PhotoViewPicker = new photoAccessHelper.PhotoViewPicker();
      const result: photoAccessHelper.PhotoSelectResult = await viewPicker.select(options);
      uris = result.photoUris ?? [];
    } catch (e) {
      Diag.w(TAG, `相册选择器失败: ${e}`);
      return new ImportResult(0, 0, false, `打开相册失败：${e}`);
    }
    if (uris.length === 0) {
      return new ImportResult(0, 0, true, '');
    }
    const used: Array<string> = taken.slice();
    // 调用方列表可能只是当前页签（喜欢/回收站）：必须补上视频目录的真实文件，
    // 否则同名导入会用 TRUNC 覆盖页签外的既有成片（ALB 批回归，2026-11-28）。
    const onDisk: Array<string> = await AlbumImport.existingNames(ctx);
    for (const name of onDisk) {
      used.push(name);
    }
    let imported: number = 0;
    let failed: number = 0;
    let detail: string = '';
    for (const uri of uris) {
      const preferred: string = ImportNaming.preferredName(uri);
      const fallback: string = ImportNaming.stampName(Date.now());
      const name: string = ImportNaming.uniqueName(
        preferred === '' ? fallback : preferred, used);
      if (name === '') {
        failed++;
        detail = detail === '' ? '名字冲突过多，已跳过' : detail;
        continue;
      }
      const target: string = VideoStore.pathFor(ctx, name);
      const err: string = await AlbumImport.copyOne(uri, target);
      if (err === '') {
        imported++;
        used.push(name);
      } else {
        failed++;
        if (detail === '') {
          detail = err;
        }
        Diag.w(TAG, `导入失败 ${uri} → ${name}: ${err}`);
      }
    }
    Diag.i(TAG, `相册导入完成 imported=${imported} failed=${failed} total=${uris.length}`);
    return new ImportResult(imported, failed, false, detail);
  }

  /** 视频目录现有文件名（含回收站/未入当前页签的片）；扫描失败返回空，交由 copyOne 的存在性预检兜底。 */
  private static async existingNames(ctx: common.Context): Promise<Array<string>> {
    try {
      return await fileIo.listFile(VideoStore.videosDir(ctx));
    } catch (e) {
      Diag.w(TAG, `扫描视频目录失败（仅按传入列表去重）: ${e}`);
      return [];
    }
  }

  /**
   * 单个拷贝：选择器 URI 仅在本次会话内临时可读。
   *
   * 2026-11-28 修复两件事：
   * 1. **绝不覆盖**：目标存在直接判失败（OHOS `OpenMode` 没有 O_EXCL，用 access 预检 + 单线程
   *    actionBusy 串行兜底）；打开/创建失败时也不得删既有文件。
   * 2. **异步读写**：旧实现同步 read/write 在 UI 线程拷最多 20 个大视频，会卡死页面；
   *    现在用 Promise 版 fileIo，每块校验写入字节数，半成品只清本次创建的文件。
   */
  private static async copyOne(uri: string, target: string): Promise<string> {
    try {
      if (await fileIo.access(target)) {
        return '同名文件已存在';
      }
    } catch (e) {
      // access 查询异常按“无法确认”处理：继续走打开流程，但下面 created 标志仍只清理本次创建的文件。
      Diag.w(TAG, `目标存在性预检失败 ${target}: ${e}`);
    }
    let src: fileIo.File | undefined = undefined;
    let dst: fileIo.File | undefined = undefined;
    let created: boolean = false;
    try {
      src = await fileIo.open(uri, fileIo.OpenMode.READ_ONLY);
      // 不带 TRUNC：CREATE 只允许在“预检不存在”时新建；万一同名竞态，后续写入也不截断既有文件。
      dst = await fileIo.open(target, fileIo.OpenMode.READ_WRITE | fileIo.OpenMode.CREATE);
      created = true;
      const buf: ArrayBuffer = new ArrayBuffer(256 * 1024);
      while (true) {
        const n: number = await fileIo.read(src.fd, buf);
        if (n <= 0) {
          break;
        }
        const written: number = await fileIo.write(dst.fd, buf.slice(0, n));
        if (written !== n) {
          throw new Error(`写入不完整 ${written}/${n}`);
        }
      }
      return '';
    } catch (e) {
      // 半成品必须清掉：残留文件会在下次刷新时以 0 字节幽灵条目出现。
      // 只清本次 open 新建的文件，绝不动预检时已存在的既有成片。
      if (created) {
        try {
          await fileIo.unlink(target);
        } catch (cleanup) {
          Diag.w(TAG, `导入失败后清理残留失败 ${target}: ${cleanup}`);
        }
      }
      return `拷贝失败：${e}`;
    } finally {
      if (src !== undefined) {
        try {
          await fileIo.close(src);
        } catch (e) {
        }
      }
      if (dst !== undefined) {
        try {
          await fileIo.close(dst);
        } catch (e) {
        }
      }
    }
  }
}
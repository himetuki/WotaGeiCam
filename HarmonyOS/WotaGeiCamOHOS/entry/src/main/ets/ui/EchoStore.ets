/**
 * 残影参数持久化（`@kit.ArkData` preferences 平台适配层，与 ui/GlowStore.ets 同构）。
 *
 * 键名与单串编解码全部收在 `core/Echo.ets`（encodeEcho/decodeEcho，纯逻辑、已有全表用例）；
 * 本文件只做同步读/写：缺键/坏串/平台异常一律回 `ECHO_DEFAULT` 的新副本（sanitize 产出），
 * 写失败只 Diag.w，绝不抛——持久化坏了最多丢一次残影偏好，不影响取景与录制。
 *
 * store 名复用 PARAMS_STORE_NAME；键 `echo_params` 与上游 WotaSettings.KEY_ECHO 逐字一致。
 */
import { preferences } from '@kit.ArkData';
import { common } from '@kit.AbilityKit';
import { ECHO_DEFAULT, EchoParams, decodeEcho, encodeEcho } from '../core/Echo';
import { Diag } from '../diag/Diag';
import { PARAMS_STORE_NAME } from './ParamsStore';

const TAG: string = 'WotaEchoStore';
/** 持久键（上游 WotaSettings.KEY_ECHO 逐字一致） */
const KEY_ECHO_PARAMS: string = 'echo_params';

export class EchoStore {
  /** 同步读：缺键/坏串/读失败 → ECHO_DEFAULT（副本，不与 core 常量共享可变状态） */
  static load(ctx: common.Context): EchoParams {
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      const raw: preferences.ValueType = store.getSync(KEY_ECHO_PARAMS, '');
      return decodeEcho(typeof raw === 'string' ? raw as string : '').sanitize();
    } catch (e) {
      Diag.w(TAG, `read echo_params failed, use default: ${e}`);
      return ECHO_DEFAULT.sanitize();
    }
  }

  /** 同步写：编码串进内存后立即 flush（残影调参频率低，不做批写合并） */
  static save(ctx: common.Context, p: EchoParams): void {
    try {
      const store: preferences.Preferences =
        preferences.getPreferencesSync(ctx, { name: PARAMS_STORE_NAME } as preferences.Options);
      store.putSync(KEY_ECHO_PARAMS, encodeEcho(p));
      store.flushSync();
    } catch (e) {
      Diag.w(TAG, `write echo_params failed: ${e}`);
    }
  }
}

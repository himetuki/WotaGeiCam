import { CamPill, CamPills } from '../../entry/src/main/ets/core/Constants';
import {
  HudEntry, HudLayoutTable, HudZone
} from '../../entry/src/main/ets/core/HudLayout';

function ids(entries: Array<HudEntry>): string {
  return entries.map((x: HudEntry): string => x.id).join(',');
}

test('十七颗CamPill位值声明序与P序号逐项对齐', () => {
  // 2026-11-25 对齐安卓：CamPillTest.kt:47-99、HudLayoutCodecTest.kt:110-130
  const expected: Array<CamPill> = [
    CamPill.LEVEL, CamPill.VOLUME, CamPill.BT, CamPill.ZOOM, CamPill.FOCUS, CamPill.STAB,
    CamPill.REFLINE, CamPill.MONITOR, CamPill.CURVE, CamPill.FLASH, CamPill.LENS, CamPill.SIZE,
    CamPill.STORAGE, CamPill.DENOISE, CamPill.GLOW, CamPill.TONE, CamPill.ECHO
  ];
  const bits: Array<number> = [
    1, 2, 4, 8, 16, 32, 64, 128, 256, 512, 1024, 2048, 4096, 8192, 16384, 32768, 65536
  ];
  assertEq(17, CamPills.ALL.length);
  assertEq('LEVEL,VOLUME,BT,ZOOM,FOCUS,STAB,REFLINE,MONITOR,CURVE,FLASH,LENS,SIZE,STORAGE,DENOISE,GLOW,TONE,ECHO',
    CamPills.ALL.map((p: CamPill): string => CamPills.nameOf(p)).join(','));
  assertEq(17, new Set<number>(bits).size);
  for (let i = 0; i < expected.length; i++) {
    assertEq(bits[i], CamPills.bit(expected[i]));
    assertEq(expected[i], CamPills.ALL[i]);
    assertEq('P' + i, HudEntry.ofPill(expected[i]).id);
  }
});

test('出厂掩码只隐藏TONE与ECHO', () => {
  // 2026-11-25 对齐安卓：CamPillTest.kt:16-33
  const hidden: Set<CamPill> = CamPills.hiddenOf(CamPills.DEFAULT_MASK);
  assertEq(2, hidden.size);
  assertTrue(hidden.has(CamPill.TONE));
  assertTrue(hidden.has(CamPill.ECHO));
  assertEq(32767, CamPills.DEFAULT_MASK);
  assertEq(CamPills.maskOf(CamPills.ALL),
    CamPills.DEFAULT_MASK | CamPills.bit(CamPill.TONE) | CamPills.bit(CamPill.ECHO));
});

test('掩码迁移保持幂等且负值与未来版本原样返回', () => {
  // 2026-11-25 对齐安卓：CamPillTest.kt:47-119
  const withoutGlow: number = CamPills.DEFAULT_MASK & ~CamPills.bit(CamPill.GLOW);
  assertEq(16383, withoutGlow);
  assertEq(CamPills.DEFAULT_MASK, CamPills.migrateMask(withoutGlow, 1));
  assertEq(withoutGlow, CamPills.migrateMask(withoutGlow, CamPills.MASK_SCHEMA));
  const once: number = CamPills.migrateMask(withoutGlow, 0);
  assertEq(once, CamPills.migrateMask(once, CamPills.MASK_SCHEMA));
  assertEq(withoutGlow, CamPills.migrateMask(withoutGlow, -1));
  assertEq(withoutGlow, CamPills.migrateMask(withoutGlow, -2147483648));
  assertEq(withoutGlow, CamPills.migrateMask(withoutGlow, 1000000000));
  assertEq(withoutGlow, CamPills.migrateMask(withoutGlow, CamPills.MASK_SCHEMA + 7));
  assertEq(CamPills.DEFAULT_MASK, CamPills.migrateMask(withoutGlow, 1));
  assertEq(4, CamPills.MASK_SCHEMA);
  assertEq(CamPills.bit(CamPill.DENOISE), CamPills.ADDED_IN_SCHEMA.get(1));
  assertEq(CamPills.bit(CamPill.GLOW), CamPills.ADDED_IN_SCHEMA.get(2));
  assertFalse(Array.from(CamPills.ADDED_IN_SCHEMA.values()).indexOf(CamPills.bit(CamPill.TONE)) >= 0);
  assertFalse(Array.from(CamPills.ADDED_IN_SCHEMA.values()).indexOf(CamPills.bit(CamPill.ECHO)) >= 0);
  assertEq(CamPills.bit(CamPill.DENOISE) | CamPills.bit(CamPill.GLOW), CamPills.migrateMask(0, 0));
  assertEq(CamPills.bit(CamPill.GLOW), CamPills.migrateMask(0, 1));
  assertEq(CamPills.DEFAULT_MASK, CamPills.migrateMask(CamPills.DEFAULT_MASK, 2));
  const oldWithTone: number = CamPills.DEFAULT_MASK | CamPills.bit(CamPill.TONE);
  assertEq(oldWithTone, CamPills.migrateMask(oldWithTone, 3));
});

test('五枚容器homeZone与默认顺序逐项对齐', () => {
  // 2026-11-25 对齐安卓：HudLayoutCodecTest.kt:79-106、457-476
  const expected: Map<HudZone, string> = new Map<HudZone, string>([
    [HudZone.TOP, 'P11,P12'],
    [HudZone.LEFT, 'P6,P7,P8,P9,P14,P15'],
    [HudZone.RIGHT, 'P0,P1,P2,P3,P4,P5'],
    [HudZone.READOUT, 'H0,H1,H2,H3,H4,H5,H6'],
    [HudZone.BOTTOM, 'P16,P13,P10']
  ]);
  for (const zone of [HudZone.TOP, HudZone.LEFT, HudZone.RIGHT, HudZone.READOUT, HudZone.BOTTOM]) {
    assertEq(expected.get(zone), ids(HudLayoutTable.defaultOrderOf(zone)));
  }
  const counts: Map<HudZone, number> = new Map<HudZone, number>();
  for (const entry of HudEntry.ALL) {
    const cur: number | undefined = counts.get(entry.homeZone);
    counts.set(entry.homeZone, cur === undefined ? 1 : cur + 1);
  }
  assertEq(2, counts.get(HudZone.TOP));
  assertEq(6, counts.get(HudZone.LEFT));
  assertEq(6, counts.get(HudZone.RIGHT));
  assertEq(7, counts.get(HudZone.READOUT));
  assertEq(3, counts.get(HudZone.BOTTOM));
});

test('P13到P16解析且P17越界拒绝', () => {
  // 2026-11-25 对齐安卓：HudLayoutCodecTest.kt:110-130
  assertEq(CamPill.DENOISE, HudEntry.fromId('P13')?.pill);
  assertEq(CamPill.GLOW, HudEntry.fromId('P14')?.pill);
  assertEq(CamPill.TONE, HudEntry.fromId('P15')?.pill);
  assertEq(CamPill.ECHO, HudEntry.fromId('P16')?.pill);
  assertTrue(HudEntry.fromId('P17') === undefined);
});

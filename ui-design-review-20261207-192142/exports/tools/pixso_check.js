// pixso_check.js — 在 Pixso MCP eval_script 里粘贴执行（O6 校验脚本 · Pixso 端）
// 检查：越界（子节点超出画框）/ 画框之间重叠 / 文本旧值统计
// 结果：{ frames, oobFrames, overlaps, text: { c415, c450, c750, c055 }, oldHits }
const page = pixso.currentPage;
let frames = 0;
const oob = [];
const list = [];
for (const f of page.children) {
  if (f.type !== 'FRAME') continue;
  frames++;
  const fb = f.absoluteBoundingBox;
  list.push({ name: f.name, x: fb.x, y: fb.y, w: fb.width, h: fb.height });
  let hit = false;
  (function walk(n) {
    const b = n.absoluteBoundingBox;
    if (b && (b.x < fb.x - 0.5 || b.y < fb.y - 0.5 || b.x + b.width > fb.x + fb.width + 0.5 || b.y + b.height > fb.y + fb.height + 0.5)) hit = true;
    if ('children' in n) n.children.forEach(walk);
  })(f);
  if (hit) oob.push(f.name);
}
const ov = [];
for (let i = 0; i < list.length; i++) {
  for (let j = i + 1; j < list.length; j++) {
    const a = list[i], b = list[j];
    if (!(a.x + a.w <= b.x || b.x + b.w <= a.x || a.y + a.h <= b.y || b.y + b.h <= a.y)) ov.push(a.name + ' × ' + b.name);
  }
}
const text = { c415: 0, c450: 0, c750: 0, c055: 0 };
const oldHits = [];
for (const f of page.children) {
  if (f.type !== 'FRAME') continue;
  (function walk(n) {
    if (n.type === 'TEXT') {
      const c = n.characters || '';
      text.c415 += (c.match(/415/g) || []).length;
      text.c450 += (c.match(/450/g) || []).length;
      text.c750 += (c.match(/750/g) || []).length;
      text.c055 += (c.match(/0\.55\b/g) || []).length;
      if (c.indexOf('450') >= 0) oldHits.push([f.name.slice(0, 18), c.slice(0, 48)]);
    }
    if ('children' in n) n.children.forEach(walk);
  })(f);
}
return { frames, oobFrames: oob, overlaps: ov, text, oldHits };

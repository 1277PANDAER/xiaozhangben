const E = (...codes) => String.fromCodePoint(...codes);
const PALETTE = ['#4C6FFF', '#10B981', '#F59E0B', '#8B5CF6', '#EC4899', '#06B6D4', '#F97316', '#84CC16'];
const EMOJI_CODES = [0x1F35A, 0x1F4DA, [0x1F6CD, 0xFE0F], 0x1F3AE, 0x1F455, 0x1F68C, 0x1F48A, 0x1F3E0, 0x2615, 0x1F381, 0x1F9E7, 0x1F4B0, 0x1F4C8, [0x2708, 0xFE0F], 0x1F431, 0x1F4E6, 0x1F35C, 0x1F3A7, 0x1F484, 0x26BD];
const EMOJI_SET = EMOJI_CODES.map((c) => Array.isArray(c) ? E(...c) : E(c));
const IC = {
  meal: E(0x1F35A), book: E(0x1F4DA), bag: E(0x1F6CD, 0xFE0F), game: E(0x1F3AE),
  shirt: E(0x1F455), bus: E(0x1F68C), pill: E(0x1F48A), box: E(0x1F4E6), plus: E(0x2795)
};

const state = {
  view: 'home',
  range: 'month',
  customStart: null,
  customEnd: null,
  mode: 'light',
  accent: 'blue',
  openRow: null,
  add: null,
  edit: null,
  cal: null,
  timeWheel: null,
  amountWheel: null,
  catFilter: null,
  catFilterName: '',
  hintShown: false
};

let uid = 1000;

function ts(daysAgo, h, m, s) {
  const d = new Date();
  d.setDate(d.getDate() - daysAgo);
  d.setHours(h, m, s || 0, 0);
  return d.getTime();
}

let categories = [
  { id: 'e1', name: '吃饭', icon: IC.meal },
  { id: 'e2', name: '学习', icon: IC.book },
  { id: 'e3', name: '日常', icon: IC.bag },
  { id: 'e4', name: '娱乐', icon: IC.game },
  { id: 'e5', name: '衣服', icon: IC.shirt },
  { id: 'e6', name: '交通', icon: IC.bus },
  { id: 'e7', name: '医疗', icon: IC.pill },
  { id: 'e8', name: '其他', icon: IC.box, locked: true }
];

let transactions = [
  { id: 1, cat: 'e1', amount: 1250, note: '包子豆浆', at: ts(0, 8, 12, 33), created: ts(0, 8, 12, 33), updated: null },
  { id: 2, cat: 'e1', amount: 2500, note: '食堂午饭', at: ts(0, 12, 6, 45), created: ts(0, 12, 6, 45), updated: null },
  { id: 3, cat: 'e1', amount: 1500, note: '奶茶', at: ts(1, 15, 20, 8), created: ts(1, 15, 20, 8), updated: null },
  { id: 4, cat: 'e4', amount: 4500, note: '电影票', at: ts(1, 19, 40, 11), created: ts(1, 19, 40, 11), updated: null },
  { id: 5, cat: 'e5', amount: 19900, note: '外套', at: ts(3, 16, 2, 5), created: ts(3, 16, 2, 5), updated: null },
  { id: 6, cat: 'e2', amount: 8900, note: '专业课资料', at: ts(5, 10, 30, 22), created: ts(5, 10, 30, 22), updated: null },
  { id: 7, cat: 'e6', amount: 3200, note: '打车', at: ts(8, 22, 10, 59), created: ts(8, 22, 10, 59), updated: null },
  { id: 8, cat: 'e3', amount: 12800, note: '超市采购', at: ts(12, 18, 45, 30), created: ts(12, 18, 45, 30), updated: null },
  { id: 9, cat: 'e4', amount: 29900, note: '健身年卡', at: ts(40, 11, 20, 0), created: ts(40, 11, 20, 0), updated: null },
  { id: 10, cat: 'e2', amount: 49900, note: '网课', at: ts(100, 20, 15, 0), created: ts(100, 20, 15, 0), updated: null },
  { id: 11, cat: 'e7', amount: 3600, note: '感冒药', at: ts(200, 14, 5, 0), created: ts(200, 14, 5, 0), updated: null },
  { id: 12, cat: 'e5', amount: 29900, note: '夏装', at: ts(400, 13, 0, 0), created: ts(400, 13, 0, 0), updated: null }
];

const $ = (id) => document.getElementById(id);
const pad = (n) => String(n).padStart(2, '0');

function money(cents) {
  const v = Math.abs(cents);
  let s;
  if (v % 100 === 0) s = String(v / 100);
  else if (v % 10 === 0) s = (v / 100).toFixed(1);
  else s = (v / 100).toFixed(2);
  return (cents < 0 ? '-' : '') + '¥' + s;
}
function amountStr(cents) {
  return cents % 100 === 0 ? String(cents / 100) : (cents % 10 === 0 ? (cents / 100).toFixed(1) : (cents / 100).toFixed(2));
}
function fmtDateTime(t) {
  const d = new Date(t);
  return d.getFullYear() + '年' + (d.getMonth() + 1) + '月' + d.getDate() + '日 ' + pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':' + pad(d.getSeconds());
}
function fmtDateCN(t) {
  const d = new Date(t);
  return d.getFullYear() + '年' + (d.getMonth() + 1) + '月' + d.getDate() + '日';
}
function fmtHM(t) {
  const d = new Date(t);
  return pad(d.getHours()) + ':' + pad(d.getMinutes());
}
function timeParts(t) {
  const d = new Date(t);
  return pad(d.getHours()) + ':' + pad(d.getMinutes()) + ':' + pad(d.getSeconds());
}
function dayStart(t) { const d = new Date(t); d.setHours(0, 0, 0, 0); return d.getTime(); }
function dayEnd(t) { const d = new Date(t); d.setHours(23, 59, 59, 999); return d.getTime(); }
function catOf(id) {
  return categories.find((c) => c.id === id) || { name: '其他', icon: IC.box };
}
function otherCat() {
  return categories.find((c) => c.locked) || categories[categories.length - 1];
}
function sum(arr) { return arr.reduce((a, b) => a + b.amount, 0); }
function escapeHtml(s) {
  return String(s).replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

function rangeBounds() {
  const now = new Date();
  let start, end;
  if (state.range === 'week') {
    const d = new Date(now);
    const wd = (d.getDay() + 6) % 7;
    d.setDate(d.getDate() - wd);
    start = dayStart(d.getTime());
    end = dayEnd(now.getTime());
  } else if (state.range === 'month') {
    start = new Date(now.getFullYear(), now.getMonth(), 1).getTime();
    end = dayEnd(now.getTime());
  } else if (state.range === 'year') {
    start = new Date(now.getFullYear(), 0, 1).getTime();
    end = dayEnd(now.getTime());
  } else {
    if (state.customStart == null || state.customEnd == null) return null;
    start = dayStart(state.customStart);
    end = dayEnd(state.customEnd);
  }
  const label = state.range === 'custom'
    ? fmtDateCN(start) + ' — ' + fmtDateCN(end)
    : fmtDateCN(start) + ' — ' + fmtDateCN(end) + '（截至今天）';
  return { start, end, label };
}

function go(view) {
  state.view = view;
  closeRow();
  document.querySelectorAll('.view').forEach((v) => v.classList.toggle('active', v.id === 'view-' + view));
  const isTab = view === 'home' || view === 'settings';
  $('tabbar').style.display = isTab ? '' : 'none';
  $('tab-home').classList.toggle('on', view === 'home');
  $('tab-settings').classList.toggle('on', view === 'settings');
  if (view === 'home') renderHome();
  if (view === 'settings') renderSettings();
  if (view === 'categories') renderCategoryPage();
}

function showOverlay(id) { $(id).classList.add('show'); }
function hideOverlay(id) { $(id).classList.remove('show'); }
function blurActive() { if (document.activeElement && document.activeElement.blur) document.activeElement.blur(); }

function toast(msg) {
  const el = $('toast');
  el.textContent = msg;
  el.classList.add('show');
  clearTimeout(el._t);
  el._t = setTimeout(() => el.classList.remove('show'), 1800);
}

function renderHome() {
  const b = rangeBounds();
  if (!b) return;
  const now = new Date();
  $('home-date').textContent = (now.getMonth() + 1) + '月' + now.getDate() + '日 · 周' + '一二三四五六日'[(now.getDay() + 6) % 7];
  document.querySelectorAll('#chips .chip').forEach((c) => c.classList.toggle('on', c.dataset.range === state.range));
  $('range-label').textContent = b.label;
  const list = transactions.filter((t) => t.at >= b.start && t.at <= b.end);
  renderDonut(list);
  renderList(list);
  renderFilterBar();
}

function renderFilterBar() {
  const bar = $('filter-bar');
  if (!state.catFilter) { bar.innerHTML = ''; return; }
  bar.innerHTML = '<button class="filter-chip" id="filter-clear">仅看「' + escapeHtml(state.catFilterName) + '」<span class="x">✕</span></button>';
  $('filter-clear').addEventListener('click', () => {
    state.catFilter = null;
    renderHome();
  });
}

function setCatFilter(catId) {
  if (state.catFilter === catId) {
    state.catFilter = null;
  } else {
    const cat = categories.find((c) => c.id === catId);
    if (!cat) return;
    state.catFilter = catId;
    state.catFilterName = cat.name;
  }
  renderHome();
}

function renderDonut(expenses) {
  const svg = $('donut-svg');
  const legend = $('legend');
  const total = sum(expenses);
  $('donut-total').textContent = money(total);
  if (!total) {
    svg.innerHTML = '<circle cx="100" cy="100" r="70" fill="none" stroke="var(--line)" stroke-width="26"/>';
    legend.innerHTML = '<div class="chart-empty">这个时间段还没有支出记录</div>';
    return;
  }
  const groups = {};
  expenses.forEach((t) => { groups[t.cat] = (groups[t.cat] || 0) + t.amount; });
  const rows = Object.keys(groups)
    .map((id) => ({ id, amount: groups[id], cat: catOf(id) }))
    .sort((a, b) => b.amount - a.amount);
  const C = 2 * Math.PI * 70;
  let off = 0;
  let html = '<circle cx="100" cy="100" r="70" fill="none" stroke="var(--line)" stroke-width="26"/>';
  rows.forEach((r) => {
    const idx = Math.max(0, categories.findIndex((c) => c.id === r.id));
    const color = PALETTE[idx % PALETTE.length];
    const share = r.amount / total;
    const len = Math.max(0, share * C - 3);
    const on = state.catFilter === r.id ? ' opacity="0.55"' : '';
    html += '<circle data-cat="' + r.id + '" cx="100" cy="100" r="70" fill="none" stroke="' + color + '" stroke-width="26" stroke-dasharray="' + len + ' ' + (C - len) + '" stroke-dashoffset="' + (-off) + '" transform="rotate(-90 100 100)"' + on + '/>';
    off += share * C;
  });
  svg.innerHTML = html;
  legend.innerHTML = rows.map((r) => {
    const idx = Math.max(0, categories.findIndex((c) => c.id === r.id));
    const color = PALETTE[idx % PALETTE.length];
    const pct = (r.amount / total * 100).toFixed(1) + '%';
    const on = state.catFilter === r.id ? ' on' : '';
    return '<div class="legend-row' + on + '" data-cat="' + r.id + '"><span class="dot" style="background:' + color + '"></span><span class="name">' + r.cat.icon + ' ' + r.cat.name + '</span><span class="amt">' + money(r.amount) + '</span><span class="pct">' + pct + '</span></div>';
  }).join('');
}

function dayLabel(t) {
  const d = dayStart(t);
  const today = dayStart(Date.now());
  const diff = Math.round((today - d) / 86400000);
  if (diff === 0) return '今天';
  if (diff === 1) return '昨天';
  const dt = new Date(t);
  return (dt.getMonth() + 1) + '月' + dt.getDate() + '日 周' + '一二三四五六日'[(dt.getDay() + 6) % 7];
}

function renderList(list) {
  const host = $('record-list');
  const shown = state.catFilter ? list.filter((t) => t.cat === state.catFilter) : list;
  const sorted = [...shown].sort((a, b) => b.at - a.at);
  if (!sorted.length) {
    host.innerHTML = '<div class="empty">' + (state.catFilter ? '这个分类在所选时间段没有账单' : '这个时间段还没有账单') + '<br><b>点下方 ' + IC.plus + ' 记一笔</b></div>';
    return;
  }
  const groups = [];
  let cur = null;
  sorted.forEach((t) => {
    const key = dayStart(t.at);
    if (!cur || cur.key !== key) { cur = { key, items: [] }; groups.push(cur); }
    cur.items.push(t);
  });
  let html = '';
  groups.forEach((g, gi) => {
    html += '<div class="group"><div class="group-head"><span>' + dayLabel(g.key) + '</span><span>支出 ' + money(sum(g.items)) + '</span></div><div class="group-card">';
    g.items.forEach((t, ti) => {
      const cat = catOf(t.cat);
      const hint = (!state.hintShown && gi === 0 && ti === 0) ? ' hint' : '';
      const title = t.note && t.note.trim() ? t.note : cat.name;
      const sub = cat.name + ' · ' + fmtHM(t.at);
      html += '<div class="row-wrap' + hint + '" data-id="' + t.id + '">' +
        '<div class="row-actions"><button class="act-edit" data-act="edit">编辑</button><button class="act-del" data-act="del">删除</button></div>' +
        '<div class="row">' +
          '<div class="row-icon">' + cat.icon + '</div>' +
          '<div class="row-mid"><div class="row-name">' + escapeHtml(title) + '</div><div class="row-note">' + escapeHtml(sub) + '</div></div>' +
          '<div class="row-amt exp">-' + money(t.amount) + '</div>' +
        '</div></div>';
    });
    html += '</div></div>';
  });
  host.innerHTML = html;
  state.hintShown = true;
}

function closeRow() {
  if (state.openRow == null) return;
  const wrap = document.querySelector('.row-wrap[data-id="' + state.openRow + '"]');
  if (wrap) wrap.querySelector('.row').style.transform = '';
  state.openRow = null;
}

function attachSwipe(hostId, onEdit, onDelete) {
  const host = $(hostId);
  let suppressClick = false;
  host.addEventListener('pointerdown', (e) => {
    const row = e.target.closest('.row');
    if (!row) return;
    const wrap = row.parentElement;
    const id = wrap.dataset.id;
    if (state.openRow != null && String(state.openRow) !== String(id)) closeRow();
    const startX = e.clientX, startY = e.clientY;
    let dx = 0, dragging = false, decided = false;
    const base = (state.openRow != null && String(state.openRow) === String(id)) ? -144 : 0;
    const move = (ev) => {
      const mx = ev.clientX - startX, my = ev.clientY - startY;
      if (!decided) {
        if (Math.abs(mx) < 6 && Math.abs(my) < 6) return;
        decided = true;
        dragging = Math.abs(mx) > Math.abs(my);
      }
      if (!dragging) return;
      row.classList.add('dragging');
      dx = Math.min(0, Math.max(-144, base + mx));
      row.style.transform = 'translateX(' + dx + 'px)';
      if (ev.cancelable) ev.preventDefault();
    };
    const up = () => {
      document.removeEventListener('pointermove', move);
      document.removeEventListener('pointerup', up);
      row.classList.remove('dragging');
      if (!dragging) return;
      const open = dx < -72;
      row.style.transform = open ? 'translateX(-144px)' : '';
      state.openRow = open ? id : null;
      suppressClick = true;
      setTimeout(() => { suppressClick = false; }, 300);
    };
    document.addEventListener('pointermove', move, { passive: false });
    document.addEventListener('pointerup', up);
  });
  host.addEventListener('click', (e) => {
    if (suppressClick) return;
    const btn = e.target.closest('button');
    if (!btn) { closeRow(); return; }
    const wrap = btn.closest('.row-wrap');
    const id = wrap.dataset.id;
    if (btn.dataset.act === 'edit') { closeRow(); onEdit(id); }
    if (btn.dataset.act === 'del') { closeRow(); onDelete(id); }
  });
}

function askDeleteTx(id) {
  const t = transactions.find((x) => x.id === Number(id));
  if (!t) return;
  const cat = catOf(t.cat);
  showDialog({
    title: '删除这笔账单？',
    body: cat.icon + ' ' + (t.note ? escapeHtml(t.note) : cat.name) + '　-' + money(t.amount) + '<br>' + fmtDateTime(t.at),
    okText: '删除',
    danger: true,
    onOk() {
      const i = transactions.findIndex((x) => x.id === Number(id));
      if (i >= 0) transactions.splice(i, 1);
      toast('已删除');
      renderHome();
    }
  });
}

function renderCatGrid(hostId, selectedId) {
  $(hostId).innerHTML = categories.map((c) =>
    '<button class="cat' + (c.id === selectedId ? ' on' : '') + '" data-id="' + c.id + '"><span class="ic">' + c.icon + '</span>' + c.name + '</button>'
  ).join('');
}

function openAmountWheel(initialCents, onDone) {
  state.amountWheel = { onDone };
  const cents = Math.max(0, Math.round(initialCents || 0));
  const yuan = Math.min(999, Math.floor(cents / 100));
  const jiao = Math.floor((cents % 100) / 10);
  const fen = cents % 10;
  buildWheel($('wa-y'), 1000, yuan);
  buildWheel($('wa-j'), 10, jiao);
  buildWheel($('wa-f'), 10, fen);
  const upd = () => {
    const v = $('wa-y')._val * 100 + $('wa-j')._val * 10 + $('wa-f')._val;
    $('amount-preview').textContent = money(v);
  };
  $('wa-y')._onScroll = upd;
  $('wa-j')._onScroll = upd;
  $('wa-f')._onScroll = upd;
  upd();
  showOverlay('amount-overlay');
}

function openAdd() {
  const now = Date.now();
  state.add = { cat: null, amount: 0, openedAt: now, date: null, note: '' };
  $('add-amount').textContent = '0';
  $('add-amount').classList.add('empty');
  $('add-note').value = '';
  $('add-date').textContent = '今天 · ' + timeParts(now);
  $('add-hint').textContent = '时间固定为点 ' + IC.plus + ' 的那一刻（' + fmtDateTime(now) + '）；点「发生日期」可改到往日，时间保持不变。';
  renderCatGrid('add-cats', null);
  showOverlay('add-overlay');
}

function saveAdd() {
  const d = state.add;
  if (!d) return;
  if (!d.amount || d.amount <= 0) { toast('请输入金额'); return; }
  if (!d.cat) { toast('请选择分类'); return; }
  const base = d.date == null ? d.openedAt : d.date;
  const o = new Date(d.openedAt);
  const occurred = new Date(base);
  occurred.setHours(o.getHours(), o.getMinutes(), o.getSeconds(), 0);
  transactions.push({
    id: ++uid,
    cat: d.cat,
    amount: d.amount,
    note: $('add-note').value.trim(),
    at: occurred.getTime(),
    created: d.openedAt,
    updated: null
  });
  state.add = null;
  blurActive();
  hideOverlay('add-overlay');
  toast('已记一笔');
  renderHome();
}

function openEdit(id) {
  const t = transactions.find((x) => x.id === Number(id));
  if (!t) return;
  state.edit = {
    id: t.id,
    cat: t.cat,
    amount: t.amount,
    date: dayStart(t.at),
    time: timeParts(t.at),
    updated: t.updated
  };
  $('edit-amount').textContent = amountStr(t.amount);
  $('edit-amount').classList.remove('empty');
  $('edit-note').value = t.note || '';
  $('edit-date').textContent = fmtDateCN(state.edit.date);
  $('edit-time').textContent = state.edit.time;
  $('edit-updated').textContent = state.edit.updated ? fmtDateTime(state.edit.updated) : '—（尚未编辑过）';
  renderCatGrid('edit-cats', state.edit.cat);
  showOverlay('edit-overlay');
}

function saveEdit() {
  const d = state.edit;
  if (!d) return;
  const t = transactions.find((x) => x.id === d.id);
  if (!t) return;
  if (!d.amount || d.amount <= 0) { toast('请输入金额'); return; }
  if (!d.cat) { toast('请选择分类'); return; }
  const parts = d.time.split(':').map(Number);
  const at = new Date(d.date);
  at.setHours(parts[0] || 0, parts[1] || 0, parts[2] || 0, 0);
  t.cat = d.cat;
  t.amount = d.amount;
  t.note = $('edit-note').value.trim();
  t.at = at.getTime();
  t.updated = Date.now();
  state.edit = null;
  blurActive();
  hideOverlay('edit-overlay');
  toast('已保存修改');
  renderHome();
}

function renderCategoryPage() {
  $('cat-list').innerHTML = categories.map((c) => {
    const used = transactions.filter((t) => t.cat === c.id).length;
    return '<div class="row-wrap" data-id="' + c.id + '">' +
      '<div class="row-actions">' +
        '<button class="act-edit" data-act="edit">编辑</button>' +
        (c.locked ? '' : '<button class="act-del" data-act="del">删除</button>') +
      '</div>' +
      '<div class="row">' +
        '<div class="row-icon">' + c.icon + '</div>' +
        '<div class="row-mid"><div class="row-name">' + escapeHtml(c.name) + '</div><div class="row-note">' + (used ? '已用于 ' + used + ' 笔账单' : '未使用') + (c.locked ? ' · 保留分类' : '') + '</div></div>' +
      '</div></div>';
  }).join('');
}

function askDeleteCat(id) {
  const cat = categories.find((c) => c.id === id);
  if (!cat || cat.locked) return;
  const used = transactions.filter((t) => t.cat === cat.id);
  const other = otherCat();
  const body = used.length
    ? '「' + escapeHtml(cat.name) + '」下已有 ' + used.length + ' 笔账单，删除后这些账单会自动归入「' + other.name + '」。'
    : '确定删除分类「' + escapeHtml(cat.name) + '」吗？';
  showDialog({
    title: '删除分类',
    body,
    okText: '删除',
    danger: true,
    onOk() {
      used.forEach((t) => { t.cat = other.id; });
      const i = categories.findIndex((c) => c.id === cat.id);
      if (i >= 0) categories.splice(i, 1);
      renderCategoryPage();
      toast('已删除分类');
    }
  });
}

function categoryDialog(mode, cat) {
  let picked = cat ? cat.icon : IC.box;
  const bodyHtml = '<input class="ipt2" id="cat-name" placeholder="分类名称" value="' + (cat ? escapeHtml(cat.name) : '') + '">' +
    '<div class="emoji-grid" id="emoji-grid">' + EMOJI_SET.map((ic) => '<button class="emoji-cell' + (picked === ic ? ' on' : '') + '" data-icon="' + ic + '">' + ic + '</button>').join('') + '</div>';
  showDialog({
    title: mode === 'add' ? '新增分类' : '编辑分类',
    body: bodyHtml,
    okText: mode === 'add' ? '添加' : '保存',
    onOk(box) {
      const name = box.querySelector('#cat-name').value.trim();
      if (!name) { toast('请输入分类名称'); return false; }
      if (mode === 'add') categories.push({ id: 'c' + Date.now(), name, icon: picked });
      else { cat.name = name; cat.icon = picked; }
      renderCategoryPage();
      toast(mode === 'add' ? '已添加分类' : '已保存');
    }
  });
  const grid = $('emoji-grid');
  grid.addEventListener('click', (e) => {
    const b = e.target.closest('.emoji-cell');
    if (!b) return;
    picked = b.dataset.icon;
    grid.querySelectorAll('.emoji-cell').forEach((x) => x.classList.toggle('on', x === b));
  });
}

function backupPayload() {
  return JSON.stringify({
    app: '小账本',
    schema: 1,
    exportedAt: new Date().toISOString(),
    categories: categories,
    transactions: transactions
  }, null, 2);
}

function defaultBackupName() {
  const d = new Date();
  return 'xiaozhangben-backup-' + d.getFullYear() + pad(d.getMonth() + 1) + pad(d.getDate()) + '-' + pad(d.getHours()) + pad(d.getMinutes()) + '.json';
}

async function exportData() {
  const payload = backupPayload();
  try {
    if (window.showSaveFilePicker) {
      const handle = await window.showSaveFilePicker({
        suggestedName: defaultBackupName(),
        types: [{ description: 'JSON 备份文件', accept: { 'application/json': ['.json'] } }]
      });
      const w = await handle.createWritable();
      await w.write(payload);
      await w.close();
      toast('已导出到所选位置');
      return;
    }
  } catch (err) {
    if (err && err.name === 'AbortError') return;
  }
  const a = document.createElement('a');
  a.href = URL.createObjectURL(new Blob([payload], { type: 'application/json' }));
  a.download = defaultBackupName();
  a.click();
  setTimeout(() => URL.revokeObjectURL(a.href), 5000);
  toast('已导出（浏览器下载）');
}

function importData(text) {
  let data;
  try { data = JSON.parse(text); } catch (e) { toast('文件不是有效的 JSON'); return; }
  if (!data || !Array.isArray(data.transactions)) { toast('文件格式不正确'); return; }
  if (Array.isArray(data.categories)) {
    data.categories.forEach((c) => {
      if (!c.id || !c.name) return;
      if (!categories.some((x) => x.id === c.id)) categories.push({ id: c.id, name: c.name, icon: c.icon || IC.box, locked: !!c.locked });
    });
  }
  let added = 0, skipped = 0;
  data.transactions.forEach((t) => {
    if (t.id == null || !t.amount || !t.at) { skipped++; return; }
    if (transactions.some((x) => x.id === t.id)) { skipped++; return; }
    transactions.push({ id: t.id, cat: t.cat || otherCat().id, amount: Math.round(t.amount), note: t.note || '', at: t.at, created: t.created || t.at, updated: t.updated || null });
    added++;
  });
  renderHome();
  toast('导入完成：新增 ' + added + ' 笔' + (skipped ? '，跳过 ' + skipped + ' 笔' : ''));
}

function openCalendar(cfg) {
  const ref = cfg.start != null ? new Date(cfg.start) : new Date();
  state.cal = {
    mode: cfg.mode,
    start: cfg.start != null ? dayStart(cfg.start) : null,
    end: cfg.end != null ? dayStart(cfg.end) : null,
    onConfirm: cfg.onConfirm,
    viewY: ref.getFullYear(),
    viewM: ref.getMonth()
  };
  renderCal();
  showOverlay('cal-overlay');
}

function renderCal() {
  const c = state.cal;
  if (!c) return;
  $('cal-title').textContent = c.viewY + '年' + (c.viewM + 1) + '月';
  const first = new Date(c.viewY, c.viewM, 1);
  const lead = (first.getDay() + 6) % 7;
  const days = new Date(c.viewY, c.viewM + 1, 0).getDate();
  const todayStart = dayStart(Date.now());
  let html = '';
  for (let i = 0; i < lead; i++) html += '<button class="cal-day off" disabled></button>';
  for (let d = 1; d <= days; d++) {
    const t = new Date(c.viewY, c.viewM, d).getTime();
    const future = t > todayStart;
    let cls = 'cal-day';
    if (future) cls += ' dim';
    if (t === todayStart) cls += ' today';
    if (c.mode === 'single') {
      if (c.start === t) cls += ' sel';
    } else {
      if (c.start != null && c.end != null && t > c.start && t < c.end) cls += ' in-range';
      if (c.start === t || c.end === t) cls += ' sel';
    }
    html += '<button class="' + cls + '" data-ts="' + t + '"' + (future ? ' disabled' : '') + '>' + d + '</button>';
  }
  $('cal-grid').innerHTML = html;
  $('cal-ok').disabled = c.mode === 'single' ? c.start == null : (c.start == null || c.end == null);
}

const WHEEL_ITEM_H = 44;

function buildWheel(el, count, current) {
  let html = '<div class="wheel-pad"></div>';
  for (let i = 0; i < count; i++) html += '<div class="wheel-item' + (i === current ? ' sel' : '') + '">' + pad(i) + '</div>';
  html += '<div class="wheel-pad"></div>';
  el.innerHTML = html;
  el._count = count;
  el._val = current;
  el.scrollTop = current * WHEEL_ITEM_H;
  if (!el._bound) {
    el._bound = true;
    let raf = 0;
    el.addEventListener('scroll', () => {
      cancelAnimationFrame(raf);
      raf = requestAnimationFrame(() => {
        const idx = Math.max(0, Math.min(el._count - 1, Math.round(el.scrollTop / WHEEL_ITEM_H)));
        el._val = idx;
        const items = el.querySelectorAll('.wheel-item');
        for (let i = 0; i < items.length; i++) items[i].classList.toggle('sel', i === idx);
        if (typeof el._onScroll === 'function') el._onScroll();
      });
    }, { passive: true });
  }
}

function openTimeWheel(initial, onDone) {
  state.timeWheel = { onDone };
  buildWheel($('wh-h'), 24, initial[0]);
  buildWheel($('wh-m'), 60, initial[1]);
  buildWheel($('wh-s'), 60, initial[2]);
  showOverlay('time-overlay');
}

function showDialog(cfg) {
  const box = $('dialog-box');
  box.innerHTML = '<h3>' + cfg.title + '</h3>' +
    '<div class="d-body">' + (cfg.body || '') + '</div>' +
    '<div class="d-foot">' +
      (cfg.okOnly ? '' : '<button class="btn" id="dlg-cancel">' + (cfg.cancelText || '取消') + '</button>') +
      '<button class="btn ' + (cfg.danger ? 'danger' : 'primary') + '" id="dlg-ok">' + (cfg.okText || '确定') + '</button>' +
    '</div>';
  $('dialog-overlay').classList.add('show');
  $('dlg-ok').onclick = () => {
    if (cfg.onOk && cfg.onOk(box) === false) return;
    closeDialog();
  };
  const cancel = $('dlg-cancel');
  if (cancel) cancel.onclick = closeDialog;
}

function closeDialog() {
  $('dialog-overlay').classList.remove('show');
}

function renderSettings() {
  document.querySelectorAll('#mode-pills .pill').forEach((p) => p.classList.toggle('on', p.dataset.mode === state.mode));
  document.querySelectorAll('#swatches .swatch').forEach((s) => s.classList.toggle('on', s.dataset.accent === state.accent));
}

const mq = window.matchMedia('(prefers-color-scheme: dark)');

function effectiveMode() {
  return state.mode === 'system' ? (mq.matches ? 'dark' : 'light') : state.mode;
}

function applyTheme() {
  document.body.dataset.mode = effectiveMode();
  document.body.dataset.accent = state.accent;
}

function init() {
  $('clock').textContent = fmtHM(Date.now());
  setInterval(() => { $('clock').textContent = fmtHM(Date.now()); }, 30000);

  $('btn-add').addEventListener('click', openAdd);
  $('tab-home').addEventListener('click', () => go('home'));
  $('tab-settings').addEventListener('click', () => go('settings'));
  document.querySelectorAll('.appbar .back').forEach((b) => {
    b.addEventListener('click', () => go(b.dataset.close === 'categories' ? 'settings' : 'home'));
  });

  document.querySelectorAll('#chips .chip').forEach((c) => {
    c.addEventListener('click', () => {
      const r = c.dataset.range;
      if (r === 'custom') {
        openCalendar({
          mode: 'range',
          start: state.customStart,
          end: state.customEnd,
          onConfirm(res) {
            state.customStart = res.start;
            state.customEnd = res.end;
            state.range = 'custom';
            renderHome();
          }
        });
      } else {
        state.range = r;
        renderHome();
      }
    });
  });

  attachSwipe('record-list', openEdit, askDeleteTx);
  attachSwipe('cat-list', (id) => categoryDialog('rename', categories.find((c) => c.id === id)), askDeleteCat);

  $('legend').addEventListener('click', (e) => {
    const row = e.target.closest('.legend-row');
    if (row) setCatFilter(row.dataset.cat);
  });
  $('donut-svg').addEventListener('click', (e) => {
    const c = e.target.closest('circle[data-cat]');
    if (c) setCatFilter(c.dataset.cat);
  });

  $('add-close').addEventListener('click', () => { blurActive(); hideOverlay('add-overlay'); });
  $('add-overlay').addEventListener('click', (e) => { if (e.target === $('add-overlay')) { blurActive(); hideOverlay('add-overlay'); } });
  $('add-amount-row').addEventListener('click', () => {
    if (!state.add) return;
    blurActive();
    openAmountWheel(state.add.amount, (v) => {
      state.add.amount = v;
      $('add-amount').textContent = v ? amountStr(v) : '0';
      $('add-amount').classList.toggle('empty', !v);
    });
  });
  $('add-note').addEventListener('keydown', (e) => { if (e.key === 'Enter') saveAdd(); });
  $('add-cats').addEventListener('click', (e) => {
    const b = e.target.closest('.cat');
    if (!b || !state.add) return;
    state.add.cat = b.dataset.id;
    renderCatGrid('add-cats', state.add.cat);
  });
  $('add-date-row').addEventListener('click', () => {
    if (!state.add) return;
    blurActive();
    openCalendar({
      mode: 'single',
      start: state.add.date || state.add.openedAt,
      onConfirm(t) {
        state.add.date = t;
        $('add-date').textContent = fmtDateCN(t) + ' · ' + timeParts(state.add.openedAt);
      }
    });
  });
  $('add-save').addEventListener('click', saveAdd);

  $('edit-close').addEventListener('click', () => { blurActive(); hideOverlay('edit-overlay'); });
  $('edit-overlay').addEventListener('click', (e) => { if (e.target === $('edit-overlay')) { blurActive(); hideOverlay('edit-overlay'); } });
  $('edit-amount-row').addEventListener('click', () => {
    if (!state.edit) return;
    blurActive();
    openAmountWheel(state.edit.amount, (v) => {
      state.edit.amount = v;
      $('edit-amount').textContent = v ? amountStr(v) : '0';
      $('edit-amount').classList.toggle('empty', !v);
    });
  });
  $('edit-cats').addEventListener('click', (e) => {
    const b = e.target.closest('.cat');
    if (!b || !state.edit) return;
    state.edit.cat = b.dataset.id;
    renderCatGrid('edit-cats', state.edit.cat);
  });
  $('edit-date-row').addEventListener('click', () => {
    if (!state.edit) return;
    blurActive();
    openCalendar({
      mode: 'single',
      start: state.edit.date,
      onConfirm(t) {
        state.edit.date = t;
        $('edit-date').textContent = fmtDateCN(t);
      }
    });
  });
  $('edit-time-row').addEventListener('click', () => {
    if (!state.edit) return;
    blurActive();
    const p = state.edit.time.split(':').map(Number);
    openTimeWheel(p, (v) => {
      state.edit.time = pad(v[0]) + ':' + pad(v[1]) + ':' + pad(v[2]);
      $('edit-time').textContent = state.edit.time;
    });
  });
  $('edit-save').addEventListener('click', saveEdit);

  $('amount-cancel').addEventListener('click', () => hideOverlay('amount-overlay'));
  $('amount-ok').addEventListener('click', () => {
    const v = $('wa-y')._val * 100 + $('wa-j')._val * 10 + $('wa-f')._val;
    hideOverlay('amount-overlay');
    if (state.amountWheel && state.amountWheel.onDone) state.amountWheel.onDone(v);
  });
  $('amount-overlay').addEventListener('click', (e) => { if (e.target === $('amount-overlay')) hideOverlay('amount-overlay'); });

  $('time-cancel').addEventListener('click', () => hideOverlay('time-overlay'));
  $('time-ok').addEventListener('click', () => {
    const v = [$('wh-h')._val, $('wh-m')._val, $('wh-s')._val];
    hideOverlay('time-overlay');
    if (state.timeWheel && state.timeWheel.onDone) state.timeWheel.onDone(v);
  });
  $('time-overlay').addEventListener('click', (e) => { if (e.target === $('time-overlay')) hideOverlay('time-overlay'); });

  $('cal-prev').addEventListener('click', () => {
    state.cal.viewM -= 1;
    if (state.cal.viewM < 0) { state.cal.viewM = 11; state.cal.viewY -= 1; }
    renderCal();
  });
  $('cal-next').addEventListener('click', () => {
    state.cal.viewM += 1;
    if (state.cal.viewM > 11) { state.cal.viewM = 0; state.cal.viewY += 1; }
    renderCal();
  });
  $('cal-grid').addEventListener('click', (e) => {
    const b = e.target.closest('.cal-day');
    if (!b || b.disabled || !state.cal) return;
    const t = Number(b.dataset.ts);
    const c = state.cal;
    if (c.mode === 'single') {
      c.start = t;
    } else if (c.start == null || (c.start != null && c.end != null)) {
      c.start = t;
      c.end = null;
    } else if (t < c.start) {
      c.end = c.start;
      c.start = t;
    } else {
      c.end = t;
    }
    renderCal();
  });
  $('cal-cancel').addEventListener('click', () => hideOverlay('cal-overlay'));
  $('cal-ok').addEventListener('click', () => {
    const c = state.cal;
    if (!c) return;
    if (c.mode === 'single') {
      const t = c.start;
      hideOverlay('cal-overlay');
      c.onConfirm(t);
    } else {
      const res = { start: c.start, end: c.end };
      hideOverlay('cal-overlay');
      c.onConfirm(res);
    }
  });
  $('cal-overlay').addEventListener('click', (e) => { if (e.target === $('cal-overlay')) hideOverlay('cal-overlay'); });
  $('dialog-overlay').addEventListener('click', (e) => { if (e.target === $('dialog-overlay')) closeDialog(); });

  $('go-categories').addEventListener('click', () => go('categories'));
  $('btn-add-cat').addEventListener('click', () => categoryDialog('add', null));

  document.querySelectorAll('#mode-pills .pill').forEach((p) => {
    p.addEventListener('click', () => {
      state.mode = p.dataset.mode;
      applyTheme();
      renderSettings();
    });
  });
  document.querySelectorAll('#swatches .swatch').forEach((s) => {
    s.addEventListener('click', () => {
      state.accent = s.dataset.accent;
      applyTheme();
      renderSettings();
    });
  });

  $('btn-export').addEventListener('click', exportData);
  $('btn-import').addEventListener('click', () => $('import-file').click());
  $('import-file').addEventListener('change', (e) => {
    const f = e.target.files[0];
    if (!f) return;
    const reader = new FileReader();
    reader.onload = () => importData(String(reader.result));
    reader.readAsText(f);
    e.target.value = '';
  });

  mq.addEventListener('change', () => { if (state.mode === 'system') applyTheme(); });

  applyTheme();
  go('home');
}

init();

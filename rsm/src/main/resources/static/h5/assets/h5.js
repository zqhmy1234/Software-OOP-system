/* RSM MVP · 移动端 H5 公共脚本
 * 负责：登录态、请求、拍照加水印、定位、弱网离线队列（IndexedDB）。
 */
const API = '/api/mp';
const TOKEN_KEY = 'rsm_token';
const USER_KEY = 'rsm_user';

/* ---------------- 会话与请求 ---------------- */

const token = () => localStorage.getItem(TOKEN_KEY);

function currentUser() {
  try { return JSON.parse(localStorage.getItem(USER_KEY) || 'null'); } catch (e) { return null; }
}

function saveSession(data) {
  localStorage.setItem(TOKEN_KEY, data.token);
  localStorage.setItem(USER_KEY, JSON.stringify(data.user));
}

function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
  localStorage.removeItem('rsm_h5_base');
}

function goLogin() {
  location.href = '/h5/login.html?redirect=' + encodeURIComponent(location.pathname + location.search);
}

function requireLogin() {
  if (!token() || !currentUser()) {
    goLogin();
    return false;
  }
  return true;
}

async function api(path, options = {}) {
  const opts = Object.assign({ method: 'GET' }, options);
  opts.headers = Object.assign({}, opts.headers);
  if (token()) opts.headers['authorization'] = token();
  if (opts.body && !(opts.body instanceof FormData)) {
    opts.headers['content-type'] = 'application/json';
    opts.body = JSON.stringify(opts.body);
  }
  const resp = await fetch(API + path, opts);
  if (resp.status === 401) {
    clearSession();
    goLogin();
    throw new Error('登录已失效');
  }
  let payload = null;
  try { payload = await resp.json(); } catch (e) { throw new Error('响应格式错误（HTTP ' + resp.status + '）'); }
  if (!resp.ok || (payload && payload.code && payload.code !== 200)) {
    throw new Error((payload && payload.msg) || ('请求失败（HTTP ' + resp.status + '）'));
  }
  return payload;
}

async function uploadBlob(blob, filename) {
  const form = new FormData();
  form.append('file', blob, filename || 'photo.jpg');
  const payload = await api('/files', { method: 'POST', body: form });
  return payload.data.path;
}

/* ---------------- 页面骨架 ---------------- */

const TABS = [
  { href: 'lists.html', text: '清单', ico: '☑', page: 'lists' },
  { href: 'snapshot.html', text: '随手拍', ico: '📷', page: 'snapshot' },
  { href: 'rectify.html', text: '整改', ico: '🛠', page: 'rectify' },
  { href: 'me.html', text: '我的', ico: '👤', page: 'me' }
];

function mountH5(title, activePage, options = {}) {
  if (!requireLogin()) return null;
  const back = options.back
    ? `<a class="back" href="${options.back}">‹</a>`
    : '<span class="back"></span>';
  document.body.insertAdjacentHTML('afterbegin', `
    <div class="topbar">
      ${back}
      <h1>${esc(title)}</h1>
      ${options.action || ''}
    </div>
    <div class="wrap" id="content"></div>
    <div class="toast" id="toast"></div>
    <div class="pending-badge" id="pending-badge" onclick="syncQueue(true)">待同步 <span id="pending-count">0</span> 条 · 点击重试</div>
    <div class="tabbar">
      ${TABS.map(t => `<a class="${t.page === activePage ? 'active' : ''}" href="${t.href}">
        <span class="ico">${t.ico}</span>${t.text}</a>`).join('')}
    </div>`);
  refreshPendingBadge();
  window.addEventListener('online', () => syncQueue(false));
  // 页面加载时尝试补传
  setTimeout(() => syncQueue(false), 800);
  return document.getElementById('content');
}

function esc(value) {
  return String(value == null ? '' : value)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

function fmtTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 16) : '—';
}

let toastTimer = null;

function toast(msg) {
  let el = document.getElementById('toast');
  if (!el) {
    el = document.createElement('div');
    el.id = 'toast';
    el.className = 'toast';
    document.body.appendChild(el);
  }
  el.textContent = msg;
  el.classList.add('show');
  clearTimeout(toastTimer);
  toastTimer = setTimeout(() => el.classList.remove('show'), 2400);
}

const STATUS_LABEL = {
  list: { 0: ['未完成', 'warn'], 1: ['已完成', 'ok'], 2: ['已过期', 'bad'] },
  item: { 0: ['未检查', ''], 2: ['未发现隐患', 'ok'], 3: ['发现隐患', 'bad'] },
  trouble: { 0: ['待审核', 'warn'], 1: ['待指派', 'warn'], 2: ['整改中', ''], 3: ['待复查', ''], 4: ['已闭环', 'ok'] }
};

function statusTag(kind, value) {
  const conf = (STATUS_LABEL[kind] || {})[value];
  if (!conf) return `<span class="tag">${esc(value)}</span>`;
  return `<span class="tag ${conf[1]}">${conf[0]}</span>`;
}

/* ---------------- 定位 ---------------- */

function getLocation(timeout = 6000) {
  return new Promise(resolve => {
    if (!navigator.geolocation) {
      resolve(null);
      return;
    }
    const timer = setTimeout(() => resolve(null), timeout + 500);
    navigator.geolocation.getCurrentPosition(
      pos => {
        clearTimeout(timer);
        resolve({ lat: pos.coords.latitude, lng: pos.coords.longitude, source: 'device' });
      },
      () => { clearTimeout(timer); resolve(null); },
      { enableHighAccuracy: true, timeout, maximumAge: 60000 }
    );
  });
}

/* ---------------- 拍照与水印 ---------------- */

/**
 * 压缩并烧录水印。
 * @param {File} file 拍照文件
 * @param {string[]} lines 水印文本，如 ["2026-11-30 21:00", "主井井口 · 王工"]
 */
async function processPhoto(file, lines) {
  let bitmap;
  try {
    bitmap = await createImageBitmap(file, { imageOrientation: 'from-image' });
  } catch (e) {
    bitmap = await createImageBitmap(file);
  }
  const max = 1600;
  const scale = Math.min(1, max / Math.max(bitmap.width, bitmap.height));
  const w = Math.max(1, Math.round(bitmap.width * scale));
  const h = Math.max(1, Math.round(bitmap.height * scale));

  const canvas = document.createElement('canvas');
  canvas.width = w;
  canvas.height = h;
  const ctx = canvas.getContext('2d');
  ctx.drawImage(bitmap, 0, 0, w, h);

  const barH = Math.max(70, Math.round(h * 0.14));
  ctx.fillStyle = 'rgba(0,0,0,.45)';
  ctx.fillRect(0, h - barH, w, barH);
  ctx.fillStyle = '#fff';
  ctx.textBaseline = 'top';
  ctx.font = `${Math.max(14, Math.round(w * 0.033))}px system-ui, sans-serif`;
  const textLines = (lines || []).slice(0, 3);
  textLines.forEach((line, i) => {
    ctx.fillText(line, Math.round(w * 0.03), h - barH + Math.round(barH * 0.16) + i * Math.round(barH * 0.28));
  });

  const blob = await new Promise(resolve => canvas.toBlob(resolve, 'image/jpeg', 0.85));
  return blob;
}

/* ---------------- 离线队列（IndexedDB） ---------------- */

const DB_NAME = 'rsm_mvp';
const STORE = 'pending_items';

function openDb() {
  return new Promise((resolve, reject) => {
    const req = indexedDB.open(DB_NAME, 1);
    req.onupgradeneeded = () => {
      const db = req.result;
      if (!db.objectStoreNames.contains(STORE)) {
        db.createObjectStore(STORE, { keyPath: 'clientSubmitId' });
      }
    };
    req.onsuccess = () => resolve(req.result);
    req.onerror = () => reject(req.error);
  });
}

async function dbPut(record) {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE, 'readwrite');
    tx.objectStore(STORE).put(record);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

async function dbAll() {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE, 'readonly');
    const req = tx.objectStore(STORE).getAll();
    req.onsuccess = () => resolve(req.result || []);
    req.onerror = () => reject(req.error);
  });
}

async function dbDel(key) {
  const db = await openDb();
  return new Promise((resolve, reject) => {
    const tx = db.transaction(STORE, 'readwrite');
    tx.objectStore(STORE).delete(key);
    tx.oncomplete = () => resolve();
    tx.onerror = () => reject(tx.error);
  });
}

/** 入队：照片以 Blob 存，恢复网络后重传 */
async function queueSubmit(record) {
  await dbPut(record);
  await refreshPendingBadge();
}

async function refreshPendingBadge() {
  try {
    const all = await dbAll();
    const badge = document.getElementById('pending-badge');
    const count = document.getElementById('pending-count');
    if (count) count.textContent = all.length;
    if (badge) badge.classList.toggle('show', all.length > 0);
  } catch (e) { /* IndexedDB 不可用时忽略 */ }
}

let syncing = false;

/** 依次补传；成功即出队，失败保留 */
async function syncQueue(manual) {
  if (syncing) return;
  syncing = true;
  try {
    const all = await dbAll();
    if (!all.length) {
      if (manual) toast('没有待同步的记录');
      return;
    }
    if (!navigator.onLine) {
      if (manual) toast('网络未连接，稍后再试');
      return;
    }
    let ok = 0;
    for (const rec of all) {
      try {
        let imgPath = rec.imgPath;
        if (!imgPath && rec.blob) {
          imgPath = await uploadBlob(rec.blob, rec.clientSubmitId + '.jpg');
        }
        await api(`/patrol/items/${rec.itemId}/submit`, {
          method: 'POST',
          body: {
            status: rec.status,
            imgPath,
            desc: rec.desc,
            meta: rec.meta,
            clientSubmitId: rec.clientSubmitId
          }
        });
        await dbDel(rec.clientSubmitId);
        ok += 1;
      } catch (e) {
        // 已完成或数据非法：直接出队，避免卡住队列
        if (/已完成|不存在|只能是/.test(e.message)) {
          await dbDel(rec.clientSubmitId);
        }
      }
    }
    await refreshPendingBadge();
    if (manual) toast(ok ? `已同步 ${ok} 条` : '没有可同步的记录');
  } finally {
    syncing = false;
  }
}

function uuid() {
  if (crypto && crypto.randomUUID) return crypto.randomUUID();
  return 'c' + Date.now() + Math.random().toString(16).slice(2);
}

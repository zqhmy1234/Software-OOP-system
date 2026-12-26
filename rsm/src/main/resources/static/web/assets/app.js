/* RSM MVP · Web 管理台公共脚本
 * 只做三件事：带 token 的 fetch、按角色渲染菜单、少量格式化工具。
 */
const API = '/api/mp';
const TOKEN_KEY = 'rsm_token';
const USER_KEY = 'rsm_user';

/* ---------------- 令牌与请求 ---------------- */

function token() {
  return localStorage.getItem(TOKEN_KEY);
}

function currentUser() {
  try {
    return JSON.parse(localStorage.getItem(USER_KEY) || 'null');
  } catch (e) {
    return null;
  }
}

function saveSession(data) {
  localStorage.setItem(TOKEN_KEY, data.token);
  localStorage.setItem(USER_KEY, JSON.stringify(data.user));
}

function clearSession() {
  localStorage.removeItem(TOKEN_KEY);
  localStorage.removeItem(USER_KEY);
}

function goLogin() {
  const back = encodeURIComponent(location.pathname + location.search);
  location.href = '/web/login.html?redirect=' + back;
}

/**
 * 统一请求：返回 data；失败抛 Error。
 * 401 自动回登录页。
 */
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
  try {
    payload = await resp.json();
  } catch (e) {
    throw new Error('响应格式错误（HTTP ' + resp.status + '）');
  }
  if (!resp.ok || (payload && payload.code && payload.code !== 200)) {
    throw new Error((payload && payload.msg) || ('请求失败（HTTP ' + resp.status + '）'));
  }
  return payload;
}

/** 上传图片，返回 /files/... 路径 */
async function uploadImage(file) {
  const form = new FormData();
  form.append('file', file);
  const payload = await api('/files', { method: 'POST', body: form });
  return payload.data.path;
}

/* ---------------- 界面 ---------------- */

const MENU = [
  { href: 'index.html', text: '今日看板', page: 'index' },
  { href: 'risks.html', text: '风险库', page: 'risks', perm: 'risk:look' },
  { href: 'points.html', text: '巡查点与二维码', page: 'points', perm: 'point:look' },
  { href: 'tasks.html', text: '作业与审批', page: 'tasks', perm: 'task:look' },
  { href: 'troubles.html', text: '隐患台账', page: 'troubles', perm: 'trouble:look' },
  { href: 'snapshots.html', text: '随手拍审核', page: 'snapshots', perm: 'snapshot:look' }
];

/** 每个角色能看到的权限串（与服务端 RoleCode 对齐，只用于隐藏菜单） */
const ROLE_PERMS = {
  ADMIN: ['risk:look', 'risk:edit', 'point:look', 'point:edit', 'task:look', 'task:add', 'task:audit',
    'trouble:look', 'trouble:audit', 'trouble:assign', 'trouble:review', 'snapshot:look', 'snapshot:audit'],
  SUPERVISOR: ['risk:look', 'point:look', 'task:look', 'task:audit', 'trouble:look', 'trouble:audit',
    'trouble:assign', 'trouble:review', 'snapshot:look', 'snapshot:audit'],
  SAFETY: ['risk:look', 'risk:edit', 'point:look', 'point:edit', 'task:look', 'task:add', 'trouble:look', 'snapshot:look'],
  WORKER: ['risk:look', 'point:look', 'task:look', 'task:add', 'trouble:look', 'snapshot:look']
};

function can(perm) {
  const user = currentUser();
  if (!user) return false;
  return (ROLE_PERMS[user.roleCode] || []).includes(perm);
}

function renderShell(activePage) {
  const user = currentUser();
  if (!token() || !user) {
    goLogin();
    return null;
  }
  const nav = MENU
    .filter(item => !item.perm || can(item.perm))
    .map(item => `<a class="nav ${item.page === activePage ? 'active' : ''}" href="${item.href}">${item.text}</a>`)
    .join('');
  return `
    <aside class="sidebar">
      <div class="brand">RSM 矿山安全管理系统</div>
      ${nav}
    </aside>`;
}

function mountShell(activePage, title, subtitle) {
  const shell = renderShell(activePage);
  if (!shell) return null;
  const user = currentUser();
  document.body.innerHTML = `
    <div class="layout">
      ${shell}
      <div class="main">
        <header class="navbar">
          <div class="crumbs">首页<span class="sep">/</span><b>${esc(title)}</b></div>
          <div class="navbar-right">
            <a href="/h5/lists.html" target="_blank">移动端 H5 ↗</a>
            <span class="user-chip">${esc(user.nickName || user.username)}<b>${esc(user.roleLabel || user.roleCode)}</b></span>
            <a href="#" onclick="logout();return false;">退出登录</a>
          </div>
        </header>
        <div class="page-content">
          <div class="page-head">
            <div>
              <h2>${esc(title)}</h2>
              ${subtitle ? `<div class="sub">${esc(subtitle)}</div>` : ''}
            </div>
            <div id="head-extra"></div>
          </div>
          <div id="content"></div>
        </div>
      </div>
    </div>
    <div class="toast" id="toast"></div>`;
  return document.getElementById('content');
}

function logout() {
  api('/logout', { method: 'POST' }).catch(() => {}).finally(() => {
    clearSession();
    location.href = '/web/login.html';
  });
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
  toastTimer = setTimeout(() => el.classList.remove('show'), 2200);
}

function openModal(html) {
  let mask = document.getElementById('modal-mask');
  if (!mask) {
    mask = document.createElement('div');
    mask.id = 'modal-mask';
    mask.className = 'modal-mask';
    document.body.appendChild(mask);
  }
  mask.innerHTML = `<div class="modal">${html}</div>`;
  mask.classList.add('open');
  mask.onclick = e => { if (e.target === mask) closeModal(); };
  return mask;
}

function closeModal() {
  const mask = document.getElementById('modal-mask');
  if (mask) mask.classList.remove('open');
}

/* ---------------- 格式化 ---------------- */

function esc(value) {
  return String(value == null ? '' : value)
    .replace(/&/g, '&amp;').replace(/</g, '&lt;').replace(/>/g, '&gt;')
    .replace(/"/g, '&quot;').replace(/'/g, '&#39;');
}

function fmtTime(value) {
  return value ? String(value).replace('T', ' ').slice(0, 19) : '—';
}

function levelTag(level) {
  if (!level) return '—';
  const cls = { A: 'a', B: 'b', C: 'c', D: 'd' }[level] || '';
  return `<span class="tag ${cls}">${esc(level)} 级</span>`;
}

/** 状态 → 标签（各页面共用） */
const STATUS_LABEL = {
  task: { 0: ['待审批', 'warn'], 1: ['已通过', 'ok'], 2: ['已驳回', 'bad'] },
  list: { 0: ['未完成', 'warn'], 1: ['已完成', 'ok'], 2: ['已过期', 'bad'] },
  item: { 0: ['未检查', ''], 2: ['未发现隐患', 'ok'], 3: ['发现隐患', 'bad'] },
  trouble: { 0: ['待审核', 'warn'], 1: ['待指派', 'warn'], 2: ['整改中', ''], 3: ['待复查', ''], 4: ['已闭环', 'ok'] },
  snapshot: { 0: ['待审核', 'warn'], 1: ['已定性', 'ok'] }
};

function statusTag(kind, value) {
  const conf = (STATUS_LABEL[kind] || {})[value];
  if (!conf) return `<span class="tag">${esc(value)}</span>`;
  return `<span class="tag ${conf[1]}">${conf[0]}</span>`;
}

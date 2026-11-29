'use strict';

// ---------------------------------------------------------------- 基础
const $ = (sel) => document.querySelector(sel);
const $$ = (sel) => Array.from(document.querySelectorAll(sel));

let me = null;
let labs = [];

async function api(path, opts = {}) {
  const res = await fetch(path, {
    credentials: 'same-origin',
    headers: { 'Content-Type': 'application/json' },
    ...opts,
  });
  let data = null;
  try { data = await res.json(); } catch { /* 非 JSON */ }
  if (!res.ok) {
    throw new Error((data && data.error) || `HTTP ${res.status}`);
  }
  return data;
}

function toast(msg, kind = '') {
  const el = $('#toast');
  el.textContent = msg;
  el.className = 'toast ' + kind;
  el.hidden = false;
  clearTimeout(toast._t);
  toast._t = setTimeout(() => { el.hidden = true; }, 2600);
}

function esc(s) {
  return String(s ?? '').replace(/[&<>"']/g, (c) => ({ '&': '&amp;', '<': '&lt;', '>': '&gt;', '"': '&quot;', "'": '&#39;' }[c]));
}

const STATUS_TEXT = {
  pending: '待审批', approved: '已通过', rejected: '已驳回',
  cancelled: '已取消', finished: '已结束',
};

// ---------------------------------------------------------------- 登录
async function refreshMe() {
  const data = await api('/api/me');
  me = data.user;
  const isAdmin = me && me.role === 'admin';
  const isStaff = me && (me.role === 'admin' || me.role === 'teacher');

  $('#whoText').textContent = me ? `${me.name}（${me.role}）` : '未登录';
  $('#logoutBtn').hidden = !me;
  $('#view-auth').hidden = !!me;
  $('#view-app').hidden = !me;

  $$('.admin-only').forEach((el) => {
    if (el.dataset.tab === 'review' || el.dataset.tab === 'stats') el.hidden = !isStaff;
    else el.hidden = !isAdmin;
  });

  if (me) {
    await loadLabs();
    await loadMine();
    if (isStaff) await loadPending();
    if (isStaff) await loadStats();
    if (isAdmin) await loadAudit();
  }
}

$('#loginBtn').onclick = async () => {
  try {
    await api('/api/login', {
      method: 'POST',
      body: JSON.stringify({ username: $('#loginUser').value.trim(), password: $('#loginPass').value }),
    });
    toast('登录成功', 'ok');
    await refreshMe();
  } catch (e) { toast(e.message, 'bad'); }
};

$('#regBtn').onclick = async () => {
  try {
    await api('/api/register', {
      method: 'POST',
      body: JSON.stringify({
        username: $('#regUser').value.trim(),
        name: $('#regName').value.trim(),
        password: $('#regPass').value,
        role: $('#regRole').value,
      }),
    });
    toast('注册成功', 'ok');
    await refreshMe();
  } catch (e) { toast(e.message, 'bad'); }
};

$('#logoutBtn').onclick = async () => {
  await api('/api/logout', { method: 'POST' });
  location.reload();
};

// ---------------------------------------------------------------- Tabs
$$('.tab').forEach((tab) => {
  tab.onclick = () => {
    $$('.tab').forEach((t) => t.classList.remove('active'));
    tab.classList.add('active');
    $$('.panel').forEach((p) => { p.hidden = true; });
    const panel = $('#tab-' + tab.dataset.tab);
    if (panel) panel.hidden = false;
  };
});

// ---------------------------------------------------------------- 实验室
async function loadLabs() {
  const data = await api('/api/labs');
  labs = data.labs;

  const risk = { 1: '普通', 2: '中危', 3: '高危' };
  $('#labList').innerHTML = labs.map((l) => `
    <div class="item">
      <div>
        <div class="title">${esc(l.name)} <span class="badge">${esc(l.location)}</span></div>
        <div class="meta">容量 ${l.capacity} 人 · 开放 ${esc(l.open_from)}–${esc(l.open_to)} · 风险：${risk[l.risk_level] || l.risk_level}${l.need_quiz ? ' · 需通过安全测验' : ''}${l.active ? '' : ' · 已停用'}</div>
      </div>
    </div>`).join('') || '<div class="item">暂无实验室</div>';

  const opts = labs.filter((l) => l.active).map((l) => `<option value="${l.id}">${esc(l.name)}（${esc(l.location)}）</option>`).join('');
  $('#resLab').innerHTML = opts;
  $('#quizLab').innerHTML = opts;
}

$('#newLabBtn').onclick = () => { $('#labForm').hidden = false; };
$('#cancelLabBtn').onclick = () => { $('#labForm').hidden = true; };

$('#saveLabBtn').onclick = async () => {
  try {
    await api('/api/labs', {
      method: 'POST',
      body: JSON.stringify({
        name: $('#labName').value.trim(),
        location: $('#labLocation').value.trim(),
        capacity: Number($('#labCapacity').value || 10),
        risk_level: Number($('#labRisk').value),
        open_from: $('#labFrom').value.trim(),
        open_to: $('#labTo').value.trim(),
        need_quiz: $('#labQuiz').checked,
      }),
    });
    toast('已新增实验室', 'ok');
    $('#labForm').hidden = true;
    await loadLabs();
  } catch (e) { toast(e.message, 'bad'); }
};

// ---------------------------------------------------------------- 预约
$('#resSubmitBtn').onclick = async () => {
  try {
    await api('/api/reservations', {
      method: 'POST',
      body: JSON.stringify({
        lab_id: Number($('#resLab').value),
        day: $('#resDay').value,
        start_time: $('#resStart').value,
        end_time: $('#resEnd').value,
        purpose: $('#resPurpose').value.trim(),
      }),
    });
    toast('预约已提交，等待审批', 'ok');
    await loadMine();
  } catch (e) { toast(e.message, 'bad'); }
};

async function loadMine() {
  const { reservations } = await api('/api/reservations?scope=mine');
  $('#mineList').innerHTML = reservations.map((r) => `
    <div class="item">
      <div>
        <div class="title">${esc(r.lab_name)} <span class="badge ${r.status}">${STATUS_TEXT[r.status] || r.status}</span></div>
        <div class="meta">${esc(r.day)} ${esc(r.start_time)}–${esc(r.end_time)} · ${esc(r.location)}${r.purpose ? ' · ' + esc(r.purpose) : ''}</div>
        ${r.status === 'approved' && r.code ? `<div class="meta">准入码 <span class="code">${esc(r.code)}</span>（${esc(r.code_expire)} 前有效）</div>` : ''}
      </div>
      <div class="actions">
        ${['pending', 'approved'].includes(r.status) ? `<button class="btn danger" data-cancel="${r.id}">取消</button>` : ''}
      </div>
    </div>`).join('') || '<div class="item">还没有预约</div>';

  $$('[data-cancel]').forEach((btn) => {
    btn.onclick = async () => {
      try {
        await api(`/api/reservations/${btn.dataset.cancel}/cancel`, { method: 'POST' });
        toast('已取消', 'ok');
        await loadMine();
      } catch (e) { toast(e.message, 'bad'); }
    };
  });
}

$('#refreshMine').onclick = () => loadMine();

async function loadPending() {
  const { reservations } = await api('/api/reservations?scope=pending');
  $('#pendingList').innerHTML = reservations.map((r) => `
    <div class="item">
      <div>
        <div class="title">${esc(r.user_name)} 申请 ${esc(r.lab_name)}</div>
        <div class="meta">${esc(r.day)} ${esc(r.start_time)}–${esc(r.end_time)} · ${esc(r.location)}${r.purpose ? ' · ' + esc(r.purpose) : ''}</div>
      </div>
      <div class="actions">
        <button class="btn primary" data-approve="${r.id}">通过</button>
        <button class="btn danger" data-reject="${r.id}">驳回</button>
      </div>
    </div>`).join('') || '<div class="item">没有待审批的预约</div>';

  $$('[data-approve]').forEach((b) => { b.onclick = () => decide(b.dataset.approve, 'approve'); });
  $$('[data-reject]').forEach((b) => { b.onclick = () => decide(b.dataset.reject, 'reject'); });
}

async function decide(id, action) {
  try {
    await api(`/api/reservations/${id}/decision`, { method: 'POST', body: JSON.stringify({ action }) });
    toast(action === 'approve' ? '已通过，准入码已生成' : '已驳回', 'ok');
    await loadPending();
    await loadMine();
  } catch (e) { toast(e.message, 'bad'); }
}

$('#refreshPending').onclick = () => loadPending();

// ---------------------------------------------------------------- 测验
$('#loadQuizBtn').onclick = async () => {
  const labId = $('#quizLab').value;
  try {
    const { questions } = await api(`/api/quiz?lab_id=${labId}`);
    const form = $('#quizForm');
    form.dataset.lab = labId;
    form.innerHTML = questions.map((q, i) => `
      <div class="card">
        <div class="title">${i + 1}. ${esc(q.question)}</div>
        ${q.options.map((opt, oi) => `
          <label class="inline"><input type="radio" name="q${q.id}" value="${oi}"> ${esc(opt)}</label>`).join('')}
      </div>`).join('') + '<button class="btn primary" id="submitQuiz">提交答卷</button>';
    form.hidden = false;
    $('#submitQuiz').onclick = () => submitQuiz(form, questions);
  } catch (e) { toast(e.message, 'bad'); }
};

async function submitQuiz(form, questions) {
  const answers = {};
  for (const q of questions) {
    const picked = form.querySelector(`input[name="q${q.id}"]:checked`);
    if (picked) answers[q.id] = Number(picked.value);
  }
  try {
    const res = await api('/api/quiz/submit', {
      method: 'POST',
      body: JSON.stringify({ lab_id: Number(form.dataset.lab), answers }),
    });
    toast(`得分 ${res.score}，${res.passed ? '通过' : '未通过（需 ≥ 80）'}`, res.passed ? 'ok' : 'bad');
  } catch (e) { toast(e.message, 'bad'); }
}

// ---------------------------------------------------------------- 门禁
$('#gateEnterBtn').onclick = async () => {
  try {
    const res = await api('/api/gate/verify', {
      method: 'POST',
      body: JSON.stringify({ code: $('#gateCode').value.trim() }),
    });
    showGate(true, `允许进入 · ${res.user} · ${res.lab}<br>时段：${res.slot}`);
  } catch (e) {
    showGate(false, e.message);
  }
};

$('#gateExitBtn').onclick = async () => {
  try {
    await api('/api/gate/exit', {
      method: 'POST',
      body: JSON.stringify({ code: $('#exitCode').value.trim() }),
    });
    showGate(true, '已签退');
  } catch (e) {
    showGate(false, e.message);
  }
};

function showGate(ok, html) {
  const box = $('#gateResult');
  box.className = 'card result ' + (ok ? 'ok' : 'bad');
  box.innerHTML = `<strong>${ok ? '✅' : '⛔'} ${html}</strong>`;
  box.hidden = false;
}

// ---------------------------------------------------------------- 统计
async function loadStats() {
  try {
    const { stats, by_lab } = await api('/api/stats');
    const cards = [
      ['今日预约', stats.today_reservations],
      ['待审批', stats.pending],
      ['在室人数', stats.inside],
      ['今日拦截', stats.denied_today],
      ['实验室', stats.labs],
      ['用户', stats.users],
    ];
    $('#statsCards').innerHTML = cards.map(([k, v]) => `
      <div class="stat-card"><div class="num">${v}</div><div class="lbl">${k}</div></div>`).join('');

    const max = Math.max(1, ...by_lab.map((x) => x.total));
    $('#statsLabs').innerHTML = by_lab.map((x) => `
      <div class="bar-row">
        <span class="name">${esc(x.name)}</span>
        <span class="bar" style="width:${(x.total / max) * 55}%"></span>
        <span class="val">${x.total} 次（通过 ${x.approved || 0}）</span>
      </div>`).join('');
  } catch { /* 非管理角色忽略 */ }
}

$('#refreshStats').onclick = () => loadStats();

async function loadAudit() {
  try {
    const { audit } = await api('/api/audit');
    $('#auditList').innerHTML = audit.map((a) => `
      <div class="item">
        <div>
          <div class="title">${esc(a.action)} <span class="badge">${esc(a.actor)}</span></div>
          <div class="meta">${esc(a.at)} · ${esc(a.target)}${a.detail ? ' · ' + esc(a.detail) : ''}</div>
        </div>
      </div>`).join('') || '<div class="item">暂无记录</div>';
  } catch { /* ignore */ }
}

$('#refreshAudit').onclick = () => loadAudit();

// ---------------------------------------------------------------- 启动
(function init() {
  const today = new Date();
  const iso = new Date(today.getTime() - today.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
  $('#resDay').value = iso;
  refreshMe().catch(() => {});
})();

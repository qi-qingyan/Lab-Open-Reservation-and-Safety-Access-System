/* ============================================================================
 * 在线演示版的「假后端」
 * 拦截 axios 使用的 XMLHttpRequest，用真实接口快照（mock-data.js）返回数据。
 * 只用于 GitHub Pages 演示，不涉及任何服务器。
 * ========================================================================== */
(function () {
  'use strict'

  var FIX = window.__MOCK_DATA__ || {}
  var NativeXHR = window.XMLHttpRequest

  // ---- 演示账号 ----
  var ACCOUNTS = {
    admin:   { id: 1, username: 'admin',   password: 'admin123',   realName: '系统管理员', role: 'ADMIN',   dept: '实验中心',   creditScore: 100 },
    dept:    { id: 2, username: 'dept',    password: 'dept123',    realName: '院系管理员', role: 'DEPT',    dept: '人工智能与大数据学院', creditScore: 100 },
    teacher: { id: 3, username: 'teacher', password: 'teacher123', realName: '指导教师',   role: 'TEACHER', dept: '计算机应用工程专升本2班', creditScore: 100 },
    student: { id: 4, username: 'student', password: 'student123', realName: '示范学生',   role: 'STUDENT', dept: '计算机应用工程专升本2班', creditScore: 100 }
  }

  function clone(v) { return JSON.parse(JSON.stringify(v === undefined ? null : v)) }

  // ---- 可变状态（页面上的操作会改它，刷新页面重置）----
  var st = {
    labs: clone(FIX.labs || []),
    reservations: clone(FIX.reservationsAll || []),
    pending: clone(FIX.reservationsPending || []),
    permits: clone(FIX.permits || []),
    questions: clone(FIX.examQuestions || []),
    examRecords: clone(FIX.examRecords || []),
    faults: clone((FIX.faults || []).slice(0)),
    auditLogs: clone(FIX.auditLogs || []),
    gateLogs: clone(FIX.gateLogs || []),
    usageMine: clone(FIX.usageMine || []),
    users: clone((FIX.adminUsers && FIX.adminUsers.list) || []),
    deletedUsers: clone(FIX.deletedUsers || []),
    current: null
  }

  function ok(data) { return { code: 0, message: 'ok', data: data } }
  function fail(code, msg) { return { code: code, message: msg, data: null } }

  function parseUrl(raw) {
    var u = String(raw || '')
    u = u.replace(/^https?:\/\/[^/]+/, '')
    var hash = u.indexOf('#')
    if (hash >= 0) u = u.slice(0, hash)
    var q = u.indexOf('?')
    var path = q >= 0 ? u.slice(0, q) : u
    var query = {}
    if (q >= 0) {
      u.slice(q + 1).split('&').forEach(function (kv) {
        if (!kv) return
        var p = kv.split('=')
        query[decodeURIComponent(p[0])] = decodeURIComponent(p[1] || '')
      })
    }
    path = path.replace(/^\/api/, '')
    if (path.length > 1 && path.endsWith('/')) path = path.slice(0, -1)
    return { path: path, query: query }
  }

  function sameDept(u) {
    return st.current && u.dept === st.current.dept
  }

  function visibleUsers() {
    var op = st.current
    if (!op) return []
    if (op.role === 'ADMIN' || op.role === 'DEPT') return st.users
    return st.users.filter(function (u) {
      return u.id === op.id || (u.role === 'STUDENT' && u.dept === op.dept)
    })
  }

  function mineReservations() {
    if (!st.current) return []
    return st.reservations.filter(function (r) { return r.userId === st.current.id })
  }

  // ---------------------------------------------------------------- GET ----
  function handleGet(path, query) {
    switch (path) {
      case '/labs': return ok(st.labs)
      case '/reservations': {
        var scope = query.scope || 'all'
        if (scope === 'mine') return ok(mineReservations())
        if (scope === 'pending') return ok(st.reservations.filter(function (r) { return r.status === 'PENDING' }))
        return ok(st.reservations)
      }
      case '/stats/overview': return ok(FIX.statsOverview || {})
      case '/stats/trend': return ok(FIX.statsTrend || [])
      case '/stats/labs': return ok(FIX.statsLabs || [])
      case '/stats/hours': return ok(FIX.statsHours || [])
      case '/permits': {
        var all = st.permits
        if (st.current && st.current.role === 'STUDENT') {
          all = all.filter(function (p) { return p.userId === st.current.id })
        }
        return ok(all)
      }
      case '/exam/questions': return ok(st.questions)
      case '/exam/records': {
        var recs = st.examRecords
        if (st.current && st.current.role === 'STUDENT') {
          recs = recs.filter(function (r) { return r.userId === st.current.id })
        }
        return ok(recs)
      }
      case '/faults': return ok(st.faults)
      case '/audit': return ok(st.auditLogs)
      case '/gate/logs': return ok(st.gateLogs)
      case '/usage/mine': return ok(st.usageMine)
      case '/auth/me': return ok(st.current)
      case '/admin/users': {
        var list = visibleUsers()
        var isAdmin = st.current && (st.current.role === 'ADMIN' || st.current.role === 'DEPT')
        return ok({
          list: list,
          scope: isAdmin ? 'ALL' : 'CLASS',
          scopeName: isAdmin ? '全部用户' : '本班学生',
          teacherDept: st.current ? st.current.dept : ''
        })
      }
      case '/admin/audit/pending': return ok([])
      case '/admin/audit/pending/count': return ok({ count: 0 })
      case '/admin/users/deleted': return ok(st.deletedUsers)
      default: return ok([])
    }
  }

  // --------------------------------------------------------------- POST ----
  function handlePost(path, body) {
    body = body || {}

    if (path === '/auth/login') {
      var acc = ACCOUNTS[String(body.username || '').trim()]
      if (!acc || acc.password !== body.password) {
        return { code: 401, message: '演示版：账号或密码错误（可用 admin/admin123、teacher/teacher123、student/student123）', data: null }
      }
      st.current = acc
      return ok({
        token: 'demo-token-' + acc.username,
        id: acc.id, username: acc.username, realName: acc.realName,
        role: acc.role, dept: acc.dept, creditScore: acc.creditScore
      })
    }

    if (path === '/auth/register') {
      var needApproval = String(body.role || '').toUpperCase() === 'TEACHER'
      return ok(needApproval
        ? { needApproval: true, message: '演示版：教师注册需管理员审核', id: 99 }
        : { token: 'demo-token-new', id: 98, username: body.username, realName: body.realName, role: 'STUDENT', dept: body.dept, creditScore: 100 })
    }

    if (path === '/auth/password') return ok(null)

    if (path === '/reservations') {
      var lab = st.labs.find(function (l) { return l.id === Number(body.labId) }) || {}
      var r = {
        id: 9000 + st.reservations.length,
        userId: st.current ? st.current.id : 4,
        userName: st.current ? st.current.realName : '示范学生',
        labId: Number(body.labId),
        labName: lab.name,
        reserveDate: body.day,
        startTime: body.startTime,
        endTime: body.endTime,
        purpose: body.purpose,
        status: 'PENDING',
        createdAt: new Date().toISOString()
      }
      st.reservations.unshift(r)
      return ok(r)
    }

    if (/^\/reservations\/\d+\/cancel$/.test(path)) {
      var cid = Number(path.split('/')[2])
      st.reservations.forEach(function (x) { if (x.id === cid) x.status = 'CANCELLED' })
      return ok(null)
    }

    if (/^\/reservations\/\d+\/decision$/.test(path)) {
      var did = Number(path.split('/')[2])
      st.reservations.forEach(function (x) {
        if (x.id === did) x.status = body.action === 'approve' ? 'APPROVED' : 'REJECTED'
      })
      return ok(null)
    }

    if (path === '/usage/checkin' || path === '/usage/checkout') return ok(null)

    if (path === '/gate/scan') {
      return ok({
        allowed: true, reason: '放行并自动签到（演示）',
        userName: ACCOUNTS.student.realName, labName: (st.labs[0] || {}).name || '物联网实验室',
        reservationId: 1, slot: '14:00-16:00', usageId: 1
      })
    }
    if (path === '/gate/exit') return ok(null)

    if (path === '/exam/submit') {
      return ok({ score: 92, passed: true, correct: 23, total: 25, permitNo: 'PDEMO20260001' })
    }

    if (path === '/faults') {
      st.faults.unshift({
        id: 8000 + st.faults.length,
        userId: st.current ? st.current.id : 4,
        userName: st.current ? st.current.realName : '示范学生',
        labId: Number(body.labId || 1),
        title: body.title || '设备故障',
        content: body.content || '',
        status: 'OPEN',
        createdAt: new Date().toISOString()
      })
      return ok(null)
    }
    if (/^\/faults\/\d+\/handle$/.test(path)) return ok(null)

    if (path === '/admin/demo/seed') return ok({ days: 14, summary: '演示版：已生成示例数据' })
    if (path === '/admin/noshow/run') return ok({ handled: 2, detail: [] })

    if (/^\/admin\/users\/\d+\/(status|dept|credit|reset-password)$/.test(path)) return ok(null)
    if (path === '/admin/users/dept-batch') return ok({ updated: 1 })
    if (path === '/admin/users/import') return ok({ total: 0, success: 0, failed: 0, errors: [], message: '演示版：导入功能需本地运行' })
    if (path === '/admin/users') return ok({ id: 100, username: body.username, defaultPassword: '123456' })
    if (/^\/admin\/users\/\d+\/restore$/.test(path)) return ok(null)
    if (/^\/admin\/audit\/\d+\/(approve|reject)$/.test(path)) return ok(null)

    return ok(null)
  }

  function handlePut(path) { return ok(null) }
  function handleDelete(path) {
    var m = path.match(/^\/admin\/users\/(\d+)$/)
    if (m) {
      var id = Number(m[1])
      st.users = st.users.filter(function (u) { return u.id !== id })
    }
    return ok(null)
  }

  function route(method, rawUrl, rawBody) {
    var p = parseUrl(rawUrl)
    var body = null
    if (rawBody) {
      try { body = typeof rawBody === 'string' ? JSON.parse(rawBody) : rawBody } catch (e) { body = null }
    }
    if (method === 'GET') return handleGet(p.path, p.query)
    if (method === 'POST') return handlePost(p.path, body)
    if (method === 'PUT') return handlePut(p.path, body)
    if (method === 'DELETE') return handleDelete(p.path)
    return ok(null)
  }

  // ------------------------------------------------- XHR 拦截（axios 用）----
  function FakeXHR() {
    this.readyState = 0
    this.status = 0
    this.statusText = ''
    this.response = ''
    this.responseText = ''
    this.responseType = ''
    this.withCredentials = false
    this.timeout = 0
    this.upload = { addEventListener: function () {}, removeEventListener: function () {} }
    this.onreadystatechange = null
    this.onload = null
    this.onerror = null
    this.ontimeout = null
    this.onabort = null
    this._headers = {}
    this._method = 'GET'
    this._url = ''
    this._async = true
  }
  FakeXHR.prototype.open = function (method, url, async) {
    this._method = String(method || 'GET').toUpperCase()
    this._url = url
    this._async = async !== false
    this.readyState = 1
  }
  FakeXHR.prototype.setRequestHeader = function (k, v) { this._headers[String(k).toLowerCase()] = v }
  FakeXHR.prototype.getAllResponseHeaders = function () { return 'content-type: application/json\r\n' }
  FakeXHR.prototype.getResponseHeader = function (name) {
    return String(name).toLowerCase() === 'content-type' ? 'application/json' : null
  }
  FakeXHR.prototype.abort = function () { this.readyState = 0 }
  FakeXHR.prototype.addEventListener = function (ev, fn) { this['on' + ev] = fn }
  FakeXHR.prototype.removeEventListener = function () {}
  FakeXHR.prototype.send = function (body) {
    var self = this
    var result, status = 200
    try {
      result = route(self._method, self._url, body)
      status = result && result.code >= 400 ? result.code : 200
    } catch (e) {
      result = { code: 500, message: String(e && e.message || e), data: null }
      status = 500
    }
    var text = JSON.stringify(result)
    function finish() {
      self.readyState = 4
      self.status = status
      self.statusText = status === 200 ? 'OK' : 'Error'
      self.responseText = text
      self.response = self.responseType === 'json' ? result : text
      if (typeof self.onreadystatechange === 'function') self.onreadystatechange()
      if (typeof self.onload === 'function') self.onload()
      if (typeof self.onloadend === 'function') self.onloadend()
    }
    if (self._async) { setTimeout(finish, 60) } else { finish() }
  }

  window.XMLHttpRequest = FakeXHR

  // ---------------------------------------------------- fetch 兜底（备用）----
  if (window.fetch) {
    var nativeFetch = window.fetch
    window.fetch = function (input, init) {
      var url = typeof input === 'string' ? input : (input && input.url) || ''
      if (!/\/api/.test(url)) return nativeFetch.apply(window, arguments)
      var method = String((init && init.method) || 'GET').toUpperCase()
      var body = (init && init.body) || null
      var result = route(method, url, body)
      var status = result && result.code >= 400 ? result.code : 200
      return Promise.resolve(new Response(JSON.stringify(result), {
        status: status, headers: { 'Content-Type': 'application/json' }
      }))
    }
  }

  // ---- 顶部提示条：说明这是在线演示版 ----
  window.addEventListener('DOMContentLoaded', function () {
    var tip = document.createElement('div')
    tip.style.cssText = 'position:fixed;top:0;left:0;right:0;z-index:99999;background:#2f6fb0;color:#fff;' +
      'font:12.5px/30px system-ui,-apple-system,"Microsoft YaHei",sans-serif;text-align:center;height:30px;' +
      'box-shadow:0 1px 6px rgba(0,0,0,.18)'
    tip.textContent = '在线体验版 · 数据为演示快照，操作不会真正保存 · 账号 admin/admin123（管理员）、teacher/teacher123、student/student123'
    document.body.appendChild(tip)
    document.body.style.paddingTop = '30px'
  })
})()

// 通用展示映射与格式化（纯函数，便于单元测试）

export const RESERVATION_STATUS = {
  PENDING: { text: '待审批', type: 'warning' },
  APPROVED: { text: '已通过', type: 'success' },
  REJECTED: { text: '已驳回', type: 'danger' },
  CANCELLED: { text: '已取消', type: 'info' },
  FINISHED: { text: '已结束', type: 'info' },
  MISSED: { text: '爽约', type: 'danger' }
}

export function statusText(status) {
  return RESERVATION_STATUS[status]?.text ?? status ?? ''
}

export function statusType(status) {
  return RESERVATION_STATUS[status]?.type ?? 'info'
}

export const RISK_LEVEL = {
  1: { text: '普通', type: 'success' },
  2: { text: '中危', type: 'warning' },
  3: { text: '高危', type: 'danger' }
}

export function riskText(level) {
  return RISK_LEVEL[level]?.text ?? String(level ?? '')
}

export function riskType(level) {
  return RISK_LEVEL[level]?.type ?? 'info'
}

export const ROLE_TEXT = {
  STUDENT: '学生',
  TEACHER: '教师',
  ADMIN: '管理员',
  DEPT: '院系管理员'
}

export function roleText(role) {
  return ROLE_TEXT[role] ?? role ?? ''
}

export const FAULT_STATUS = {
  OPEN: { text: '待处理', type: 'warning' },
  HANDLING: { text: '处理中', type: 'primary' },
  FIXED: { text: '已修复', type: 'success' }
}

export function faultText(status) {
  return FAULT_STATUS[status]?.text ?? status ?? ''
}

export function faultType(status) {
  return FAULT_STATUS[status]?.type ?? 'info'
}

/** 分钟转人类可读 */
export function minutesText(minutes) {
  if (minutes === null || minutes === undefined) return '进行中'
  const m = Number(minutes)
  if (Number.isNaN(m)) return '-'
  if (m < 60) return `${m} 分钟`
  return `${Math.floor(m / 60)} 小时 ${m % 60} 分钟`
}

/** 校验预约时段是否合法，返回错误信息或 null */
export function validateSlot(startTime, endTime) {
  if (!startTime || !endTime) return '请选择开始与结束时间'
  const toMin = (t) => {
    const [h, m] = String(t).split(':').map(Number)
    return h * 60 + m
  }
  const s = toMin(startTime)
  const e = toMin(endTime)
  if (Number.isNaN(s) || Number.isNaN(e)) return '时间格式不正确'
  if (s >= e) return '开始时间必须早于结束时间'
  if (e - s < 30) return '单次预约至少 30 分钟'
  return null
}
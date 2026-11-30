export function riskText(level) {
  return ({ 1: '普通', 2: '中危', 3: '高危' })[level] ?? String(level ?? '')
}

export function riskType(level) {
  return ({ 1: 'success', 2: 'warning', 3: 'danger' })[level] ?? 'default'
}

export function statusText(status) {
  return ({
    PENDING: '待审批', APPROVED: '已通过', REJECTED: '已驳回',
    CANCELLED: '已取消', FINISHED: '已结束', MISSED: '爽约'
  })[status] ?? status ?? ''
}

export function statusTagType(status) {
  return ({
    PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger',
    CANCELLED: 'default', FINISHED: 'default', MISSED: 'danger'
  })[status] ?? 'default'
}
export function roleText(role) {
  return ({
    STUDENT: '学生', TEACHER: '教师', ADMIN: '管理员', DEPT: '院系管理员'
  })[role] ?? role ?? ''
}
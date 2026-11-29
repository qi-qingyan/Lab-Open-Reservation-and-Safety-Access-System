import { reactive } from 'vue'

export const store = reactive({
  user: JSON.parse(localStorage.getItem('lab_user') || 'null'),
  setUser(u) {
    this.user = u
    if (u) localStorage.setItem('lab_user', JSON.stringify(u))
    else localStorage.removeItem('lab_user')
  },
  get isStaff() {
    return this.user && ['TEACHER', 'ADMIN', 'DEPT'].includes(this.user.role)
  },
  get isAdmin() {
    return this.user && ['ADMIN', 'DEPT'].includes(this.user.role)
  }
})
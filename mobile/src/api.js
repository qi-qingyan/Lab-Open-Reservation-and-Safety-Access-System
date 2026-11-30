import axios from 'axios'

const http = axios.create({
  baseURL: (import.meta.env.VITE_API_BASE || '') + '/api',
  timeout: 15000
})

http.interceptors.request.use((cfg) => {
  const token = localStorage.getItem('lab_token')
  if (token) cfg.headers.Authorization = `Bearer ${token}`
  return cfg
})

http.interceptors.response.use(
  (res) => res.data?.data ?? res.data,
  (err) => {
    const status = err.response?.status
    const msg = err.response?.data?.message || err.message || '请求失败'
    if (status === 401) {
      localStorage.removeItem('lab_token')
      localStorage.removeItem('lab_user')
      if (!location.hash.startsWith('#/login')) location.hash = '#/login'
    }
    return Promise.reject(new Error(msg))
  }
)

export default http
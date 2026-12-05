<template>
  <div class="login-wrap">
    <el-card class="login-card">
      <h2 style="margin:0 0 6px">实验室开放预约与安全准入系统</h2>
      <p class="muted" style="margin:0 0 18px">先培训、后准入、再预约</p>

      <el-tabs v-model="tab">
        <el-tab-pane label="登录" name="login">
          <el-form @submit.prevent="doLogin">
            <el-form-item>
              <el-input v-model="form.username" placeholder="用户名 / 学号" clearable @keyup.enter="doLogin" />
            </el-form-item>

            <!-- 历史登录账号 -->
            <div v-if="history.length" class="history-box">
              <div class="history-title">
                <span>最近登录</span>
                <el-button link type="info" size="small" @click="clearHistory">清除记录</el-button>
              </div>
              <div class="history-chips">
                <el-tag
                  v-for="h in history"
                  :key="h.username"
                  :type="h.username === form.username ? 'primary' : 'info'"
                  :effect="h.username === form.username ? 'dark' : 'plain'"
                  class="history-chip"
                  @click="pickAccount(h)"
                >
                  {{ h.realName || h.username }}
                  <span class="chip-sub">{{ h.username }}</span>
                </el-tag>
              </div>
            </div>

            <el-form-item>
              <el-input ref="pwdRef" v-model="form.password" type="password" show-password
                        placeholder="密码" @keyup.enter="doLogin" />
            </el-form-item>
            <el-button type="primary" style="width:100%" :loading="loading" @click="doLogin">登录</el-button>
          </el-form>
          <p class="muted" style="margin-top:12px">
            演示账号：admin/admin123 · teacher/teacher123 · student/student123
          </p>
        </el-tab-pane>

        <el-tab-pane label="注册" name="register">
          <el-form @submit.prevent="doRegister">
            <el-form-item><el-input v-model="reg.username" placeholder="用户名（3~32 位）" /></el-form-item>
            <el-form-item><el-input v-model="reg.realName" placeholder="姓名" /></el-form-item>
            <el-form-item><el-input v-model="reg.password" type="password" show-password placeholder="密码（≥6 位）" /></el-form-item>
            <el-form-item>
              <el-select v-model="reg.role" style="width:100%">
                <el-option label="学生" value="STUDENT" />
                <el-option label="教师（需管理员审核）" value="TEACHER" />
              </el-select>
            </el-form-item>
            <el-alert v-if="reg.role === 'TEACHER'" type="warning" :closable="false" show-icon
              title="教师账号注册后需管理员审核通过才能登录" style="margin-bottom:12px" />
            <el-button type="primary" style="width:100%" :loading="loading" @click="doRegister">注册</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api'
import { store } from '../store'

const HISTORY_KEY = 'lab_login_history'
const MAX_HISTORY = 6

const router = useRouter()
const tab = ref('login')
const loading = ref(false)
const pwdRef = ref(null)
const history = ref([])
const form = reactive({ username: 'student', password: 'student123' })
const reg = reactive({ username: '', realName: '', password: '', role: 'STUDENT' })

function loadHistory() {
  try {
    history.value = JSON.parse(localStorage.getItem(HISTORY_KEY) || '[]')
  } catch {
    history.value = []
  }
}

function remember(data) {
  const list = history.value.filter((h) => h.username !== data.username)
  list.unshift({
    username: data.username,
    realName: data.realName || '',
    role: data.role || '',
    at: new Date().toISOString()
  })
  history.value = list.slice(0, MAX_HISTORY)
  localStorage.setItem(HISTORY_KEY, JSON.stringify(history.value))
}

function pickAccount(h) {
  form.username = h.username
  form.password = ''
  pwdRef.value?.focus()
}

function clearHistory() {
  history.value = []
  localStorage.removeItem(HISTORY_KEY)
  ElMessage.success('已清除登录记录')
}

async function afterLogin(data) {
  localStorage.setItem('lab_token', data.token)
  store.setUser({
    id: data.id, username: data.username, realName: data.realName,
    role: data.role, dept: data.dept, creditScore: data.creditScore
  })
  remember(data)
  ElMessage.success(`欢迎，${data.realName}`)
  router.replace('/labs')
}

async function doLogin() {
  if (!form.username || !form.password) return ElMessage.warning('请输入用户名和密码')
  loading.value = true
  try {
    await afterLogin(await http.post('/auth/login', form))
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function doRegister() {
  if (!reg.username || !reg.realName || !reg.password) return ElMessage.warning('请填写完整信息')
  loading.value = true
  try {
    const data = await http.post('/auth/register', reg)
    if (data.needApproval) {
      ElMessage.warning(data.message || '注册成功，等待管理员审核')
      tab.value = 'login'
      form.username = reg.username
      form.password = ''
      return
    }
    await afterLogin(data)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

onMounted(loadHistory)
</script>

<style scoped>
.login-wrap { height: 100%; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #1f3a5f, #2f6fb0); }
.login-card { width: 420px; }

.history-box { margin: -8px 0 14px; }
.history-title { display: flex; align-items: center; justify-content: space-between;
  font-size: 12.5px; color: #8a94a6; margin-bottom: 6px; }
.history-chips { display: flex; flex-wrap: wrap; gap: 8px; }
.history-chip { cursor: pointer; }
.chip-sub { opacity: .65; margin-left: 4px; font-size: 11px; }
</style>

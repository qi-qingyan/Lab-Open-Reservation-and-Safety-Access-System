<template>
  <div class="login-wrap">
    <el-card class="login-card">
      <h2 style="margin:0 0 6px">实验室开放预约与安全准入系统</h2>
      <p class="muted" style="margin:0 0 18px">先培训、后准入、再预约</p>

      <el-tabs v-model="tab">
        <el-tab-pane label="登录" name="login">
          <el-form @submit.prevent="doLogin">
            <el-form-item><el-input v-model="form.username" placeholder="用户名" /></el-form-item>
            <el-form-item><el-input v-model="form.password" type="password" show-password placeholder="密码" /></el-form-item>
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
                <el-option label="教师" value="TEACHER" />
              </el-select>
            </el-form-item>
            <el-button type="primary" style="width:100%" :loading="loading" @click="doRegister">注册并登录</el-button>
          </el-form>
        </el-tab-pane>
      </el-tabs>
    </el-card>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api'
import { store } from '../store'

const router = useRouter()
const tab = ref('login')
const loading = ref(false)
const form = reactive({ username: 'student', password: 'student123' })
const reg = reactive({ username: '', realName: '', password: '', role: 'STUDENT' })

async function afterLogin(data) {
  localStorage.setItem('lab_token', data.token)
  store.setUser({ id: data.id, username: data.username, realName: data.realName, role: data.role, dept: data.dept, creditScore: data.creditScore })
  ElMessage.success(`欢迎，${data.realName}`)
  router.replace('/labs')
}

async function doLogin() {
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
  loading.value = true
  try {
    await afterLogin(await http.post('/auth/register', reg))
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login-wrap { height: 100%; display: flex; align-items: center; justify-content: center;
  background: linear-gradient(135deg, #1f3a5f, #2f6fb0); }
.login-card { width: 400px; }
</style>
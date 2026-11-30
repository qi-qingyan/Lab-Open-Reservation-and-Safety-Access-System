<template>
  <div class="login">
    <div class="head">
      <div class="logo">LAB</div>
      <h2>实验室预约</h2>
      <p class="muted">先培训 · 后准入 · 再预约</p>
    </div>

    <div class="form">
      <van-cell-group inset>
        <van-field v-model="form.username" label="账号" placeholder="用户名" clearable />
        <van-field v-model="form.password" type="password" label="密码" placeholder="密码" />
      </van-cell-group>
      <div style="padding: 16px">
        <van-button type="primary" block round :loading="loading" @click="doLogin">登 录</van-button>
      </div>
      <p class="muted" style="text-align:center">
        演示：student/student123 · teacher/teacher123 · admin/admin123
      </p>
    </div>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import http from '../api'
import { store } from '../store'

const router = useRouter()
const loading = ref(false)
const form = reactive({ username: 'student', password: 'student123' })

async function doLogin() {
  if (!form.username || !form.password) return showToast('请输入账号和密码')
  loading.value = true
  try {
    const data = await http.post('/auth/login', form)
    localStorage.setItem('lab_token', data.token)
    store.setUser({
      id: data.id, username: data.username, realName: data.realName,
      role: data.role, dept: data.dept, creditScore: data.creditScore
    })
    showToast(`欢迎，${data.realName}`)
    router.replace('/home')
  } catch (e) {
    showToast(e.message)
  } finally {
    loading.value = false
  }
}
</script>

<style scoped>
.login { height: 100%; background: linear-gradient(160deg, #1989fa 0%, #3f6fd8 45%, #f7f8fa 45.1%); }
.head { padding: 64px 24px 32px; color: #fff; text-align: center; }
.logo { width: 56px; height: 56px; margin: 0 auto 12px; border-radius: 14px;
  background: rgba(255,255,255,.22); display: flex; align-items: center; justify-content: center;
  font-weight: 700; letter-spacing: 1px; }
.head h2 { margin: 0 0 6px; font-size: 21px; }
.head .muted { color: rgba(255,255,255,.85); }
.form { padding-top: 8px; }
</style>
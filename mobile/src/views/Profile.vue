<template>
  <div>
    <div class="card" style="text-align:center">
      <van-image round width="64" height="64" :src="avatar" />
      <div style="font-weight:600; margin-top:8px">{{ store.user?.realName }}</div>
      <div class="muted">{{ roleText }} · {{ store.user?.dept || '未填写院系' }}</div>
      <div style="margin-top:10px">
        <span class="big-num">{{ store.user?.creditScore }}</span>
        <span class="muted"> 信用分</span>
      </div>
    </div>

    <van-cell-group inset>
      <van-cell title="安全考试" icon="certificate" is-link to="/exam" />
      <van-cell title="准入凭证" icon="qr" is-link to="/permits" />
      <van-cell title="修改密码" icon="lock" is-link @click="pwdVisible = true" />
    </van-cell-group>

    <div style="padding: 16px">
      <van-button block round type="danger" plain @click="logout">退出登录</van-button>
    </div>

    <van-dialog v-model:show="pwdVisible" title="修改密码" show-cancel-button :before-close="onPwdClose">
      <div style="padding: 12px 16px">
        <van-field v-model="pwd.oldPassword" type="password" label="原密码" />
        <van-field v-model="pwd.newPassword" type="password" label="新密码" placeholder="6~32 位" />
        <van-field v-model="pwd.confirm" type="password" label="确认" />
      </div>
    </van-dialog>
  </div>
</template>

<script setup>
import { reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { showToast } from 'vant'
import http from '../api'
import { store } from '../store'
import { roleText as roleMap } from '../utils/risk'

const router = useRouter()
const pwdVisible = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })
const avatar = 'data:image/svg+xml;utf8,<svg xmlns="http://www.w3.org/2000/svg" width="64" height="64"><rect width="64" height="64" rx="32" fill="%231989fa"/><text x="32" y="40" font-size="26" fill="white" text-anchor="middle">LAB</text></svg>'
const roleText = roleMap(store.user?.role)

async function onPwdClose(action) {
  if (action !== 'confirm') return true
  if (pwd.newPassword !== pwd.confirm) { showToast('两次输入不一致'); return false }
  if (!pwd.newPassword || pwd.newPassword.length < 6) { showToast('新密码至少 6 位'); return false }
  try {
    await http.post('/auth/password', { oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    showToast('密码已修改，请重新登录')
    setTimeout(() => logout(), 800)
    return true
  } catch (e) {
    showToast(e.message)
    return false
  }
}

function logout() {
  localStorage.removeItem('lab_token')
  store.setUser(null)
  router.replace('/login')
}
</script>
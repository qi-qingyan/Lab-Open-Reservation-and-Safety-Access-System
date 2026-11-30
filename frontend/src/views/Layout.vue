<template>
  <el-container style="height:100%">
    <el-aside width="210px" class="aside">
      <div class="logo">实验室预约系统</div>
      <el-menu :default-active="route.path" router background-color="#1f2d3d" text-color="#c0c8d4"
               active-text-color="#fff">
        <el-menu-item v-if="store.isStaff" index="/dashboard">统计概览</el-menu-item>
        <el-menu-item index="/labs">实验室</el-menu-item>
        <el-menu-item index="/reservations">我的预约</el-menu-item>
        <el-menu-item v-if="store.isStaff" index="/review">预约审批</el-menu-item>
        <el-menu-item index="/exam">安全考试</el-menu-item>
        <el-menu-item index="/permits">准入凭证</el-menu-item>
        <el-menu-item index="/gate">门禁核验</el-menu-item>
        <el-menu-item index="/usage">使用登记</el-menu-item>
        <el-menu-item index="/faults">故障报修</el-menu-item>
        <el-menu-item v-if="store.isStaff" index="/admin">用户管理</el-menu-item>
        <el-menu-item v-if="store.isAdmin" index="/audit">审计日志</el-menu-item>
      </el-menu>
    </el-aside>

    <el-container>
      <el-header class="header">
        <span>{{ route.meta.title || '' }}</span>
        <span class="right">
          <el-tag v-if="store.user" type="success" effect="plain">信用分 {{ store.user.creditScore }}</el-tag>
          <span class="muted">{{ store.user?.realName }}（{{ roleText }}）</span>
          <el-button text @click="pwdVisible = true">修改密码</el-button>
          <el-button text @click="logout">退出</el-button>
        </span>
      </el-header>
      <el-main><router-view /></el-main>
    </el-container>

    <el-dialog v-model="pwdVisible" title="修改密码" width="380px">
      <el-form label-width="80px">
        <el-form-item label="原密码"><el-input v-model="pwd.oldPassword" type="password" show-password /></el-form-item>
        <el-form-item label="新密码"><el-input v-model="pwd.newPassword" type="password" show-password placeholder="6~32 位" /></el-form-item>
        <el-form-item label="确认密码"><el-input v-model="pwd.confirm" type="password" show-password /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="pwdVisible = false">取消</el-button>
        <el-button type="primary" :loading="pwdLoading" @click="changePassword">确定</el-button>
      </template>
    </el-dialog>
  </el-container>
</template>

<script setup>
import { computed, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api'
import { store } from '../store'

const pwdVisible = ref(false)
const pwdLoading = ref(false)
const pwd = reactive({ oldPassword: '', newPassword: '', confirm: '' })

async function changePassword() {
  if (pwd.newPassword !== pwd.confirm) {
    ElMessage.error('两次输入的新密码不一致')
    return
  }
  if (!pwd.newPassword || pwd.newPassword.length < 6) {
    ElMessage.error('新密码至少 6 位')
    return
  }
  pwdLoading.value = true
  try {
    await http.post('/auth/password', { oldPassword: pwd.oldPassword, newPassword: pwd.newPassword })
    ElMessage.success('密码已修改，请重新登录')
    pwdVisible.value = false
    setTimeout(() => logout(), 800)
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    pwdLoading.value = false
  }
}
const route = useRoute()
const router = useRouter()
const roleText = computed(() => ({ STUDENT: '学生', TEACHER: '教师', ADMIN: '管理员', DEPT: '院系管理员' }[store.user?.role] || ''))

function logout() {
  localStorage.removeItem('lab_token')
  store.setUser(null)
  router.replace('/login')
}
</script>

<style scoped>
.aside { background: #1f2d3d; }
.logo { color: #fff; font-weight: 600; padding: 18px 16px; font-size: 15px; }
.header { background: #fff; display: flex; align-items: center; justify-content: space-between;
  border-bottom: 1px solid #e8eaef; font-weight: 600; }
.right { display: flex; align-items: center; gap: 12px; font-weight: 400; }
</style>
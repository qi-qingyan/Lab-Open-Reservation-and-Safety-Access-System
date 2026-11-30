<template>
  <div>
    <div class="toolbar"><h3 style="margin:0">用户管理</h3><span><el-button @click="exportUsers">导出用户</el-button><el-button type="warning" plain @click="runNoShow">执行爽约判定</el-button><el-button text @click="load">刷新</el-button></span></div>
    <el-table :data="rows" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" width="140" />
      <el-table-column prop="realName" label="姓名" width="140" />
      <el-table-column prop="role" label="角色" width="110" />
      <el-table-column prop="dept" label="院系/班级" />
      <el-table-column prop="creditScore" label="信用分" width="90" />
      <el-table-column label="状态" width="90">
        <template #default="{ row }"><el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '正常' : '停用' }}</el-tag></template>
      </el-table-column>
      <el-table-column label="操作" width="260">
        <template #default="{ row }">
          <el-button size="small" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
          <el-button size="small" type="warning" plain @click="addCredit(row)">+5 信用分</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api'
import { downloadFile } from '../utils/download'

const rows = ref([])

async function load() { rows.value = await http.get('/admin/users') }

async function toggle(row) {
  try {
    await http.post(`/admin/users/${row.id}/status`, { status: row.status === 1 ? 0 : 1 })
    ElMessage.success('已更新')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function addCredit(row) {
  try {
    await http.post(`/admin/users/${row.id}/credit`, { delta: 5, reason: '管理员奖励' })
    ElMessage.success('信用分已调整')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function runNoShow() {
  try {
    const r = await http.post('/admin/noshow/run', {})
    ElMessage.success(`爽约判定完成，本次处理 ${r.handled} 条`)
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function exportUsers() {
  try {
    await downloadFile('/api/export/users', '用户列表.xlsx')
    ElMessage.success('已导出')
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(load)
</script>
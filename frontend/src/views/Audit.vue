<template>
  <div>
    <div class="toolbar">
      <h3 style="margin:0">操作审计日志</h3>
      <span>
        <el-select v-model="filterAction" placeholder="全部动作" clearable style="width:160px" @change="load">
          <el-option v-for="a in actions" :key="a" :label="a" :value="a" />
        </el-select>
        <el-button style="margin-left:8px" @click="exportAudit">导出 Excel</el-button>
        <el-button text @click="load">刷新</el-button>
      </span>
    </div>
    <el-table :data="rows" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="actor" label="操作人" width="130" />
      <el-table-column prop="action" label="动作" width="150">
        <template #default="{ row }"><el-tag size="small" effect="plain">{{ row.action }}</el-tag></template>
      </el-table-column>
      <el-table-column prop="target" label="对象" width="140" />
      <el-table-column prop="detail" label="详情" />
      <el-table-column prop="at" label="时间" width="180" />
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api'
import { downloadFile } from '../utils/download'

const rows = ref([])
const filterAction = ref('')
const actions = ['login', 'register', 'password_change', 'reservation_create', 'reservation_approve',
  'reservation_reject', 'reservation_cancel', 'gate_enter', 'gate_exit', 'noshow_run',
  'user_status', 'credit_adjust', 'export']

async function load() {
  const q = filterAction.value ? `&action=${filterAction.value}` : ''
  rows.value = await http.get(`/audit?limit=200${q}`)
}

async function exportAudit() {
  try {
    await downloadFile('/api/export/audit', '审计日志.xlsx')
    ElMessage.success('已导出')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(load)
</script>
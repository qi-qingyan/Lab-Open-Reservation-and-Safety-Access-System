<template>
  <div>
    <div class="card" style="margin-bottom:16px">
      <h3 style="margin-top:0">门禁扫码核验（模拟闸机）</h3>
      <p class="muted">扫码后系统会校验：凭证有效 → 当天有已批准预约 → 当前时间在时段内（提前 15 分钟 / 结束后 30 分钟）→ 自动签到放行。</p>
      <el-form :inline="true">
        <el-form-item label="准入凭证号">
          <el-input v-model="permitNo" placeholder="如 PABCDEFGHJK" style="width:220px" />
        </el-form-item>
        <el-form-item label="闸机">
          <el-input v-model="gateName" style="width:140px" />
        </el-form-item>
        <el-form-item label="设备密钥">
          <el-input v-model="gateKey" style="width:200px" show-password />
        </el-form-item>
        <el-form-item><el-button type="primary" :loading="loading" @click="scan">模拟进入</el-button><el-button type="warning" plain :loading="loading" @click="exit">模拟离场</el-button></el-form-item>
      </el-form>

      <el-alert v-if="result" :type="result.allowed ? 'success' : 'error'" :closable="false" show-icon>
        <template #title>{{ result.allowed ? '✅ 放行' : '⛔ 拒绝' }}</template>
        <div v-if="result.allowed && result.mode === 'exit'">
          用户：{{ result.userName }} ｜ 本次机时：{{ result.minutes }} 分钟
          <span v-if="result.overtime">（超时，已扣信用分）</span>
        </div>
        <div v-else-if="result.allowed">
          用户：{{ result.userName }} ｜ 实验室：{{ result.labName }} ｜ 时段：{{ result.slot }}
          ｜ 已自动签到（登记 ID {{ result.usageId }}）
        </div>
        <div v-else>原因：{{ result.reason }}</div>
      </el-alert>
    </div>

    <div class="toolbar" v-if="store.isStaff">
      <h3 style="margin:0">最近门禁记录</h3>
      <el-button text @click="loadLogs">刷新</el-button>
    </div>
    <el-table v-if="store.isStaff" :data="logs" stripe>
      <el-table-column prop="at" label="时间" width="180" />
      <el-table-column prop="permitNo" label="凭证号" width="160" />
      <el-table-column label="动作" width="90">
        <template #default="{ row }">
          <el-tag :type="row.action === 'ENTER' ? 'success' : 'danger'" size="small">{{ row.action }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column prop="reason" label="说明" />
      <el-table-column prop="gateKey" label="闸机" width="110" />
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api'
import { store } from '../store'

const permitNo = ref('')
const gateName = ref('GATE-3F')
const gateKey = ref(localStorage.getItem('lab_gate_key') || 'LAB-GATE-DEMO-KEY')
const loading = ref(false)
const result = ref(null)
const logs = ref([])

async function exit() {
  loading.value = true
  try {
    localStorage.setItem('lab_gate_key', gateKey.value)
    const r = await http.post('/gate/exit', { permitNo: permitNo.value.trim() }, {
      headers: { 'X-Gate-Key': gateKey.value, 'X-Gate-Name': gateName.value }
    })
    result.value = { ...r, mode: 'exit' }
    if (store.isStaff) await loadLogs()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function scan() {
  loading.value = true
  try {
    localStorage.setItem('lab_gate_key', gateKey.value)
    result.value = await http.post('/gate/scan', { permitNo: permitNo.value.trim() }, {
      headers: { 'X-Gate-Key': gateKey.value, 'X-Gate-Name': gateName.value }
    })
    if (store.isStaff) await loadLogs()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    loading.value = false
  }
}

async function loadLogs() {
  try { logs.value = await http.get('/gate/logs?limit=50') } catch { /* 权限不足忽略 */ }
}

onMounted(() => { if (store.isStaff) loadLogs() })
</script>
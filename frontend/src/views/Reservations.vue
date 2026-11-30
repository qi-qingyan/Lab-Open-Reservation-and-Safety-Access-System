<template>
  <div>
    <div class="card" style="margin-bottom:16px">
      <h3 style="margin-top:0">提交预约</h3>
      <el-form :inline="true">
        <el-form-item label="实验室">
          <el-select v-model="form.labId" style="width:200px" @change="onLabChange">
            <el-option v-for="l in labs" :key="l.id" :label="l.name" :value="l.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="日期">
          <el-date-picker v-model="form.day" type="date" value-format="YYYY-MM-DD" :disabled-date="disabledDate" />
        </el-form-item>
        <el-form-item label="开始"><el-time-select v-model="form.startTime" start="07:00" step="00:30" end="22:30" /></el-form-item>
        <el-form-item label="结束"><el-time-select v-model="form.endTime" start="07:30" step="00:30" end="23:00" /></el-form-item>
        <el-form-item label="用途"><el-input v-model="form.purpose" style="width:220px" /></el-form-item>
        <el-form-item><el-button type="primary" @click="submit">提交预约</el-button></el-form-item>
      </el-form>
      <p class="muted">规则：不能预约过去、最多提前 30 天、单次 ≥30 分钟；需考试的实验室必须先取得准入凭证。</p>
    </div>

    <div class="toolbar">
      <h3 style="margin:0">我的预约</h3>
      <span>
        <el-button v-if="store.isStaff" size="small" @click="exportReservations">导出预约记录</el-button>
        <el-button v-if="store.isStaff" size="small" @click="exportUsage">导出使用登记</el-button>
        <el-button text @click="load">刷新</el-button>
      </span>
    </div>
    <el-table :data="rows" stripe>
      <el-table-column prop="labId" label="实验室" width="90">
        <template #default="{ row }">{{ labName(row.labId) }}</template>
      </el-table-column>
      <el-table-column label="时段" width="200">
        <template #default="{ row }">{{ row.reserveDate }} {{ row.startTime }}–{{ row.endTime }}</template>
      </el-table-column>
      <el-table-column prop="purpose" label="用途" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }"><StatusTag :status="row.status" /></template>
      </el-table-column>
      <el-table-column label="操作" width="230">
        <template #default="{ row }">
          <el-button size="small" v-if="row.status === 'APPROVED'" @click="checkin(row)">签到</el-button>
          <el-button size="small" type="warning" v-if="row.status === 'APPROVED'" @click="checkout(row)">签退</el-button>
          <el-button size="small" type="danger" plain v-if="['PENDING','APPROVED'].includes(row.status)" @click="cancel(row)">取消</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api'
import { store } from '../store'
import { downloadFile } from '../utils/download'
import StatusTag from '../components/StatusTag.vue'

const route = useRoute()
const labs = ref([])
const rows = ref([])
const today = new Date().toISOString().slice(0, 10)
const form = reactive({ labId: null, day: today, startTime: '14:00', endTime: '16:00', purpose: '' })

const statusText = (s) => ({ PENDING: '待审批', APPROVED: '已通过', REJECTED: '已驳回', CANCELLED: '已取消', FINISHED: '已结束', MISSED: '爽约' }[s] || s)
const tagType = (s) => ({ PENDING: 'warning', APPROVED: 'success', REJECTED: 'danger', CANCELLED: 'info', FINISHED: 'info', MISSED: 'danger' }[s])
const labName = (id) => labs.value.find((l) => l.id === id)?.name || id

function disabledDate(d) {
  const todayDate = new Date(); todayDate.setHours(0, 0, 0, 0)
  const max = new Date(todayDate); max.setDate(max.getDate() + 30)
  return d < todayDate || d > max
}

async function load() {
  labs.value = await http.get('/labs')
  rows.value = await http.get('/reservations?scope=mine')
  if (route.query.labId) form.labId = Number(route.query.labId)
  else if (labs.value.length) form.labId = labs.value[0].id
}

function onLabChange(id) {
  const lab = labs.value.find((l) => l.id === id)
  if (lab?.needExam === 1) ElMessage.info('该实验室需要先通过安全考试并取得准入凭证')
}

async function submit() {
  try {
    await http.post('/reservations', form)
    ElMessage.success('已提交，等待审批')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function cancel(row) {
  try { await http.post(`/reservations/${row.id}/cancel`); ElMessage.success('已取消'); await load() } catch (e) { ElMessage.error(e.message) }
}

async function checkin(row) {
  try { await http.post('/usage/checkin', { reservationId: row.id }); ElMessage.success('签到成功'); await load() } catch (e) { ElMessage.error(e.message) }
}

async function checkout(row) {
  try {
    const r = await http.post('/usage/checkout', { reservationId: row.id })
    ElMessage.success(`签退成功，本次 ${r.minutes} 分钟${r.overtime ? '（超时已扣信用分）' : ''}`)
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function exportReservations() {
  try {
    await downloadFile('/api/export/reservations', '预约记录.xlsx')
    ElMessage.success('已导出')
  } catch (e) { ElMessage.error(e.message) }
}

async function exportUsage() {
  try {
    await downloadFile('/api/export/usage', '使用登记.xlsx')
    ElMessage.success('已导出')
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(load)
</script>
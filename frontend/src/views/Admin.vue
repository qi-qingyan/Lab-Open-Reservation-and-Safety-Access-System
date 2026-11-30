<template>
  <div>
    <div class="toolbar">
      <h3 style="margin:0">用户管理</h3>
      <span>
        <el-button @click="exportUsers">导出用户</el-button>
        <el-button type="warning" plain @click="runNoShow">执行爽约判定</el-button>
        <el-button text @click="load">刷新</el-button>
      </span>
    </div>

    <el-table :data="rows" stripe>
      <el-table-column prop="id" label="ID" width="70" />
      <el-table-column prop="username" label="用户名" width="130" />
      <el-table-column prop="realName" label="姓名" width="120" />
      <el-table-column prop="role" label="角色" width="100">
        <template #default="{ row }">{{ roleText(row.role) }}</template>
      </el-table-column>
      <el-table-column prop="dept" label="院系/班级" />
      <el-table-column label="信用分" width="110">
        <template #default="{ row }">
          <el-tag :type="creditType(row.creditScore)" size="small">{{ row.creditScore }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="90">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="360">
        <template #default="{ row }">
          <el-button size="small" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
          <el-button size="small" type="success" plain @click="quickCredit(row, 5, '管理员奖励')">+5</el-button>
          <el-button size="small" type="danger" plain @click="quickCredit(row, -5, '违规扣分')">-5</el-button>
          <el-button size="small" type="primary" plain @click="openAdjust(row)">调整</el-button>
        </template>
      </el-table-column>
    </el-table>

    <el-dialog v-model="adjustVisible" title="调整信用分" width="420px">
      <el-form label-width="90px">
        <el-form-item label="用户">
          <span>{{ adjusting?.realName }}（{{ adjusting?.username }}）当前 {{ adjusting?.creditScore }} 分</span>
        </el-form-item>
        <el-form-item label="变动分值">
          <el-input-number v-model="adjustForm.delta" :min="-100" :max="100" :step="5" style="width:160px" />
          <span class="muted" style="margin-left:8px">负数表示扣分，范围 -100 ~ 100</span>
        </el-form-item>
        <el-form-item label="原因">
          <el-select v-model="adjustForm.reason" allow-create filterable placeholder="选择或输入原因" style="width:100%">
            <el-option v-for="r in reasons" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="调整后">
          <strong>{{ previewScore }} 分</strong>
          <span v-if="previewScore < 60" class="muted" style="margin-left:8px">低于 60 分将无法预约</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="adjustLoading" @click="submitAdjust">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api'
import { downloadFile } from '../utils/download'
import { roleText } from '../utils/format'

const rows = ref([])
const adjustVisible = ref(false)
const adjustLoading = ref(false)
const adjusting = ref(null)
const adjustForm = reactive({ delta: -5, reason: '违规扣分' })
const reasons = ['违规扣分', '爽约补扣', '损坏设备', '超时未离场', '管理员奖励', '申诉恢复']

const previewScore = computed(() => {
  if (!adjusting.value) return 0
  const v = Number(adjusting.value.creditScore) + Number(adjustForm.delta || 0)
  return Math.max(0, Math.min(100, v))
})

function creditType(score) {
  if (score >= 90) return 'success'
  if (score >= 60) return 'warning'
  return 'danger'
}

async function load() { rows.value = await http.get('/admin/users') }

async function toggle(row) {
  try {
    await http.post(`/admin/users/${row.id}/status`, { status: row.status === 1 ? 0 : 1 })
    ElMessage.success('已更新')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function quickCredit(row, delta, reason) {
  try {
    const r = await http.post(`/admin/users/${row.id}/credit`, { delta, reason })
    ElMessage.success(`${row.realName} 信用分 → ${r.creditScore}`)
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

function openAdjust(row) {
  adjusting.value = row
  adjustForm.delta = -5
  adjustForm.reason = '违规扣分'
  adjustVisible.value = true
}

async function submitAdjust() {
  if (!adjusting.value) return
  adjustLoading.value = true
  try {
    const r = await http.post(`/admin/users/${adjusting.value.id}/credit`, {
      delta: adjustForm.delta,
      reason: adjustForm.reason || '管理员调整'
    })
    ElMessage.success(`${adjusting.value.realName} 信用分 → ${r.creditScore}`)
    adjustVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    adjustLoading.value = false
  }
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

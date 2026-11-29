<template>
  <div>
    <div class="toolbar"><h3 style="margin:0">待审批预约</h3><el-button text @click="load">刷新</el-button></div>
    <el-table :data="rows" stripe>
      <el-table-column prop="userId" label="申请人 ID" width="110" />
      <el-table-column label="实验室">
        <template #default="{ row }">{{ labName(row.labId) }}</template>
      </el-table-column>
      <el-table-column label="时段" width="210">
        <template #default="{ row }">{{ row.reserveDate }} {{ row.startTime }}–{{ row.endTime }}</template>
      </el-table-column>
      <el-table-column prop="purpose" label="用途" />
      <el-table-column label="操作" width="180">
        <template #default="{ row }">
          <el-button size="small" type="primary" @click="decide(row, 'approve')">通过</el-button>
          <el-button size="small" type="danger" plain @click="decide(row, 'reject')">驳回</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api'

const rows = ref([])
const labs = ref([])
const labName = (id) => labs.value.find((l) => l.id === id)?.name || id

async function load() {
  labs.value = await http.get('/labs')
  rows.value = await http.get('/reservations?scope=pending')
}

async function decide(row, action) {
  try {
    await http.post(`/reservations/${row.id}/decision`, { action })
    ElMessage.success(action === 'approve' ? '已通过' : '已驳回')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(load)
</script>
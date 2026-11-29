<template>
  <div>
    <div class="toolbar"><h3 style="margin:0">使用登记（机时）</h3><el-button text @click="load">刷新</el-button></div>
    <el-table :data="rows" stripe>
      <el-table-column prop="reservationId" label="预约 ID" width="100" />
      <el-table-column label="实验室"><template #default="{ row }">{{ labName(row.labId) }}</template></el-table-column>
      <el-table-column prop="checkinAt" label="签到时间" width="180" />
      <el-table-column prop="checkoutAt" label="签退时间" width="180" />
      <el-table-column label="时长" width="100">
        <template #default="{ row }">{{ row.minutes == null ? '进行中' : row.minutes + ' 分钟' }}</template>
      </el-table-column>
      <el-table-column label="超时" width="80">
        <template #default="{ row }"><el-tag v-if="row.overtime === 1" type="danger" size="small">超时</el-tag></template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import http from '../api'

const rows = ref([]); const labs = ref([])
const labName = (id) => labs.value.find((l) => l.id === id)?.name || id

async function load() {
  labs.value = await http.get('/labs')
  rows.value = await http.get('/usage/mine')
}
onMounted(load)
</script>
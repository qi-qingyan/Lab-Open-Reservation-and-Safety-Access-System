<template>
  <div>
    <div class="card" style="margin-bottom:16px">
      <h3 style="margin-top:0">故障报修</h3>
      <el-form :inline="true">
        <el-form-item label="实验室">
          <el-select v-model="form.labId" style="width:200px">
            <el-option v-for="l in labs" :key="l.id" :label="l.name" :value="l.id" />
          </el-select>
        </el-form-item>
        <el-form-item label="描述"><el-input v-model="form.description" style="width:320px" placeholder="如 3 号实验台无法开机" /></el-form-item>
        <el-form-item><el-button type="primary" @click="submit">提交报修</el-button></el-form-item>
      </el-form>
    </div>

    <div class="toolbar"><h3 style="margin:0">报修记录</h3><el-button text @click="load">刷新</el-button></div>
    <el-table :data="rows" stripe>
      <el-table-column label="实验室"><template #default="{ row }">{{ labName(row.labId) }}</template></el-table-column>
      <el-table-column prop="description" label="描述" />
      <el-table-column prop="createdAt" label="提交时间" width="180" />
      <el-table-column label="状态" width="110">
        <template #default="{ row }">
          <el-tag :type="{ OPEN: 'warning', HANDLING: '', FIXED: 'success' }[row.status]" size="small">
            {{ { OPEN: '待处理', HANDLING: '处理中', FIXED: '已修复' }[row.status] }}
          </el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="120" v-if="store.isStaff">
        <template #default="{ row }">
          <el-button size="small" v-if="row.status !== 'FIXED'" @click="fix(row)">标记修复</el-button>
        </template>
      </el-table-column>
    </el-table>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api'
import { store } from '../store'

const labs = ref([]); const rows = ref([])
const form = reactive({ labId: null, description: '' })
const labName = (id) => labs.value.find((l) => l.id === id)?.name || id

async function load() {
  labs.value = await http.get('/labs')
  if (!form.labId && labs.value.length) form.labId = labs.value[0].id
  rows.value = await http.get('/faults')
}

async function submit() {
  try {
    await http.post('/faults', form)
    ElMessage.success('已提交报修')
    form.description = ''
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function fix(row) {
  try {
    await http.post(`/faults/${row.id}/handle`, { status: 'FIXED', note: '管理员标记修复' })
    ElMessage.success('已标记修复')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(load)
</script>
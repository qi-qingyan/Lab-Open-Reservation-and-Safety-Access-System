<template>
  <div>
    <div class="toolbar">
      <span class="muted">共 {{ labs.length }} 间实验室</span>
      <el-button v-if="store.isAdmin" type="primary" @click="dialog = true">新增实验室</el-button>
    </div>

    <el-row :gutter="14">
      <el-col :span="12" v-for="lab in labs" :key="lab.id" style="margin-bottom:14px">
        <div class="card">
          <div style="display:flex;justify-content:space-between;align-items:center">
            <strong>{{ lab.name }}</strong>
            <el-tag :type="riskType(lab.riskLevel)" size="small">{{ riskText(lab.riskLevel) }}</el-tag>
          </div>
          <div class="muted" style="margin:8px 0">
            {{ lab.location }} · 容量 {{ lab.capacity }} 人 · 开放 {{ lab.openFrom }}–{{ lab.openTo }}
            <span v-if="lab.needExam === 1"> · 需通过安全考试</span>
          </div>
          <el-button size="small" type="primary" plain @click="goReserve(lab)">预约</el-button>
        </div>
      </el-col>
    </el-row>

    <el-dialog v-model="dialog" title="新增实验室" width="460px">
      <el-form label-width="90px">
        <el-form-item label="名称"><el-input v-model="form.name" /></el-form-item>
        <el-form-item label="位置"><el-input v-model="form.location" /></el-form-item>
        <el-form-item label="容量"><el-input-number v-model="form.capacity" :min="1" /></el-form-item>
        <el-form-item label="风险等级">
          <el-select v-model="form.riskLevel">
            <el-option :value="1" label="普通" /><el-option :value="2" label="中危" /><el-option :value="3" label="高危" />
          </el-select>
        </el-form-item>
        <el-form-item label="开放时间">
          <el-input v-model="form.openFrom" style="width:90px" /> -
          <el-input v-model="form.openTo" style="width:90px" />
        </el-form-item>
        <el-form-item label="需考试"><el-switch v-model="form.needExamBool" /></el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="dialog = false">取消</el-button>
        <el-button type="primary" @click="createLab">保存</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRouter } from 'vue-router'
import { ElMessage } from 'element-plus'
import http from '../api'
import { store } from '../store'

const router = useRouter()
const labs = ref([])
const dialog = ref(false)
const form = reactive({ name: '', location: '', capacity: 20, riskLevel: 1, openFrom: '08:00', openTo: '22:00', needExamBool: false })

const riskText = (r) => ({ 1: '普通', 2: '中危', 3: '高危' }[r] || r)
const riskType = (r) => ({ 1: 'success', 2: 'warning', 3: 'danger' }[r])

async function load() { labs.value = await http.get('/labs') }

function goReserve(lab) { router.push({ path: '/reservations', query: { labId: lab.id } }) }

async function createLab() {
  try {
    await http.post('/labs', { ...form, needExam: form.needExamBool ? 1 : 0 })
    ElMessage.success('已新增')
    dialog.value = false
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(load)
</script>
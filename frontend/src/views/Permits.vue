<template>
  <div>
    <div class="toolbar"><h3 style="margin:0">我的准入凭证</h3><el-button text @click="load">刷新</el-button></div>
    <el-row :gutter="14">
      <el-col :span="8" v-for="p in rows" :key="p.id" style="margin-bottom:14px">
        <div class="card" style="text-align:center">
          <div style="font-weight:600">{{ labName(p.labId) }}</div>
          <el-tag :type="p.status === 'VALID' ? 'success' : 'info'" size="small" style="margin:6px 0">{{ p.status }}</el-tag>
          <div style="font-family:monospace;font-size:15px;letter-spacing:1px;margin:8px 0">{{ p.permitNo }}</div>
          <img v-if="qrcodes[p.permitNo]" :src="qrcodes[p.permitNo]" style="width:150px;height:150px" />
          <div class="muted">{{ p.expireAt }} 过期</div>
        </div>
      </el-col>
    </el-row>
    <el-empty v-if="!rows.length" description="还没有凭证，请先在「安全考试」通过考试" />
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http from '../api'

const rows = ref([]); const labs = ref([]); const qrcodes = reactive({})
const labName = (id) => labs.value.find((l) => l.id === id)?.name || id

async function load() {
  labs.value = await http.get('/labs')
  rows.value = await http.get('/permits')
  for (const p of rows.value) {
    if (!qrcodes[p.permitNo]) {
      const res = await fetch(`/api/permits/${p.permitNo}/qrcode`, {
        headers: { Authorization: `Bearer ${localStorage.getItem('lab_token')}` }
      })
      if (res.ok) qrcodes[p.permitNo] = URL.createObjectURL(await res.blob())
    }
  }
}

onMounted(load)
</script>
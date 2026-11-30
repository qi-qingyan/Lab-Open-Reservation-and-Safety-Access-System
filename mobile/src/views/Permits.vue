<template>
  <div>
    <van-empty v-if="!rows.length" description="还没有凭证，先去「安全考试」通过考试" />
    <div class="card" v-for="p in rows" :key="p.id">
      <div class="row">
        <strong>{{ labName(p.labId) }}</strong>
        <van-tag :type="p.status === 'VALID' ? 'success' : 'default'">{{ p.status }}</van-tag>
      </div>
      <div class="qr-box" v-if="qrcodes[p.permitNo]">
        <img :src="qrcodes[p.permitNo]" alt="准入二维码" />
      </div>
      <div style="text-align:center; font-family: monospace; font-size: 16px; letter-spacing: 1px">
        {{ p.permitNo }}
      </div>
      <div class="muted" style="text-align:center; margin-top:6px">{{ p.expireAt }} 过期</div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import http from '../api'

const rows = ref([])
const labs = ref([])
const qrcodes = reactive({})
const labName = (id) => labs.value.find((l) => l.id === id)?.name || id

async function loadQr(permitNo) {
  const res = await fetch(`/api/permits/${permitNo}/qrcode`, {
    headers: { Authorization: `Bearer ${localStorage.getItem('lab_token')}` }
  })
  if (res.ok) qrcodes[permitNo] = URL.createObjectURL(await res.blob())
}

onMounted(async () => {
  labs.value = await http.get('/labs')
  rows.value = await http.get('/permits')
  for (const p of rows.value) await loadQr(p.permitNo)
})
</script>
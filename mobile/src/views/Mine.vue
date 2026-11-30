<template>
  <div>
    <van-pull-refresh v-model="refreshing" @refresh="load">
      <van-empty v-if="!rows.length" description="还没有预约" />
      <div class="card" v-for="r in rows" :key="r.id">
        <div class="row">
          <strong>{{ labName(r.labId) }}</strong>
          <van-tag :type="statusTagType(r.status)">{{ statusText(r.status) }}</van-tag>
        </div>
        <div class="muted" style="margin:6px 0">
          {{ r.reserveDate }} {{ r.startTime }}–{{ r.endTime }}
        </div>
        <div class="muted" v-if="r.purpose">用途：{{ r.purpose }}</div>

        <div class="row" style="margin-top:10px">
          <div></div>
          <div class="tag-group">
            <van-button v-if="r.status === 'APPROVED'" size="small" type="primary" plain @click="checkin(r)">签到</van-button>
            <van-button v-if="r.status === 'APPROVED'" size="small" type="warning" plain @click="checkout(r)">签退</van-button>
            <van-button v-if="['PENDING', 'APPROVED'].includes(r.status)" size="small" type="danger" plain @click="cancel(r)">取消</van-button>
          </div>
        </div>
      </div>
    </van-pull-refresh>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { showToast, showConfirmDialog } from 'vant'
import http from '../api'
import { statusText, statusTagType } from '../utils/risk'

const rows = ref([])
const labs = ref([])
const refreshing = ref(false)

const labName = (id) => labs.value.find((l) => l.id === id)?.name || id

async function load() {
  refreshing.value = true
  try {
    labs.value = await http.get('/labs')
    rows.value = await http.get('/reservations?scope=mine')
  } finally {
    refreshing.value = false
  }
}

async function cancel(r) {
  try {
    await showConfirmDialog({ title: '取消预约', message: '确定取消这条预约吗？' })
  } catch { return }
  try {
    await http.post(`/reservations/${r.id}/cancel`)
    showToast('已取消')
    await load()
  } catch (e) { showToast(e.message) }
}

async function checkin(r) {
  try {
    await http.post('/usage/checkin', { reservationId: r.id })
    showToast({ message: '签到成功', type: 'success' })
    await load()
  } catch (e) { showToast(e.message) }
}

async function checkout(r) {
  try {
    const res = await http.post('/usage/checkout', { reservationId: r.id })
    showToast({ message: `签退成功，${res.minutes} 分钟${res.overtime ? '（超时扣分）' : ''}`, type: 'success' })
    await load()
  } catch (e) { showToast(e.message) }
}

onMounted(load)
</script>
<template>
  <div>
    <div class="grid grid-4" style="margin-bottom:16px">
      <div class="card" v-for="s in cards" :key="s.label">
        <div class="stat-num">{{ s.value }}</div>
        <div class="stat-label">{{ s.label }}</div>
      </div>
    </div>

    <div class="grid" style="grid-template-columns: 1fr 1fr">
      <div class="card">
        <h3 style="margin-top:0">近 14 天预约趋势</h3>
        <div ref="trendRef" style="height:260px"></div>
      </div>
      <div class="card">
        <h3 style="margin-top:0">各实验室预约量</h3>
        <div ref="labRef" style="height:260px"></div>
      </div>
      <div class="card" style="grid-column: span 2">
        <h3 style="margin-top:0">机时统计（分钟 / 月）</h3>
        <div ref="hoursRef" style="height:240px"></div>
      </div>
    </div>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import * as echarts from 'echarts'
import http from '../api'

const cards = ref([])
const trendRef = ref(); const labRef = ref(); const hoursRef = ref()

onMounted(async () => {
  const ov = await http.get('/stats/overview')
  cards.value = [
    { label: '今日预约', value: ov.todayReservations },
    { label: '待审批', value: ov.pending },
    { label: '当前在室', value: ov.ongoing },
    { label: '待处理报修', value: ov.openFaults },
    { label: '实验室', value: ov.labs },
    { label: '累计机时', value: ov.totalHours + ' h' }
  ]

  const trend = await http.get('/stats/trend')
  echarts.init(trendRef.value).setOption({
    grid: { left: 40, right: 20, top: 30, bottom: 30 },
    tooltip: { trigger: 'axis' },
    xAxis: { type: 'category', data: trend.map((t) => t.day) },
    yAxis: { type: 'value' },
    series: [
      { name: '预约', type: 'line', smooth: true, data: trend.map((t) => t.total), areaStyle: {} },
      { name: '通过', type: 'line', smooth: true, data: trend.map((t) => t.approved) }
    ]
  })

  const labs = await http.get('/stats/labs')
  echarts.init(labRef.value).setOption({
    grid: { left: 90, right: 30, top: 20, bottom: 30 },
    tooltip: {},
    xAxis: { type: 'value' },
    yAxis: { type: 'category', data: labs.map((l) => l.name) },
    series: [{ type: 'bar', data: labs.map((l) => l.total), itemStyle: { color: '#409eff' } }]
  })

  const hours = await http.get('/stats/hours')
  echarts.init(hoursRef.value).setOption({
    grid: { left: 50, right: 20, top: 20, bottom: 30 },
    tooltip: {},
    xAxis: { type: 'category', data: hours.map((h) => h.month) },
    yAxis: { type: 'value' },
    series: [{ type: 'bar', data: hours.map((h) => h.minutes), itemStyle: { color: '#67c23a' } }]
  })
})
</script>
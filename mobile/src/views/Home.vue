<template>
  <div>
    <van-notice-bar v-if="store.user" left-icon="info-o"
      :text="`信用分 ${store.user.creditScore} 分${store.user.creditScore < 60 ? '（低于 60 分暂不能预约）' : ''}`" />

    <div class="card" v-for="lab in labs" :key="lab.id">
      <div class="row">
        <div class="card-title">{{ lab.name }}</div>
        <van-tag :type="riskType(lab.riskLevel)">{{ riskText(lab.riskLevel) }}</van-tag>
      </div>
      <div class="muted" style="margin:4px 0 10px">
        {{ lab.location }} · 容量 {{ lab.capacity }} 人 · {{ lab.openFrom }}–{{ lab.openTo }}
      </div>
      <div class="row">
        <div class="tag-group">
          <van-tag v-if="lab.needExam === 1" plain type="danger">需安全考试</van-tag>
          <van-tag v-else plain type="success">直接预约</van-tag>
        </div>
        <van-button size="small" type="primary" round @click="goReserve(lab)">预约</van-button>
      </div>
    </div>

    <van-empty v-if="!labs.length" description="暂无实验室" />
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { useRouter } from 'vue-router'
import http from '../api'
import { store } from '../store'
import { riskText, riskType } from '../utils/risk'

const router = useRouter()
const labs = ref([])

function goReserve(lab) {
  router.push(`/reserve/${lab.id}`)
}

onMounted(async () => {
  labs.value = await http.get('/labs')
})
</script>
<template>
  <div>
    <div class="card">
      <div class="card-title">选择实验室</div>
      <van-radio-group v-model="form.labId">
        <van-cell v-for="lab in labs" :key="lab.id" clickable @click="form.labId = lab.id">
          <template #title>
            <span>{{ lab.name }}</span>
          </template>
          <template #label>
            <span class="muted">{{ lab.location }} · {{ lab.openFrom }}–{{ lab.openTo }}</span>
          </template>
          <template #right-icon>
            <van-radio :name="lab.id" />
          </template>
        </van-cell>
      </van-radio-group>
    </div>

    <div class="card">
      <div class="card-title">预约时段</div>
      <van-cell title="日期" :value="form.day" is-link @click="showDate = true" />
      <van-cell title="开始时间" :value="form.startTime" is-link @click="showStart = true" />
      <van-cell title="结束时间" :value="form.endTime" is-link @click="showEnd = true" />
      <van-field v-model="form.purpose" label="用途" placeholder="如 网络实验课练习" />
    </div>

    <div style="padding: 0 12px 16px">
      <van-button type="primary" block round :loading="loading" @click="submit">提交预约</van-button>
      <p class="muted" style="margin-top:10px">
        规则：最多提前 30 天、单次至少 30 分钟、时段不能重叠；需考试的实验室须先取得准入凭证。
      </p>
    </div>

    <van-popup v-model:show="showDate" position="bottom" round>
      <van-date-picker v-model="dateValue" :min-date="minDate" :max-date="maxDate" title="选择日期" @confirm="onDate" />
    </van-popup>
    <van-popup v-model:show="showStart" position="bottom" round>
      <van-time-picker v-model="startValue" title="开始时间" @confirm="onStart" />
    </van-popup>
    <van-popup v-model:show="showEnd" position="bottom" round>
      <van-time-picker v-model="endValue" title="结束时间" @confirm="onEnd" />
    </van-popup>
  </div>
</template>

<script setup>
import { onMounted, reactive, ref } from 'vue'
import { useRoute, useRouter } from 'vue-router'
import { showToast } from 'vant'
import http from '../api'

const route = useRoute()
const router = useRouter()

const labs = ref([])
const loading = ref(false)
const showDate = ref(false)
const showStart = ref(false)
const showEnd = ref(false)

const now = new Date()
const iso = (d) => d.toISOString().slice(0, 10)
const minDate = new Date(now)
const maxDate = new Date(now.getTime() + 30 * 86400000)

const form = reactive({
  labId: null,
  day: iso(now),
  startTime: '14:00',
  endTime: '16:00',
  purpose: ''
})

const dateValue = ref([String(now.getFullYear()), String(now.getMonth() + 1).padStart(2, '0'), String(now.getDate()).padStart(2, '0')])
const startValue = ref(['14', '00'])
const endValue = ref(['16', '00'])

function onDate({ selectedValues }) {
  form.day = selectedValues.join('-')
  showDate.value = false
}
function onStart({ selectedValues }) {
  form.startTime = selectedValues.join(':')
  showStart.value = false
}
function onEnd({ selectedValues }) {
  form.endTime = selectedValues.join(':')
  showEnd.value = false
}

async function submit() {
  if (!form.labId) return showToast('请选择实验室')
  const toMin = (t) => Number(t.split(':')[0]) * 60 + Number(t.split(':')[1])
  if (toMin(form.startTime) >= toMin(form.endTime)) return showToast('开始时间必须早于结束时间')
  if (toMin(form.endTime) - toMin(form.startTime) < 30) return showToast('单次预约至少 30 分钟')

  loading.value = true
  try {
    await http.post('/reservations', form)
    showToast({ message: '已提交，等待审批', type: 'success' })
    setTimeout(() => router.replace('/mine'), 600)
  } catch (e) {
    showToast({ message: e.message, type: 'fail' })
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  labs.value = await http.get('/labs')
  const q = Number(route.params.labId || 0)
  form.labId = labs.value.some((l) => l.id === q) ? q : labs.value[0]?.id ?? null
})
</script>
<template>
  <div>
    <div class="card" v-if="!questions.length">
      <div class="card-title">安全知识考试</div>
      <p class="muted">通过后自动签发该实验室的准入凭证（有效期 30 天）</p>
      <van-cell title="选择实验室" :value="labName(labId)" is-link @click="showPicker = true" />
      <van-button type="primary" block round style="margin-top:12px" @click="start">开始答题</van-button>
    </div>

    <van-popup v-model:show="showPicker" position="bottom" round>
      <van-picker :columns="labColumns" title="选择实验室" @confirm="onPick" @cancel="showPicker = false" />
    </van-popup>

    <div v-if="questions.length">
      <div class="card" v-for="(q, i) in questions" :key="q.id">
        <div style="font-weight:600; margin-bottom:8px">{{ i + 1 }}. {{ q.question }}</div>
        <van-radio-group v-model="answers[q.id]">
          <van-cell-group inset>
            <van-cell v-for="opt in parseOptions(q.options)" :key="opt.key" clickable @click="answers[q.id] = opt.key">
              <template #title>{{ opt.key }}. {{ opt.text }}</template>
              <template #right-icon><van-radio :name="opt.key" /></template>
            </van-cell>
          </van-cell-group>
        </van-radio-group>
      </div>

      <div style="padding: 0 12px 16px">
        <van-button type="primary" block round :loading="loading" @click="submit">提交答卷</van-button>
      </div>
    </div>

    <van-dialog v-model:show="showResult" :title="result?.passed ? '通过' : '未通过'" show-cancel-button
      :cancel-button-text="'关闭'" confirm-button-text="知道了" @confirm="showResult = false">
      <div style="padding: 16px; text-align: center">
        <div class="big-num">{{ result?.score }} 分</div>
        <p class="muted">答对 {{ result?.correct }} / {{ result?.total }}</p>
        <p v-if="result?.permitNo">凭证号：{{ result.permitNo }}</p>
      </div>
    </van-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, ref } from 'vue'
import { showToast } from 'vant'
import http from '../api'

const labs = ref([])
const labId = ref(null)
const showPicker = ref(false)
const questions = ref([])
const answers = ref({})
const loading = ref(false)
const result = ref(null)
const showResult = ref(false)

const labColumns = computed(() => labs.value.map((l) => ({ text: l.name, value: l.id })))
const labName = (id) => labs.value.find((l) => l.id === id)?.name || '-'
const parseOptions = (json) => { try { return JSON.parse(json) } catch { return [] } }

function onPick({ selectedOptions }) {
  labId.value = selectedOptions[0].value
  showPicker.value = false
}

async function start() {
  questions.value = await http.get('/exam/questions')
  answers.value = {}
}

async function submit() {
  loading.value = true
  try {
    result.value = await http.post('/exam/submit', { labId: labId.value, answers: answers.value })
    showResult.value = true
  } catch (e) {
    showToast(e.message)
  } finally {
    loading.value = false
  }
}

onMounted(async () => {
  labs.value = await http.get('/labs')
  labId.value = labs.value.find((l) => l.needExam === 1)?.id ?? labs.value[0]?.id ?? null
})
</script>
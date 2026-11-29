<template>
  <div>
    <div class="card" style="margin-bottom:16px">
      <h3 style="margin-top:0">安全知识考试</h3>
      <el-form :inline="true">
        <el-form-item label="针对实验室">
          <el-select v-model="labId" style="width:200px">
            <el-option v-for="l in labs" :key="l.id" :label="l.name" :value="l.id" />
          </el-select>
        </el-form-item>
        <el-form-item><el-button type="primary" @click="loadQuestions">开始答题</el-button></el-form-item>
      </el-form>
      <p class="muted">题目 6 道，正确率 ≥ 80% 通过；通过后自动签发该实验室的准入凭证（有效期 30 天）。</p>
    </div>

    <div class="card" v-if="questions.length">
      <div v-for="(q, i) in questions" :key="q.id" style="margin-bottom:18px">
        <div style="font-weight:600;margin-bottom:8px">{{ i + 1 }}. {{ q.question }}</div>
        <el-radio-group v-model="answers[q.id]">
          <el-radio v-for="opt in parseOptions(q.options)" :key="opt.key" :value="opt.key">{{ opt.key }}. {{ opt.text }}</el-radio>
        </el-radio-group>
      </div>
      <el-button type="primary" @click="submit">提交答卷</el-button>
    </div>

    <el-card v-if="result" style="margin-top:16px">
      <h3 style="margin-top:0">{{ result.passed ? '✅ 通过' : '❌ 未通过' }}</h3>
      <p>得分：{{ result.score }}（{{ result.correct }}/{{ result.total }}）</p>
      <p v-if="result.permitNo">准入凭证：<strong>{{ result.permitNo }}</strong>（{{ result.permitExpireAt }} 过期）</p>
      <p v-else class="muted">未达到 80 分，请复习后重考。</p>
    </el-card>
  </div>
</template>

<script setup>
import { onMounted, ref } from 'vue'
import { ElMessage } from 'element-plus'
import http from '../api'

const labs = ref([]); const labId = ref(null)
const questions = ref([]); const answers = ref({}); const result = ref(null)

const parseOptions = (json) => { try { return JSON.parse(json) } catch { return [] } }

async function loadQuestions() {
  questions.value = await http.get('/exam/questions')
  answers.value = {}
  result.value = null
}

async function submit() {
  try {
    result.value = await http.post('/exam/submit', { labId: labId.value, answers: answers.value })
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(async () => {
  labs.value = await http.get('/labs')
  labId.value = labs.value.find((l) => l.needExam === 1)?.id || labs.value[0]?.id
})
</script>
<template>
  <div>
    <div class="toolbar">
      <h3 style="margin:0">用户管理</h3>
      <span>
        <el-input v-model="keyword" placeholder="搜索姓名 / 用户名 / 班级" clearable
                  style="width:240px;margin-right:8px" @keyup.enter="load" @clear="load" />
        <el-button style="margin-right:8px" @click="load">搜索</el-button>
        <el-button type="success" plain @click="openCreate">新增学生</el-button>
        <el-button type="primary" plain @click="importVisible = true">导入学生（Excel）</el-button>
        <el-badge v-if="store.isAdmin" :value="pendingCount" :hidden="pendingCount === 0" style="margin-left:8px">
          <el-button type="warning" plain @click="openAudit">注册审核</el-button>
        </el-badge>
        <el-button v-if="store.isAdmin" type="info" plain @click="openRecycle">回收站</el-button>
        <el-button v-if="store.isAdmin" @click="exportUsers">导出用户</el-button>
        <el-button v-if="selected.length" type="primary" plain @click="openBatch">
          批量设置班级（{{ selected.length }}）
        </el-button>
        <el-button v-if="store.isAdmin" type="warning" plain @click="runNoShow">执行爽约判定</el-button>
        <el-button v-if="store.isAdmin" type="success" plain @click="seedDemo">生成演示数据</el-button>
        <el-button text @click="load">刷新</el-button>
      </span>
    </div>

    <el-alert v-if="scope === 'CLASS'" type="warning" :closable="false" show-icon style="margin-bottom:12px"
      :title="'当前数据范围：' + scopeName + '（' + (teacherDept || '未设置班级') + '）—— 你只能查看和修改本班学生'" />
    <el-alert v-else type="info" :closable="false" show-icon style="margin-bottom:12px"
      title="当前数据范围：全部用户（管理员可查看与修改所有人）" />

    <el-table :data="rows" stripe @selection-change="onSelect">
      <el-table-column type="selection" width="46" :selectable="(row) => row.role !== 'ADMIN' && row.role !== 'DEPT'" />
      <el-table-column prop="id" label="ID" width="64" />
      <el-table-column prop="username" label="用户名" width="120" />
      <el-table-column prop="realName" label="姓名" width="110" />
      <el-table-column prop="role" label="角色" width="100">
        <template #default="{ row }">{{ roleText(row.role) }}</template>
      </el-table-column>
      <el-table-column label="院系/班级" min-width="200">
        <template #default="{ row }">
          <span v-if="row.dept">{{ row.dept }}</span>
          <span v-else class="muted">未设置</span>
          <el-button link type="primary" size="small" style="margin-left:8px" @click="openDept(row)">设置</el-button>
        </template>
      </el-table-column>
      <el-table-column label="信用分" width="100">
        <template #default="{ row }">
          <el-tag :type="creditType(row.creditScore)" size="small">{{ row.creditScore }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="状态" width="86">
        <template #default="{ row }">
          <el-tag :type="row.status === 1 ? 'success' : 'info'" size="small">{{ row.status === 1 ? '正常' : '停用' }}</el-tag>
        </template>
      </el-table-column>
      <el-table-column label="操作" width="520">
        <template #default="{ row }">
          <el-button v-if="store.isStaff" size="small" type="primary" plain @click="openEdit(row)">编辑</el-button>
          <el-button v-if="store.isStaff" size="small" type="danger" plain @click="removeUser(row)">删除</el-button>
          <el-button v-if="store.isStaff" size="small" @click="toggle(row)">{{ row.status === 1 ? '停用' : '启用' }}</el-button>
          <el-button v-if="store.isStaff" size="small" type="warning" plain @click="resetPassword(row)">重置密码</el-button>
          <el-button v-if="store.isStaff" size="small" type="success" plain @click="quickCredit(row, 5, '奖励')">+5</el-button>
          <el-button v-if="store.isStaff" size="small" type="danger" plain @click="quickCredit(row, -5, '违规扣分')">-5</el-button>
        </template>
      </el-table-column>
    </el-table>

    <!-- 回收站 -->
    <el-dialog v-model="recycleVisible" title="回收站（已删除的学生）" width="640px">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
        title="删除是逻辑删除，数据仍保留；在这里可以恢复账号（密码沿用删除前，或由管理员重置）。" />
      <el-table :data="recycleList" size="small" max-height="360">
        <el-table-column prop="id" label="ID" width="70" />
        <el-table-column prop="username" label="用户名/学号" width="150" />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column prop="dept" label="班级" />
        <el-table-column label="操作" width="120">
          <template #default="{ row }">
            <el-button size="small" type="success" @click="restoreUser(row)">恢复</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!recycleList.length" description="回收站是空的" />
      <template #footer>
        <el-button @click="recycleVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 注册审核 -->
    <el-dialog v-model="auditVisible" title="教师注册审核" width="620px">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
        title="教师自助注册后处于待审核状态，通过后才能登录；驳回则账号停用。" />
      <el-table :data="pendingList" size="small" max-height="360">
        <el-table-column prop="username" label="用户名" width="150" />
        <el-table-column prop="realName" label="姓名" width="110" />
        <el-table-column label="角色" width="90">
          <template #default="{ row }">{{ roleText(row.role) }}</template>
        </el-table-column>
        <el-table-column prop="createdAt" label="注册时间" width="180" />
        <el-table-column label="操作" width="170">
          <template #default="{ row }">
            <el-button size="small" type="success" @click="approveUser(row)">通过</el-button>
            <el-button size="small" type="danger" plain @click="rejectUser(row)">驳回</el-button>
          </template>
        </el-table-column>
      </el-table>
      <el-empty v-if="!pendingList.length" description="暂无待审核账号" />
      <template #footer>
        <el-button @click="auditVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 新增 / 编辑学生 -->
    <el-dialog v-model="userVisible" :title="userForm.id ? '编辑学生' : '新增学生'" width="480px">
      <el-form label-width="90px">
        <el-form-item label="学号">
          <el-input v-model="userForm.username" placeholder="3~32 位字母、数字或下划线" maxlength="32" />
        </el-form-item>
        <el-form-item label="姓名">
          <el-input v-model="userForm.realName" placeholder="学生真实姓名" maxlength="32" />
        </el-form-item>
        <el-form-item label="班级">
          <el-select v-if="store.isAdmin" v-model="userForm.dept" allow-create filterable clearable
                     placeholder="选择或输入班级" style="width:100%">
            <el-option v-for="d in deptOptions" :key="d" :label="d" :value="d" />
          </el-select>
          <el-tag v-else type="info">{{ teacherDept || '未设置班级' }}</el-tag>
        </el-form-item>
        <el-form-item v-if="store.isAdmin" label="角色">
          <el-select v-model="userForm.role" style="width:100%">
            <el-option label="学生" value="STUDENT" />
            <el-option label="教师" value="TEACHER" />
          </el-select>
        </el-form-item>
        <el-form-item :label="userForm.id ? '重置密码' : '初始密码'">
          <el-input v-model="userForm.password" :placeholder="userForm.id ? '留空则不修改' : '留空默认 123456'" show-password />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="userVisible = false">取消</el-button>
        <el-button type="primary" :loading="userSaving" @click="saveUser">保存</el-button>
      </template>
    </el-dialog>

    <!-- 单个用户设置院系班级 -->
    <el-dialog v-model="deptVisible" title="设置院系 / 班级" width="440px">
      <el-form label-width="80px">
        <el-form-item label="用户">
          <span>{{ deptTarget?.realName }}（{{ deptTarget?.username }}）</span>
        </el-form-item>
        <el-form-item label="院系班级">
          <el-input v-model="deptForm.dept" placeholder="如 计算机应用工程专升本2班" maxlength="60" show-word-limit />
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="deptVisible = false">取消</el-button>
        <el-button type="primary" :loading="deptLoading" @click="submitDept">保存</el-button>
      </template>
    </el-dialog>

    <!-- 批量设置班级 -->
    <el-dialog v-model="batchVisible" title="批量设置院系班级" width="460px">
      <p class="muted">将把选中的 {{ selected.length }} 名学生统一设置为同一院系班级。</p>
      <el-form label-width="80px">
        <el-form-item label="院系班级">
          <el-select v-model="batchDept" allow-create filterable style="width:100%" placeholder="选择或输入">
            <el-option v-for="d in deptOptions" :key="d" :label="d" :value="d" />
          </el-select>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="batchVisible = false">取消</el-button>
        <el-button type="primary" :loading="batchLoading" @click="submitBatch">确定</el-button>
      </template>
    </el-dialog>

    <!-- 批量导入 -->
    <el-dialog v-model="importVisible" title="批量导入学生" width="620px">
      <el-alert type="info" :closable="false" show-icon style="margin-bottom:12px"
        title="支持 .xlsx / .xls：表头需包含「用户名」「姓名」，可选「院系班级」「角色」「密码」" />
      <div style="display:flex;justify-content:space-between;align-items:center;gap:12px;margin-bottom:10px">
        <el-button link type="primary" @click="downloadTemplate">下载导入模板</el-button>
        <span class="muted">密码留空默认 123456；角色留空默认学生</span>
      </div>
      <el-upload drag :show-file-list="false" :auto-upload="false" accept=".xlsx,.xls"
                 :on-change="onFileChange">

        <div class="el-upload__text">把 Excel 拖到这里，或<em>点击选择文件</em></div>
      </el-upload>
      <div v-if="importResult" style="margin-top:14px">
        <el-alert :type="importResult.failed > 0 ? 'warning' : 'success'" :closable="false" show-icon>
          <template #title>{{ importResult.message }}</template>
          <div class="muted">共 {{ importResult.total }} 行，成功 {{ importResult.success }} 条，失败 {{ importResult.failed }} 条
            <span v-if="importResult.defaultPassword">｜ 初始密码：{{ importResult.defaultPassword }}</span>
          </div>
        </el-alert>
        <el-table v-if="importResult.errors && importResult.errors.length" :data="importResult.errors"
                  size="small" max-height="220" style="margin-top:10px">
          <el-table-column prop="row" label="行号" width="80" />
          <el-table-column prop="username" label="用户名" width="160" />
          <el-table-column prop="reason" label="失败原因" />
        </el-table>
      </div>
      <template #footer>
        <el-button @click="importVisible = false">关闭</el-button>
      </template>
    </el-dialog>

    <!-- 调整信用分 -->
    <el-dialog v-model="adjustVisible" title="调整信用分" width="440px">
      <el-form label-width="90px">
        <el-form-item label="用户">
          <span>{{ adjusting?.realName }}（{{ adjusting?.username }}）当前 {{ adjusting?.creditScore }} 分</span>
        </el-form-item>
        <el-form-item label="变动分值">
          <el-input-number v-model="adjustForm.delta" :min="-100" :max="100" :step="5" style="width:160px" />
          <span class="muted" style="margin-left:8px">负数表示扣分</span>
        </el-form-item>
        <el-form-item label="原因">
          <el-select v-model="adjustForm.reason" allow-create filterable style="width:100%">
            <el-option v-for="r in reasons" :key="r" :label="r" :value="r" />
          </el-select>
        </el-form-item>
        <el-form-item label="调整后">
          <strong>{{ previewScore }} 分</strong>
          <span v-if="previewScore < 60" class="muted" style="margin-left:8px">低于 60 分将无法预约</span>
        </el-form-item>
      </el-form>
      <template #footer>
        <el-button @click="adjustVisible = false">取消</el-button>
        <el-button type="primary" :loading="adjustLoading" @click="submitAdjust">确定</el-button>
      </template>
    </el-dialog>
  </div>
</template>

<script setup>
import { computed, onMounted, reactive, ref } from 'vue'
import { ElMessage, ElMessageBox } from 'element-plus'
import http from '../api'
import { store } from '../store'
import { downloadFile } from '../utils/download'
import { roleText } from '../utils/format'

const rows = ref([])
const selected = ref([])
const keyword = ref('')
const scope = ref('ALL')
const scopeName = ref('全部用户')
const teacherDept = ref('')
const deptOptions = ref(['计算机应用工程专升本2班', '计算机应用工程专升本1班', '网络工程1班', '软件工程2班', '人工智能1班'])

const deptVisible = ref(false)
const deptLoading = ref(false)
const deptTarget = ref(null)
const deptForm = reactive({ dept: '' })

const batchVisible = ref(false)
const batchLoading = ref(false)
const batchDept = ref('')

const adjustVisible = ref(false)
const adjustLoading = ref(false)
const adjusting = ref(null)
const adjustForm = reactive({ delta: -5, reason: '违规扣分' })
const reasons = ['违规扣分', '爽约补扣', '损坏设备', '超时未离场', '管理员奖励', '申诉恢复']

const previewScore = computed(() => {
  if (!adjusting.value) return 0
  return Math.max(0, Math.min(100, Number(adjusting.value.creditScore) + Number(adjustForm.delta || 0)))
})

function creditType(score) {
  if (score >= 90) return 'success'
  if (score >= 60) return 'warning'
  return 'danger'
}

function onSelect(list) { selected.value = list }

const userVisible = ref(false)
const userSaving = ref(false)
const userForm = reactive({ id: null, username: '', realName: '', dept: '', role: 'STUDENT', password: '' })

function openCreate() {
  Object.assign(userForm, { id: null, username: '', realName: '', dept: teacherDept.value || '', role: 'STUDENT', password: '' })
  userVisible.value = true
}

function openEdit(row) {
  Object.assign(userForm, {
    id: row.id, username: row.username, realName: row.realName,
    dept: row.dept || '', role: row.role, password: ''
  })
  userVisible.value = true
}

async function saveUser() {
  if (!userForm.username || !userForm.realName) return ElMessage.warning('学号和姓名不能为空')
  userSaving.value = true
  try {
    if (userForm.id) {
      await http.put(`/admin/users/${userForm.id}`, userForm)
      ElMessage.success('已保存')
    } else {
      const r = await http.post('/admin/users', userForm)
      ElMessage.success(`已新增，初始密码：${r.defaultPassword}`)
    }
    userVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    userSaving.value = false
  }
}

async function removeUser(row) {
  try {
    await ElMessageBox.confirm(
      `确定删除「${row.realName}（${row.username}）」吗？删除后该学生无法登录，历史记录保留。`,
      '删除学生', { type: 'warning', confirmButtonText: '删除', cancelButtonText: '取消' }
    )
  } catch { return }
  try {
    await http.delete(`/admin/users/${row.id}`)
    ElMessage.success('已删除')
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  }
}

const recycleVisible = ref(false)
const recycleList = ref([])

async function openRecycle() {
  recycleVisible.value = true
  recycleList.value = await http.get('/admin/users/deleted')
}

async function restoreUser(row) {
  try {
    await http.post(`/admin/users/deleted/${row.id}/restore`, {})
    ElMessage.success(`已恢复：${row.realName}（${row.username}）`)
    await openRecycle()
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

const auditVisible = ref(false)
const pendingList = ref([])
const pendingCount = ref(0)

async function loadPending() {
  try {
    pendingCount.value = (await http.get('/admin/audit/pending/count')).count || 0
  } catch { pendingCount.value = 0 }
}

async function openAudit() {
  auditVisible.value = true
  pendingList.value = await http.get('/admin/audit/pending')
}

async function approveUser(row) {
  try {
    await http.post(`/admin/audit/${row.id}/approve`, {})
    ElMessage.success(`已通过：${row.realName}（${row.username}）`)
    await openAudit()
    await loadPending()
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function rejectUser(row) {
  try {
    await ElMessageBox.confirm(`确定驳回「${row.realName}」的注册吗？账号将被停用。`, '驳回注册', { type: 'warning' })
  } catch { return }
  try {
    await http.post(`/admin/audit/${row.id}/reject`, {})
    ElMessage.success('已驳回')
    await openAudit()
    await loadPending()
  } catch (e) { ElMessage.error(e.message) }
}

async function load() {
  const res = await http.get('/admin/users', { params: { keyword: keyword.value || undefined } })
  rows.value = res.list || []
  scope.value = res.scope || 'ALL'
  scopeName.value = res.scopeName || '全部用户'
  teacherDept.value = res.teacherDept || ''
  const ds = [...new Set(rows.value.map((u) => u.dept).filter(Boolean))]
  if (ds.length) deptOptions.value = [...new Set([...deptOptions.value, ...ds])]
}

async function toggle(row) {
  try {
    await http.post(`/admin/users/${row.id}/status`, { status: row.status === 1 ? 0 : 1 })
    ElMessage.success('已更新')
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

/** 重置他人密码为 123456 */
async function resetPassword(row) {
  if (row.username === store.user?.username) {
    return ElMessage.warning('请使用右上角「修改密码」修改自己的密码')
  }
  try {
    await ElMessageBox.confirm(
      `确定把「${row.realName}（${row.username}）」的密码重置为 123456 吗？对方需用新密码重新登录。`,
      '重置密码',
      { type: 'warning', confirmButtonText: '确定重置', cancelButtonText: '取消' }
    )
  } catch { return }
  try {
    const r = await http.post(`/admin/users/${row.id}/reset-password`, {})
    ElMessage.success(`已重置，新密码：${r.defaultPassword}`)
  } catch (e) { ElMessage.error(e.message) }
}

function openDept(row) {
  deptTarget.value = row
  deptForm.dept = row.dept || ''
  deptVisible.value = true
}

async function submitDept() {
  deptLoading.value = true
  try {
    await http.post(`/admin/users/${deptTarget.value.id}/dept`, { dept: deptForm.dept })
    ElMessage.success('已保存')
    deptVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    deptLoading.value = false
  }
}

function openBatch() {
  batchDept.value = deptOptions.value[0] || ''
  batchVisible.value = true
}

async function submitBatch() {
  if (!batchDept.value.trim()) return ElMessage.warning('请填写院系班级')
  batchLoading.value = true
  try {
    const r = await http.post('/admin/users/dept-batch', {
      dept: batchDept.value.trim(),
      userIds: selected.value.map((u) => u.id)
    })
    ElMessage.success(`已更新 ${r.updated} 人`)
    batchVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    batchLoading.value = false
  }
}

async function quickCredit(row, delta, reason) {
  try {
    const r = await http.post(`/admin/users/${row.id}/credit`, { delta, reason })
    ElMessage.success(`${row.realName} 信用分 → ${r.creditScore}`)
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

function openAdjust(row) {
  adjusting.value = row
  adjustForm.delta = -5
  adjustForm.reason = '违规扣分'
  adjustVisible.value = true
}

async function submitAdjust() {
  if (!adjusting.value) return
  adjustLoading.value = true
  try {
    const r = await http.post(`/admin/users/${adjusting.value.id}/credit`, {
      delta: adjustForm.delta,
      reason: adjustForm.reason || '管理员调整'
    })
    ElMessage.success(`${adjusting.value.realName} 信用分 → ${r.creditScore}`)
    adjustVisible.value = false
    await load()
  } catch (e) {
    ElMessage.error(e.message)
  } finally {
    adjustLoading.value = false
  }
}

const importVisible = ref(false)
const importResult = ref(null)

async function downloadTemplate() {
  try {
    await downloadFile('/api/admin/users/import/template', '学生导入模板.xlsx')
  } catch (e) { ElMessage.error(e.message) }
}

async function onFileChange(uploadFile) {
  const file = uploadFile.raw
  if (!file) return
  const fd = new FormData()
  fd.append('file', file)
  fd.append('defaultRole', 'STUDENT')
  const loading = ElMessage({ message: '正在导入…', duration: 0 })
  try {
    const res = await http.post('/admin/users/import', fd, {
      headers: { 'Content-Type': 'multipart/form-data' }
    })
    importResult.value = res
    ElMessage.closeAll()
    if (res.success > 0) {
      await load()
      ElMessage.success(`成功导入 ${res.success} 条`)
    } else {
      ElMessage.warning(res.message || '没有可导入的数据')
    }
  } catch (e) {
    ElMessage.closeAll()
    ElMessage.error(e.message)
  } finally {
    loading.close()
  }
}

async function runNoShow() {
  try {
    const r = await http.post('/admin/noshow/run', {})
    ElMessage.success(`爽约判定完成，本次处理 ${r.handled} 条`)
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function seedDemo() {
  try {
    await ElMessageBox.confirm(
      '将生成近 14 天的预约与使用记录，用于填充统计图表（不影响账号与实验室配置）。',
      '生成演示数据',
      { type: 'info', confirmButtonText: '生成', cancelButtonText: '取消' }
    )
  } catch { return }
  try {
    const r = await http.post('/admin/demo/seed', { days: 14 })
    ElMessage.success(`已生成：${r.summary}`)
    await load()
  } catch (e) { ElMessage.error(e.message) }
}

async function exportUsers() {
  try {
    await downloadFile('/api/export/users', '用户列表.xlsx')
    ElMessage.success('已导出')
  } catch (e) { ElMessage.error(e.message) }
}

onMounted(() => { load(); loadPending() })
</script>

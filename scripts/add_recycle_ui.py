"""给 Admin.vue 加「回收站」按钮与弹窗。"""

from pathlib import Path

P = Path(r"C:\Users\孔子聪\projects\lab-reservation\frontend\src\views\Admin.vue")
s = P.read_text(encoding="utf-8")

if "recycleVisible" in s:
    print("已存在，跳过")
    raise SystemExit(0)

# 1) 工具栏按钮：放在「注册审核」之后
anchor_btn = '''        <el-badge v-if="store.isAdmin" :value="pendingCount" :hidden="pendingCount === 0" style="margin-left:8px">
          <el-button type="warning" plain @click="openAudit">注册审核</el-button>
        </el-badge>
'''
add_btn = anchor_btn + '''        <el-button v-if="store.isAdmin" type="info" plain @click="openRecycle">回收站</el-button>
'''
assert anchor_btn in s
s = s.replace(anchor_btn, add_btn, 1)

# 2) 弹窗：放在「注册审核」弹窗之前
anchor_dialog = "    <!-- 注册审核 -->"
dialog = '''    <!-- 回收站 -->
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

'''
assert anchor_dialog in s
s = s.replace(anchor_dialog, dialog + anchor_dialog, 1)

# 3) 脚本：状态与函数
anchor_script = "const auditVisible = ref(false)"
script = '''const recycleVisible = ref(false)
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

''' + anchor_script
assert anchor_script in s
s = s.replace(anchor_script, script, 1)

P.write_text(s, encoding="utf-8", newline="")
print("Admin.vue 已加回收站")

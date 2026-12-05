"""给 UserRestoreService 加回收站方法，给 AdminController 加回收站接口。"""

from pathlib import Path

NL = "\n"

svc = Path(r"C:\Users\孔子聪\projects\lab-reservation\backend\src\main\java\com\lab\service\UserRestoreService.java")
s = svc.read_text(encoding="utf-8")
if "listDeleted" not in s:
    add = '''
    /** 回收站：列出被逻辑删除的账号 */
    public List<Map<String, Object>> listDeleted() {
        return jdbc.queryForList(
                "select id, username, real_name as realName, role, dept, created_at as createdAt "
                        + "from t_user where deleted = 1 order by id desc");
    }

    /** 按 id 恢复 */
    @Transactional
    public boolean restoreById(Long id) {
        int n = jdbc.update("update t_user set deleted = 0, status = 1, credit_score = 100 where id = ?", id);
        return n > 0;
    }
'''
    idx = s.rstrip().rfind("}")
    s = s[:idx] + add + "}" + s[idx + 1:]
    svc.write_text(s, encoding="utf-8", newline="")
    print("UserRestoreService 已加 listDeleted / restoreById")
else:
    print("service 已有方法，跳过")

ctl = Path(r"C:\Users\孔子聪\projects\lab-reservation\backend\src\main\java\com\lab\controller\AdminController.java")
c = ctl.read_text(encoding="utf-8")
if "users/deleted" in c:
    print("controller 已有接口，跳过")
else:
    add2 = '''    /** 回收站列表（管理员） */
    @GetMapping("/users/deleted")
    public Result<List<Map<String, Object>>> deletedUsers() {
        Permission.admin();
        return Result.ok(userRestoreService.listDeleted());
    }

    /** 从回收站恢复（管理员） */
    @PostMapping("/users/deleted/{id}/restore")
    public Result<Void> restoreDeleted(@PathVariable Long id) {
        Permission.admin();
        boolean ok = userRestoreService.restoreById(id);
        if (!ok) {
            throw new BizException(404, "账号不存在或未被删除");
        }
        auditService.record("user_restore", String.valueOf(id), "从回收站恢复账号");
        return Result.ok();
    }

'''
    anchor = "    /** 恢复被删除的账号（管理员）"
    assert anchor in c, "未找到插入点"
    c = c.replace(anchor, add2 + anchor, 1)
    ctl.write_text(c, encoding="utf-8", newline="")
    print("AdminController 已加回收站接口")

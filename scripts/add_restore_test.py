"""追加第 15 个用例：删除后可恢复（回收站）。"""

from pathlib import Path

P = Path(r"C:\Users\孔子聪\projects\lab-reservation\backend\src\test\java\com\lab\LabFlowIntegrationTest.java")
raw = P.read_text(encoding="utf-8")
if "restoreDeletedUser" in raw:
    print("已存在，跳过")
    raise SystemExit(0)

test = '''
    @Test
    @Order(15)
    @DisplayName("误删可恢复：删除后进回收站，恢复后能重新登录")
    void restoreDeletedUser() {
        // 造一个学生
        JsonNode created = call(HttpMethod.POST, "/api/admin/users", Map.of(
                "username", "it_restore_01", "realName", "误删测试生",
                "dept", "计算机应用工程专升本2班", "password", "abc123456"), adminToken, null);
        assertThat(created.path("code").asInt()).isEqualTo(0);
        long uid = created.path("data").path("id").asLong();

        // 删除
        JsonNode del = call(HttpMethod.DELETE, "/api/admin/users/" + uid, null, adminToken, null);
        assertThat(del.path("code").asInt()).isEqualTo(0);

        // 回收站里能看到
        JsonNode recycle = call(HttpMethod.GET, "/api/admin/users/deleted", null, adminToken, null);
        boolean found = false;
        for (JsonNode u : recycle.path("data")) {
            if (u.path("id").asLong() == uid) {
                found = true;
            }
        }
        assertThat(found).isTrue();

        // 按用户名恢复
        JsonNode restore = call(HttpMethod.POST, "/api/admin/users/restore", Map.of(
                "username", "it_restore_01", "password", "abc123456",
                "realName", "恢复后的学生", "dept", "计算机应用工程专升本2班"), adminToken, null);
        assertThat(restore.path("code").asInt()).isEqualTo(0);
        assertThat(restore.path("data").path("restored").asBoolean()).isTrue();

        // 恢复后能登录
        JsonNode login = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", "it_restore_01", "password", "abc123456"), null, null);
        assertThat(login.path("code").asInt()).isEqualTo(0);
        assertThat(login.path("data").path("realName").asText()).isEqualTo("恢复后的学生");

        // 回收站里不再出现
        JsonNode recycle2 = call(HttpMethod.GET, "/api/admin/users/deleted", null, adminToken, null);
        boolean stillThere = false;
        for (JsonNode u : recycle2.path("data")) {
            if (u.path("id").asLong() == uid) {
                stillThere = true;
            }
        }
        assertThat(stillThere).isFalse();
    }
'''

idx = raw.rstrip().rfind("}")
P.write_text(raw[:idx] + test + "\n}\n", encoding="utf-8", newline="")
print("已追加用例 15")

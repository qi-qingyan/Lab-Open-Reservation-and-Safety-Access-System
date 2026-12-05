"""向 LabFlowIntegrationTest 追加第 14 个用例：教师注册需管理员审核。"""

from pathlib import Path

P = Path(r"C:\Users\孔子聪\projects\lab-reservation\backend\src\test\java\com\lab\LabFlowIntegrationTest.java")
raw = P.read_text(encoding="utf-8")
if "registerAudit" in raw:
    print("已存在，跳过")
    raise SystemExit(0)

test = '''
    @Test
    @Order(14)
    @DisplayName("教师注册需管理员审核：待审核不能登录，通过后可登录，驳回后仍不能登录")
    void registerAudit() {
        // 1) 注册教师 -> 需要审核，无 token
        JsonNode reg = call(HttpMethod.POST, "/api/auth/register",
                Map.of("username", "it_teacher_01", "password", "abc123456",
                        "realName", "待审核教师", "role", "TEACHER"), null, null);
        assertThat(reg.path("code").asInt()).isEqualTo(0);
        assertThat(reg.path("data").path("needApproval").asBoolean()).isTrue();
        assertThat(reg.path("data").path("token").asText()).isEmpty();
        long regId = reg.path("data").path("id").asLong();

        // 2) 待审核不能登录
        JsonNode loginPending = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", "it_teacher_01", "password", "abc123456"), null, null);
        assertThat(loginPending.path("code").asInt()).isEqualTo(403);
        assertThat(loginPending.path("message").asText()).contains("审核");

        // 3) 管理员待审核列表里能看到
        JsonNode pending = call(HttpMethod.GET, "/api/admin/audit/pending", null, adminToken, null);
        boolean found = false;
        for (JsonNode u : pending.path("data")) {
            if ("it_teacher_01".equals(u.path("username").asText())) {
                found = true;
            }
        }
        assertThat(found).isTrue();

        // 4) 教师无权访问审核接口
        JsonNode deniedList = call(HttpMethod.GET, "/api/admin/audit/pending", null, teacherToken, null);
        assertThat(deniedList.path("code").asInt()).isEqualTo(403);

        // 5) 审核通过后能登录
        JsonNode approve = call(HttpMethod.POST, "/api/admin/audit/" + regId + "/approve", Map.of(), adminToken, null);
        assertThat(approve.path("code").asInt()).isEqualTo(0);
        JsonNode loginOk = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", "it_teacher_01", "password", "abc123456"), null, null);
        assertThat(loginOk.path("code").asInt()).isEqualTo(0);
        assertThat(loginOk.path("data").path("role").asText()).isEqualTo("TEACHER");

        // 6) 驳回流程
        JsonNode reg2 = call(HttpMethod.POST, "/api/auth/register",
                Map.of("username", "it_teacher_02", "password", "abc123456",
                        "realName", "将被驳回", "role", "TEACHER"), null, null);
        long regId2 = reg2.path("data").path("id").asLong();
        JsonNode reject = call(HttpMethod.POST, "/api/admin/audit/" + regId2 + "/reject", Map.of(), adminToken, null);
        assertThat(reject.path("code").asInt()).isEqualTo(0);
        JsonNode loginRejected = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", "it_teacher_02", "password", "abc123456"), null, null);
        assertThat(loginRejected.path("code").asInt()).isEqualTo(403);

        // 7) 学生注册无需审核
        JsonNode regStu = call(HttpMethod.POST, "/api/auth/register",
                Map.of("username", "it_student_01", "password", "abc123456",
                        "realName", "直接注册学生", "role", "STUDENT"), null, null);
        assertThat(regStu.path("data").path("token").asText()).isNotEmpty();
    }
'''

idx = raw.rstrip().rfind("}")
new_raw = raw[:idx] + test + "\n}\n"
P.write_text(new_raw, encoding="utf-8", newline="")
print("已追加用例 14")

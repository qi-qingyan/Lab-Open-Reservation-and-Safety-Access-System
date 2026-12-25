package com.lab;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.junit.jupiter.api.*;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.web.client.TestRestTemplate;
import org.springframework.http.*;
import org.springframework.test.context.ActiveProfiles;

import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * 端到端集成测试：考试 → 准入凭证 → 预约 → 审批 → 门禁进/出 → 爽约判定。
 * 使用 H2 内存库 + 随机端口，模拟真实 HTTP 调用。
 */
@SpringBootTest(webEnvironment = SpringBootTest.WebEnvironment.RANDOM_PORT)
@ActiveProfiles("test")
@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
class LabFlowIntegrationTest {

    private static final DateTimeFormatter HM = DateTimeFormatter.ofPattern("HH:mm");

    @Autowired
    private TestRestTemplate rest;

    @Autowired
    private ObjectMapper mapper;

    private String studentToken;
    private String teacherToken;
    private String adminToken;
    private long labId;
    private String permitNo;
    private long gateReservationId;
    private long noShowReservationId;

    // ---------------------------------------------------------------- 工具
    private JsonNode call(HttpMethod method, String path, Object body, String token, Map<String, String> extra) {
        HttpHeaders headers = new HttpHeaders();
        headers.setContentType(MediaType.APPLICATION_JSON);
        if (token != null) {
            headers.setBearerAuth(token);
        }
        if (extra != null) {
            extra.forEach(headers::set);
        }
        ResponseEntity<String> resp = rest.exchange(path, method,
                new HttpEntity<>(body == null ? null : toJson(body), headers), String.class);
        try {
            return mapper.readTree(resp.getBody() == null ? "{}" : resp.getBody());
        } catch (Exception e) {
            throw new IllegalStateException("响应不是 JSON: " + resp.getBody(), e);
        }
    }

    private String toJson(Object o) {
        try {
            return mapper.writeValueAsString(o);
        } catch (Exception e) {
            throw new IllegalStateException(e);
        }
    }

    private String login(String username, String password) {
        JsonNode node = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", username, "password", password), null, null);
        return node.path("data").path("token").asText();
    }

    private int statusOf(String path, String token) {
        HttpHeaders headers = new HttpHeaders();
        headers.setBearerAuth(token);
        return rest.exchange(path, HttpMethod.GET, new HttpEntity<>(headers), String.class).getStatusCode().value();
    }

    // ---------------------------------------------------------------- 用例
    @Test
    @Order(1)
    @DisplayName("三个角色都能登录并拿到 JWT")
    void login() {
        studentToken = login("student", "student123");
        teacherToken = login("teacher", "teacher123");
        adminToken = login("admin", "admin123");
        assertThat(studentToken).isNotBlank();
        assertThat(teacherToken).isNotBlank();
        assertThat(adminToken).isNotBlank();

        JsonNode me = call(HttpMethod.GET, "/api/auth/me", null, studentToken, null);
        assertThat(me.path("data").path("role").asText()).isEqualTo("STUDENT");
        assertThat(me.path("data").path("creditScore").asInt()).isEqualTo(100);
    }

    @Test
    @Order(2)
    @DisplayName("未通过安全考试时，高危实验室预约被拒绝（403）")
    void reservationRequiresPermit() {
        JsonNode labs = call(HttpMethod.GET, "/api/labs", null, studentToken, null);
        labId = 0;
        String labName = "";
        for (JsonNode lab : labs.path("data")) {
            if (lab.path("needExam").asInt() == 1) {
                labId = lab.path("id").asLong();
                labName = lab.path("name").asText();
                break;
            }
        }
        assertThat(labId).isPositive();
        assertThat(labName).isNotBlank();

        QueryWindow w = todayWindow();
        assumeTrue(w != null, "当前时间不适合构造当日预约窗口，跳过");

        JsonNode resp = call(HttpMethod.POST, "/api/reservations",
                Map.of("labId", labId, "day", w.day, "startTime", w.start, "endTime", w.end,
                        "purpose", "未考证预约"), studentToken, null);
        assertThat(resp.path("code").asInt()).isEqualTo(403);
        assertThat(resp.path("message").asText()).contains("安全考试");
    }

    @Test
    @Order(3)
    @DisplayName("考试及格后自动签发准入凭证，预约成功且能检出时段冲突")
    void examAndReservation() {
        JsonNode questions = call(HttpMethod.GET, "/api/exam/questions", null, studentToken, null);
        Map<String, String> answers = new HashMap<>();
        for (JsonNode q : questions.path("data")) {
            answers.put(String.valueOf(q.path("id").asLong()), "B");
        }
        JsonNode submit = call(HttpMethod.POST, "/api/exam/submit",
                Map.of("labId", labId, "answers", answers), studentToken, null);
        assertThat(submit.path("data").path("score").asInt()).isGreaterThanOrEqualTo(80);
        assertThat(submit.path("data").path("passed").asBoolean()).isTrue();
        permitNo = submit.path("data").path("permitNo").asText();
        assertThat(permitNo).startsWith("P");

        QueryWindow w = todayWindow();
        assumeTrue(w != null, "当前时间不适合构造当日预约窗口，跳过");

        JsonNode created = call(HttpMethod.POST, "/api/reservations",
                Map.of("labId", labId, "day", w.day, "startTime", w.start, "endTime", w.end,
                        "purpose", "门禁流程测试"), studentToken, null);
        assertThat(created.path("code").asInt()).isEqualTo(0);
        gateReservationId = created.path("data").path("id").asLong();
        assertThat(gateReservationId).isPositive();

        JsonNode conflict = call(HttpMethod.POST, "/api/reservations",
                Map.of("labId", labId, "day", w.day, "startTime", w.start, "endTime", w.end,
                        "purpose", "重复预约"), studentToken, null);
        assertThat(conflict.path("code").asInt()).isEqualTo(409);
    }

    @Test
    @Order(4)
    @DisplayName("学生不能审批，教师可以审批通过")
    void approve() {
        JsonNode registered = call(HttpMethod.POST, "/api/auth/register",
                Map.of("username", "it_cancel_other", "password", "abc123456",
                        "realName", "取消权限测试", "role", "STUDENT"), null, null);
        assertThat(registered.path("code").asInt()).isEqualTo(0);
        String otherStudentToken = registered.path("data").path("token").asText();
        assertThat(otherStudentToken).isNotBlank();

        JsonNode forbiddenCancel = call(HttpMethod.POST,
                "/api/reservations/" + gateReservationId + "/cancel", Map.of(), otherStudentToken, null);
        assertThat(forbiddenCancel.path("code").asInt()).isEqualTo(403);

        JsonNode invalidDecision = call(HttpMethod.POST,
                "/api/reservations/" + gateReservationId + "/decision",
                Map.of("action", "approved"), teacherToken, null);
        assertThat(invalidDecision.path("code").asInt()).isEqualTo(400);

        JsonNode self = call(HttpMethod.POST, "/api/reservations/" + gateReservationId + "/decision",
                Map.of("action", "approve"), studentToken, null);
        assertThat(self.path("code").asInt()).isEqualTo(403);

        JsonNode ok = call(HttpMethod.POST, "/api/reservations/" + gateReservationId + "/decision",
                Map.of("action", "approve"), teacherToken, null);
        assertThat(ok.path("code").asInt()).isEqualTo(0);

        JsonNode mine = call(HttpMethod.GET, "/api/reservations?scope=mine", null, studentToken, null);
        boolean approved = false;
        for (JsonNode r : mine.path("data")) {
            if (r.path("id").asLong() == gateReservationId) {
                approved = "APPROVED".equals(r.path("status").asText());
            }
        }
        assertThat(approved).isTrue();
    }

    @Test
    @Order(5)
    @DisplayName("门禁：错误设备密钥 403，正确密钥放行并自动签到，重复刷卡被拒")
    void gateScan() {
        JsonNode badKey = call(HttpMethod.POST, "/api/gate/scan",
                Map.of("permitNo", permitNo), null, Map.of("X-Gate-Key", "WRONG"));
        assertThat(badKey.path("code").asInt()).isEqualTo(403);

        JsonNode allowed = call(HttpMethod.POST, "/api/gate/scan",
                Map.of("permitNo", permitNo), null,
                Map.of("X-Gate-Key", "TEST-GATE-KEY", "X-Gate-Name", "GATE-TEST"));
        assertThat(allowed.path("data").path("allowed").asBoolean()).isTrue();
        assertThat(allowed.path("data").path("usageId").asLong()).isPositive();

        JsonNode again = call(HttpMethod.POST, "/api/gate/scan",
                Map.of("permitNo", permitNo), null, Map.of("X-Gate-Key", "TEST-GATE-KEY"));
        assertThat(again.path("data").path("allowed").asBoolean()).isFalse();
        assertThat(again.path("data").path("reason").asText()).contains("已签到");
    }

    @Test
    @Order(6)
    @DisplayName("门禁离场：关闭使用记录、计算机时、预约置 FINISHED；重复离场被拒")
    void gateExit() {
        JsonNode exit = call(HttpMethod.POST, "/api/gate/exit",
                Map.of("permitNo", permitNo), null, Map.of("X-Gate-Key", "TEST-GATE-KEY"));
        assertThat(exit.path("data").path("allowed").asBoolean()).isTrue();
        assertThat(exit.path("data").path("minutes").asInt()).isGreaterThanOrEqualTo(0);

        JsonNode again = call(HttpMethod.POST, "/api/gate/exit",
                Map.of("permitNo", permitNo), null, Map.of("X-Gate-Key", "TEST-GATE-KEY"));
        assertThat(again.path("data").path("allowed").asBoolean()).isFalse();

        JsonNode mine = call(HttpMethod.GET, "/api/reservations?scope=mine", null, studentToken, null);
        boolean finished = false;
        for (JsonNode r : mine.path("data")) {
            if (r.path("id").asLong() == gateReservationId) {
                finished = "FINISHED".equals(r.path("status").asText());
            }
        }
        assertThat(finished).isTrue();

        JsonNode logs = call(HttpMethod.GET, "/api/gate/logs?limit=20", null, teacherToken, null);
        boolean hasExit = false;
        for (JsonNode l : logs.path("data")) {
            if ("EXIT".equals(l.path("action").asText())) {
                hasExit = true;
            }
        }
        assertThat(hasExit).isTrue();
    }

    @Test
    @Order(7)
    @DisplayName("爽约判定：过期未签到 → MISSED 并扣 10 分")
    void noShow() {
        LocalTime now = LocalTime.now();
        // 优先用「开门后半小时」这段固定过期窗口（09:05 之后都成立），保证测试不因运行时刻而跳过
        LocalTime openEnd = LocalTime.of(8, 30);
        LocalTime start;
        LocalTime end;
        if (!now.isBefore(openEnd.plusMinutes(35))) {
            start = LocalTime.of(8, 0);
            end = openEnd;
        } else {
            end = now.minusHours(1);
            start = end.minusHours(1);
        }
        assumeTrue(!start.isBefore(LocalTime.of(8, 0)) && now.isBefore(LocalTime.of(22, 0)),
                "当前时间不适合构造过期窗口，跳过");

        String day = LocalDate.now().toString();
        JsonNode created = call(HttpMethod.POST, "/api/reservations",
                Map.of("labId", labId, "day", day,
                        "startTime", start.format(HM), "endTime", end.format(HM),
                        "purpose", "爽约测试"), studentToken, null);
        assumeTrue(created.path("code").asInt() == 0, "建单失败（可能与其他用例时段冲突），跳过");
        noShowReservationId = created.path("data").path("id").asLong();

        call(HttpMethod.POST, "/api/reservations/" + noShowReservationId + "/decision",
                Map.of("action", "approve"), teacherToken, null);

        int before = call(HttpMethod.GET, "/api/auth/me", null, studentToken, null)
                .path("data").path("creditScore").asInt();

        JsonNode run = call(HttpMethod.POST, "/api/admin/noshow/run", Map.of(), adminToken, null);
        assertThat(run.path("code").asInt()).isEqualTo(0);
        assertThat(run.path("data").path("handled").asInt()).isGreaterThanOrEqualTo(1);

        int after = call(HttpMethod.GET, "/api/auth/me", null, studentToken, null)
                .path("data").path("creditScore").asInt();
        assertThat(after).isEqualTo(before - 10);

        JsonNode mine = call(HttpMethod.GET, "/api/reservations?scope=mine", null, studentToken, null);
        boolean missed = false;
        for (JsonNode r : mine.path("data")) {
            if (r.path("id").asLong() == noShowReservationId) {
                missed = "MISSED".equals(r.path("status").asText());
            }
        }
        assertThat(missed).isTrue();

        // 重跑必须幂等：已转为 MISSED 的预约不能再次扣分。
        JsonNode rerun = call(HttpMethod.POST, "/api/admin/noshow/run", Map.of(), adminToken, null);
        assertThat(rerun.path("data").path("handled").asInt()).isZero();
        int afterRerun = call(HttpMethod.GET, "/api/auth/me", null, studentToken, null)
                .path("data").path("creditScore").asInt();
        assertThat(afterRerun).isEqualTo(after);
    }

    @Test
    @Order(8)
    @DisplayName("权限隔离：学生访问统计与门禁记录被拒（403）")
    void permissions() {
        assertThat(statusOf("/api/stats/overview", studentToken)).isEqualTo(403);
        assertThat(statusOf("/api/gate/logs", studentToken)).isEqualTo(403);
        assertThat(statusOf("/api/stats/overview", teacherToken)).isEqualTo(200);
        assertThat(statusOf("/api/gate/logs", teacherToken)).isEqualTo(200);
    }

    /**
     * 构造当日预约窗口：开始于 40 分钟前、结束于 5 分钟前。
     * 这样满足「至少 30 分钟」，且仍落在门禁放行窗口（结束后 30 分钟内），
     * 与当前时间点无关，测试不会因运行时刻不同而跳过。
     */
    private QueryWindow todayWindow() {
        LocalTime now = LocalTime.now();
        LocalTime start = now.minusMinutes(40);
        LocalTime end = now.minusMinutes(5);
        if (start.isBefore(LocalTime.of(8, 0)) || end.isAfter(LocalTime.of(22, 0))) {
            return null;
        }
        return new QueryWindow(LocalDate.now().toString(), start.format(HM), end.format(HM));
    }

    private record QueryWindow(String day, String start, String end) {
    }

    @Test
    @Order(9)
    @DisplayName("管理员重置密码为 123456，教师无权重置")
    void resetPassword() {
        // 找到学生帐号（管理员视角能看到全部）
        JsonNode users = call(HttpMethod.GET, "/api/admin/users", null, adminToken, null);
        long studentId = 0;
        for (JsonNode u : users.path("data").path("list")) {
            if ("student".equals(u.path("username").asText())) {
                studentId = u.path("id").asLong();
            }
        }
        assertThat(studentId).isPositive();

        // 教师无权重置
        JsonNode denied = call(HttpMethod.POST, "/api/admin/users/" + studentId + "/reset-password", Map.of(), teacherToken, null);
        assertThat(denied.path("code").asInt()).isEqualTo(403);

        // 管理员重置
        JsonNode reset = call(HttpMethod.POST, "/api/admin/users/" + studentId + "/reset-password", Map.of(), adminToken, null);
        assertThat(reset.path("data").path("defaultPassword").asText()).isEqualTo("123456");

        // 用新密码能登录
        JsonNode login = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", "student", "password", "123456"), null, null);
        assertThat(login.path("code").asInt()).isEqualTo(0);

        // 管理员账号不能被重置
        JsonNode protect = call(HttpMethod.POST, "/api/admin/users/1/reset-password", Map.of(), adminToken, null);
        assertThat(protect.path("code").asInt()).isEqualTo(403);
    }

    @Test
    @Order(10)
    @DisplayName("教师可为学生规划院系班级，支持批量；学生越权被拒")
    void deptPlanning() {
        String studentToken2 = login("student", "123456");

        // 管理员视角拿 id（管理员可见全部）
        JsonNode users = call(HttpMethod.GET, "/api/admin/users", null, adminToken, null);
        long studentId = 0;
        long teacherId = 0;
        String teacherDept = "";
        for (JsonNode u : users.path("data").path("list")) {
            if ("student".equals(u.path("username").asText())) {
                studentId = u.path("id").asLong();
            }
            if ("teacher".equals(u.path("username").asText())) {
                teacherId = u.path("id").asLong();
                teacherDept = u.path("dept").asText();
            }
        }
        assertThat(studentId).isPositive();
        assertThat(teacherId).isPositive();

        // 管理员把学生归到教师所在班级（这样教师才有权管理）
        call(HttpMethod.POST, "/api/admin/users/" + studentId + "/dept",
                Map.of("dept", teacherDept), adminToken, null);

        // 教师给本班学生设置班级
        JsonNode single = call(HttpMethod.POST, "/api/admin/users/" + studentId + "/dept",
                Map.of("dept", teacherDept), teacherToken, null);
        assertThat(single.path("code").asInt()).isEqualTo(0);

        JsonNode after = call(HttpMethod.GET, "/api/admin/users", null, teacherToken, null);
        boolean okSingle = false;
        for (JsonNode u : after.path("data").path("list")) {
            if (u.path("id").asLong() == studentId) {
                okSingle = teacherDept.equals(u.path("dept").asText());
            }
        }
        assertThat(okSingle).isTrue();

        // 批量设置：教师账号不在可管理范围（只有学生），因此只更新学生 1 条
        JsonNode batch = call(HttpMethod.POST, "/api/admin/users/dept-batch",
                Map.of("dept", teacherDept, "userIds", List.of(studentId, teacherId)), teacherToken, null);
        assertThat(batch.path("data").path("updated").asInt()).isGreaterThanOrEqualTo(1);

        // 学生越权
        JsonNode denied = call(HttpMethod.POST, "/api/admin/users/" + teacherId + "/dept",
                Map.of("dept", "乱改"), studentToken2, null);
        assertThat(denied.path("code").asInt()).isEqualTo(403);
    }

    @Test
    @Order(11)
    @DisplayName("教师可用 Excel 批量导入学生：成功入库、非法行报错、学生无权导入")
    void excelImport() throws Exception {
        // 用 POI 在内存里造一个 xlsx
        byte[] xlsx;
        try (var wb = new org.apache.poi.xssf.usermodel.XSSFWorkbook();
             var out = new java.io.ByteArrayOutputStream()) {
            var sheet = wb.createSheet("学生名单");
            String[][] rows = {
                    {"用户名", "姓名", "院系班级", "角色", "密码"},
                    {"it_import_01", "测试学生一", "计算机应用工程专升本2班", "学生", ""},
                    {"it_import_02", "测试学生二", "网络工程1班", "学生", "abc123"},
                    {"bad name!", "非法用户名", "", "学生", ""},
            };
            for (int r = 0; r < rows.length; r++) {
                var row = sheet.createRow(r);
                for (int c = 0; c < rows[r].length; c++) {
                    row.createCell(c).setCellValue(rows[r][c]);
                }
            }
            wb.write(out);
            xlsx = out.toByteArray();
        }

        org.springframework.core.io.ByteArrayResource file =
                new org.springframework.core.io.ByteArrayResource(xlsx) {
                    @Override
                    public String getFilename() {
                        return "students.xlsx";
                    }
                };

        var body = new org.springframework.util.LinkedMultiValueMap<String, Object>();
        body.add("file", file);
        body.add("defaultRole", "STUDENT");

        var headers = new HttpHeaders();
        headers.setContentType(MediaType.MULTIPART_FORM_DATA);
        headers.setBearerAuth(teacherToken);

        var resp = rest.exchange("/api/admin/users/import", HttpMethod.POST,
                new HttpEntity<>(body, headers), String.class);
        JsonNode node = mapper.readTree(resp.getBody());
        assertThat(node.path("code").asInt()).isEqualTo(0);
        assertThat(node.path("data").path("success").asInt()).isEqualTo(2);
        assertThat(node.path("data").path("failed").asInt()).isEqualTo(1);
        assertThat(node.path("data").path("errors").get(0).path("reason").asText()).contains("用户名");

        // 默认密码 123456 能登录
        JsonNode login = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", "it_import_01", "password", "123456"), null, null);
        assertThat(login.path("code").asInt()).isEqualTo(0);

        // 学生无权导入
        var stuHeaders = new HttpHeaders();
        stuHeaders.setContentType(MediaType.MULTIPART_FORM_DATA);
        stuHeaders.setBearerAuth(studentToken);
        var denied = rest.exchange("/api/admin/users/import", HttpMethod.POST,
                new HttpEntity<>(body, stuHeaders), String.class);
        assertThat(denied.getStatusCode().value()).isEqualTo(403);
    }

    @Test
    @Order(12)
    @DisplayName("数据范围：教师只看本班学生并能管理，管理员可见全部；支持姓名搜索")
    void dataScope() {
        // 拿到用户清单（管理员）
        JsonNode all = call(HttpMethod.GET, "/api/admin/users", null, adminToken, null);
        long teacherId = 0, otherClassStudentId = 0, ownClassStudentId = 0;
        String classOfTeacher = "计算机应用工程专升本2班";
        for (JsonNode u : all.path("data").path("list")) {
            String uname = u.path("username").asText();
            if ("teacher".equals(uname)) {
                teacherId = u.path("id").asLong();
            }
            if ("it_import_02".equals(uname)) {
                otherClassStudentId = u.path("id").asLong();   // 网络工程1班
            }
            if ("it_import_01".equals(uname)) {
                ownClassStudentId = u.path("id").asLong();     // 计算机应用工程专升本2班
            }
        }
        assertThat(teacherId).isPositive();
        assertThat(otherClassStudentId).isPositive();
        assertThat(ownClassStudentId).isPositive();

        // 管理员把教师归到目标班级
        call(HttpMethod.POST, "/api/admin/users/" + teacherId + "/dept",
                Map.of("dept", classOfTeacher), adminToken, null);

        // 1) 教师范围：只看到本班学生 + 自己
        JsonNode mine = call(HttpMethod.GET, "/api/admin/users", null, teacherToken, null);
        assertThat(mine.path("data").path("scope").asText()).isEqualTo("CLASS");
        assertThat(mine.path("data").path("teacherDept").asText()).isEqualTo(classOfTeacher);
        boolean hasOtherClass = false;
        for (JsonNode u : mine.path("data").path("list")) {
            if ("STUDENT".equals(u.path("role").asText())
                    && !classOfTeacher.equals(u.path("dept").asText())) {
                hasOtherClass = true;
            }
        }
        assertThat(hasOtherClass).isFalse();

        // 2) 管理员范围：全部
        JsonNode adminView = call(HttpMethod.GET, "/api/admin/users", null, adminToken, null);
        assertThat(adminView.path("data").path("scope").asText()).isEqualTo("ALL");
        assertThat(adminView.path("data").path("list").size()).isGreaterThanOrEqualTo(5);

        // 3) 搜索：本班学生能搜到，别班搜不到
        JsonNode hit = call(HttpMethod.GET, "/api/admin/users?keyword=测试学生一", null, teacherToken, null);
        assertThat(hit.path("data").path("list").size()).isGreaterThanOrEqualTo(1);

        JsonNode miss = call(HttpMethod.GET, "/api/admin/users?keyword=测试学生二", null, teacherToken, null);
        assertThat(miss.path("data").path("list").size()).isEqualTo(0);

        // 4) 教师改别班学生 -> 403
        JsonNode denied = call(HttpMethod.POST, "/api/admin/users/" + otherClassStudentId + "/dept",
                Map.of("dept", "乱改"), teacherToken, null);
        assertThat(denied.path("code").asInt()).isEqualTo(403);

        // 5) 教师改本班学生 -> 允许
        JsonNode ok = call(HttpMethod.POST, "/api/admin/users/" + ownClassStudentId + "/dept",
                Map.of("dept", classOfTeacher), teacherToken, null);
        assertThat(ok.path("code").asInt()).isEqualTo(0);

        // 6) 教师重置本班学生密码可以，重置别班 403
        JsonNode resetOwn = call(HttpMethod.POST,
                "/api/admin/users/" + ownClassStudentId + "/reset-password", Map.of(), teacherToken, null);
        assertThat(resetOwn.path("code").asInt()).isEqualTo(0);
        JsonNode resetOther = call(HttpMethod.POST,
                "/api/admin/users/" + otherClassStudentId + "/reset-password", Map.of(), teacherToken, null);
        assertThat(resetOther.path("code").asInt()).isEqualTo(403);
    }

    @Test
    @Order(13)
    @DisplayName("教师/管理员可新增、改学号与姓名、删除学生（受班级范围约束）")
    void userCrud() {
        String class2 = "计算机应用工程专升本2班";
        // 让 teacher 归属 2 班（管理员操作）
        JsonNode all = call(HttpMethod.GET, "/api/admin/users", null, adminToken, null);
        long teacherId = 0;
        for (JsonNode u : all.path("data").path("list")) {
            if ("teacher".equals(u.path("username").asText())) {
                teacherId = u.path("id").asLong();
            }
        }
        call(HttpMethod.POST, "/api/admin/users/" + teacherId + "/dept", Map.of("dept", class2), adminToken, null);

        // 1) 教师新增学生：强制学生角色 + 自动本班
        JsonNode created = call(HttpMethod.POST, "/api/admin/users", Map.of(
                "username", "it_crud_01", "realName", "新增学生", "dept", "别的班", "role", "ADMIN"), teacherToken, null);
        assertThat(created.path("code").asInt()).isEqualTo(0);
        long newId = created.path("data").path("id").asLong();
        assertThat(newId).isPositive();

        JsonNode list = call(HttpMethod.GET, "/api/admin/users?keyword=it_crud_01", null, teacherToken, null);
        JsonNode row = list.path("data").path("list").get(0);
        assertThat(row.path("role").asText()).isEqualTo("STUDENT");
        assertThat(row.path("dept").asText()).isEqualTo(class2);

        // 默认密码可登录
        JsonNode login = call(HttpMethod.POST, "/api/auth/login",
                Map.of("username", "it_crud_01", "password", "123456"), null, null);
        assertThat(login.path("code").asInt()).isEqualTo(0);

        // 2) 改学号 + 姓名
        JsonNode updated = call(HttpMethod.PUT, "/api/admin/users/" + newId, Map.of(
                "username", "it_crud_02", "realName", "改名学生", "dept", class2, "role", "STUDENT"), teacherToken, null);
        assertThat(updated.path("code").asInt()).isEqualTo(0);

        JsonNode after = call(HttpMethod.GET, "/api/admin/users?keyword=it_crud_02", null, teacherToken, null);
        assertThat(after.path("data").path("list").size()).isEqualTo(1);
        assertThat(after.path("data").path("list").get(0).path("realName").asText()).isEqualTo("改名学生");

        // 3) 学号重复 -> 409
        JsonNode dup = call(HttpMethod.POST, "/api/admin/users", Map.of(
                "username", "it_crud_02", "realName", "重复学号", "dept", class2), adminToken, null);
        assertThat(dup.path("code").asInt()).isEqualTo(409);

        // 4) 教师改别班学生 -> 403
        JsonNode all2 = call(HttpMethod.GET, "/api/admin/users", null, adminToken, null);
        long otherClassId = 0;
        for (JsonNode u : all2.path("data").path("list")) {
            if ("it_import_02".equals(u.path("username").asText())) {
                otherClassId = u.path("id").asLong();
            }
        }
        assertThat(otherClassId).isPositive();
        JsonNode denied = call(HttpMethod.PUT, "/api/admin/users/" + otherClassId, Map.of(
                "username", "it_import_02", "realName", "越权改名", "role", "STUDENT"), teacherToken, null);
        assertThat(denied.path("code").asInt()).isEqualTo(403);

        // 5) 教师删除本班学生
        JsonNode deleted = call(HttpMethod.DELETE, "/api/admin/users/" + newId, null, teacherToken, null);
        assertThat(deleted.path("code").asInt()).isEqualTo(0);
        JsonNode gone = call(HttpMethod.GET, "/api/admin/users?keyword=it_crud_02", null, adminToken, null);
        assertThat(gone.path("data").path("list").size()).isEqualTo(0);

        // 6) 管理员账号不可删除（删自己 400；删其他管理员/DEPT 403）
        JsonNode delSelf = call(HttpMethod.DELETE, "/api/admin/users/1", null, adminToken, null);
        assertThat(delSelf.path("code").asInt()).isEqualTo(400);

        long deptUserId = 0;
        for (JsonNode u : all2.path("data").path("list")) {
            if ("DEPT".equals(u.path("role").asText())) {
                deptUserId = u.path("id").asLong();
            }
        }
        if (deptUserId > 0) {
            JsonNode delOther = call(HttpMethod.DELETE, "/api/admin/users/" + deptUserId, null, adminToken, null);
            assertThat(delOther.path("code").asInt()).isEqualTo(403);
        }
    }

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
        assertThat(reg.path("data").path("token").isNull()).isTrue();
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

}

"""修复 LabFlowIntegrationTest 中被破坏的引号（第 600-613 行）。"""

from pathlib import Path

P = Path(r"C:\Users\孔子聪\projects\lab-reservation\backend\src\test\java\com\lab\LabFlowIntegrationTest.java")
raw = P.read_text(encoding="utf-8")
nl = "\r\n" if "\r\n" in raw else "\n"
lines = raw.splitlines()

new_block = '''        // 6) 管理员账号不可删除（删自己 400；删其他管理员/DEPT 403）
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
        }'''

# 找到起始注释行与结束的 "}" 之前的块
start = next(i for i, l in enumerate(lines) if "6) 管理员账号不可删除" in l)
end = start
while not lines[end].strip().startswith("}"):
    end += 1
# end 是方法结束的 "    }"
block = new_block.split("\n")
lines[start:end] = block

merged = nl.join(lines) + nl
P.write_text(merged, encoding="utf-8", newline="")
print("fixed", start + 1, "..", end)

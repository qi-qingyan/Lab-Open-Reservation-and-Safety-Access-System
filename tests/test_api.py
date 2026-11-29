import json
import sys
import urllib.error
import urllib.request
from datetime import date, timedelta

BASE = "http://127.0.0.1:8077"


class Client:
    def __init__(self):
        self.cookie = None

    def req(self, method, path, body=None):
        data = json.dumps(body).encode() if body is not None else None
        r = urllib.request.Request(BASE + path, data=data, method=method)
        r.add_header("Content-Type", "application/json")
        if self.cookie:
            r.add_header("Cookie", self.cookie)
        try:
            with urllib.request.urlopen(r, timeout=10) as resp:
                raw = resp.read().decode()
                setc = resp.headers.get("Set-Cookie")
                if setc:
                    self.cookie = setc.split(";")[0]
                return resp.status, json.loads(raw) if raw else {}
        except urllib.error.HTTPError as e:
            raw = e.read().decode()
            return e.code, json.loads(raw) if raw else {}

    def login(self, u, p):
        code, data = self.req("POST", "/api/login", {"username": u, "password": p})
        assert code == 200, (code, data)
        return data


def main():
    ok = 0
    fail = []

    def check(name, cond, extra=""):
        nonlocal ok
        if cond:
            ok += 1
            print(f"  ✓ {name}")
        else:
            fail.append(name)
            print(f"  ✗ {name} {extra}")

    tomorrow = (date.today() + timedelta(days=2)).isoformat()

    print("[1] 登录")
    student = Client(); student.login("student", "student123")
    teacher = Client(); teacher.login("teacher", "teacher123")
    admin = Client(); admin.login("admin", "admin123")
    check("三个默认账号都能登录", True)

    print("[2] 实验室列表")
    code, data = admin.req("GET", "/api/labs")
    labs = {l["name"]: l for l in data["labs"]}
    check("实验室有种子数据", len(labs) >= 4, data)
    secure = labs["网络安全实验室"]
    normal = labs["软件工程实验室"]

    print("[3] 高危实验室必须先过测验")
    code, data = student.req("POST", "/api/reservations", {
        "lab_id": secure["id"], "day": tomorrow, "start_time": "14:00", "end_time": "16:00"})
    check("未测验预约被拒（403）", code == 403, (code, data))

    print("[4] 做安全测验")
    code, data = student.req("GET", f"/api/quiz?lab_id={secure['id']}")
    qs = data["questions"]
    check("拿到 5 道题", len(qs) == 5, len(qs))

    # 正确答案从数据库取（测试脚本直连）
    import sqlite3
    conn = sqlite3.connect(r"C:\Users\孔子聪\projects\lab-reservation\data\lab.db")
    answers = {str(r[0]): r[1] for r in conn.execute(
        "SELECT id,answer FROM quiz_questions WHERE risk_level>=2")}
    conn.close()

    code, data = student.req("POST", "/api/quiz/submit", {"lab_id": secure["id"], "answers": answers})
    check("测验满分通过", code == 200 and data.get("passed") is True, (code, data))

    print("[5] 提交预约")
    code, data = student.req("POST", "/api/reservations", {
        "lab_id": secure["id"], "day": tomorrow, "start_time": "14:00", "end_time": "16:00",
        "purpose": "安全实验练习"})
    check("预约成功", code == 200, (code, data))
    rid = data.get("id")

    print("[6] 冲突检测")
    other = Client(); other.login("admin", "admin123")
    code, data = student.req("POST", "/api/reservations", {
        "lab_id": secure["id"], "day": tomorrow, "start_time": "15:00", "end_time": "17:00"})
    check("重叠时段被拒（409）", code == 409, (code, data))

    code, data = student.req("POST", "/api/reservations", {
        "lab_id": normal["id"], "day": tomorrow, "start_time": "20:00", "end_time": "23:00"})
    check("超出开放时间被拒（400）", code == 400, (code, data))

    print("[7] 审批")
    code, data = teacher.req("GET", "/api/reservations?scope=pending")
    check("教师能看到待审批", any(r["id"] == rid for r in data["reservations"]), data)
    code, data = student.req("POST", f"/api/reservations/{rid}/decision", {"action": "approve"})
    check("学生不能审批（403）", code == 403, (code, data))
    code, data = teacher.req("POST", f"/api/reservations/{rid}/decision", {"action": "approve"})
    check("教师审批通过", code == 200, (code, data))

    code, data = student.req("GET", "/api/reservations?scope=mine")
    row = [r for r in data["reservations"] if r["id"] == rid][0]
    code_ = row.get("code")
    check("生成了 6 位准入码", bool(code_) and len(code_) == 6 and code_.isdigit(), code_)

    print("[8] 门禁核验")
    # 预约在未来，准入码尚未到生效窗口 -> 应当拒绝（过期判断用的是 end+30min，未来日期不会过期，所以这里只验证码有效）
    code, data = admin.req("POST", "/api/gate/verify", {"code": "000000"})
    check("错误准入码被拒（403）", code == 403, (code, data))

    print("[9] 统计与权限")
    code, data = teacher.req("GET", "/api/stats")
    check("教师可看统计", code == 200 and "stats" in data, (code, data))
    code, data = student.req("GET", "/api/stats")
    check("学生看统计被拒（403）", code == 403, (code, data))
    code, data = student.req("GET", "/api/audit")
    check("学生看审计被拒（403）", code == 403, (code, data))
    code, data = admin.req("GET", "/api/audit")
    check("管理员可看审计", code == 200 and len(data["audit"]) > 0, (code, data))

    print(f"\n通过 {ok} 项，失败 {len(fail)} 项")
    if fail:
        print("失败项：", ", ".join(fail))
        return 1
    return 0


if __name__ == "__main__":
    sys.exit(main())

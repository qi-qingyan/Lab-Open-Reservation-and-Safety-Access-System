"""从本机运行中的后端抓取真实响应，保存为在线演示版的演示数据。"""

import json
import urllib.request
from pathlib import Path

BASE = "http://127.0.0.1:8080"
OUT = Path(r"C:\Users\孔子聪\projects\lab-reservation\docs\demo")
OUT.mkdir(parents=True, exist_ok=True)


def call(path, token=None, method="GET", body=None):
    req = urllib.request.Request(BASE + path, method=method)
    if token:
        req.add_header("Authorization", "Bearer " + token)
    data = None
    if body is not None:
        data = json.dumps(body).encode("utf-8")
        req.add_header("Content-Type", "application/json; charset=utf-8")
    with urllib.request.urlopen(req, data=data, timeout=15) as r:
        return json.loads(r.read().decode("utf-8"))


def login(u, p):
    return call("/api/auth/login", method="POST", body={"username": u, "password": p})["data"]["token"]


admin = login("admin", "admin123")
student = login("student", "student123")

gets = {
    "labs": "/api/labs",
    "reservationsAll": "/api/reservations?scope=all",
    "reservationsPending": "/api/reservations?scope=pending",
    "reservationsMine": "/api/reservations?scope=mine",
    "statsOverview": "/api/stats/overview",
    "statsTrend": "/api/stats/trend",
    "statsLabs": "/api/stats/labs",
    "statsHours": "/api/stats/hours",
    "permits": "/api/permits",
    "examQuestions": "/api/exam/questions",
    "examRecords": "/api/exam/records",
    "faults": "/api/faults",
    "auditLogs": "/api/audit?limit=200",
    "gateLogs": "/api/gate/logs?limit=50",
    "usageMine": "/api/usage/mine",
    "adminUsers": "/api/admin/users",
    "pendingAudit": "/api/admin/audit/pending",
    "pendingCount": "/api/admin/audit/pending/count",
    "deletedUsers": "/api/admin/users/deleted",
}

data = {}
for key, path in gets.items():
    token = student if key == "reservationsMine" else admin
    try:
        data[key] = call(path, token)["data"]
        print(f"  OK  {key:22s} {path}")
    except Exception as e:  # noqa: BLE001
        print(f"  ERR {key:22s} {path} -> {e}")
        data[key] = [] if "pendingCount" not in key else {"count": 0}

js = "/* 自动生成：来自真实后端的接口快照（%s） */\nwindow.__MOCK_DATA__ = %s;\n" % (
    "lab-reservation demo",
    json.dumps(data, ensure_ascii=False, indent=1),
)
(OUT / "mock-data.js").write_text(js, encoding="utf-8")
print(f"\n已生成 {OUT / 'mock-data.js'}（{len(js) // 1024} KB）")

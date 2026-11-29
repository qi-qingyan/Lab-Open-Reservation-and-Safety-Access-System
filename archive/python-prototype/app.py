#!/usr/bin/env python3
"""实验室开放预订与安全访问系统 —— 零依赖单体服务。

启动：
    python app.py            # 默认 http://127.0.0.1:8000
    python app.py --port 8080

默认账号（首次启动自动创建，可用环境变量改密码）：
    admin   / admin123     管理员
    teacher / teacher123   指导教师
    student / student123   学生
"""

from __future__ import annotations

import argparse
import json
import re
import secrets
import sqlite3
import sys
from datetime import date, datetime, timedelta
from http.cookies import SimpleCookie
from http.server import BaseHTTPRequestHandler, ThreadingHTTPServer
from pathlib import Path

import auth
import db

ROOT = Path(__file__).resolve().parent
STATIC = ROOT / "static"

MIME = {
    ".html": "text/html; charset=utf-8",
    ".css": "text/css; charset=utf-8",
    ".js": "application/javascript; charset=utf-8",
    ".svg": "image/svg+xml",
    ".ico": "image/x-icon",
    ".json": "application/json; charset=utf-8",
}

TIME_RE = re.compile(r"^([01]\d|2[0-3]):[0-5]\d$")
DATE_RE = re.compile(r"^\d{4}-\d{2}-\d{2}$")


# ----------------------------------------------------------------- utils
def now_str() -> str:
    return datetime.now().strftime("%Y-%m-%d %H:%M:%S")


def minutes(hhmm: str) -> int:
    h, m = hhmm.split(":")
    return int(h) * 60 + int(m)


def overlap(a1: str, a2: str, b1: str, b2: str) -> bool:
    return minutes(a1) < minutes(b2) and minutes(b1) < minutes(a2)


def gen_code() -> str:
    return f"{secrets.randbelow(1_000_000):06d}"


class ApiError(Exception):
    def __init__(self, status: int, message: str):
        super().__init__(message)
        self.status = status
        self.message = message


# ---------------------------------------------------------------- server
class Handler(BaseHTTPRequestHandler):
    server_version = "LabReservation/1.0"

    # ---- 基础设施
    def log_message(self, fmt: str, *args) -> None:  # 精简日志
        sys.stderr.write("%s - %s\n" % (self.address_string(), fmt % args))

    def _send(self, status: int, body: bytes, ctype: str, extra: list[tuple[str, str]] | None = None) -> None:
        self.send_response(status)
        self.send_header("Content-Type", ctype)
        self.send_header("Content-Length", str(len(body)))
        self.send_header("Cache-Control", "no-store")
        for k, v in extra or []:
            self.send_header(k, v)
        self.end_headers()
        if self.command != "HEAD":
            self.wfile.write(body)

    def json(self, data, status: int = 200, extra=None) -> None:
        body = json.dumps(data, ensure_ascii=False).encode("utf-8")
        self._send(status, body, "application/json; charset=utf-8", extra)

    def error(self, status: int, message: str) -> None:
        self.json({"error": message}, status)

    def body_json(self) -> dict:
        length = int(self.headers.get("Content-Length") or 0)
        if length <= 0:
            return {}
        raw = self.rfile.read(length)
        try:
            data = json.loads(raw.decode("utf-8"))
        except (json.JSONDecodeError, UnicodeDecodeError):
            raise ApiError(400, "请求体不是合法 JSON")
        if not isinstance(data, dict):
            raise ApiError(400, "请求体必须是对象")
        return data

    def cookie_uid(self) -> int | None:
        raw = self.headers.get("Cookie")
        if not raw:
            return None
        jar = SimpleCookie()
        try:
            jar.load(raw)
        except Exception:  # noqa: BLE001
            return None
        morsel = jar.get("sid")
        return auth.parse_session(morsel.value if morsel else None)

    def current_user(self, required: bool = True):
        uid = self.cookie_uid()
        if uid is None:
            if required:
                raise ApiError(401, "请先登录")
            return None
        conn = db.connect()
        try:
            row = conn.execute("SELECT id,username,name,role FROM users WHERE id=?", (uid,)).fetchone()
        finally:
            conn.close()
        if row is None:
            if required:
                raise ApiError(401, "会话失效，请重新登录")
            return None
        return dict(row)

    def require_role(self, *roles: str) -> dict:
        user = self.current_user()
        if user["role"] not in roles:
            raise ApiError(403, "没有权限执行该操作")
        return user

    def audit(self, actor: str, action: str, target: str = "", detail: str = "") -> None:
        conn = db.connect()
        try:
            conn.execute(
                "INSERT INTO audit(actor,action,target,detail) VALUES (?,?,?,?)",
                (actor, action, target, detail),
            )
            conn.commit()
        finally:
            conn.close()

    # ---- 路由分发
    def do_GET(self) -> None:  # noqa: N802
        self.dispatch("GET")

    def do_POST(self) -> None:  # noqa: N802
        self.dispatch("POST")

    def do_PATCH(self) -> None:  # noqa: N802
        self.dispatch("PATCH")

    def dispatch(self, method: str) -> None:
        path, _, query = self.path.partition("?")
        self.query = {}
        for pair in query.split("&"):
            if not pair:
                continue
            k, _, v = pair.partition("=")
            from urllib.parse import unquote_plus

            self.query[unquote_plus(k)] = unquote_plus(v)
        try:
            if path.startswith("/api/"):
                self.route_api(method, path)
            else:
                self.serve_static(path)
        except ApiError as e:
            self.error(e.status, e.message)
        except Exception as e:  # noqa: BLE001
            import traceback

            traceback.print_exc()
            self.error(500, f"服务器内部错误：{e}")

    def route_api(self, method: str, path: str) -> None:
        routes = [
            ("POST", r"^/api/register$", self.api_register),
            ("POST", r"^/api/login$", self.api_login),
            ("POST", r"^/api/logout$", self.api_logout),
            ("GET", r"^/api/me$", self.api_me),
            ("GET", r"^/api/labs$", self.api_labs_list),
            ("POST", r"^/api/labs$", self.api_labs_create),
            ("PATCH", r"^/api/labs/(\d+)$", self.api_labs_update),
            ("GET", r"^/api/reservations$", self.api_res_list),
            ("POST", r"^/api/reservations$", self.api_res_create),
            ("POST", r"^/api/reservations/(\d+)/decision$", self.api_res_decision),
            ("POST", r"^/api/reservations/(\d+)/cancel$", self.api_res_cancel),
            ("GET", r"^/api/quiz$", self.api_quiz_get),
            ("POST", r"^/api/quiz/submit$", self.api_quiz_submit),
            ("POST", r"^/api/gate/verify$", self.api_gate_verify),
            ("POST", r"^/api/gate/exit$", self.api_gate_exit),
            ("GET", r"^/api/stats$", self.api_stats),
            ("GET", r"^/api/audit$", self.api_audit),
        ]
        for m, pattern, fn in routes:
            if m != method:
                continue
            match = re.match(pattern, path)
            if match:
                fn(*match.groups())
                return
        raise ApiError(404, "接口不存在")

    # ---- 静态资源
    def serve_static(self, path: str) -> None:
        if path in ("/", "/index.html"):
            target = STATIC / "index.html"
        elif path.startswith("/static/"):
            target = STATIC / path[len("/static/"):]
        else:
            target = STATIC / "index.html"
        try:
            target = target.resolve()
            if STATIC.resolve() not in target.parents and target != STATIC.resolve():
                raise ApiError(403, "禁止访问")
            data = target.read_bytes()
        except FileNotFoundError:
            raise ApiError(404, "文件不存在")
        self._send(200, data, MIME.get(target.suffix.lower(), "application/octet-stream"))

    # ------------------------------------------------------------ 账号
    def api_register(self) -> None:
        data = self.body_json()
        username = str(data.get("username", "")).strip()
        password = str(data.get("password", ""))
        name = str(data.get("name", "")).strip() or username
        role = str(data.get("role", "student"))
        if not re.match(r"^[A-Za-z0-9_]{3,32}$", username):
            raise ApiError(400, "用户名需为 3~32 位字母、数字或下划线")
        if len(password) < 6:
            raise ApiError(400, "密码至少 6 位")
        if role not in ("student", "teacher"):
            raise ApiError(400, "只能注册学生或教师账号")

        conn = db.connect()
        try:
            if conn.execute("SELECT 1 FROM users WHERE username=?", (username,)).fetchone():
                raise ApiError(409, "用户名已存在")
            conn.execute(
                "INSERT INTO users(username,password_hash,name,role) VALUES (?,?,?,?)",
                (username, auth.hash_password(password), name, role),
            )
            conn.commit()
            uid = conn.execute("SELECT id FROM users WHERE username=?", (username,)).fetchone()["id"]
        finally:
            conn.close()
        self.audit(username, "register", username, f"role={role}")
        self.json({"ok": True, "uid": uid}, extra=[("Set-Cookie", self._session_cookie(uid))])

    def _session_cookie(self, uid: int) -> str:
        return f"sid={auth.make_session(uid)}; Path=/; HttpOnly; SameSite=Lax; Max-Age={auth.SESSION_TTL}"

    def api_login(self) -> None:
        data = self.body_json()
        username = str(data.get("username", "")).strip()
        password = str(data.get("password", ""))
        conn = db.connect()
        try:
            row = conn.execute("SELECT * FROM users WHERE username=?", (username,)).fetchone()
        finally:
            conn.close()
        if row is None or not auth.verify_password(password, row["password_hash"]):
            self.audit(username or "-", "login_failed", username)
            raise ApiError(401, "用户名或密码错误")
        self.audit(username, "login", username)
        self.json(
            {"ok": True, "user": {"id": row["id"], "username": row["username"], "name": row["name"], "role": row["role"]}},
            extra=[("Set-Cookie", self._session_cookie(row["id"]))],
        )

    def api_logout(self) -> None:
        user = self.current_user(required=False)
        if user:
            self.audit(user["username"], "logout", user["username"])
        self.json({"ok": True}, extra=[("Set-Cookie", "sid=; Path=/; HttpOnly; Max-Age=0")])

    def api_me(self) -> None:
        user = self.current_user(required=False)
        self.json({"user": user})

    # ------------------------------------------------------------ 实验室
    def api_labs_list(self) -> None:
        conn = db.connect()
        try:
            rows = [dict(r) for r in conn.execute("SELECT * FROM labs ORDER BY id")]
        finally:
            conn.close()
        self.json({"labs": rows})

    def api_labs_create(self) -> None:
        user = self.require_role("admin")
        data = self.body_json()
        name = str(data.get("name", "")).strip()
        location = str(data.get("location", "")).strip()
        if not name or not location:
            raise ApiError(400, "名称和位置必填")
        capacity = max(1, int(data.get("capacity") or 1))
        open_from = str(data.get("open_from", "08:00"))
        open_to = str(data.get("open_to", "22:00"))
        if not TIME_RE.match(open_from) or not TIME_RE.match(open_to) or minutes(open_from) >= minutes(open_to):
            raise ApiError(400, "开放时间不合法")
        risk = int(data.get("risk_level") or 1)
        if risk not in (1, 2, 3):
            raise ApiError(400, "风险等级只能是 1/2/3")
        need_quiz = 1 if data.get("need_quiz") else 0
        conn = db.connect()
        try:
            cur = conn.execute(
                "INSERT INTO labs(name,location,capacity,open_from,open_to,risk_level,need_quiz)"
                " VALUES (?,?,?,?,?,?,?)",
                (name, location, capacity, open_from, open_to, risk, need_quiz),
            )
            conn.commit()
            new_id = cur.lastrowid
        finally:
            conn.close()
        self.audit(user["username"], "lab_create", str(new_id), name)
        self.json({"ok": True, "id": new_id})

    def api_labs_update(self, lab_id: str) -> None:
        user = self.require_role("admin")
        data = self.body_json()
        fields, values = [], []
        for key in ("name", "location", "open_from", "open_to"):
            if key in data:
                fields.append(f"{key}=?")
                values.append(str(data[key]).strip())
        for key in ("capacity", "risk_level"):
            if key in data:
                fields.append(f"{key}=?")
                values.append(int(data[key]))
        if "need_quiz" in data:
            fields.append("need_quiz=?")
            values.append(1 if data["need_quiz"] else 0)
        if "active" in data:
            fields.append("active=?")
            values.append(1 if data["active"] else 0)
        if not fields:
            raise ApiError(400, "没有需要更新的字段")
        values.append(int(lab_id))
        conn = db.connect()
        try:
            conn.execute(f"UPDATE labs SET {', '.join(fields)} WHERE id=?", values)
            conn.commit()
        finally:
            conn.close()
        self.audit(user["username"], "lab_update", lab_id, json.dumps(data, ensure_ascii=False))
        self.json({"ok": True})

    # ------------------------------------------------------------ 预约
    def _res_row(self, conn, rid: int):
        return conn.execute(
            """SELECT r.*, u.username, u.name AS user_name, l.name AS lab_name, l.location
               FROM reservations r
               JOIN users u ON u.id = r.user_id
               JOIN labs  l ON l.id = r.lab_id
               WHERE r.id = ?""",
            (rid,),
        ).fetchone()

    def api_res_list(self) -> None:
        user = self.current_user()
        scope = self.query.get("scope", "mine")
        conn = db.connect()
        try:
            base = """SELECT r.*, u.username, u.name AS user_name, l.name AS lab_name, l.location
                      FROM reservations r
                      JOIN users u ON u.id = r.user_id
                      JOIN labs  l ON l.id = r.lab_id"""
            if scope == "mine":
                rows = conn.execute(base + " WHERE r.user_id=? ORDER BY r.day DESC, r.start_time DESC", (user["id"],))
            elif scope == "pending":
                if user["role"] == "student":
                    raise ApiError(403, "只有教师/管理员可以查看待审列表")
                rows = conn.execute(base + " WHERE r.status='pending' ORDER BY r.day, r.start_time")
            elif scope == "all":
                if user["role"] == "student":
                    raise ApiError(403, "没有权限")
                rows = conn.execute(base + " ORDER BY r.day DESC, r.start_time DESC LIMIT 200")
            else:
                raise ApiError(400, "未知的 scope")
            data = [dict(r) for r in rows]
        finally:
            conn.close()
        self.json({"reservations": data})

    def api_res_create(self) -> None:
        user = self.current_user()
        data = self.body_json()
        lab_id = int(data.get("lab_id") or 0)
        day = str(data.get("day", "")).strip()
        start = str(data.get("start_time", "")).strip()
        end = str(data.get("end_time", "")).strip()
        purpose = str(data.get("purpose", "")).strip()

        if not DATE_RE.match(day):
            raise ApiError(400, "日期格式应为 YYYY-MM-DD")
        try:
            d = date.fromisoformat(day)
        except ValueError:
            raise ApiError(400, "日期不合法")
        if d < date.today():
            raise ApiError(400, "不能预约过去的日期")
        if d > date.today() + timedelta(days=30):
            raise ApiError(400, "最多只能预约 30 天内")
        if not TIME_RE.match(start) or not TIME_RE.match(end) or minutes(start) >= minutes(end):
            raise ApiError(400, "时间段不合法")
        if minutes(end) - minutes(start) < 30:
            raise ApiError(400, "单次预约至少 30 分钟")

        conn = db.connect()
        try:
            lab = conn.execute("SELECT * FROM labs WHERE id=? AND active=1", (lab_id,)).fetchone()
            if lab is None:
                raise ApiError(404, "实验室不存在或已停用")
            if minutes(start) < minutes(lab["open_from"]) or minutes(end) > minutes(lab["open_to"]):
                raise ApiError(400, f"超出开放时间（{lab['open_from']}–{lab['open_to']}）")

            # 安全准入：高危实验室需先通过测验
            if lab["need_quiz"]:
                passed = conn.execute(
                    "SELECT 1 FROM quiz_results WHERE user_id=? AND lab_id=? AND passed=1 LIMIT 1",
                    (user["id"], lab_id),
                ).fetchone()
                if not passed:
                    raise ApiError(403, "该实验室要求先通过安全知识测验")

            # 冲突检测：同一实验室同一天时间重叠
            rows = conn.execute(
                "SELECT start_time,end_time,status,user_id FROM reservations"
                " WHERE lab_id=? AND day=? AND status IN ('pending','approved')",
                (lab_id, day),
            ).fetchall()
            for r in rows:
                if overlap(start, end, r["start_time"], r["end_time"]):
                    if r["user_id"] == user["id"]:
                        raise ApiError(409, "你在这个时段已有预约")
                    raise ApiError(409, f"该时段已被占用（{r['start_time']}–{r['end_time']}）")

            # 容量：同一时段已批准的人数
            approved = conn.execute(
                "SELECT COUNT(*) c FROM reservations WHERE lab_id=? AND day=? AND status='approved'"
                " AND start_time < ? AND end_time > ?",
                (lab_id, day, end, start),
            ).fetchone()["c"]
            if approved >= lab["capacity"]:
                raise ApiError(409, "该时段人数已满")

            cur = conn.execute(
                "INSERT INTO reservations(user_id,lab_id,day,start_time,end_time,purpose)"
                " VALUES (?,?,?,?,?,?)",
                (user["id"], lab_id, day, start, end, purpose),
            )
            conn.commit()
            rid = cur.lastrowid
        finally:
            conn.close()
        self.audit(user["username"], "reservation_create", str(rid), f"{day} {start}-{end} lab={lab_id}")
        self.json({"ok": True, "id": rid})

    def api_res_decision(self, rid: str) -> None:
        user = self.require_role("teacher", "admin")
        data = self.body_json()
        action = str(data.get("action", ""))
        if action not in ("approve", "reject"):
            raise ApiError(400, "action 只能是 approve 或 reject")

        conn = db.connect()
        try:
            row = self._res_row(conn, int(rid))
            if row is None:
                raise ApiError(404, "预约不存在")
            if row["status"] != "pending":
                raise ApiError(409, f"该预约当前状态为 {row['status']}，不能再次审批")
            if row["user_id"] == user["id"]:
                raise ApiError(403, "不能审批自己的预约")

            if action == "approve":
                code = gen_code()
                start_dt = datetime.fromisoformat(f"{row['day']} {row['start_time']}")
                end_dt = datetime.fromisoformat(f"{row['day']} {row['end_time']}")
                expire = end_dt + timedelta(minutes=30)
                conn.execute(
                    "UPDATE reservations SET status='approved', code=?, code_expire=?, approver_id=?, approved_at=?"
                    " WHERE id=?",
                    (code, expire.strftime("%Y-%m-%d %H:%M:%S"), user["id"], now_str(), int(rid)),
                )
            else:
                conn.execute("UPDATE reservations SET status='rejected', approver_id=?, approved_at=? WHERE id=?", (user["id"], now_str(), int(rid)))
            conn.commit()
        finally:
            conn.close()
        self.audit(user["username"], f"reservation_{action}", rid, row["user_name"])
        self.json({"ok": True})

    def api_res_cancel(self, rid: str) -> None:
        user = self.current_user()
        conn = db.connect()
        try:
            row = self._res_row(conn, int(rid))
            if row is None:
                raise ApiError(404, "预约不存在")
            if user["role"] == "student" and row["user_id"] != user["id"]:
                raise ApiError(403, "只能取消自己的预约")
            if row["status"] in ("cancelled", "finished"):
                raise ApiError(409, "该预约已结束，无法取消")
            conn.execute("UPDATE reservations SET status='cancelled' WHERE id=?", (int(rid),))
            conn.commit()
        finally:
            conn.close()
        self.audit(user["username"], "reservation_cancel", rid)
        self.json({"ok": True})

    # ------------------------------------------------------------ 安全测验
    def api_quiz_get(self) -> None:
        self.current_user()
        lab_id = int(self.query.get("lab_id", "0") or 0)
        conn = db.connect()
        try:
            rows = conn.execute(
                "SELECT id,question,options FROM quiz_questions WHERE risk_level>=2 ORDER BY id"
            ).fetchall()
        finally:
            conn.close()
        questions = [{"id": r["id"], "question": r["question"], "options": json.loads(r["options"])} for r in rows]
        self.json({"lab_id": lab_id, "questions": questions})

    def api_quiz_submit(self) -> None:
        user = self.current_user()
        data = self.body_json()
        lab_id = int(data.get("lab_id") or 0)
        answers = data.get("answers") or {}
        if not isinstance(answers, dict):
            raise ApiError(400, "answers 必须是对象")

        conn = db.connect()
        try:
            if conn.execute("SELECT 1 FROM labs WHERE id=?", (lab_id,)).fetchone() is None:
                raise ApiError(404, "实验室不存在")
            rows = conn.execute("SELECT id,answer FROM quiz_questions WHERE risk_level>=2").fetchall()
            if not rows:
                raise ApiError(500, "题库为空")
            correct = 0
            for r in rows:
                got = answers.get(str(r["id"]))
                if got is not None and int(got) == r["answer"]:
                    correct += 1
            score = round(correct / len(rows) * 100)
            passed = 1 if score >= 80 else 0
            conn.execute(
                "INSERT INTO quiz_results(user_id,lab_id,score,passed) VALUES (?,?,?,?)",
                (user["id"], lab_id, score, passed),
            )
            conn.commit()
        finally:
            conn.close()
        self.audit(user["username"], "quiz_submit", str(lab_id), f"score={score} passed={passed}")
        self.json({"ok": True, "score": score, "passed": bool(passed)})

    # ------------------------------------------------------------ 门禁
    def api_gate_verify(self) -> None:
        data = self.body_json()
        code = str(data.get("code", "")).strip()
        if not code.isdigit() or len(code) != 6:
            raise ApiError(400, "准入码应为 6 位数字")
        conn = db.connect()
        try:
            row = conn.execute(
                """SELECT r.*, u.name AS user_name, l.name AS lab_name
                   FROM reservations r JOIN users u ON u.id=r.user_id JOIN labs l ON l.id=r.lab_id
                   WHERE r.code=? AND r.status='approved'""",
                (code,),
            ).fetchone()
            if row is None:
                conn.execute("INSERT INTO access_logs(action,allowed,reason) VALUES ('denied',0,'准入码无效')")
                conn.commit()
                self.json({"allowed": False, "reason": "准入码无效"}, 403)
                return

            expire = datetime.strptime(row["code_expire"], "%Y-%m-%d %H:%M:%S")
            if datetime.now() > expire:
                conn.execute(
                    "INSERT INTO access_logs(reservation_id,user_id,lab_id,action,allowed,reason)"
                    " VALUES (?,?,?,'denied',0,'准入码已过期')",
                    (row["id"], row["user_id"], row["lab_id"]),
                )
                conn.commit()
                self.json({"allowed": False, "reason": "准入码已过期"}, 403)
                return

            inside = conn.execute(
                "SELECT 1 FROM access_logs WHERE reservation_id=? AND action='enter' AND allowed=1"
                " AND id > COALESCE((SELECT MAX(id) FROM access_logs WHERE reservation_id=? AND action='exit'),0)",
                (row["id"], row["id"]),
            ).fetchone()
            if inside:
                self.json({"allowed": False, "reason": "已在实验室内，请勿重复进入"}, 409)
                return

            conn.execute(
                "INSERT INTO access_logs(reservation_id,user_id,lab_id,action,allowed,reason)"
                " VALUES (?,?,?,'enter',1,'准入通过')",
                (row["id"], row["user_id"], row["lab_id"]),
            )
            conn.commit()
        finally:
            conn.close()
        self.json(
            {
                "allowed": True,
                "user": row["user_name"],
                "lab": row["lab_name"],
                "slot": f"{row['day']} {row['start_time']}-{row['end_time']}",
            }
        )

    def api_gate_exit(self) -> None:
        data = self.body_json()
        code = str(data.get("code", "")).strip()
        conn = db.connect()
        try:
            row = conn.execute("SELECT * FROM reservations WHERE code=? AND status='approved'", (code,)).fetchone()
            if row is None:
                raise ApiError(404, "准入码无效")
            conn.execute(
                "INSERT INTO access_logs(reservation_id,user_id,lab_id,action,allowed,reason)"
                " VALUES (?,?,?,'exit',1,'签退')",
                (row["id"], row["user_id"], row["lab_id"]),
            )
            conn.commit()
            over = minutes(datetime.now().strftime("%H:%M")) > minutes(row["end_time"])
            if over and row["day"] == date.today().isoformat():
                conn.execute("UPDATE reservations SET status='finished' WHERE id=?", (row["id"],))
                conn.commit()
        finally:
            conn.close()
        self.json({"ok": True, "overtime": bool(over and row["day"] == date.today().isoformat())})

    # ------------------------------------------------------------ 统计
    def api_stats(self) -> None:
        user = self.require_role("teacher", "admin")
        today = date.today().isoformat()
        conn = db.connect()
        try:
            def one(sql, params=()):
                return conn.execute(sql, params).fetchone()[0]

            stats = {
                "today_reservations": one("SELECT COUNT(*) FROM reservations WHERE day=?", (today,)),
                "pending": one("SELECT COUNT(*) FROM reservations WHERE status='pending'"),
                "inside": one(
                    """SELECT COUNT(*) FROM access_logs a
                       WHERE a.action='enter' AND a.allowed=1
                       AND a.id > COALESCE((SELECT MAX(b.id) FROM access_logs b
                                            WHERE b.reservation_id=a.reservation_id AND b.action='exit'),0)"""
                ),
                "denied_today": one("SELECT COUNT(*) FROM access_logs WHERE action='denied' AND date(at)=?", (today,)),
                "labs": one("SELECT COUNT(*) FROM labs WHERE active=1"),
                "users": one("SELECT COUNT(*) FROM users"),
            }
            by_lab = [
                dict(r)
                for r in conn.execute(
                    """SELECT l.name, COUNT(r.id) AS total,
                              SUM(CASE WHEN r.status='approved' THEN 1 ELSE 0 END) AS approved
                       FROM labs l LEFT JOIN reservations r ON r.lab_id=l.id
                       GROUP BY l.id ORDER BY total DESC"""
                )
            ]
        finally:
            conn.close()
        self.json({"stats": stats, "by_lab": by_lab})

    def api_audit(self) -> None:
        self.require_role("admin")
        conn = db.connect()
        try:
            rows = [dict(r) for r in conn.execute("SELECT * FROM audit ORDER BY id DESC LIMIT 100")]
        finally:
            conn.close()
        self.json({"audit": rows})


# ---------------------------------------------------------------- main
def main() -> None:
    ap = argparse.ArgumentParser(description="实验室开放预订与安全访问系统")
    ap.add_argument("--host", default="127.0.0.1")
    ap.add_argument("--port", type=int, default=8000)
    args = ap.parse_args()

    db.init_db()
    httpd = ThreadingHTTPServer((args.host, args.port), Handler)
    print(f"实验室预订系统已启动：http://{args.host}:{args.port}")
    print("默认账号 admin/admin123 · teacher/teacher123 · student/student123")
    try:
        httpd.serve_forever()
    except KeyboardInterrupt:
        print("\n正在关闭…")
    finally:
        httpd.server_close()


if __name__ == "__main__":
    main()

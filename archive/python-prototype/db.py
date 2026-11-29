#!/usr/bin/env python3
"""数据库：建表、种子数据、连接管理。纯标准库 sqlite3。"""

from __future__ import annotations

import sqlite3
from pathlib import Path

DB_PATH = Path(__file__).resolve().parent / "data" / "lab.db"

SCHEMA = """
CREATE TABLE IF NOT EXISTS users (
    id            INTEGER PRIMARY KEY AUTOINCREMENT,
    username      TEXT UNIQUE NOT NULL,
    password_hash TEXT NOT NULL,
    name          TEXT NOT NULL,
    role          TEXT NOT NULL CHECK (role IN ('student','teacher','admin')),
    created_at    TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS labs (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    name       TEXT NOT NULL,
    location   TEXT NOT NULL,
    capacity   INTEGER NOT NULL DEFAULT 10,
    open_from  TEXT NOT NULL DEFAULT '08:00',
    open_to    TEXT NOT NULL DEFAULT '22:00',
    risk_level INTEGER NOT NULL DEFAULT 1,      -- 1 普通 / 2 中危 / 3 高危
    need_quiz  INTEGER NOT NULL DEFAULT 0,      -- 预约前是否必须通过安全测验
    active     INTEGER NOT NULL DEFAULT 1
);

CREATE TABLE IF NOT EXISTS reservations (
    id          INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id     INTEGER NOT NULL REFERENCES users(id),
    lab_id      INTEGER NOT NULL REFERENCES labs(id),
    day         TEXT NOT NULL,                  -- YYYY-MM-DD
    start_time  TEXT NOT NULL,                  -- HH:MM
    end_time    TEXT NOT NULL,
    purpose     TEXT NOT NULL DEFAULT '',
    status      TEXT NOT NULL DEFAULT 'pending',-- pending/approved/rejected/cancelled/finished
    code        TEXT,                           -- 准入码（审批通过后生成）
    code_expire TEXT,
    created_at  TEXT NOT NULL DEFAULT (datetime('now','localtime')),
    approver_id INTEGER REFERENCES users(id),
    approved_at TEXT
);

CREATE TABLE IF NOT EXISTS quiz_results (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    user_id    INTEGER NOT NULL REFERENCES users(id),
    lab_id     INTEGER NOT NULL REFERENCES labs(id),
    score      INTEGER NOT NULL,
    passed     INTEGER NOT NULL,
    created_at TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS access_logs (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    reservation_id INTEGER,
    user_id        INTEGER,
    lab_id         INTEGER,
    action         TEXT NOT NULL,               -- enter / exit / denied
    allowed        INTEGER NOT NULL DEFAULT 0,
    reason         TEXT NOT NULL DEFAULT '',
    at             TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS audit (
    id     INTEGER PRIMARY KEY AUTOINCREMENT,
    actor  TEXT NOT NULL,
    action TEXT NOT NULL,
    target TEXT NOT NULL DEFAULT '',
    detail TEXT NOT NULL DEFAULT '',
    at     TEXT NOT NULL DEFAULT (datetime('now','localtime'))
);

CREATE TABLE IF NOT EXISTS quiz_questions (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    question TEXT NOT NULL,
    options  TEXT NOT NULL,   -- JSON 数组
    answer   INTEGER NOT NULL,
    risk_level INTEGER NOT NULL DEFAULT 2
);

CREATE INDEX IF NOT EXISTS idx_res_lab_day ON reservations(lab_id, day);
CREATE INDEX IF NOT EXISTS idx_res_user ON reservations(user_id);
"""

# 初始实验室
SEED_LABS = [
    ("网络安全实验室", "3F-301", 20, "08:00", "22:00", 3, 1),
    ("网络工程实验室", "3F-302", 24, "08:00", "22:00", 2, 1),
    ("软件工程实验室", "4F-401", 30, "08:00", "22:00", 1, 0),
    ("人工智能实验室", "4F-402", 16, "09:00", "21:00", 2, 1),
]

# 安全测验题库（单选，答案下标从 0 开始）
SEED_QUESTIONS = [
    ("进入高危实验室前，第一件应该做的事是？",
     ["直接开机做实验", "确认已通过安全培训并穿戴防护用品", "先拍照发朋友圈", "打开窗户通风即可"], 1, 3),
    ("发现实验设备冒烟并伴有焦味，正确做法是？",
     ["用水浇灭", "继续观察", "立即切断电源并报告实验室管理员", "拔掉自己的电脑就走"], 2, 3),
    ("多人同时使用同一台实验台时，应如何安排？",
     ["谁先到谁独占", "按预约时段与人数上限使用", "随便挤", "找管理员换设备"], 1, 2),
    ("实验结束后设备应如何处理？",
     ["保持开机方便下次", "按规程断电、复位并登记", "直接离开", "让下一个人处理"], 1, 2),
    ("未经授权把实验室账号借给他人使用，属于？",
     ["正常协作", "违规行为，可能被取消预约资格", "没关系", "管理员才管"], 1, 3),
]


def connect() -> sqlite3.Connection:
    DB_PATH.parent.mkdir(parents=True, exist_ok=True)
    conn = sqlite3.connect(DB_PATH)
    conn.row_factory = sqlite3.Row
    conn.execute("PRAGMA foreign_keys = ON")
    return conn


def init_db() -> None:
    conn = connect()
    try:
        conn.executescript(SCHEMA)
        conn.commit()

        if conn.execute("SELECT COUNT(*) c FROM labs").fetchone()["c"] == 0:
            conn.executemany(
                "INSERT INTO labs(name,location,capacity,open_from,open_to,risk_level,need_quiz)"
                " VALUES (?,?,?,?,?,?,?)",
                SEED_LABS,
            )
            conn.commit()

        if conn.execute("SELECT COUNT(*) c FROM quiz_questions").fetchone()["c"] == 0:
            import json

            conn.executemany(
                "INSERT INTO quiz_questions(question,options,answer,risk_level) VALUES (?,?,?,?)",
                [(q, json.dumps(o, ensure_ascii=False), a, r) for q, o, a, r in SEED_QUESTIONS],
            )
            conn.commit()

        # 默认账号（首次启动时创建，密码可用环境变量覆盖）
        from auth import hash_password

        defaults = [
            ("admin", "admin123", "系统管理员", "admin"),
            ("teacher", "teacher123", "指导教师", "teacher"),
            ("student", "student123", "示范学生", "student"),
        ]
        import os

        for username, pw, name, role in defaults:
            if conn.execute("SELECT 1 FROM users WHERE username=?", (username,)).fetchone():
                continue
            real_pw = os.environ.get(f"LAB_DEFAULT_{username.upper()}_PASSWORD", pw)
            conn.execute(
                "INSERT INTO users(username,password_hash,name,role) VALUES (?,?,?,?)",
                (username, hash_password(real_pw), name, role),
            )
        conn.commit()
    finally:
        conn.close()


if __name__ == "__main__":
    init_db()
    print(f"数据库已初始化：{DB_PATH}")

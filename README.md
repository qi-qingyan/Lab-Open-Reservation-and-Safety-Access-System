# 实验室开放预订与安全访问系统

一个**零依赖**（纯 Python 标准库 + 原生前端）的实验室预订系统，覆盖「账号 → 实验室管理 → 预约 → 审批 → 安全测验 → 门禁核销 → 统计审计」的完整闭环，适合课程设计 / 实训答辩。

## 功能

| 模块 | 说明 |
| --- | --- |
| 账号与权限 | 学生 / 教师 / 管理员三种角色，PBKDF2 密码哈希，HMAC 签名 Cookie 会话 |
| 实验室管理 | 管理员维护名称、位置、容量、开放时段、风险等级、是否需安全测验 |
| 预约 | 选实验室 + 日期 + 时段，自动做**冲突检测**、开放时段校验、容量校验、30 分钟最小粒度 |
| 审批 | 教师/管理员审批，不能审批自己的预约；通过后自动生成 **6 位准入码**（带有效期） |
| 安全准入 | 高危实验室（risk_level=3 或勾选 need_quiz）**必须先通过安全测验**（80 分及格） |
| 门禁核验 | 模拟闸机：核验准入码 → 记录进入；重复进入拦截；签退记录，超时可标记结束 |
| 统计 | 今日预约、待审批、在室人数、今日拦截、各实验室预约量 |
| 审计 | 所有关键操作留痕（登录、预约、审批、测验、门禁） |

## 启动

```bash
python db.py     # 首次初始化数据库（自动建表 + 种子数据）
python app.py    # 默认 http://127.0.0.1:8000
```

可选参数：

```bash
python app.py --host 0.0.0.0 --port 8080
```

**不需要 pip install 任何东西。**

## 默认账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `admin123` | 管理员 |
| `teacher` | `teacher123` | 教师 |
| `student` | `student123` | 学生 |

> 生产/演示环境请用环境变量覆盖：`LAB_DEFAULT_ADMIN_PASSWORD`、`LAB_DEFAULT_TEACHER_PASSWORD`、`LAB_DEFAULT_STUDENT_PASSWORD`。

## 目录结构

```
lab-reservation/
├── app.py              # HTTP 服务 + 路由 + 业务逻辑
├── db.py               # 建表、种子数据（实验室 / 题库 / 默认账号）
├── auth.py             # PBKDF2 密码哈希 + HMAC 会话
├── static/
│   ├── index.html      # 单页界面
│   ├── style.css
│   └── app.js          # 前端逻辑（fetch 调 API）
├── tests/
│   └── test_api.py     # 17 项接口冒烟测试
└── data/               # 运行时生成（lab.db / .secret），不入库
```

## 关键业务规则

1. **不能预约过去**，最多提前 30 天，单次至少 30 分钟，必须在实验室开放时段内。
2. **同一实验室同一天时段不能重叠**（pending / approved 都算占用）。
3. **时段人数上限** = 实验室容量。
4. **高危实验室**：预约前必须通过安全测验（80 分及格），否则返回 403。
5. **审批通过**才生成准入码，有效期到 `结束时间 + 30 分钟`。
6. **门禁**：错误码 / 过期码 → 拒绝并记日志；已在室内 → 重复进入拦截。

## API 一览

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/register` | 注册（student/teacher） |
| POST | `/api/login` / `/api/logout` | 登录 / 退出 |
| GET | `/api/me` | 当前用户 |
| GET/POST | `/api/labs` | 实验室列表 / 新增（admin） |
| PATCH | `/api/labs/<id>` | 修改实验室（admin） |
| GET | `/api/reservations?scope=mine\|pending\|all` | 预约列表 |
| POST | `/api/reservations` | 提交预约 |
| POST | `/api/reservations/<id>/decision` | 审批 `{action: approve\|reject}` |
| POST | `/api/reservations/<id>/cancel` | 取消 |
| GET | `/api/quiz?lab_id=` | 取题 |
| POST | `/api/quiz/submit` | 交卷 `{lab_id, answers}` |
| POST | `/api/gate/verify` | 门禁核验 `{code}` |
| POST | `/api/gate/exit` | 签退 `{code}` |
| GET | `/api/stats` | 统计（teacher/admin） |
| GET | `/api/audit` | 审计（admin） |

## 测试

先启动服务，再跑：

```bash
python app.py --port 8077
python tests/test_api.py      # 默认连 127.0.0.1:8077
```

覆盖：登录、权限隔离、冲突检测、开放时段、安全测验准入、审批生成准入码、门禁拒绝、统计与审计权限。

## 设计取舍

- **不用框架**：标准库 `http.server` + `sqlite3`，避免答辩环境装不上依赖。
- **单进程**：`ThreadingHTTPServer` 足够课堂/实验场景；高并发应换 WSGI/ASGI。
- **会话用签名 Cookie**：无需服务端 session 表，重启不掉登录（密钥在 `data/.secret`）。
- **准入码 6 位**：便于门禁键盘输入；真实场景应换成带时效的二维码/JWT。

## 许可

MIT

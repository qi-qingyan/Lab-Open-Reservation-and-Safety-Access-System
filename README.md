# 高校实验室开放预约与安全准入系统

> ⚠️ **自用声明**：本项目为个人学习与毕业设计用途，未经审计，请勿直接用于生产环境。详见 [DISCLAIMER.md](DISCLAIMER.md)。

基于 **Vue 3 + Spring Boot 3** 的高校实验室开放预约与安全准入系统，围绕「**先培训、后准入、再预约**」的闭环设计，覆盖安全学习与考试、准入授权、仪器预约、使用登记、故障报修与信用约束。



## 🚀 快速开始（两种方式）

### 方式一：下载即用（推荐，答辩现场用这个）

1. 打开 [Releases](https://github.com/qi-qingyan/Lab-Open-Reservation-and-Safety-Access-System/releases/latest)
2. 下载 `LabReservation-portable.zip`
3. 解压到任意目录，双击 **启动.bat**
4. 浏览器自动打开 `http://127.0.0.1:8080`

> 无需安装 Java / MySQL / Node，也不需要联网。压缩包内附 `文档/`（项目介绍、答辩脚本、代码导读、答辩题库、调用链图、逐行注释）。

### 方式二：在线体验（不用下载）

打开 **[在线体验版](https://qi-qingyan.github.io/Lab-Open-Reservation-and-Safety-Access-System/)**，
直接就是登录页，用 `admin/admin123` 或 `student/student123` 登录即可浏览全部页面。

> 在线版使用真实接口快照 + 前端拦截模拟，数据不会真正保存，仅用于快速演示。

---

## 功能闭环

```
安全考试 → 准入凭证(QR) → 预约(冲突检测+信用门槛) → 审批
                                        ↓
门禁扫码核验（凭证有效 + 当天有效预约 + 时段内）→ 自动签到放行 → 签退 → 机时统计
                                        ↓
                          爽约自动判定（超时未签到）+ 信用分扣减
```

| 模块 | 实现要点 |
| --- | --- |
| 角色权限 | `STUDENT` / `TEACHER` / `ADMIN` / `DEPT` 四类，JWT + 拦截器统一鉴权 |
| 安全学习与考试 | 题库 6 题，≥80 分通过，通过后**自动签发该实验室准入凭证**（有效期 30 天） |
| 准入凭证 | 凭证号 + **ZXing 二维码**，门禁/扫码场景可直接使用 |
| **门禁进/出** | `POST /api/gate/scan` 刷卡进入：设备密钥 → 凭证有效性 → 当天已批准预约 → 时段窗口（提前 15 分钟 / 结束后 30 分钟）→ **自动签到放行**；`POST /api/gate/exit` 离场：关闭使用记录、计算机时、超时扣分。重复刷卡、凭证过期、无预约、无在室记录全部拦截并留痕 |
| **爽约判定** | 定时任务每 10 分钟扫描「已批准但结束 30 分钟后仍未签到」的预约，标记 `MISSED` 并扣信用分；管理员可手动触发 |
| 仪器预约 | 开放时段校验、30 分钟最小粒度、**时段冲突检测**、容量上限、**信用分门槛** |
| 审批 | 教师/管理员审批，不能自审；驳回、取消留痕 |
| 使用登记 | 签到 / 签退，自动计算机时；超时签退**自动扣信用分** |
| 信用分 | 默认 100 分，低于 60 分禁止预约；变更全部写入 `t_credit_log` |
| **修改密码** | 需原密码校验，BCrypt 重新加密，改完强制重新登录 |
| **重置密码** | 管理员可把他人（学生/教师）密码一键重置为 **123456**；管理员账号受保护，不能互相重置 |
| **班级规划** | 教师与管理员可修改学生院系班级：单个设置 + 勾选**批量设置** |
| **删除可恢复** | 删除为逻辑删除，管理端「回收站」可一键恢复；也可按用户名走 `POST /api/admin/users/restore` 复活并重置密码 |
| **教师注册审核** | 教师自助注册后进入「待审核」（不能登录），管理员在用户管理点「注册审核」通过或驳回；学生注册直接可用 |
| **记住登录账号** | 登录页保存最近 6 个成功登录的账号（姓名+账号），点击即可填入，可一键清除 |
| **学生增删改** | 教师/管理员可**新增学生**（教师自动归入本班）、**修改学号与姓名**、**删除学生**（逻辑删除；有进行中预约时拒绝） |
| **数据范围隔离** | 管理员看全部；教师只能查看/管理**本班学生**（后端强制校验，越权返回 403） |
| **姓名搜索** | 用户管理支持按姓名 / 用户名 / 班级模糊搜索（教师搜索同样受班级范围限制） |
| **Excel 批量导入** | 教师/管理员上传 `.xlsx/.xls` 一次性导入学生（或教师）账号：表头按名称识别、逐行校验、失败行给出行号与原因、密码留空默认 123456、可下载模板 |
| **Excel 导出** | Apache POI 导出预约记录 / 使用登记 / 用户列表 / 审计日志（`.xlsx`，中文文件名） |
| **操作审计** | `t_audit_log` 记录登录、注册、改密、重置密码、院系调整、预约、审批、门禁、爽约、导出、用户/信用调整；管理员可筛选查看与导出 |
| 故障报修 | 学生提交 → 管理员处理/标记修复 |
| 统计 | 今日预约、在室人数、待处理报修、各实验室预约量、近 14 天趋势、月度机时（ECharts） |

## 技术栈

**后端**：JDK 17 · Spring Boot 3.3 · MyBatis-Plus 3.5 · MySQL 8.0（本地开发可切 H2）· JWT(jjwt) · BCrypt · ZXing
**前端**：Vue 3 · Vue Router 4 · Element Plus · ECharts · Axios · Vite 5
**工具**：Maven · Node.js 22 · IDEA / VS Code · Postman

## 目录结构

```
lab-reservation/
├── backend/                     Spring Boot 后端
│   ├── pom.xml
│   └── src/main/
│       ├── java/com/lab/
│       │   ├── common/          统一返回体、异常、全局处理
│       │   ├── config/          Web/CORS/拦截器注册、MyBatis-Plus、种子数据
│       │   ├── controller/      Auth/Lab/Exam/Permit/Reservation/Usage/Fault/Stats/Admin
│       │   ├── dto/             请求响应对象
│       │   ├── entity/          10 张表实体
│       │   ├── mapper/          MyBatis-Plus Mapper
│       │   ├── security/        JWT、当前用户、鉴权拦截器
│       │   └── service/         业务逻辑
│       └── resources/
│           ├── application.yml / application-local.yml / application-mysql.yml
│           └── db/schema.sql
├── frontend/                    Vue 3 前端
│   ├── src/views/               Login/Layout/Dashboard/Labs/Reservations/Review/Exam/Permits/Usage/Faults/Admin
│   ├── src/api.js               Axios 封装 + JWT 注入 + 401 跳转
│   └── vite.config.js           /api 代理到后端
├── serve.ps1                    单进程启动脚本（javaw 后台 + 自动开浏览器）
├── 启动系统.bat / 停止系统.bat     日常使用：双击启动 / 双击停止
├── dev.ps1                      开发模式：前后端分开跑（热更新）
└── archive/python-prototype/    早期 Python 零依赖原型（保留作对比）
```

## 移动版（H5）

移动端在独立目录 `F:\github\lab-mobile`（Vue 3 + Vant 4），构建产物已打包进后端：

- 电脑预览：`http://127.0.0.1:8080/mobile/`
- 手机（同一 WiFi）：`http://<电脑IP>:8080/mobile/`

重新构建移动版：`cd F:\github\lab-mobile && npm run build`，把 `dist/*` 复制到 `backend/src/main/resources/static/mobile/`，再 `mvn -DskipTests package`。

## 自己运行（不依赖开发者/终端）

**双击桌面「实验室预约系统」快捷方式**，或双击项目根目录的 **`启动系统.bat`**：

- 自动启动后端（`javaw` 后台运行，无黑框）
- 自动等待就绪后打开浏览器 `http://127.0.0.1:8080`
- 页面和接口由**同一个 jar** 提供（前端已打包进 `backend/src/main/resources/static`），**不需要 Node、不需要 npm**

停止：双击 **`停止系统.bat`**（或任务管理器结束 `javaw.exe`）。



## 快速启动

### 0. 单进程（推荐日常使用）

```bash
cd backend
mvn -DskipTests package          # 首次或改动后打包（前端已内置）
java -jar target/lab-reservation-1.0.0.jar --spring.profiles.active=local
# 浏览器打开 http://127.0.0.1:8080
```

改前端后需要重新打包：

```bash
cd frontend && npm run build
# 把 dist/* 复制到 backend/src/main/resources/static，再重新 mvn package
```

### 1. 后端（本地免装 MySQL）

```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
# 或：mvn -DskipTests package && java -jar target/lab-reservation-1.0.0.jar --spring.profiles.active=local
```

- 地址：http://127.0.0.1:8080
- 本地档使用 **H2 文件库**（`backend/data/labdb`），首次启动自动建表并写入种子数据

### 2. 后端（MySQL 8.0，答辩环境）

```sql
CREATE DATABASE lab_system DEFAULT CHARSET utf8mb4;
```

```bash
mysql -uroot -p lab_system < backend/src/main/resources/db/schema.sql
mvn spring-boot:run -Dspring-boot.run.profiles=mysql
```

`application-mysql.yml` 里改用户名/密码；`t_lab`、`t_exam_question`、默认账号仍由 `DataInitializer` 首次启动写入。

### 3. 前端

```bash
cd frontend
npm install
npm run dev        # http://127.0.0.1:5173，/api 自动代理到 8080
npm run build      # 产出 dist/
```

后端端口不是 8080 时：

```bash
VITE_API_TARGET=http://127.0.0.1:8090 npm run dev
```

## 默认账号

| 用户名 | 密码 | 角色 |
| --- | --- | --- |
| `admin` | `admin123` | 管理员 |
| `dept` | `dept123` | 院系管理员 |
| `teacher` | `teacher123` | 教师 |
| `student` | `student123` | 学生 |

首次启动由 `DataInitializer` 自动创建（BCrypt 加密存储）。

## 核心接口

| 方法 | 路径 | 说明 |
| --- | --- | --- |
| POST | `/api/auth/login` `/api/auth/register` | 登录 / 注册 |
| GET | `/api/auth/me` | 当前用户（含信用分） |
| GET/POST/PUT/DELETE | `/api/labs` `/api/labs/{id}` | 实验室管理（管理员） |
| GET | `/api/exam/questions` | 安全考试题库 |
| POST | `/api/exam/submit` | 交卷，≥80 分签发准入凭证 |
| GET | `/api/permits` | 我的准入凭证 |
| GET | `/api/permits/{permitNo}/qrcode` | **凭证二维码 PNG** |
| POST/GET | `/api/reservations` | 提交预约 / 查询（mine·pending·all） |
| POST | `/api/reservations/{id}/decision` | 审批 `{action: approve\|reject}` |
| POST | `/api/reservations/{id}/cancel` | 取消预约 |
| POST | `/api/usage/checkin` `/api/usage/checkout` | 签到 / 签退（计机时、超时扣分） |
| POST | `/api/gate/scan` | **刷卡进入** `{permitNo}`，需 Header `X-Gate-Key`，放行即自动签到 |
| POST | `/api/gate/exit` | **刷卡离场** `{permitNo}`，关闭记录、计算机时、超时扣分 |
| GET | `/api/gate/logs` | 门禁刷卡记录（教师/管理员） |
| POST | `/api/admin/noshow/run` | **手动触发爽约判定**（管理员，答辩演示用） |
| POST | `/api/auth/password` | **修改密码** `{oldPassword, newPassword}` |
| GET | `/api/export/reservations` `/usage` | **导出 Excel**（教师/管理员） |
| GET | `/api/export/users` `/audit` | **导出 Excel**（管理员） |
| GET | `/api/audit` | **操作审计列表**（管理员，可 `?action=` 过滤） |
| GET | `/api/admin/users/import/template` | 下载批量导入模板（教师/管理员） |
| POST | `/api/admin/users/import` | **批量导入账号**（multipart `file`，教师/管理员） |
| POST/GET | `/api/faults` | 报修提交 / 列表 |
| POST | `/api/faults/{id}/handle` | 处理报修（教师/管理员） |
| GET | `/api/stats/overview\|labs\|trend\|hours` | 统计（教师/管理员） |
| GET/POST | `/api/admin/users` `/api/admin/users/{id}/credit` | 用户管理、信用分调整 |

统一返回体：`{ code, message, data }`，`code=0` 为成功；异常按业务码返回 400/401/403/404/409。

## 数据库设计（12 张表）

| 表 | 说明 |
| --- | --- |
| `t_user` | 用户（角色、院系、信用分、状态、逻辑删除） |
| `t_lab` | 实验室（容量、开放时段、风险等级、是否需考试） |
| `t_equipment` | 仪器设备（所属实验室、型号、数量、状态） |
| `t_exam_question` | 安全考试题库（选项 JSON、正确答案、风险等级） |
| `t_exam_record` | 考试记录（分数、是否通过） |
| `t_access_permit` | 准入凭证（凭证号、状态、有效期） |
| `t_reservation` | 预约（时段、状态、审批人、用途） |
| `t_usage_record` | 使用登记（签到/签退、时长、是否超时） |
| `t_fault_report` | 故障报修（描述、状态、处理说明） |
| `t_credit_log` | 信用分变更流水 |
| `t_access_log` | 门禁刷卡记录（凭证号、动作、放行结果、闸机、拒绝原因） |

## 已验证（本地实测）

| 项 | 结果 |
| --- | --- |
| 后端编译打包 | ✅ `mvn package` 通过，产出 31.9 MB 可执行 jar |
| 服务启动 | ✅ H2 档启动成功，健康检查 `{"status":"UP"}` |
| 接口联调 | ✅ 11 项全通过：登录、取题（83 分通过）、签发凭证、提交预约、冲突 409、超时段 400、学生自审 403、教师审批、签到、签退、统计、越权 403、二维码 PNG |
| 前端构建 | ✅ `npm run build` 通过（dist 约 2.5 MB） |
| 前后端联调 | ✅ Vite 代理 `/api` 正常，经代理登录返回 TEACHER |
| **刷卡进入** | ✅ 正确密钥放行并自动签到（usageId 生成）；重复刷卡拒绝「已签到，请勿重复刷卡」；错误设备密钥 403；伪造凭证拒绝「凭证不存在」 |
| **刷卡离场** | ✅ 离场成功（机时 1 分钟）、使用记录 `CLOSED`、预约 `FINISHED`、门禁日志记 `EXIT`；重复离场拒绝「没有进行中的使用记录」 |
| **爽约判定** | ✅ 过期未签到预约 → 状态 `MISSED`，信用分 100→90，门禁/使用记录全部留痕 |
| **修改密码（实测）** | ✅ 原密码错误 400；正确改密后可用新密码登录；改回原密码正常 |
| **Excel 导出（实测）** | ✅ 四类文件均生成合法 xlsx（文件头 `PK`，3.6~3.9 KB），导出行为写入审计 |
| **操作审计（实测）** | ✅ 登录/改密/导出/审批等动作均落库，管理端页面可见并支持按动作筛选 |


## 自动化测试

```bash
cd backend
mvn test
```

`LabFlowIntegrationTest` 基于 **Spring Boot Test + TestRestTemplate + H2 内存库 + 随机端口**，跑的是真实 HTTP 请求，覆盖整条业务链：

| # | 用例 | 断言重点 |
| --- | --- | --- |
| 1 | 三角色登录 | JWT 签发、`/api/auth/me` 返回角色与信用分 |
| 2 | 未考证预约 | **403**，提示需先通过安全考试 |
| 3 | 考试 + 签发凭证 + 预约 | 得分 ≥80、凭证号以 `P` 开头、重复时段 **409** |
| 4 | 审批权限 | 学生自审 **403**、教师审批通过、状态变 `APPROVED` |
| 5 | 门禁进入 | 错误密钥 **403**、正确密钥放行并生成 usageId、重复刷卡被拒 |
| 6 | 门禁离场 | 机时计算、预约变 `FINISHED`、重复离场被拒、日志含 `EXIT` |
| 7 | 爽约判定 | 过期未签到 → `MISSED`、信用分 **-10** |
| 8 | 权限隔离 | 学生访问统计/门禁记录 **403**，教师 **200** |

最近一次运行结果：**Tests run: 15, Failures: 0, Errors: 0, Skipped: 0**（约 18 秒）。

### 前端单元测试（Vitest）

```bash
cd frontend
npm test
```

| 测试文件 | 覆盖内容 |
| --- | --- |
| `src/utils/format.test.js` | 预约状态/风险等级/角色/故障状态映射、机时格式化、**预约时段校验**（至少 30 分钟、开始早于结束） |
| `src/components/StatusTag.test.js` | `StatusTag` 组件渲染、标签类型、未知状态兜底、props 变更重渲染（Element Plus 用轻量桩替代） |

最近一次运行结果：**Test Files 2 passed · Tests 14 passed**。

## 安全与并发加固（2026-12-25）

以下改动由 **Team Studio 工作台**（DSH + ChatGPT/Codex + Gemini/Antigravity）协作完成：

| 项目 | 改动 |
| --- | --- |
| 预约取消越权（IDOR） | `ReservationService.cancel` 改为仅预约本人或 `ADMIN` 可取消；使用 `WHERE id=? AND status IN ('PENDING','APPROVED')` 条件更新，并发/终态返回 409 |
| 审批并发与非法动作 | `decide` 仅接受 `approve` / `reject`（忽略大小写和首尾空格），其余返回 400；对实验室行加 `FOR UPDATE` 锁并做 `FOR UPDATE` 当前读冲突复查；`WHERE status='PENDING'` 条件更新，重复审批返回 409 |
| 预约创建并发 | `create` 通过 `SELECT ... FOR UPDATE` 锁定实验室行，串行化同时段冲突检查 |
| 爽约判定幂等 | 每条预约独立事务（`TransactionTemplate` + `REQUIRES_NEW`）；仅当条件更新 `APPROVED → MISSED` 成功（行数=1）才扣信用分，重复扫描/重复触发不重复扣分 |
| 信用分并发 | `CreditService.change` 改为原子 SQL：`LEAST(100, GREATEST(0, credit_score + delta))`，避免读改写丢失更新 |
| 密钥外置 | `application.yml` 支持环境变量覆盖：`LAB_JWT_SECRET`、`LAB_JWT_EXPIRE_HOURS`、`LAB_GATE_KEY`（默认值仅供本地演示/便携版，生产部署务必覆盖） |
| 前端缓存优化 | Vite 构建使用 `manualChunks` 拆分 `vendor-vue` / `vendor-element-plus` / `vendor-echarts` / `vendor`，业务代码变更时无需重新下载大依赖 |

回归测试由 `LabFlowIntegrationTest` 覆盖（15 项）：学生取消他人预约 403、非法审批动作 400、爽约重跑幂等不重复扣分等；前端 14 项 Vitest 通过，`npm run build` 通过。

> 说明：本项目仍有演示用默认账号与默认密钥（README 的 DISCLAIMER 已声明未经审计、勿直接用于生产）。公网部署前请修改默认密码、设置上述环境变量并使用 MySQL。

## 许可

MIT

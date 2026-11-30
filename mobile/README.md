# 实验室预约 · 移动版（H5）

高校实验室开放预约与安全准入系统的**移动端 H5**，基于 Vue 3 + Vant 4 + Vite，后端复用同一套 Spring Boot 接口。

> 适合手机浏览器 / 微信内打开；同一 WiFi 下可直接访问电脑上运行的服务。

## 功能

| 页面 | 能力 |
| --- | --- |
| 登录 | 账号密码登录，JWT 存 localStorage |
| 实验室 | 卡片列表，显示位置、容量、开放时段、风险等级、是否需考试 |
| 预约 | 选实验室 + 日期 + 开始/结束时间 + 用途，前端先校验时段合法性 |
| 我的预约 | 状态标签、下拉刷新、签到 / 签退 / 取消 |
| 安全考试 | 答题（单选）、提交后显示得分与凭证号 |
| 准入凭证 | 凭证号 + **二维码**（门禁扫码用） |
| 我的 | 信用分、角色、修改密码、退出登录 |

底部 TabBar：实验室 / 我的预约 / 准入凭证 / 我的。

## 启动

### 开发（热更新）

```bash
npm install
npm run dev          # http://127.0.0.1:5180，/api 自动代理到 8080
```

后端不在 8080 时：

```bash
VITE_API_TARGET=http://127.0.0.1:8090 npm run dev
```

### 构建（发布到后端）

```bash
npm run build        # 输出 dist/，资源路径前缀 /mobile/
# 把 dist/* 复制到后端 static/mobile/，然后重新打包后端 jar
```

后端重新打包后：

- 电脑：`http://127.0.0.1:8080/mobile/`
- 手机（同一 WiFi）：`http://<电脑局域网IP>:8080/mobile/`

## 接口约定

与 PC 端完全一致，统一返回 `{ code, message, data }`：

```text
POST /api/auth/login              登录
GET  /api/auth/me                 当前用户
POST /api/auth/password           修改密码
GET  /api/labs                    实验室列表
GET  /api/exam/questions          题库
POST /api/exam/submit             交卷（≥80 分发凭证）
GET  /api/permits                 我的凭证
GET  /api/permits/{no}/qrcode     凭证二维码（PNG）
POST /api/reservations            提交预约
GET  /api/reservations?scope=mine 我的预约
POST /api/reservations/{id}/cancel       取消
POST /api/usage/checkin|checkout        签到 / 签退
```

## 目录

```
lab-mobile/
├── index.html              移动端入口（viewport / 主题色）
├── vite.config.js          dev 代理 + 端口 5180
├── src/
│   ├── main.js             注册 Vant
│   ├── api.js              Axios + JWT + 401 跳登录
│   ├── store.js            当前用户
│   ├── router.js           hash 路由，未登录拦截
│   ├── utils/risk.js       风险等级/预约状态/角色映射
│   └── views/
│       ├── Login.vue  Layout.vue  Home.vue  Reserve.vue
│       └── Mine.vue   Permits.vue  Exam.vue  Profile.vue
└── README.md
```

## 注意

- 使用 **hash 路由**（`#/home`），静态托管到任意目录都能直接工作，不需要服务端 fallback
- 二维码通过 `<img src="/api/permits/{no}/qrcode">` 带 token 拉取（fetch → blob）
- 手机访问需要电脑防火墙放行 8080 端口（首次运行 Java 时选择「允许访问」即可）

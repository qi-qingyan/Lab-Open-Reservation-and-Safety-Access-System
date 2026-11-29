# 自用声明 / Personal Use Statement

本仓库（Lab-Open-Reservation-and-Safety-Access-System）仅供**个人学习、课程设计与技术研究**使用，未经审计，请勿直接用于生产环境。

This repository is provided for **personal study, coursework and technical research only**. It is not audited and must not be used in production as-is.

## 1. 非生产级 / Not production-ready

代码面向学习与演示，未做压力测试、渗透测试与高可用设计。默认密码、明文 HTTP、6 位数字准入码等设计**不适合真实门禁场景**。

若要投入实际使用，至少需要补充：

- HTTPS/TLS 与合理的证书管理
- 强密码策略、登录失败锁定、双因素认证
- 对接学校统一身份认证或真实门禁硬件
- 操作留痕、数据备份、并发控制与容灾
- 权限最小化与定期安全审计

## 2. 自担风险 / Use at your own risk

作者不对因使用本项目造成的任何直接或间接损失负责，包括但不限于数据丢失、系统不可用、门禁误放行、安全事故、第三方索赔。

## 3. 数据合规 / Data compliance

若接入真实学生信息、门禁记录、实验数据等，请自行确保符合《中华人民共和国个人信息保护法》《数据安全法》及所在单位的管理规定。

本项目默认使用本地 SQLite 存储，不做任何数据外传；请勿自行修改为向未授权第三方上传数据。

## 4. 不用于商业用途 / No commercial use

不得将本项目或其修改版用于盈利、对外销售、SaaS 化转售或未授权的大规模部署。

## 5. 仅限授权环境 / Authorized environments only

请在你自己拥有或已明确获授权的设备、网络与实验环境中运行。不得用它访问、控制或影响他人的系统与设备。

## 6. 二次分发 / Redistribution

转载或二次分发时，请保留本声明与 `LICENSE` 原文，不得删除或弱化免责条款。

---

以上声明在课程提交、作业演示范围内同样适用：允许在课程范围内演示与评分，但不构成任何形式的可用性、安全性或适配性担保。

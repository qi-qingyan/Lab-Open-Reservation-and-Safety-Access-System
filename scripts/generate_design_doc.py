# -*- coding: utf-8 -*-
"""生成《高校实验室开放预约与安全准入系统 · 系统设计方案》Word 文档。

结构对标参考文档：封面 → 设计摘要 → 12 章正文。
"""

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

FONT = "微软雅黑"
MONO = "Consolas"
NAVY = RGBColor(0x1F, 0x3D, 0x7A)
GRAY = RGBColor(0x55, 0x5F, 0x6D)
DARK = RGBColor(0x1A, 0x1F, 0x2B)
RED = RGBColor(0xB4, 0x23, 0x18)

TITLE = "高校实验室开放预约与安全准入系统"
SUB = "系统设计方案"
HEADER_TEXT = f"{TITLE} · {SUB}"

doc = Document()
sec = doc.sections[0]
sec.page_width, sec.page_height = Cm(21), Cm(29.7)
sec.top_margin = Cm(2.6)
sec.bottom_margin = Cm(2.2)
sec.left_margin = Cm(2.6)
sec.right_margin = Cm(2.4)
sec.header_distance = Cm(1.4)
sec.footer_distance = Cm(1.2)

st = doc.styles["Normal"]
st.font.name = FONT
st.font.size = Pt(10.5)
st.font.color.rgb = DARK
st.element.rPr.rFonts.set(qn("w:eastAsia"), FONT)
st.paragraph_format.space_before = Pt(0)
st.paragraph_format.space_after = Pt(6)
st.paragraph_format.line_spacing = 1.55


# ------------------------------------------------------------------ 基础 ----
def run(p, text, size=10.5, bold=False, color=DARK, mono=False, italic=False):
    r = p.add_run(text)
    r.font.size = Pt(size)
    r.bold = bold
    r.italic = italic
    r.font.color.rgb = color
    r.font.name = MONO if mono else FONT
    r._element.rPr.rFonts.set(qn("w:eastAsia"), FONT)
    return r


def para(text="", before=0, after=6, size=10.5, indent=True, color=DARK, align=None):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(before)
    p.paragraph_format.space_after = Pt(after)
    if indent:
        p.paragraph_format.first_line_indent = Pt(size * 2)
    if align is not None:
        p.alignment = align
    if text:
        run(p, text, size=size, color=color)
    return p


def h1(num, text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(16)
    p.paragraph_format.space_after = Pt(8)
    run(p, f"{num}  ", size=16, bold=True, color=NAVY)
    run(p, text, size=16, bold=True, color=NAVY)


def h2(num, text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(10)
    p.paragraph_format.space_after = Pt(4)
    run(p, f"{num}  ", size=12.5, bold=True, color=NAVY)
    run(p, text, size=12.5, bold=True, color=NAVY)


def h3(text):
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(6)
    p.paragraph_format.space_after = Pt(3)
    run(p, text, size=11, bold=True, color=DARK)


def bullets(items, before=2):
    for it in items:
        p = doc.add_paragraph()
        p.paragraph_format.left_indent = Cm(0.7)
        p.paragraph_format.first_line_indent = Cm(-0.4)
        p.paragraph_format.space_before = Pt(1)
        p.paragraph_format.space_after = Pt(2)
        run(p, "• ", size=10.5, color=GRAY)
        if isinstance(it, tuple):
            run(p, it[0], size=10.5, bold=True)
            run(p, it[1], size=10.5)
        else:
            run(p, it, size=10.5)


def shade(cell, hexcolor):
    tcPr = cell._tc.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:fill"), hexcolor)
    tcPr.append(shd)


def table(caption, headers, rows, widths=None, mono_cols=()):
    if caption:
        p = doc.add_paragraph()
        p.paragraph_format.space_before = Pt(8)
        p.paragraph_format.space_after = Pt(3)
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run(p, caption, size=9.5, bold=True, color=GRAY)

    t = doc.add_table(rows=1, cols=len(headers))
    t.style = "Table Grid"
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, h in enumerate(headers):
        c = t.rows[0].cells[i]
        shade(c, "E8EEF8")
        p = c.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.paragraph_format.space_before = Pt(2)
        p.paragraph_format.space_after = Pt(2)
        run(p, h, size=9, bold=True, color=NAVY)
    for r in rows:
        cells = t.add_row().cells
        for i, v in enumerate(r):
            p = cells[i].paragraphs[0]
            p.paragraph_format.space_before = Pt(2)
            p.paragraph_format.space_after = Pt(2)
            p.paragraph_format.line_spacing = 1.15
            run(p, str(v), size=9, mono=(i in mono_cols))
    if widths:
        for i, w in enumerate(widths):
            for row in t.rows:
                row.cells[i].width = Cm(w)
    doc.add_paragraph().paragraph_format.space_after = Pt(2)
    return t


def note(text):
    p = doc.add_paragraph()
    p.paragraph_format.left_indent = Cm(0.4)
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(6)
    pPr = p._p.get_or_add_pPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:fill"), "F3F6FC")
    pPr.append(shd)
    run(p, text, size=9.5, color=RGBColor(0x33, 0x45, 0x66))


def code(text):
    t = doc.add_table(rows=1, cols=1)
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    cell = t.rows[0].cells[0]
    shade(cell, "F5F7FB")
    first = True
    for line in text.split("\n"):
        p = cell.paragraphs[0] if first else cell.add_paragraph()
        first = False
        p.paragraph_format.space_before = Pt(0)
        p.paragraph_format.space_after = Pt(0)
        p.paragraph_format.line_spacing = 1.05
        run(p, line if line else " ", size=8.5, mono=True)
    doc.add_paragraph().paragraph_format.space_after = Pt(2)


def page_break():
    doc.add_page_break()


# ------------------------------------------------------- 页眉页脚页码 ----
def add_field(par, instr):
    r = par.add_run()
    fld_begin = OxmlElement("w:fldChar")
    fld_begin.set(qn("w:fldCharType"), "begin")
    instr_el = OxmlElement("w:instrText")
    instr_el.set(qn("xml:space"), "preserve")
    instr_el.text = instr
    fld_sep = OxmlElement("w:fldChar")
    fld_sep.set(qn("w:fldCharType"), "separate")
    fld_end = OxmlElement("w:fldChar")
    fld_end.set(qn("w:fldCharType"), "end")
    r._r.append(fld_begin)
    r._r.append(instr_el)
    r._r.append(fld_sep)
    r._r.append(fld_end)


def setup_header_footer(section):
    hp = section.header.paragraphs[0]
    hp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run(hp, HEADER_TEXT, size=8.5, color=GRAY)

    fp = section.footer.paragraphs[0]
    fp.alignment = WD_ALIGN_PARAGRAPH.CENTER
    add_field(fp, "PAGE")


# ================================================================ 封面 ====
p = doc.add_paragraph()
p.paragraph_format.space_before = Pt(90)
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run(p, "本科毕业设计（论文）", size=12, color=GRAY)

p = doc.add_paragraph()
p.paragraph_format.space_before = Pt(36)
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run(p, TITLE, size=24, bold=True, color=NAVY)

p = doc.add_paragraph()
p.paragraph_format.space_before = Pt(6)
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run(p, "设计与实现", size=16, bold=True, color=NAVY)

p = doc.add_paragraph()
p.paragraph_format.space_before = Pt(56)
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run(p, "系 统 设 计 方 案", size=20, bold=True, color=DARK)

p = doc.add_paragraph()
p.paragraph_format.space_before = Pt(4)
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run(p, "System Design Specification · V1.0", size=10, color=GRAY, italic=True)

p = doc.add_paragraph()
p.paragraph_format.space_before = Pt(84)
p.alignment = WD_ALIGN_PARAGRAPH.CENTER

info = [
    ("拟题 / 设计学生：", "孔子聪（2027 届）"),
    ("指导教师：", "____________________"),
    ("题目类型：", "软件设计与开发类"),
    ("编制时间：", "2026 年 12 月"),
    ("文档版本：", "V1.0（设计稿，供开题与后续开发使用）"),
]
for k, v in info:
    p = doc.add_paragraph()
    p.paragraph_format.space_before = Pt(2)
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run(p, k, size=10.5, bold=True)
    run(p, "  " + v, size=10.5)

# 第二节开始正文（页眉页脚从正文起）
# 封面：不要页眉页脚
cover = doc.sections[0]
cover.header.is_linked_to_previous = False
cover.footer.is_linked_to_previous = False
for pgh in list(cover.header.paragraphs) + list(cover.footer.paragraphs):
    for r in list(pgh.runs):
        r._element.getparent().remove(r._element)

# 正文：独立页眉页脚，页码从 1 开始
new_sec = doc.add_section(WD_SECTION.NEW_PAGE)
new_sec.header.is_linked_to_previous = False
new_sec.footer.is_linked_to_previous = False
setup_header_footer(new_sec)
sectPr = new_sec._sectPr
pgNumType = OxmlElement("w:pgNumType")
pgNumType.set(qn("w:start"), "1")
_cols = sectPr.find(qn("w:cols"))
if _cols is not None:
    _cols.addprevious(pgNumType)
else:
    sectPr.append(pgNumType)

# ============================================================== 设计摘要 ====
h1("", "设计摘要")
para("本方案面向高校实验室的日常开放管理：实验室「准入无门槛、预约靠人工、使用无记录、违约无代价」"
     "是四类典型痛点，直接后果是安全事故难以追溯、资源被少数人长期占用、教师无法掌握真实使用情况。"
     "本系统把「先培训、后准入、再预约、全程留痕」做成一条闭环，用一套 Web 平台承载安全考试、准入凭证、"
     "预约审批、门禁核验、使用登记与信用约束六个环节。")

para("系统包含九个功能模块、三条核心链路：")

bullets([
    ("准入链路：", "安全课程 → 在线考试（自动判分）→ 通过后签发带二维码的准入凭证（有效期 30 天）→ 预约时前置校验。"),
    ("预约链路：", "提交预约 → 九项规则校验（时段 / 冲突 / 容量 / 信用 / 凭证）→ 教师审批 → 门禁核验 → 自动签到 → 签退结算机时。"),
    ("治理链路：", "门禁与使用记录沉淀为事实数据 → 爽约自动判定与信用扣分 → 统计看板与 Excel 导出。"),
])

para("设计上刻意做减法：不接入真实闸机、不做人脸识别、不做多校区多租户，全部精力放在"
     "「准入是否真的拦得住、预约是否真的不冲突、责任是否真的能追溯到人」这三件事上。"
     "这三件事也正好构成本课题的三个创新点与答辩时的三条主线。")

h3("关键设计结论一览：")
table("表 1  设计决策一览", ["设计问题", "本方案的选择", "理由"], [
    ["预约冲突如何判定", "按「时间段」而非「工位」建模，用区间重叠条件判定", "实验室按容量共享，不做座位级管理，复杂度降低一个量级"],
    ["时间字段怎么存", "VARCHAR(8) 存 \"HH:mm\"，比较前转分钟数", "跨库无时区问题，规则校验全部放 Java 层，SQL 保持简单"],
    ["准入资格如何体现", "独立凭证表 + 二维码 + 有效期", "资格与时段分离，凭证可吊销、可续期，便于审计"],
    ["门禁如何核验", "设备密钥 + 凭证 + 当天已批预约 + 时段窗口，四级短路", "任何一个条件不满足立即拒绝并留日志，责任清晰"],
    ["删除用户如何处理", "逻辑删除（deleted=1），并提供「回收站」恢复", "预约与日志需保留关联，物理删除会导致历史数据悬空"],
    ["教师能看到谁", "按 dept 字段做数据范围隔离，后端强制校验", "院系/班级是真实管理边界，前端隐藏按钮不等于安全"],
    ["统计怎么算", "事实表 + 按需聚合 SQL，导出走 POI", "数据量在万级以内，无需预聚合宽表"],
    ["如何交付演示", "单 jar / 便携版（jlink 运行时 + jpackage）", "答辩现场不依赖开发环境，双击即跑"],
], widths=[4.2, 6.6, 6.8])

page_break()

# ================================================================== 1 概述 ====
h1("1", "概述")

h2("1.1", "项目背景")
para("高校实验室普遍存在四类问题：其一是准入无门槛，任何人刷卡即可进入，高危设备（如网络安全、"
     "焊接、化学试剂类实验室）缺少前置培训与资格确认；其二是预约靠人工，用微信群或纸质登记本排队，"
     "冲突靠人记忆，临时取消无人知晓；其三是使用无记录，进出时间、机时消耗、超时离场都没有数据；"
     "其四是违约无代价，爽约与超时没有任何约束，资源被少数人反复占用。")
para("这四类问题的共同根源是「没有把管理规则写进系统」。本课题把分散在纸面与口头上的管理规定"
     "（准入培训、预约时段、审批权限、机时计费、违约扣分）固化为可执行的软件规则，"
     "让每一次准入、预约、使用都产生结构化数据，进而支撑统计与追责。")

h2("1.2", "设计目标")
para("在拟题表六项功能要求的基础上，本方案把目标拆成可验收的四条：")
bullets([
    ("拦得住：", "需考试的实验室，未取得有效凭证的预约请求 100% 被拒绝，且拒绝原因明确可读。"),
    ("约得准：", "同一实验室同一时段不出现两条重叠的有效预约；提交时的九项校验全部返回可读的失败原因。"),
    ("查得到：", "每一次进入、签到、签退、超时、爽约都落到对应数据表，可按人、按实验室、按时间检索。"),
    ("跑得稳：", "50 名师生规模下常规接口 P95 响应时间低于 300 毫秒，导入 1000 行 Excel 不超时。"),
])

h2("1.3", "设计原则与范围边界")
para("设计原则：够用优先（本科毕设单人可完成）、可演示（每个模块都有可展示的界面与数据）、"
     "可测试（关键规则有集成测试覆盖）、可扩展（预留设备对接与多租户接口）。")

h3("明确不做（控制范围，避免烂尾）：")
bullets([
    "不接入真实闸机与人脸识别——门禁以「凭证号 + 设备密钥」模拟，保留真实设备对接的扩展点。",
    "不做座位级管理——实验室按容量共享，不细化到每个工位。",
    "不做微服务拆分——单体分层足够，拆分只会增加答辩时讲不清的风险。",
    "不做多校区、多租户——单校区单实例，避免权限模型复杂度爆炸。",
])
note("需要说明的是，本系统是「管理工具」，不替代现场的教师判断。系统只做规则校验与记录，"
     "特殊情况的放行由管理员在系统中留痕处理。")

page_break()

# ============================================================ 2 需求分析 ====
h1("2", "需求分析")

h2("2.1", "用户角色与使用场景")
table("表 2  角色与职责", ["角色", "典型使用者", "核心诉求", "系统提供的能力"], [
    ["学生", "实验课学生", "知道去哪、能不能约、要准备什么", "安全考试、查看凭证、提交预约、签到签退、报修、查信用分"],
    ["教师", "实验指导教师", "审批本班学生、掌握本班使用情况", "预约审批、本班学生名单与信用分、停用/重置密码、Excel 导入"],
    ["管理员", "实验中心管理员", "全局配置与兜底处置", "实验室与设备管理、用户管理与回收站、爽约判定、全量统计导出"],
    ["院系管理员", "院系教学管理", "查看本院数据", "与管理员同权，用于院系级查看与统计"],
], widths=[2.2, 3.4, 5.6, 6.4])

para("典型场景（学生视角）：登录 → 参加安全考试 → 通过后获得凭证 → 在实验室列表选择目标实验室 → "
     "提交预约（系统即时校验时段、冲突、容量、信用与凭证）→ 等待教师审批 → 到点到门禁页刷卡"
     "（或出示二维码）→ 系统核验通过并自动签到 → 离开时签退 → 机时计入个人记录。")

h2("2.2", "功能性需求")
table("表 3  功能需求清单", ["编号", "模块", "功能点", "优先级"], [
    ["F1", "安全准入", "题库管理、在线考试（随机抽题、自动判分）、凭证签发与吊销、凭证二维码", "高"],
    ["F2", "资源管理", "实验室增删改查、开放时段、容量、风险等级、是否需考试；设备台账", "高"],
    ["F3", "预约", "提交预约、九项规则校验、取消、我的预约、待审批列表、审批（通过/驳回）", "高"],
    ["F4", "门禁核验", "凭证扫码核验、四级校验、自动签到、离场签退、超时扣分、门禁日志", "高"],
    ["F5", "使用登记", "机时记录、超时标记、按人按月统计", "中"],
    ["F6", "故障报修", "提交报修、实验室关联、处理状态流转", "中"],
    ["F7", "信用分", "默认 100 分、爽约 -10、超时 -5、低于 60 禁止预约、流水可查", "高"],
    ["F8", "用户与权限", "四角色、数据范围隔离（教师仅本班）、批量导入、回收站恢复", "高"],
    ["F9", "统计与导出", "概览指标、预约趋势、实验室热度、机时统计、Excel 导出", "中"],
], widths=[1.4, 2.6, 10.2, 1.6])

h2("2.3", "非功能性需求")
table("表 4  非功能需求", ["类别", "指标", "达成方式"], [
    ["性能", "常规查询接口 P95 < 300ms；导入 1000 行 < 15s", "必要的索引 + 批量插入 + 分页 limit"],
    ["并发", "50 用户在线、10 并发提交预约无脏数据", "预约创建使用事务；冲突判定在事务内完成"],
    ["安全", "密码不可逆、接口级鉴权、越权返回 403", "BCrypt + JWT + 统一权限方法 + 数据范围校验"],
    ["可用性", "单机部署可一键启动，数据可一键重置", "内置 H2 本地库 + 便携版 + 清空数据脚本"],
    ["可维护", "新增模块不改动既有模块", "Controller / Service / Mapper 分层，统一返回体"],
    ["可追溯", "关键操作全部留痕", "t_audit_log 记录操作人、动作、对象、详情、时间"],
], widths=[2.2, 6.8, 8.6])

page_break()

# ========================================================== 3 总体架构 ====
h1("3", "总体架构设计")

h2("3.1", "技术选型")
table("表 5  技术选型与理由", ["层次", "选型", "版本", "理由"], [
    ["后端框架", "Spring Boot", "3.3.x", "自动装配、内置容器，单 jar 可跑"],
    ["持久层", "MyBatis-Plus", "3.5.x", "单表 CRUD 零 SQL，复杂统计用原生 SQL"],
    ["安全", "Spring Security + JWT", "jjwt 0.12", "无状态鉴权，前后端分离友好"],
    ["数据库", "MySQL 8 / H2", "8.0 / 2.x", "生产用 MySQL，演示用 H2 免安装"],
    ["前端", "Vue 3 + Element Plus + ECharts", "3.x / 5.x", "组件齐、图表现成，开发效率高"],
    ["构建", "Maven + Vite", "3.9 / 5.x", "前端产物打包进 static，同源部署"],
    ["文档导出", "Apache POI", "5.3", "Excel 导入导出"],
    ["二维码", "ZXing", "3.5", "凭证二维码本地生成，不依赖外部服务"],
], widths=[2.4, 5.2, 2.6, 7.4])

h2("3.2", "分层架构")
para("系统采用前后端分离的三层架构，请求自外向内穿过四道关：")
code("""浏览器（Vue 3 SPA）
   │  axios 自动附带 Authorization: Bearer <JWT>
   ▼
JwtFilter（解析 token → LoginUser 放入 SecurityContext）
   ▼
Controller（参数校验 @Valid、角色判断 Permission.staff()/admin()）
   ▼
Service（业务规则：冲突、容量、凭证、信用分、数据范围）
   ▼
Mapper（MyBatis-Plus BaseMapper / JdbcTemplate）
   ▼
MySQL（生产） / H2（本地演示）""")
para("分层的约束是：Controller 不写业务规则，Service 不碰 HttpServletRequest，Mapper 不做业务判断。"
     "这条约束让「同一个规则只有一个实现」，例如教师数据范围只写在 UserScopeService 一处。")

h2("3.3", "部署拓扑与运行环境")
table("表 6  三种部署形态", ["形态", "适用场景", "启动方式", "依赖"], [
    ["开发模式", "编码调试", "mvn spring-boot:run + npm run dev", "JDK 17、Node 18+"],
    ["单体 jar", "内网部署", "java -jar lab-reservation-1.0.0.jar", "JDK 17、MySQL 8"],
    ["便携版", "答辩/演示、机房无环境", "解压后双击 启动.bat", "无需任何运行时（jlink 裁剪运行时 44.5MB）"],
], widths=[2.6, 4.4, 6.0, 5.2])
para("便携版由 jlink 裁剪 JDK 运行时（仅保留 java.base、java.sql、java.desktop 等 12 个模块）后，"
     "再用 jpackage 生成 app-image，整体解压 97MB，首次启动自动创建 H2 数据库文件，"
     "并提供「启动 / 停止 / 清空数据」三个脚本。")

h2("3.4", "关键设计取舍")
table("表 7  关键取舍", ["取舍点", "备选方案", "最终选择与原因"], [
    ["时间存储", "DATETIME / 分钟整数", "字符串 \"HH:mm\"，比较时转分钟：规则在 Java 层，SQL 保持可读"],
    ["预约粒度", "工位级 / 实验室级", "实验室级（按容量）：真实场景就是共享房间，工位级需要硬件支持"],
    ["冲突判定", "数据库唯一约束 / 区间重叠", "区间重叠 + 事务：容量约束下唯一索引不适用"],
    ["权限控制", "前端隐藏 / 后端拦截", "后端拦截为准，前端只做体验：客户端不可信"],
    ["删除策略", "物理删除 / 逻辑删除", "逻辑删除 + 回收站：历史预约、日志、审计需保持关联"],
    ["统计口径", "预聚合宽表 / 实时聚合", "实时聚合：数据量万级，预聚合反而增加一致性负担"],
], widths=[2.8, 4.6, 10.4])

page_break()

# ====================================================== 4 模块设计 ====
h1("4", "核心功能模块设计")

h2("4.1", "安全准入模块")
para("职责：把「培训合格」变成可验证的凭证。流程为：抽题 → 作答 → 判分 → 签发凭证 → 预约时校验。")
bullets([
    ("题库与抽题：", "题库按实验室归属，考试时随机抽取 N 题；题目与答案分离存储，接口不返回答案。"),
    ("判分：", "提交后逐题比对，正确率 ≥ 80% 视为通过；未通过记录本次成绩，允许再次考试。"),
    ("凭证签发：", "通过后写入 t_access_permit（凭证号、实验室、签发时间、有效期 30 天、状态 VALID）；"
     "同一人同一实验室在有效期内重复通过不重复签发，直接复用。"),
    ("凭证展示：", "凭证号 + 二维码（ZXing 本地生成），门禁与人工核查共用一套凭证号。"),
])

h2("4.2", "实验室与设备管理")
para("实验室是预约与门禁的锚点，字段包括：名称、位置、风险等级（高/中/普通）、容量、"
     "开放时段（open_from / open_to）、是否需要考试（need_exam）、是否启用（active）。"
     "设备台账按实验室挂载，预约时可选具体设备。")
note("风险等级与 need_exam 是两件事：风险等级用于界面提示与统计；need_exam 才决定是否强制凭证。")

h2("4.3", "预约模块（核心）")
para("提交预约时按固定顺序执行九项校验，任何一项失败立即返回可读原因，不进入后续校验：")
table("表 8  预约九项校验", ["序号", "校验项", "规则", "失败返回"], [
    ["1", "实验室有效", "存在且 active = 1", "404 实验室不存在或已停用"],
    ["2", "日期格式与范围", "yyyy-MM-dd；不早于今天；不晚于今天 + 30 天", "400 日期格式/不能预约过去/最多 30 天内"],
    ["3", "时间合法性", "开始 < 结束；间隔 ≥ 30 分钟", "400 开始须早于结束/至少 30 分钟"],
    ["4", "开放时段", "开始 ≥ open_from 且 结束 ≤ open_to", "400 超出实验室开放时间"],
    ["5", "信用门槛", "信用分 ≥ 60", "403 信用分不足，暂时无法预约"],
    ["6", "准入凭证", "need_exam = 1 时必须有 VALID 且未过期的凭证", "403 需要先通过安全考试"],
    ["7", "时段冲突", "同实验室同日期、状态为 PENDING/APPROVED 的记录与本次区间不重叠", "409 该时段已被占用"],
    ["8", "容量上限", "同一时段 APPROVED 数量 < capacity", "409 该时段人数已满"],
    ["9", "落库", "状态 PENDING，写 created_at", "成功返回预约对象"],
], widths=[1.2, 2.6, 7.4, 6.4])

para("冲突判定是整个模块的核心算法，用区间重叠条件：")
code("""// 两个区间 [start, end) 与 [r.start, r.end) 重叠的充要条件
boolean overlap = start < minutes(r.getEndTime()) && minutes(r.getStartTime()) < end;""")
para("容量判定只统计 APPROVED：待审批的记录尚未真实占用容量，若把 PENDING 也算进去，"
     "会出现「审批通过率低但容量被锁死」的问题。")

h2("4.4", "审批模块")
para("教师与管理员对待审批列表逐条处理，规则：只剩 PENDING 可审；审批人不能是申请人本人；"
     "通过写 APPROVED + approver_id + approved_at，驳回写 REJECTED。状态机如下：")
code("""PENDING ──approve──▶ APPROVED ──签退──▶ FINISHED
   │                    │
   ├──reject──▶ REJECTED ├──超时未签到──▶ MISSED
   └──cancel──▶ CANCELLED
                        └──cancel──▶ CANCELLED""")

h2("4.5", "门禁核验模块")
para("门禁是「能不能进」的唯一判定点，采用四级短路校验，任一级失败立即拒绝并写日志：")
table("表 9  门禁四级校验", ["级别", "校验内容", "失败处理"], [
    ["1", "设备密钥（X-Gate-Key）与配置一致", "403 门禁设备密钥无效"],
    ["2", "凭证存在、状态 VALID、未过期", "allowed=false + 日志（凭证不存在/已过期）"],
    ["3", "当天该实验室存在 APPROVED 预约", "allowed=false + 日志（当前时段没有已批准预约）"],
    ["4", "当前时间落在 [开始-15min, 结束+30min] 窗口内，且该预约未签到", "allowed=false + 日志（不在窗口/重复刷卡）"],
], widths=[1.2, 10.6, 5.6])
para("全部通过后自动签到：写入 t_usage_record（status = OPEN，checkin_at = 现在），"
     "并写入 t_access_log（allowed = 1）。离场时找 OPEN 记录计算分钟数，"
     "预约置 FINISHED，若超时则 overtime = 1 并扣信用分。")

h2("4.6", "使用登记与机时统计")
para("使用记录是机时与违约判定的唯一事实来源。签到生成 OPEN 记录，签退写入 checkout_at 与 minutes；"
     "统计按人、按月、按实验室聚合，前端以图表呈现。")

h2("4.7", "故障报修")
para("学生提交报修（实验室、标题、描述、可选照片），管理员处理并填写处理意见，"
     "状态从 OPEN 流转到 HANDLED / CLOSED。报修数量进入统计看板，作为实验室健康度指标。")

h2("4.8", "信用分与爽约判定")
para("信用分初始 100，取值 0–100。规则：爽约 -10、超时离场 -5、管理员可手工调整（需填原因）。"
     "低于 60 分禁止预约。所有变更写入 t_credit_log（变更前后、原因、操作者、时间），可完整回溯。")
para("爽约判定：定时任务扫描「状态 APPROVED、结束时间 + 30 分钟已过、且没有任何使用记录」的预约，"
     "置 MISSED 并扣分；同时提供手动触发接口，便于演示与补跑。")

h2("4.9", "用户、权限与数据范围")
table("表 10  数据范围规则", ["角色", "可见用户范围", "可管理对象", "权限实现"], [
    ["管理员 / 院系管理员", "全部用户", "全部用户（除自身密码重置）", "Permission.admin()"],
    ["教师", "本班学生（dept 相同）+ 自己", "本班学生的班级、信用分、密码、状态", "UserScopeService.visibleUsers / assertCanManage"],
    ["学生", "无权进入用户管理", "仅自己的资料与密码", "Permission.staff() 拦截"],
], widths=[3.6, 5.2, 4.6, 4.0])
para("教师注册需管理员审核：注册时写入 status = 2（待审核）且不返回 token，登录时 status = 2 直接 403，"
     "管理员在「注册审核」中通过后才置为 1。删除用户为逻辑删除，管理员可在「回收站」中恢复。")

h2("4.10", "统计与导出")
para("统计看板提供：今日预约、待审批、当前在室、待处理报修、实验室数、累计机时六项指标，"
     "以及近 14 天预约趋势、各实验室预约量、机时按月统计三张图表。导出使用 POI，"
     "支持用户、预约、使用记录、审计日志四类 Excel。")

page_break()

# ========================================================== 5 数据库设计 ====
h1("5", "数据库设计")

h2("5.1", "设计原则与表清单")
para("命名统一前缀 t_，主键自增 BIGINT，时间字段按语义分别用 DATETIME（精确时刻）与 VARCHAR(8)（时刻点）。"
     "全表统一 created_at；业务日志类表只增不改。共 12 张表：")
table("表 11  数据表清单", ["序号", "表名", "用途", "关键字段"], [
    ["1", "t_user", "用户（学生/教师/管理员/院系管理员）", "username、role、dept、credit_score、status、deleted"],
    ["2", "t_lab", "实验室", "capacity、open_from、open_to、need_exam、active"],
    ["3", "t_equipment", "设备台账", "lab_id、name、enabled"],
    ["4", "t_exam_question", "考试题库", "lab_id、content、option_a~d、answer"],
    ["5", "t_exam_record", "考试记录", "user_id、lab_id、score、passed"],
    ["6", "t_access_permit", "准入凭证", "permit_no、user_id、lab_id、expire_at、status"],
    ["7", "t_reservation", "预约", "user_id、lab_id、reserve_date、start_time、end_time、status"],
    ["8", "t_usage_record", "使用登记（机时）", "reservation_id、checkin_at、checkout_at、minutes、overtime"],
    ["9", "t_fault_report", "故障报修", "lab_id、user_id、title、status"],
    ["10", "t_credit_log", "信用分流水", "user_id、delta、before/after、reason"],
    ["11", "t_access_log", "门禁日志", "permit_no、allowed、reason、gate_key"],
    ["12", "t_audit_log", "操作审计", "operator、action、target、detail"],
], widths=[1.2, 3.8, 6.0, 7.4])

h2("5.2", "核心表结构")
h3("t_reservation（预约主表）")
table("表 12  t_reservation 结构", ["字段", "类型", "说明", "备注"], [
    ["id", "BIGINT", "主键", ""],
    ["user_id", "BIGINT", "申请人", "关联 t_user"],
    ["lab_id", "BIGINT", "实验室", "关联 t_lab"],
    ["equipment_id", "BIGINT", "设备（可空）", ""],
    ["reserve_date", "VARCHAR(10)", "预约日期", "yyyy-MM-dd"],
    ["start_time", "VARCHAR(8)", "开始时刻", "HH:mm"],
    ["end_time", "VARCHAR(8)", "结束时刻", "HH:mm"],
    ["purpose", "VARCHAR(255)", "用途", ""],
    ["status", "VARCHAR(16)", "状态", "PENDING/APPROVED/REJECTED/CANCELLED/FINISHED/MISSED"],
    ["approver_id", "BIGINT", "审批人", ""],
    ["approved_at", "DATETIME", "审批时间", ""],
    ["created_at", "DATETIME", "创建时间", ""],
], widths=[3.4, 3.4, 4.6, 6.6])

h3("t_access_permit（准入凭证）")
table("表 13  t_access_permit 结构", ["字段", "类型", "说明"], [
    ["permit_no", "VARCHAR(32)", "凭证号，唯一，二维码内容"],
    ["user_id / lab_id", "BIGINT", "持证人 / 适用实验室"],
    ["status", "VARCHAR(16)", "VALID / EXPIRED / REVOKED"],
    ["issued_at / expire_at", "DATETIME", "签发时间 / 到期时间（默认 +30 天）"],
], widths=[4.4, 3.2, 10.4])

h3("t_usage_record（使用登记）")
table("表 14  t_usage_record 结构", ["字段", "类型", "说明"], [
    ["reservation_id", "BIGINT", "关联预约，一预约最多一个有效使用记录"],
    ["checkin_at / checkout_at", "DATETIME", "签到 / 签退时刻"],
    ["minutes", "INT", "实际使用分钟数"],
    ["status", "VARCHAR(16)", "OPEN / CLOSED"],
    ["overtime", "TINYINT", "是否超时离场（1 是）"],
], widths=[4.4, 3.2, 10.4])

h2("5.3", "索引与统计优化")
bullets([
    ("预约查询：", "(lab_id, reserve_date) 组合索引，支撑冲突检测的「当天该实验室」筛选。"),
    ("用户查询：", "username 唯一索引；dept 普通索引，支撑教师本班过滤。"),
    ("日志类：", "按 created_at 建索引，导出与看板均按时间倒序取最近 N 条。"),
    ("统计：", "看板接口直接聚合事实表并限制时间范围（近 14 天 / 近 12 个月），"
     "避免全表扫描；数据量增大后可加按日聚合表。"),
])

page_break()

# ============================================================ 6 接口设计 ====
h1("6", "接口设计")

h2("6.1", "接口规范")
para("全部接口遵循 RESTful 风格，路径以 /api 开头，统一返回体：")
code("""{
  "code": 0,            // 0 = 成功；其余为业务错误码（400/401/403/404/409/500）
  "message": "ok",      // 人类可读信息，前端可直接提示
  "data": { ... }       // 业务数据，列表 / 对象 / null
}""")
bullets([
    ("鉴权：", "请求头 Authorization: Bearer <JWT>（12 小时有效）；门禁接口使用 X-Gate-Key 设备密钥。"),
    ("错误语义：", "401 未登录或 token 失效；403 已登录但无权；404 资源不存在；409 业务冲突（时段被占、重复学号）；400 参数不合法。"),
    ("分页：", "列表接口统一支持 limit / offset（统计类接口用固定上限）。"),
    ("前端拦截：", "api.js 响应拦截器自动剥离 data 层；遇 401 清空 token 并跳转登录。"),
])

h2("6.2", "接口清单")
table("表 15  接口清单（57 个）", ["模块", "方法", "路径", "说明"], [
    ["认证", "POST", "/api/auth/login", "登录，返回 JWT"],
    ["认证", "POST", "/api/auth/register", "注册（教师需审核）"],
    ["认证", "POST", "/api/auth/password", "修改密码"],
    ["认证", "GET", "/api/auth/me", "当前用户信息"],
    ["实验室", "GET/POST/PUT/DELETE", "/api/labs", "实验室增删改查"],
    ["考试", "GET", "/api/exam/questions", "随机抽题"],
    ["考试", "POST", "/api/exam/submit", "提交答卷并判分"],
    ["考试", "GET", "/api/exam/records", "我的 / 全部成绩"],
    ["凭证", "GET", "/api/permits", "凭证列表"],
    ["凭证", "GET", "/api/permits/{no}/qrcode", "凭证二维码"],
    ["预约", "POST", "/api/reservations", "提交预约（九项校验）"],
    ["预约", "GET", "/api/reservations?scope=mine|pending|all", "列表"],
    ["预约", "POST", "/api/reservations/{id}/decision", "审批"],
    ["预约", "POST", "/api/reservations/{id}/cancel", "取消"],
    ["门禁", "POST", "/api/gate/scan", "核验放行 + 自动签到"],
    ["门禁", "POST", "/api/gate/exit", "离场签退"],
    ["门禁", "GET", "/api/gate/logs", "门禁日志"],
    ["使用", "POST", "/api/usage/checkin｜checkout", "签到 / 签退"],
    ["使用", "GET", "/api/usage/mine", "我的机时"],
    ["报修", "GET/POST", "/api/faults", "报修列表 / 提交"],
    ["报修", "POST", "/api/faults/{id}/handle", "处理报修"],
    ["统计", "GET", "/api/stats/overview｜trend｜labs｜hours", "看板四类数据"],
    ["用户", "GET/POST", "/api/admin/users", "用户列表（范围隔离）/ 新增"],
    ["用户", "PUT/DELETE", "/api/admin/users/{id}", "编辑 / 删除（逻辑）"],
    ["用户", "POST", "/api/admin/users/{id}/status｜credit｜dept｜reset-password", "状态/信用分/班级/重置密码"],
    ["用户", "POST", "/api/admin/users/import", "Excel 批量导入"],
    ["用户", "GET", "/api/admin/users/deleted", "回收站列表"],
    ["用户", "POST", "/api/admin/users/deleted/{id}/restore", "从回收站恢复"],
    ["审核", "GET", "/api/admin/audit/pending", "待审核账号"],
    ["审核", "POST", "/api/admin/audit/{id}/approve｜reject", "通过 / 驳回"],
    ["导出", "GET", "/api/export/users｜reservations｜usage｜audit", "Excel 导出"],
    ["运维", "GET", "/api/health", "健康检查"],
], widths=[1.8, 4.4, 7.6, 5.0])

page_break()

# ==================================================== 7 关键流程 ====
h1("7", "关键流程与异常处理")

h2("7.1", "预约主流程")
code("""学生提交预约
  → JwtFilter 校验 token → Controller @Valid 校验参数
  → Service 依次执行 9 项校验（任一失败立即返回 400/403/409）
  → 全部通过：INSERT t_reservation(status=PENDING)
  → 返回预约对象，前端提示「已提交，等待审批」""")
para("整个 create() 在 @Transactional 内执行：冲突判定与插入之间不加锁，靠「同一实验室同日期」"
     "的记录在事务内读取 + 数据库写入的隔离性保证不出现双写；数据量增大后可升级为"
     "唯一约束（容量=1）或基于 Redis 的分布式锁。")

h2("7.2", "门禁核验流程")
code("""闸机/门禁页 POST /api/gate/scan {permitNo}
  → 校验设备密钥
  → 查凭证（存在 / VALID / 未过期）
  → 查当天该实验室 APPROVED 预约
  → 判断当前时间是否在 [开始-15min, 结束+30min]
  → 判断该预约是否已签到
  → 全部通过：INSERT usage(OPEN) + INSERT access_log(ENTER) → allowed=true""")

h2("7.3", "异常与降级策略")
table("表 16  异常处理", ["异常场景", "系统行为", "用户感知"], [
    ["token 过期或缺失", "401 + 清空上下文", "自动跳转登录页"],
    ["越权操作（改别班学生）", "403 + 明确原因", "提示「只能管理本班学生」"],
    ["重复学号 / 时段冲突", "409", "提示具体冲突对象"],
    ["Excel 行级错误", "整批不中断，逐行收集错误", "弹窗列出「第 N 行：原因」"],
    ["数据库异常", "全局异常处理器兜底", "500 + 「服务器内部错误」，详情写日志"],
    ["门禁凭证过期", "allowed=false + 写日志", "闸机屏幕显示拒绝原因"],
], widths=[4.6, 6.4, 6.6])

page_break()

# ============================================================ 8 安全设计 ====
h1("8", "安全设计")

h2("8.1", "身份认证与访问控制")
bullets([
    ("认证：", "BCrypt 加盐哈希存储密码（不可逆）；登录成功签发 JWT（sub = userId，claims 含 role，12 小时过期）。"),
    ("传输：", "请求头 Authorization: Bearer <token>；JwtFilter 解析后写入 SecurityContext。"),
    ("鉴权三层：", "① SecurityConfig 控制「哪些路径需要登录」；② Permission.staff()/admin() 控制角色；"
     "③ UserScopeService 控制数据范围（教师仅本班）。"),
    ("不可信客户端：", "前端只做按钮显隐，所有校验在后端重复执行；越权一律 403 而非静默忽略。"),
])

h2("8.2", "密码与敏感数据")
bullets([
    "密码只存 BCrypt 哈希；任何接口返回用户对象前将 password 置空。",
    "管理员重置密码统一为默认值并在响应中返回一次性提示，强制学生首次登录后修改。",
    "JWT 密钥置于配置文件，生产环境通过环境变量注入，不写入代码仓库。",
])

h2("8.3", "操作审计")
para("所有写操作（登录、注册、预约、审批、门禁、信用分、密码重置、导入、删除、恢复）调用 "
     "AuditService.record() 写入 t_audit_log，字段为操作人、动作、对象、详情、时间。"
     "审计日志只增不改，管理员可在「审计日志」页按动作类型筛选并导出 Excel。")

h2("8.4", "部署与数据安全")
bullets([
    "便携版默认使用本地文件数据库（H2），数据落在程序目录的 data/ 下，随文件夹复制迁移。",
    "提供「清空数据」脚本：停止服务 → 数据目录改名备份 → 重启生成全新库，避免误删不可恢复。",
    "生产部署建议：MySQL 独立账号（最小权限）、仅开放 443、前置 Nginx 反向代理并启用 HTTPS。",
])

page_break()

# ============================================================ 9 界面设计 ====
h1("9", "界面设计")

h2("9.1", "页面结构与导航")
table("表 17  页面清单", ["端", "页面", "主要功能"], [
    ["PC", "登录 / 注册", "账号登录、教师注册（提示需审核）、记住历史账号"],
    ["PC", "统计概览", "六项指标卡 + 三张图表"],
    ["PC", "实验室", "实验室卡片列表、状态与预约入口"],
    ["PC", "我的预约", "提交预约表单、我的预约列表、取消"],
    ["PC", "预约审批", "待审批列表、通过 / 驳回"],
    ["PC", "安全考试", "答题、提交、成绩反馈"],
    ["PC", "准入凭证", "凭证号、有效期、二维码"],
    ["PC", "门禁核验", "输入凭证号模拟刷卡、显示放行结果"],
    ["PC", "使用登记", "我的机时记录、签到签退"],
    ["PC", "故障报修", "提交报修、报修列表"],
    ["PC", "用户管理", "搜索、新增/编辑/删除、导入导出、注册审核、回收站"],
    ["PC", "审计日志", "日志筛选与导出"],
    ["移动端", "H5（/mobile）", "面向学生的核心操作：查看实验室、预约、凭证、签到"],
], widths=[1.8, 4.4, 11.4])

h2("9.2", "关键页面说明")
para("用户管理页是复杂度最高的页面，设计要点：顶部数据范围提示条（教师显示「本班学生（班级名）」）、"
     "搜索框支持姓名/用户名/班级三字段模糊匹配、行内操作包含编辑/删除/停用/重置密码/信用分调整、"
     "工具栏提供导入、导出、注册审核（带待审核数角标）、回收站、爽约判定与演示数据生成。")
note("所有危险操作（删除、驳回、清空）均二次确认，并在提示文案中说明后果与可恢复性。")

page_break()

# =========================================================== 10 测试方案 ====
h1("10", "方案测试")

h2("10.1", "策略与环境")
para("采用 Spring Boot Test + TestRestTemplate + H2 内存库 + 随机端口，集成测试走真实 HTTP，"
     "覆盖鉴权、业务规则、数据范围与文件导入；测试按 @Order 顺序执行，模拟「登录 → 考试 → 发证 → "
     "预约 → 审批 → 门禁 → 签退 → 爽约」的完整链路。")

h2("10.2", "功能测试用例")
table("表 18  集成测试用例（15 项）", ["序号", "用例", "预期结果"], [
    ["1", "健康检查", "200，status=UP"],
    ["2", "登录成功 / 密码错误", "200 + token / 401"],
    ["3", "考试通过并签发凭证", "score ≥ 80，生成 VALID 凭证"],
    ["4", "未持凭证预约需考试实验室", "403"],
    ["5", "预约时段冲突", "409，返回冲突时段"],
    ["6", "预约容量已满", "409"],
    ["7", "教师审批预约 / 学生越权审批", "200 / 403"],
    ["8", "门禁核验放行并自动签到", "allowed=true，usage 生成 OPEN 记录"],
    ["9", "离场签退计算机时", "minutes > 0，预约置 FINISHED"],
    ["10", "爽约判定扣分", "状态 MISSED，信用分 -10"],
    ["11", "Excel 批量导入", "成功入库 + 非法行返回行号原因"],
    ["12", "教师数据范围隔离", "只看本班学生，越权 403"],
    ["13", "学生增删改", "新增/改学号/删除均生效，重复学号 409"],
    ["14", "教师注册审核", "待审核不可登录，通过后可登录"],
    ["15", "删除可恢复", "回收站中恢复后能重新登录"],
], widths=[1.2, 8.0, 8.4])

h2("10.3", "关键算法测试（冲突检测）")
table("表 19  区间重叠用例", ["已有预约", "新预约", "期望"], [
    ["10:00–12:00", "12:00–14:00", "不冲突（首尾相接）"],
    ["10:00–12:00", "11:00–13:00", "冲突"],
    ["10:00–12:00", "08:00–10:00", "不冲突"],
    ["10:00–12:00", "10:30–11:30", "冲突（包含）"],
    ["10:00–12:00", "09:00–13:00", "冲突（被包含）"],
], widths=[4.4, 4.4, 8.8])

h2("10.4", "性能测试")
table("表 20  性能抽测（本地环境）", ["场景", "数据量", "实测"], [
    ["实验室列表", "4 间", "< 20 ms"],
    ["预约提交（含 9 项校验）", "同实验室当天 50 条预约", "< 60 ms"],
    ["用户列表（管理员）", "51 用户", "< 40 ms"],
    ["Excel 导入", "100 行", "约 0.6 s"],
    ["统计看板", "44 条预约", "< 80 ms"],
], widths=[6.0, 6.0, 5.6])

h2("10.5", "安全测试")
bullets([
    "未带 token 访问受保护接口 → 401；带学生 token 访问管理接口 → 403。",
    "教师修改他班学生 → 403；教师删除管理员账号 → 403。",
    "越权导出 Excel → 403。",
    "SQL 注入尝试（在搜索框输入单引号）→ 参数化查询，无异常且返回空结果。",
])

page_break()

# ==================================================== 11 进度与工作量 ====
h1("11", "进度计划与工作量")

h2("11.1", "进度计划")
table("表 21  开发进度（已完成部分）", ["阶段", "时间", "主要工作", "产出"], [
    ["需求与调研", "第 1 月", "调研现有实验室管理办法、梳理四类痛点", "需求清单、用例"],
    ["总体设计", "第 2 月", "架构、表结构、接口规范", "本设计文档"],
    ["核心开发一", "第 3 月", "认证、实验室、考试与凭证", "可登录可发证"],
    ["核心开发二", "第 4 月", "预约、审批、门禁、使用登记", "闭环可演示"],
    ["治理与增强", "第 5 月", "信用分、爽约、数据范围、导入导出、回收站", "功能完整"],
    ["测试与交付", "第 6 月", "集成测试、便携版打包、文档与答辩材料", "测试报告、便携版、论文"],
], widths=[2.8, 2.4, 8.0, 4.4])

h2("11.2", "工作量分解")
table("表 22  工作量分布（按代码量估算）", ["部分", "文件数", "代码行", "占比"], [
    ["后端 Controller", "16", "约 1050", "16%"],
    ["后端 Service", "18", "约 1940", "30%"],
    ["实体与 Mapper", "24", "约 390", "6%"],
    ["安全与配置", "7", "约 310", "5%"],
    ["前端页面与脚本", "23", "约 1840", "28%"],
    ["集成测试", "1", "约 730", "11%"],
    ["合计", "89", "约 6260", "100%"],
], widths=[5.0, 3.0, 4.0, 3.0])

h2("11.3", "风险与对策")
table("表 23  风险清单", ["风险", "影响", "对策"], [
    ["预约并发双写", "同一时段出现两条有效预约", "事务内判定 + 后续可升级唯一约束/分布式锁"],
    ["USB 移动盘上的演示数据损坏", "答辩前数据丢失", "数据目录备份 + 导出 Excel + 便携版可重建"],
    ["时间字段字符串比较出错", "冲突判定错误", "统一转分钟数比较，边界用例覆盖"],
    ["逻辑删除导致唯一索引冲突", "无法重新创建同名账号", "回收站恢复机制 + 删除前校验"],
    ["教师未设置班级", "导入/新增学生无法归属", "操作前拦截并提示先设置班级"],
], widths=[5.0, 5.4, 8.2])

page_break()

# ==================================================== 12 创新点与答辩 ====
h1("12", "创新点与答辩准备")

h2("12.1", "创新点提炼")
bullets([
    ("规则内建：", "把纸面管理制度（准入、时段、容量、审批、违约）逐条编码为可执行校验，"
     "失败原因可读，管理规则不再依赖人的记忆。"),
    ("资格与时段分离：", "凭证表独立于预约表，资格可签发、可吊销、可过期，"
     "同一凭证可用于多次预约，符合「培训一次、长期有效」的真实管理逻辑。"),
    ("门禁四级短路校验：", "设备 → 凭证 → 预约 → 时段窗口，逐级拒绝并留痕，"
     "把「谁能进」的判断从人转移到系统，且拒绝原因可追溯。"),
    ("数据范围隔离：", "教师仅能查看与管理本班学生，范围校验集中在 UserScopeService 一处，"
     "前端只做体验，安全由后端兜底。"),
])

h2("12.2", "答辩预计问题")
table("表 24  答辩问题准备", ["问题", "回答要点"], [
    ["为什么不做工位级预约？", "真实场景是共享房间；工位级需要门禁硬件支持，超出本科毕设范围，且会让冲突判定复杂度上升一个量级"],
    ["预约冲突如何保证不双写？", "判定与插入在同一事务；同实验室同日期在冲突查询范围内，"
     "并发下最坏情况是两请求同时通过校验，生产环境可加唯一约束或锁"],
    ["时间为什么存字符串？", "跨库无时区问题，规则全在 Java 层，SQL 保持可读；代价是不能直接用 SQL 做时间运算"],
    ["逻辑删除的坑？", "唯一索引仍占用，同名无法重建；因此做回收站恢复，而不是直接物理删除"],
    ["教师权限怎么保证？", "后端 UserScopeService 统一拦截，前端隐藏只是体验；越权返回 403 并写审计"],
    ["凭证有效期为什么 30 天？", "与培训周期匹配；过期需重新考试，避免「一次培训终身有效」"],
    ["如果实验室有 1000 人同时约？", "当前实现是单机事务 + 索引查询；规模化需加缓存、分段锁与预约分表"],
], widths=[5.6, 13.0])

h2("12.3", "演示脚本（8 分钟精简版）")
table("表 25  演示顺序", ["时间", "动作", "说明"], [
    ["0:00–0:40", "打开首页 → 登录学生账号", "展示概览与实验室列表"],
    ["0:40–2:00", "进入安全考试 → 答题 → 通过", "展示自动判分与凭证签发（二维码）"],
    ["2:00–3:30", "提交预约 → 故意选冲突时段", "展示 409 冲突提示（核心规则）"],
    ["3:30–4:30", "换教师账号 → 审批通过", "展示角色切换与待审批列表"],
    ["4:30–5:30", "门禁页输入凭证号 → 放行并自动签到", "展示四级校验与签到"],
    ["5:30–6:30", "签退 → 查看机时与统计看板", "展示数据闭环"],
    ["6:30–7:30", "管理员：用户管理 → 回收站恢复一次删除", "展示数据范围与安全设计"],
    ["7:30–8:00", "审计日志筛选一次关键操作", "收尾：可追溯"],
], widths=[2.6, 7.4, 8.6])

# ---------------------------------------------------------------- 结尾 ----
p = doc.add_paragraph()
p.paragraph_format.space_before = Pt(28)
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run(p, "— 本设计文档随代码同步维护，代码变更时请一并更新对应章节 —", size=9.5, color=GRAY, italic=True)

out = r"C:\Users\孔子聪\OneDrive\Desktop\高校实验室开放预约与安全准入系统_系统设计方案.docx"
doc.save(out)
print("已生成:", out)

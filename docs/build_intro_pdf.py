"""生成《实验室预约系统 项目介绍》Word 文档（随后转 PDF）。

排版：A4，页边距 2.2cm，正文宋体 11pt/1.5 倍行距，标题黑体深蓝，表格深蓝表头。
"""

from pathlib import Path

from docx import Document
from docx.enum.section import WD_SECTION
from docx.enum.table import WD_TABLE_ALIGNMENT
from docx.enum.text import WD_ALIGN_PARAGRAPH, WD_BREAK
from docx.oxml import OxmlElement
from docx.oxml.ns import qn
from docx.shared import Cm, Pt, RGBColor

ROOT = Path(r"C:\Users\孔子聪\projects\lab-reservation")
SHOTS = ROOT / "docs" / "shots"
OUT = ROOT / "docs" / "实验室预约系统-项目介绍.docx"

NAVY = RGBColor(0x1F, 0x3D, 0x7A)
BLUE = RGBColor(0x2F, 0x6F, 0xB0)
GRAY = RGBColor(0x59, 0x5F, 0x69)
LIGHT = "DCE6F1"


# ---------------------------------------------------------------- 基础工具
def set_font(run, name="宋体", size=11, bold=False, color=None):
    run.font.name = name
    run.font.size = Pt(size)
    run.bold = bold
    if color is not None:
        run.font.color.rgb = color
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = rpr.makeelement(qn("w:rFonts"), {})
        rpr.append(rfonts)
    for attr in ("w:eastAsia", "w:ascii", "w:hAnsi"):
        rfonts.set(qn(attr), name)


def para(doc, text="", size=11, bold=False, color=None, align=None,
         space_before=0, space_after=6, indent=None, line=1.5, font="宋体"):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.space_before = Pt(space_before)
    pf.space_after = Pt(space_after)
    pf.line_spacing = line
    if indent is not None:
        pf.first_line_indent = Cm(indent)
    if align is not None:
        p.alignment = align
    if text:
        run = p.add_run(text)
        set_font(run, font, size, bold, color)
    return p


def h1(doc, text, num=None):
    p = doc.add_paragraph()
    pf = p.paragraph_format
    pf.space_before = Pt(16)
    pf.space_after = Pt(8)
    run = p.add_run((f"{num}  " if num else "") + text)
    set_font(run, "黑体", 16, True, NAVY)
    # 下划线装饰
    pPr = p._element.get_or_add_pPr()
    borders = OxmlElement("w:pBdr")
    bottom = OxmlElement("w:bottom")
    bottom.set(qn("w:val"), "single")
    bottom.set(qn("w:sz"), "8")
    bottom.set(qn("w:space"), "4")
    bottom.set(qn("w:color"), "2F6FB0")
    borders.append(bottom)
    pPr.append(borders)
    return p


def h2(doc, text):
    p = doc.add_paragraph()
    p.paragraph_format.keep_with_next = True
    p.paragraph_format.space_before = Pt(10)
    p.paragraph_format.space_after = Pt(4)
    run = p.add_run(text)
    set_font(run, "黑体", 12.5, True, BLUE)
    return p


def bullet(doc, text, size=11):
    p = doc.add_paragraph(style="List Bullet")
    p.paragraph_format.space_after = Pt(2)
    p.paragraph_format.line_spacing = 1.45
    run = p.add_run(text)
    set_font(run, "宋体", size)
    return p


def shade(cell, color):
    tcPr = cell._element.get_or_add_tcPr()
    shd = OxmlElement("w:shd")
    shd.set(qn("w:val"), "clear")
    shd.set(qn("w:color"), "auto")
    shd.set(qn("w:fill"), color)
    tcPr.append(shd)


def table(doc, headers, rows, widths=None, font_size=9.5):
    t = doc.add_table(rows=1, cols=len(headers))
    t.style = "Table Grid"
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    hdr = t.rows[0].cells
    for i, h in enumerate(headers):
        hdr[i].text = ""
        p = hdr[i].paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = p.add_run(h)
        set_font(run, "黑体", font_size + 0.5, True, RGBColor(0xFF, 0xFF, 0xFF))
        shade(hdr[i], "1F3D7A")
    for r in rows:
        cells = t.add_row().cells
        for i, v in enumerate(r):
            cells[i].text = ""
            p = cells[i].paragraphs[0]
            p.paragraph_format.space_after = Pt(1)
            run = p.add_run(str(v))
            set_font(run, "宋体", font_size)
    if widths:
        for i, w in enumerate(widths):
            for row in t.rows:
                row.cells[i].width = Cm(w)
    doc.add_paragraph().paragraph_format.space_after = Pt(2)
    return t


def image(doc, name, width_cm, caption):
    p = doc.add_paragraph()
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    p.paragraph_format.space_before = Pt(4)
    p.paragraph_format.space_after = Pt(2)
    p.add_run().add_picture(str(SHOTS / name), width=Cm(width_cm))
    cap = doc.add_paragraph()
    cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
    cap.paragraph_format.space_after = Pt(10)
    run = cap.add_run(caption)
    set_font(run, "楷体", 9, False, GRAY)


def image_row(doc, items, caption):
    """两张竖图并排"""
    t = doc.add_table(rows=2, cols=len(items))
    t.alignment = WD_TABLE_ALIGNMENT.CENTER
    for i, (name, w) in enumerate(items):
        cell = t.cell(0, i)
        p = cell.paragraphs[0]
        p.alignment = WD_ALIGN_PARAGRAPH.CENTER
        p.add_run().add_picture(str(SHOTS / name), width=Cm(w))
        cap_cell = t.cell(1, i)
        cp = cap_cell.paragraphs[0]
        cp.alignment = WD_ALIGN_PARAGRAPH.CENTER
        run = cp.add_run(name.split("-")[-1].replace(".png", ""))
        set_font(run, "楷体", 8.5, False, GRAY)
    cap = doc.add_paragraph()
    cap.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = cap.add_run(caption)
    set_font(run, "楷体", 9, False, GRAY)


def page_break(doc):
    doc.add_paragraph().add_run().add_break(WD_BREAK.PAGE)


def footer_text(doc, text):
    section = doc.sections[0]
    p = section.footer.paragraphs[0]
    p.alignment = WD_ALIGN_PARAGRAPH.CENTER
    run = p.add_run(text)
    set_font(run, "楷体", 8.5, False, GRAY)


# ---------------------------------------------------------------- 统计
java_files = list((ROOT / "backend" / "src").rglob("*.java"))
vue_files = list((ROOT / "frontend" / "src").rglob("*.vue"))
java_lines = sum(len(p.read_text(encoding="utf-8", errors="ignore").splitlines()) for p in java_files)
vue_lines = sum(len(p.read_text(encoding="utf-8", errors="ignore").splitlines()) for p in vue_files)

# ---------------------------------------------------------------- 文档
doc = Document()
sec = doc.sections[0]
sec.page_width = Cm(21)
sec.page_height = Cm(29.7)
sec.top_margin = Cm(2.2)
sec.bottom_margin = Cm(2.0)
sec.left_margin = Cm(2.2)
sec.right_margin = Cm(2.2)
footer_text(doc, "实验室开放预约与安全准入系统 · 项目介绍")

# ============ 封面 ============
for _ in range(4):
    doc.add_paragraph()
p = doc.add_paragraph()
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run = p.add_run("实验室开放预约与安全准入系统")
set_font(run, "黑体", 30, True, NAVY)

p = doc.add_paragraph()
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
p.paragraph_format.space_before = Pt(10)
run = p.add_run("项目介绍  ·  Product Overview")
set_font(run, "黑体", 15, False, BLUE)

doc.add_paragraph()
p = doc.add_paragraph()
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run = p.add_run("先培训 · 后准入 · 再预约")
set_font(run, "楷体", 14, False, GRAY)

for _ in range(3):
    doc.add_paragraph()

image(doc, "01-login.png", 13.2, "系统登录入口（支持学生 / 教师 / 管理员三类角色）")

for _ in range(2):
    doc.add_paragraph()
p = doc.add_paragraph()
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run = p.add_run("V1.0   ｜   2026 年 12 月")
set_font(run, "楷体", 11, False, GRAY)

page_break(doc)

# ============ 1 项目背景 ============
h1(doc, "项目背景与目标", "一")
para(doc, "高校实验室长期存在“开放了但管不住”的现象：设备闲置与排队并存、预约冲突靠电话协调、"
          "安全培训与门禁准入脱节、使用记录不完整，既影响实验室开放共享率，也带来安全隐患。",
     indent=0.74)

h2(doc, "1.1  四个核心痛点")
table(doc, ["痛点", "具体表现", "系统对策"], [
    ["准入无门槛", "未参加安全培训的学生也能进入实验室", "安全考试通过后才签发准入凭证，凭证与预约资格绑定"],
    ["预约靠人工", "时段冲突、超员、占用无法及时感知", "服务端冲突检测 + 容量上限 + 开放时段校验"],
    ["进出无记录", "谁在什么时间用过哪间实验室说不清", "门禁扫码自动签到，签退记录机时，全程留痕"],
    ["违约零成本", "爽约、超时离场没有约束", "信用分机制：爽约扣 10 分、超时扣 5 分，低于 60 分禁止预约"],
], widths=[3.2, 6.4, 6.9], font_size=9)

h2(doc, "1.2  设计目标")
bullet(doc, "把「安全培训 → 准入授权 → 仪器预约 → 使用登记 → 违约约束」串成一条可追溯的闭环；")
bullet(doc, "让同一套业务规则同时服务 PC 端、移动端与门禁设备，避免多端口径不一致；")
bullet(doc, "零依赖部署，答辩现场或演示环境双击即可运行，不依赖 MySQL、Node 等外部环境。")

page_break(doc)

# ============ 2 功能架构 ============
h1(doc, "核心功能", "二")
h2(doc, "2.1  功能模块")
table(doc, ["模块", "功能要点"], [
    ["账号与权限", "学生 / 教师 / 管理员 / 院系管理员四类角色；JWT 鉴权；管理员可重置他人密码为 123456"],
    ["安全学习与考试", "题库 6 题，≥80 分通过；通过后自动签发该实验室准入凭证（30 天有效）"],
    ["准入凭证", "凭证号 + 二维码（ZXing 生成），可直接对接门禁扫码设备"],
    ["仪器预约", "开放时段校验、30 分钟最小粒度、时段冲突检测、容量上限、信用分门槛"],
    ["预约审批", "教师 / 管理员审批，不能自审；驳回与取消全程留痕"],
    ["门禁进 / 出", "刷凭证进入自动签到；离场关闭记录并计算机时；重复刷卡、过期凭证全部拦截"],
    ["使用登记", "签到签退自动计算分钟数；超时离场自动扣信用分"],
    ["爽约判定", "定时任务每 10 分钟扫描“已批准但超时未签到”，标记爽约并扣分"],
    ["信用分", "初始 100 分，全部变更写入流水表，低于 60 分禁止预约"],
    ["故障报修", "学生提交 → 教师/管理员处理并标记修复"],
    ["统计看板", "今日预约、在室人数、待处理报修、各实验室预约量、14 天趋势、月度机时"],
    ["审计与导出", "关键操作全量审计；预约 / 使用 / 用户 / 审计四类报表导出 Excel"],
], widths=[3.4, 13.1], font_size=9)

h2(doc, "2.2  角色与权限")
table(doc, ["角色", "典型使用者", "权限范围"], [
    ["学生 STUDENT", "学生", "考试、预约、签到签退、报修、查看自己的凭证与记录"],
    ["教师 TEACHER", "指导教师", "审批预约、查看统计、规划学生院系班级"],
    ["院系管理员 DEPT", "院系管理岗", "同管理员，用于院系级数据管理"],
    ["管理员 ADMIN", "实验中心", "全部功能：用户管理、重置密码、信用分调整、审计、导出"],
], widths=[3.6, 3.4, 9.5], font_size=9)

page_break(doc)

# ============ 3 界面 ============
h1(doc, "系统界面", "三")
h2(doc, "3.1  实验室列表与预约入口")
image(doc, "03-labs.png", 15.0, "图 3-1  实验室列表：显示位置、容量、开放时段与风险等级，高风险实验室标注“需安全考试”")

h2(doc, "3.2  统计看板")
image(doc, "02-dashboard.png", 15.0, "图 3-2  统计看板：关键指标卡片 + 14 天预约趋势 + 各实验室预约量 + 月度机时（ECharts）")

page_break(doc)

# ============ 4 门禁闭环 ============
h1(doc, "门禁闭环与移动端", "四")
h2(doc, "4.1  门禁核验（模拟闸机）")
image(doc, "06-gate.png", 16.2, "图 4-1  门禁核验：输入准入码即完成“凭证校验 → 预约匹配 → 自动签到”，并能识别重复刷卡")

para(doc, "门禁接口使用设备密钥（X-Gate-Key）鉴权，不依赖用户登录态，便于对接真实闸机。"
          "放行条件为四重校验：凭证存在且在有效期 → 当天存在已批准预约 → 当前时间处于时段窗口"
          "（提前 15 分钟 / 结束后 30 分钟）→ 该预约尚未签到。", indent=0.74)

table(doc, ["校验环节", "判断依据", "不通过时"], [
    ["设备身份", "请求头 X-Gate-Key 与配置密钥一致", "403 拒绝，记录异常刷卡"],
    ["凭证有效", "凭证存在、状态 VALID、未超过有效期", "拒绝并提示“凭证无效/已过期”"],
    ["预约匹配", "当天该实验室存在已批准的预约", "拒绝并提示“当前时段没有已批准的预约”"],
    ["时段窗口", "当前时间 ∈ [开始-15 分钟, 结束+30 分钟]", "拒绝，避免提前占位或超时滞留"],
    ["签到状态", "该预约尚未生成签到记录", "拒绝并提示“已签到，请勿重复刷卡”"],
], widths=[3.0, 8.0, 6.0], font_size=9)

h2(doc, "4.2  移动端 H5")
image_row(doc, [("08-mobile-home.png", 4.6), ("09-mobile-permits.png", 4.6)],
          "图 4-2  移动端：实验室列表与准入凭证二维码（与 PC 端共用同一套接口与权限规则）")

h2(doc, "4.3  使用与管理界面")
image(doc, "04-users.png", 14.0, "图 4-3  用户管理：重置密码、停用账号、信用分调整、院系班级规划")

page_break(doc)

# ============ 5 技术架构 ============
h1(doc, "技术架构与实现", "五")
h2(doc, "5.1  技术栈")
table(doc, ["层次", "技术选型", "说明"], [
    ["表现层", "Vue 3 + Element Plus + ECharts + Axios", "PC 端管理界面与数据可视化"],
    ["移动端", "Vue 3 + Vant 4", "H5 页面，与 PC 端复用后端接口"],
    ["接口层", "Spring Boot 3.3 + Spring MVC", "RESTful 接口，统一返回 { code, message, data }"],
    ["安全", "Spring Security + JWT + BCrypt", "无状态鉴权；密码加盐哈希，不可逆"],
    ["持久层", "MyBatis-Plus 3.5 + MySQL 8", "单表 CRUD 免写 SQL，复杂统计走聚合查询"],
    ["任务调度", "Spring Task", "爽约判定、状态刷新等定时任务"],
    ["文档能力", "Apache POI + ZXing", "Excel 报表导出；准入凭证二维码"],
    ["部署", "jpackage + jlink", "打包为内含运行时的便携版，解压即用"],
], widths=[2.6, 7.2, 6.7], font_size=9)

h2(doc, "5.2  分层结构")
para(doc, "后端采用 Controller → Service → Mapper 三层结构：Controller 只做参数接收与权限判断，"
          "Service 承载业务规则（冲突检测、状态流转、信用分计算），Mapper 负责数据访问；"
          "全局异常处理器把业务异常统一转换为标准返回体，前端只需处理一套错误格式。", indent=0.74)

h2(doc, "5.3  数据库设计")
para(doc, "共 12 张表：用户、实验室、设备、题库、考试记录、准入凭证、预约、使用记录、"
          "故障报修、信用分流水、门禁日志、操作审计。其中预约表按“实验室 + 日期”建立索引，"
          "保证冲突检测在数据量增长后仍然可控。", indent=0.74)

h2(doc, "5.4  质量保障")
table(doc, ["验证项", "方式", "结果"], [
    ["后端集成测试", "Spring Boot Test + TestRestTemplate + H2 内存库，走真实 HTTP", "10 项全部通过"],
    ["前端单元测试", "Vitest + @vue/test-utils", "14 项全部通过"],
    ["接口联调", "登录、考试发证、预约冲突、审批、门禁进出、爽约扣分", "手工验证通过"],
    ["部署验证", "便携版解压到全新目录运行", "无需 Java 环境即可启动"],
], widths=[3.2, 9.0, 4.3], font_size=9)

page_break(doc)

# ============ 6 部署 ============
h1(doc, "部署与交付", "六")
h2(doc, "6.1  三种运行方式")
table(doc, ["方式", "适用场景", "操作"], [
    ["单体 Jar", "开发调试、答辩演示", "java -jar lab-reservation-1.0.0.jar --spring.profiles.active=local"],
    ["便携版", "拷到其他电脑演示", "解压后双击「启动.bat」，浏览器自动打开，无需安装 Java"],
    ["移动端", "手机访问", "同一 WiFi 下访问 http://<电脑IP>:8080/mobile/"],
], widths=[2.6, 5.0, 8.9], font_size=9)

h2(doc, "6.2  环境要求")
bullet(doc, "演示环境：Windows 10/11 64 位，端口 8080 空闲；便携版内置 Java 运行时，无需额外安装。")
bullet(doc, "生产环境：JDK 17、MySQL 8.0；导入 schema.sql 后以 mysql 配置档启动。")

h2(doc, "6.3  后续规划")
bullet(doc, "对接真实门禁硬件（二维码扫码器 / 闸机 SDK），替换当前模拟核验。")
bullet(doc, "增加消息通知渠道（企业微信、短信），让预警与审批进度触达责任人。")
bullet(doc, "引入 Redis 做分布式锁与缓存，提升高并发场景下的预约冲突处理能力。")

for _ in range(2):
    doc.add_paragraph()
p = doc.add_paragraph()
p.alignment = WD_ALIGN_PARAGRAPH.CENTER
run = p.add_run("——  谢谢阅读  ——")
set_font(run, "楷体", 12, False, GRAY)

doc.save(OUT)
print("saved", OUT, OUT.stat().st_size // 1024, "KB")

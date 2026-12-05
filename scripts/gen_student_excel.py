"""生成两个班级的学生导入表（每班 20 人），格式与系统导入模板一致。"""

from pathlib import Path

from openpyxl import Workbook
from openpyxl.styles import Alignment, Border, Font, PatternFill, Side
from openpyxl.utils import get_column_letter

OUT_DIR = Path(r"C:\Users\孔子聪\Desktop\学生导入表")
OUT_DIR.mkdir(parents=True, exist_ok=True)

CLASS_1 = "计算机应用工程专升本1班"
CLASS_2 = "计算机应用工程专升本2班"

NAMES_1 = [
    "王浩然", "李思远", "张雨欣", "刘子涵", "陈嘉怡",
    "杨博文", "赵梓萱", "黄子轩", "周诗涵", "吴俊杰",
    "徐若曦", "孙嘉豪", "马晓彤", "朱宇航", "胡佳琪",
    "郭子墨", "何欣怡", "林浩然", "高雨桐", "罗天佑",
]

NAMES_2 = [
    "王梓涵", "李欣然", "张一鸣", "刘思彤", "陈宇航",
    "杨雨泽", "赵子轩", "黄雅静", "周俊豪", "吴佳怡",
    "徐浩然", "孙梦琪", "马天宇", "朱雨欣", "胡俊熙",
    "郭思远", "何子豪", "林雨萱", "高梓豪", "罗嘉欣",
]

HEADERS = ["用户名", "姓名", "院系班级", "角色", "密码"]

HEAD_FILL = PatternFill("solid", fgColor="1F3D7A")
HEAD_FONT = Font(name="微软雅黑", bold=True, color="FFFFFF", size=11)
BODY_FONT = Font(name="微软雅黑", size=10.5)
THIN = Side(style="thin", color="BFBFBF")
BORDER = Border(left=THIN, right=THIN, top=THIN, bottom=THIN)


def build(prefix: str, names: list[str], class_name: str, filename: str) -> Path:
    wb = Workbook()
    ws = wb.active
    ws.title = "学生名单"

    for col, title in enumerate(HEADERS, start=1):
        cell = ws.cell(row=1, column=col, value=title)
        cell.fill = HEAD_FILL
        cell.font = HEAD_FONT
        cell.alignment = Alignment(horizontal="center", vertical="center")
        cell.border = BORDER

    for i, name in enumerate(names, start=1):
        row = i + 1
        values = [f"{prefix}{i:02d}", name, class_name, "学生", ""]
        for col, v in enumerate(values, start=1):
            cell = ws.cell(row=row, column=col, value=v)
            cell.font = BODY_FONT
            cell.border = BORDER
            cell.alignment = Alignment(
                horizontal="left" if col in (1, 3) else "center", vertical="center")

    widths = [16, 12, 32, 10, 12]
    for idx, w in enumerate(widths, start=1):
        ws.column_dimensions[get_column_letter(idx)].width = w
    ws.freeze_panes = "A2"
    ws.row_dimensions[1].height = 22

    # 说明页（导入时只读第一个 sheet，放这里不影响导入）
    note = wb.create_sheet("填写说明")
    tips = [
        ["说明项", "内容"],
        ["用户名", "已按学号规则生成，可自行修改（3~32 位字母、数字或下划线）"],
        ["姓名", "学生真实姓名"],
        ["院系班级", "已统一填好，导入后仍可在「用户管理」里批量调整"],
        ["角色", "统一为「学生」"],
        ["密码", "留空 → 系统默认 123456；如需自定义请填 6 位以上"],
        ["导入方式", "登录教师/管理员 → 用户管理 → 导入学生（Excel）→ 拖入本文件"],
        ["注意", "若提示用户名已存在，说明该学号已导入过，可从文件里删掉该行再导"],
    ]
    for r, row_values in enumerate(tips, start=1):
        for c, v in enumerate(row_values, start=1):
            cell = note.cell(row=r, column=c, value=v)
            cell.font = HEAD_FONT if r == 1 else BODY_FONT
            if r == 1:
                cell.fill = HEAD_FILL
            cell.border = BORDER
            cell.alignment = Alignment(vertical="center", wrap_text=True)
    note.column_dimensions["A"].width = 14
    note.column_dimensions["B"].width = 66

    path = OUT_DIR / filename
    wb.save(path)
    return path


p1 = build("2025410501", NAMES_1, CLASS_1, "计算机应用工程专升本1班-20人.xlsx")
p2 = build("2025410502", NAMES_2, CLASS_2, "计算机应用工程专升本2班-20人.xlsx")

for p in (p1, p2):
    print(f"{p.name}  {p.stat().st_size // 1024} KB")

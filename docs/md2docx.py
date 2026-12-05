"""把答辩演示脚本 Markdown 转成排版好的 Word（表格保留、标题分级）。"""
import re
from pathlib import Path

from docx import Document
from docx.enum.text import WD_ALIGN_PARAGRAPH
from docx.oxml.ns import qn
from docx.shared import Pt, RGBColor

import sys
SRC = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(r"C:\Users\孔子聪\projects\lab-reservation\docs\答辩演示脚本.md")
DST = Path(sys.argv[2]) if len(sys.argv) > 2 else Path(r"C:\Users\孔子聪\projects\lab-reservation\docs\答辩演示脚本.docx")


def set_cn_font(run, name="宋体", size=11, bold=False, color=None):
    run.font.name = name
    run.font.size = Pt(size)
    run.bold = bold
    if color:
        run.font.color.rgb = color
    rpr = run._element.get_or_add_rPr()
    rfonts = rpr.find(qn("w:rFonts"))
    if rfonts is None:
        rfonts = rpr.makeelement(qn("w:rFonts"), {})
        rpr.append(rfonts)
    rfonts.set(qn("w:eastAsia"), name)
    rfonts.set(qn("w:ascii"), name)
    rfonts.set(qn("w:hAnsi"), name)


def parse_inline(text):
    """把 **粗体** 和 `代码` 拆成 (文本, 是否粗体, 是否代码) 片段。"""
    parts = []
    for token in re.split(r"(\*\*.+?\*\*|\*[^*]+?\*|`[^`]+`)", text):
        if not token:
            continue
        if token.startswith("**") and token.endswith("**"):
            parts.append((token[2:-2], True, False))
        elif token.startswith("`") and token.endswith("`"):
            parts.append((token[1:-1], False, True))
        elif token.startswith("*") and token.endswith("*") and len(token) > 2:
            parts.append((token[1:-1], False, False, True))
        else:
            parts.append((token, False, False))
    return parts


def add_rich(paragraph, text, size=11, base_bold=False):
    for chunk in parse_inline(text):
        chunk_text, bold, code = chunk[0], chunk[1], chunk[2]
        italic = len(chunk) > 3 and chunk[3]
        run = paragraph.add_run(chunk_text)
        set_cn_font(run, "Consolas" if code else "宋体", size, bold or base_bold)
        if italic:
            run.italic = True
        if code:
            run.font.color.rgb = RGBColor(0xC7, 0x25, 0x4E)


def flush_table(doc, rows):
    if not rows:
        return
    cols = max(len(r) for r in rows)
    table = doc.add_table(rows=len(rows), cols=cols)
    table.style = "Table Grid"
    for i, row in enumerate(rows):
        for j in range(cols):
            cell = table.cell(i, j)
            cell.text = ""
            p = cell.paragraphs[0]
            value = row[j] if j < len(row) else ""
            add_rich(p, value, size=9.5, base_bold=(i == 0))
    doc.add_paragraph()


def main():
    lines = SRC.read_text(encoding="utf-8").splitlines()
    doc = Document()
    style = doc.styles["Normal"]
    style.font.name = "宋体"
    style.font.size = Pt(11)

    table_buf = []
    in_code = False
    code_buf = []

    for raw in lines:
        line = raw.rstrip()

        if line.startswith("```"):
            if in_code:
                p = doc.add_paragraph()
                p.paragraph_format.left_indent = Pt(12)
                run = p.add_run("\n".join(code_buf))
                set_cn_font(run, "Consolas", 9.5)
                run.font.color.rgb = RGBColor(0x33, 0x33, 0x33)
                code_buf = []
                in_code = False
            else:
                in_code = True
            continue
        if in_code:
            code_buf.append(line)
            continue

        if line.startswith("|"):
            cells = [c.strip() for c in line.strip().strip("|").split("|")]
            if all(re.fullmatch(r":?-{2,}:?", c) for c in cells):
                continue
            table_buf.append(cells)
            continue
        flush_table(doc, table_buf)
        table_buf = []

        if not line.strip():
            continue
        if line.startswith("> "):
            p = doc.add_paragraph()
            p.paragraph_format.left_indent = Pt(14)
            add_rich(p, line[2:], size=10.5)
            for r in p.runs:
                r.font.color.rgb = RGBColor(0x59, 0x59, 0x59)
            continue

        m = re.match(r"^(#{1,4})\s+(.*)$", line)
        if m:
            level = len(m.group(1))
            text = m.group(2)
            heading = doc.add_heading(level=min(level, 4))
            run = heading.add_run(text)
            set_cn_font(run, "黑体", {1: 18, 2: 15, 3: 13, 4: 11.5}[min(level, 4)], True)
            continue

        if re.match(r"^[-*]\s+", line):
            p = doc.add_paragraph(style="List Bullet")
            add_rich(p, re.sub(r"^[-*]\s+", "", line))
            continue
        if re.match(r"^\d+\.\s+", line):
            p = doc.add_paragraph(style="List Number")
            add_rich(p, re.sub(r"^\d+\.\s+", "", line))
            continue

        if line.strip() == "---":
            doc.add_paragraph("─" * 40).alignment = WD_ALIGN_PARAGRAPH.CENTER
            continue

        p = doc.add_paragraph()
        p.paragraph_format.space_after = Pt(4)
        add_rich(p, line)

    flush_table(doc, table_buf)
    doc.save(DST)
    print("saved", DST)


if __name__ == "__main__":
    main()

"""提取前端调用的接口与后端提供的接口，用于编写 mock 层。"""

import re
from pathlib import Path

proj = Path(r"C:\Users\孔子聪\projects\lab-reservation")
fe = proj / "frontend" / "src"
be = proj / "backend" / "src" / "main" / "java" / "com" / "lab" / "controller"

pat_quote = re.compile(r"""http\.(get|post|put|delete)\(\s*['"]([^'"]+)['"]""")
pat_tpl = re.compile(r"http\.(get|post|put|delete)\(\s*`([^`]+)`")

fe_calls = set()
for f in list(fe.rglob("*.vue")) + list(fe.rglob("*.js")):
    txt = f.read_text(encoding="utf-8", errors="ignore")
    for m in pat_quote.finditer(txt):
        fe_calls.add((m.group(1).upper(), m.group(2)))
    for m in pat_tpl.finditer(txt):
        fe_calls.add((m.group(1).upper(), m.group(2)))

print("=== 前端调用的接口（静态） ===")
for meth, url in sorted(fe_calls):
    print(f"  {meth:6s} {url}")

print("\n=== 前端调用的接口（模板字符串/动态） ===")
for meth, url in sorted(fe_calls):
    if "${" in url:
        print(f"  {meth:6s} {url}")

print("\n=== 后端暴露的接口 ===")
ep = set()
for f in be.glob("*.java"):
    txt = f.read_text(encoding="utf-8", errors="ignore")
    cls = re.search(r'@RequestMapping\("([^"]+)"\)', txt)
    base = cls.group(1) if cls else ""
    for m in re.finditer(r'@(Get|Post|Put|Delete)Mapping\(\s*(?:"([^"]*)")?', txt):
        ep.add((m.group(1).upper(), base + (m.group(2) or "")))
for meth, url in sorted(ep):
    print(f"  {meth:6s} {url}")
print(f"\n合计：前端 {len(fe_calls)} 个调用，后端 {len(ep)} 个接口")

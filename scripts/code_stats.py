"""统计项目代码规模，用于给用户做「读懂难度」评估。"""

import re
from pathlib import Path

root = Path(r"C:\Users\孔子聪\projects\lab-reservation")
be = root / "backend" / "src" / "main" / "java"
fe = root / "frontend" / "src"
tests = root / "backend" / "src" / "test"


def lines_of(files):
    return sum(len(f.read_text(encoding="utf-8", errors="ignore").splitlines()) for f in files)


java = list(be.rglob("*.java"))
vue = list(fe.rglob("*.vue"))
js = list(fe.rglob("*.js"))
t = list(tests.rglob("*.java"))

print(f"后端 Java：{len(java)} 文件 / {lines_of(java)} 行")
print(f"前端 Vue：{len(vue)} 文件 / {lines_of(vue)} 行")
print(f"前端 JS：{len(js)} 文件 / {lines_of(js)} 行")
print(f"测试代码：{len(t)} 文件 / {lines_of(t)} 行")
total = lines_of(java) + lines_of(vue) + lines_of(js) + lines_of(t)
print(f"合计约：{total} 行")

print("\n按后端分层：")
for sub in ["controller", "service", "entity", "mapper", "dto", "security", "config", "common"]:
    fs = list((be / "com" / "lab" / sub).rglob("*.java"))
    print(f"  {sub:10s} {len(fs):3d} 文件 {lines_of(fs):5d} 行")

controllers = list((be / "com" / "lab" / "controller").rglob("*.java"))
eps = sum(len(re.findall(r"@(Get|Post|Put|Delete|Patch)Mapping", f.read_text(encoding="utf-8", errors="ignore")))
          for f in controllers)
print(f"\nHTTP 接口：{eps} 个")

schema = (root / "backend" / "src" / "main" / "resources" / "db" / "schema.sql").read_text(encoding="utf-8")
tables = re.findall(r"CREATE TABLE IF NOT EXISTS (\w+)", schema)
print(f"数据库表：{len(tables)} 张")
print("  " + "、".join(tables))

print("\n最大的 Java 文件（最需要读懂的部分）：")
big = sorted(java, key=lambda f: len(f.read_text(encoding="utf-8", errors="ignore").splitlines()), reverse=True)[:8]
for f in big:
    print(f"  {f.name:30s} {len(f.read_text(encoding='utf-8', errors='ignore').splitlines()):4d} 行")

print("\n前端页面：")
for f in sorted(vue, key=lambda p: p.name):
    print(f"  {f.relative_to(fe)}  {len(f.read_text(encoding='utf-8', errors='ignore').splitlines()):4d} 行")

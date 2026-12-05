"""在 README 顶部加入「快速开始」章节（下载安装 + 在线体验）。"""

from pathlib import Path

p = Path(r"C:\Users\孔子聪\projects\lab-reservation\README.md")
text = p.read_text(encoding="utf-8")
if "在线体验版" in text:
    print("已存在，跳过")
    raise SystemExit(0)

block = """## 🚀 快速开始（两种方式）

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

"""

# 插到第一个 "## " 二级标题之前；没有就追加到开头说明之后
idx = text.find("## 功能闭环")
if idx == -1:
    idx = text.find("\n## ")
if idx == -1:
    text = text.rstrip() + "\n\n" + block
else:
    text = text[:idx] + block + text[idx:]

p.write_text(text, encoding="utf-8", newline="")
print("README 已插入快速开始章节")

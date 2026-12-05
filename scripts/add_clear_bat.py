"""更新便携版的 使用说明.txt 与 build-portable.ps1，加入「清空数据.bat」。"""

from pathlib import Path

final = Path(r"F:\github\便携版\实验室预约系统-便携版")
readme = final / "使用说明.txt"
text = readme.read_text(encoding="utf-8-sig")

if "清空数据" not in text:
    block = (
        "【想重置到初始数据】\n"
        "双击 清空数据.bat → 输入 Y 确认 → 程序会被停止，data 文件夹改名备份为\n"
        "data_backup_时间戳（不会直接删除，可回滚），再启动就是全新数据。\n"
        "确认旧数据不需要后，手动删除 data_backup_* 文件夹即可。\n"
        "\n"
    )
    text = text.replace("【数据在哪】", block + "【数据在哪】", 1)
    readme.write_text(text, encoding="utf-8-sig", newline="\r\n")
    print("使用说明.txt 已更新")
else:
    print("使用说明.txt 已包含说明")

bp = Path(r"C:\Users\孔子聪\projects\lab-reservation\scripts\build-portable.ps1")
src = bp.read_text(encoding="utf-8-sig")
if "清空数据" not in src:
    add = (
        "# ---- 一键清空数据 ----\n"
        "$clearSrc = Join-Path $proj 'scripts\\清空数据.bat'\n"
        "if (Test-Path $clearSrc) {\n"
        "    $clearTxt = [IO.File]::ReadAllText($clearSrc, [Text.Encoding]::UTF8)\n"
        "    [IO.File]::WriteAllText((Join-Path $finalDir '清空数据.bat'), $clearTxt, [Text.Encoding]::GetEncoding(936))\n"
        "    Write-Host '  + 清空数据.bat'\n"
        "}\n"
        "\n"
        "# ---- 文档 ----\n"
    )
    src = src.replace("# ---- 文档 ----", add, 1)
    bp.write_text(src, encoding="utf-8-sig", newline="")
    print("build-portable.ps1 已更新")
else:
    print("build-portable.ps1 已包含")

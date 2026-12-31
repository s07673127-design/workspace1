"""Joins fix.ps1 with a small starter into one FIX2.bat and zips it to dist/."""
import pathlib, zipfile
here = pathlib.Path(__file__).parent
head = r'''@echo off
title Wildcrown fix
set "SELF=%~f0"
net session >nul 2>&1
if errorlevel 1 (
  powershell -NoProfile -Command "Start-Process -FilePath $env:SELF -Verb RunAs"
  exit /b
)
powershell -NoProfile -ExecutionPolicy Bypass -Command "$t=[IO.File]::ReadAllText($env:SELF,[Text.Encoding]::UTF8); Invoke-Expression $t.Substring($t.IndexOf('#PS'+'START'))"
echo.
pause
exit /b
'''
text = head + "#PSSTART\n" + (here / "fix.ps1").read_text("utf-8")
data = text.replace("\n", "\r\n").encode("utf-8")
info = zipfile.ZipInfo("FIX2.bat", (2026, 12, 31, 0, 0, 0))
info.compress_type = zipfile.ZIP_DEFLATED
with zipfile.ZipFile(here.parent / "dist" / "WildcrownFix2.zip", "w") as z:
    z.writestr(info, data)

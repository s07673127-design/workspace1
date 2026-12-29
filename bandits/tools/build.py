#!/usr/bin/env python3
"""Zips the pack into dist/ of the repository."""
import zipfile
from pathlib import Path
root = Path(__file__).resolve().parent.parent
target = root.parent / "dist/bandits-1.20.1-1.0.0.zip"
with zipfile.ZipFile(target, "w", zipfile.ZIP_DEFLATED, compresslevel=9) as z:
    for f in sorted((root / "pack").rglob("*")):
        if f.is_file():
            z.writestr(zipfile.ZipInfo(f.relative_to(root / "pack").as_posix(), (2024, 1, 1, 0, 0, 0)), f.read_bytes(), zipfile.ZIP_DEFLATED)
print(target, target.stat().st_size)

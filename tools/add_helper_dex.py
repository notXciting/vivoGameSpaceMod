#!/usr/bin/env python3
"""Merges the compiled helper dex (helper/dex/classes.dex) into a rebuilt APK as classes8.dex.

Usage:
    python tools/add_helper_dex.py <unsigned.apk> <out.apk> [helper.dex]

Defaults (run from the repository root, after apktool b):
    unsigned.apk -> extraction/unsigned.apk
    out.apk      -> extraction/unsigned_with_helper.apk
    helper.dex   -> helper/dex/classes.dex
"""
import os
import shutil
import sys
import zipfile


def main():
    repo = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
    src_apk = sys.argv[1] if len(sys.argv) > 1 else os.path.join(repo, "extraction", "unsigned.apk")
    out_apk = sys.argv[2] if len(sys.argv) > 2 else os.path.join(repo, "extraction", "unsigned_with_helper.apk")
    helper = sys.argv[3] if len(sys.argv) > 3 else os.path.join(repo, "helper", "dex", "classes.dex")

    shutil.copyfile(src_apk, out_apk)
    with zipfile.ZipFile(out_apk, "a", zipfile.ZIP_DEFLATED) as z:
        names = z.namelist()
        print("classes8 already?", "classes8.dex" in names, "classes7?", "classes7.dex" in names)
        z.write(helper, "classes8.dex")
    print("merged", os.path.getsize(out_apk), "helper dex", os.path.getsize(helper))


if __name__ == "__main__":
    main()

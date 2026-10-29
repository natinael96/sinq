#!/usr/bin/env python3
"""
export_web_assets.py
Synchronizes and packages Sinq offline JSON content assets from the Android
repository into the sinq-pwa project (public/content/).
"""
import os
import shutil
import sys
import json

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SRC_CONTENT = os.path.join(ROOT, "app", "src", "main", "assets", "content")
DST_PROJECT = os.path.abspath(os.path.join(ROOT, "..", "sinq-pwa"))
DST_CONTENT = os.path.join(DST_PROJECT, "public", "content")

def copy_tree_clean(src, dst):
    if os.path.exists(dst):
        shutil.rmtree(dst)
    shutil.copytree(src, dst)
    print(f"✓ Copied {src} -> {dst}")

def copy_file(src, dst):
    os.makedirs(os.path.dirname(dst), exist_ok=True)
    shutil.copy2(src, dst)
    print(f"✓ Copied {src} -> {dst}")

def main():
    if not os.path.isdir(SRC_CONTENT):
        print(f"Error: Source content directory {SRC_CONTENT} does not exist", file=sys.stderr)
        return 1
    if not os.path.isdir(DST_PROJECT):
        print(f"Error: Destination project {DST_PROJECT} does not exist", file=sys.stderr)
        return 1

    os.makedirs(DST_CONTENT, exist_ok=True)
    print(f"Exporting assets to {DST_CONTENT}...")

    # 1. Hourly Devotions
    hours = ["morning.json", "terce.json", "sext.json", "none.json",
             "vespers.json", "compline.json", "midnight.json", "veil.json"]
    for h in hours:
        src = os.path.join(SRC_CONTENT, h)
        dst = os.path.join(DST_CONTENT, "hours", h)
        if os.path.exists(src):
            copy_file(src, dst)

    # 2. Daily Quotes & Desert Fathers
    devotional_files = [
        "daily_quotes.json",
        "desert_fathers_by_father.json",
        "desert_fathers_glossary.json",
        "prayer_levels.json"
    ]
    for df in devotional_files:
        src = os.path.join(SRC_CONTENT, df)
        dst = os.path.join(DST_CONTENT, df)
        if os.path.exists(src):
            copy_file(src, dst)

    # 3. Core Liturgical Collections
    dirs_to_copy = ["sinksar", "gitsawe", "wudase", "mahlet", "books", "bible", "holidays", "reading"]
    for d in dirs_to_copy:
        src = os.path.join(SRC_CONTENT, d)
        dst = os.path.join(DST_CONTENT, d)
        if os.path.exists(src):
            copy_tree_clean(src, dst)

    # Copy font to public/fonts/
    font_src = os.path.abspath(os.path.join(ROOT, "..", "sinq-site", "abyssinica-ethiopic.woff2"))
    font_dst = os.path.join(DST_PROJECT, "public", "fonts", "abyssinica-ethiopic.woff2")
    if os.path.exists(font_src):
        copy_file(font_src, font_dst)

    # Generate an asset index manifest
    manifest = {
        "version": "1.0.0",
        "exported_at": "2026-10-29",
        "hours": hours,
        "collections": dirs_to_copy
    }
    with open(os.path.join(DST_CONTENT, "manifest.json"), "w", encoding="utf-8") as f:
        json.dump(manifest, f, indent=2)
    print("✓ Created public/content/manifest.json")
    print("\nAsset synchronization complete!")
    return 0

if __name__ == "__main__":
    sys.exit(main())

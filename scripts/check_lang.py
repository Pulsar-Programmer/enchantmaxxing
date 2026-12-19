#!/usr/bin/env python3
"""Check the language files against en_us.json.

Run from the repository root:  python3 scripts/check_lang.py

Every lang/*.json must be valid JSON, have exactly the keys of en_us.json, and keep the same
%s placeholders. A key missing from a language still works in game (Minecraft falls back to
English), so this is a tidiness check for translators, not a build requirement.
"""
import json
import pathlib
import re
import sys

LANG_DIR = pathlib.Path(__file__).resolve().parent.parent / "src/main/resources/assets/enchantmaxxing/lang"
PLACEHOLDER = re.compile(r"%(?:\d+\$)?[sd]")


def main() -> int:
    english = json.loads((LANG_DIR / "en_us.json").read_text(encoding="utf-8"))
    problems = []
    files = sorted(LANG_DIR.glob("*.json"))
    for path in files:
        try:
            lang = json.loads(path.read_text(encoding="utf-8"))
        except json.JSONDecodeError as e:
            problems.append(f"{path.name}: invalid JSON ({e})")
            continue
        for key in sorted(set(english) - set(lang)):
            problems.append(f"{path.name}: missing {key}")
        for key in sorted(set(lang) - set(english)):
            problems.append(f"{path.name}: unknown key {key}")
        for key, text in lang.items():
            if key in english and PLACEHOLDER.findall(text) != PLACEHOLDER.findall(english[key]):
                problems.append(f"{path.name}: {key} has different placeholders than English")
    for problem in problems:
        print(problem)
    print(f"{len(files)} language files, {len(english)} keys, {len(problems)} problems")
    return 1 if problems else 0


if __name__ == "__main__":
    sys.exit(main())

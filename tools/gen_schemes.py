#!/usr/bin/env python3
"""Generate app/src/main/assets/schemes.json from iTerm2-Color-Schemes.

Downloads the Windows Terminal JSON of each scheme listed below from a pinned commit of
https://github.com/mbadolato/iTerm2-Color-Schemes (MIT; each scheme's copyright stays with
its author) and keeps only what the wallpaper uses: the background and the 16 ANSI colors.

Usage: python3 tools/gen_schemes.py   (run from the repository root)
"""
import json
import sys
import urllib.parse
import urllib.request
from pathlib import Path

COMMIT = "812b65b2054134e6f359d997cc0149f211ac1ef4"
BASE = f"https://raw.githubusercontent.com/mbadolato/iTerm2-Color-Schemes/{COMMIT}/windowsterminal/"

# (file name in the repo, name shown in the app)
SCHEMES = [
    ("Dracula", "Dracula"),
    ("iTerm2 Solarized Dark", "Solarized Dark"),
    ("iTerm2 Solarized Light", "Solarized Light"),
    ("Gruvbox Dark", "Gruvbox Dark"),
    ("Gruvbox Light", "Gruvbox Light"),
    ("Nord", "Nord"),
    ("Catppuccin Mocha", "Catppuccin Mocha"),
    ("Catppuccin Latte", "Catppuccin Latte"),
    ("TokyoNight", "Tokyo Night"),
    ("One Half Dark", "One Half Dark"),
    ("Monokai Pro", "Monokai Pro"),
    ("Everforest Dark Med", "Everforest Dark"),
    ("Kanagawa Wave", "Kanagawa Wave"),
    ("Rose Pine", "Rosé Pine"),
    ("GitHub Dark", "GitHub Dark"),
    ("Material", "Material"),
    ("Ayu", "Ayu"),
    ("Tomorrow Night", "Tomorrow Night"),
    ("Night Owl", "Night Owl"),
    ("Oceanic Next", "Oceanic Next"),
    ("Cobalt2", "Cobalt2"),
    ("Synthwave", "Synthwave"),
    ("Homebrew", "Homebrew"),
    ("Ubuntu", "Ubuntu"),
    ("Snazzy", "Snazzy"),
]

ANSI = ["black", "red", "green", "yellow", "blue", "purple", "cyan", "white"]
OUT = Path("app/src/main/assets/schemes.json")


def fetch(file_name: str) -> dict:
    url = BASE + urllib.parse.quote(file_name) + ".json"
    try:
        with urllib.request.urlopen(url, timeout=30) as r:
            return json.load(r)
    except Exception as e:
        sys.exit(f"error: couldn't fetch scheme '{file_name}' ({url}): {e}")


def main() -> None:
    if not OUT.parent.is_dir():
        sys.exit(f"error: run from the repository root ({OUT.parent} not found)")
    schemes = []
    for file_name, display in SCHEMES:
        src = fetch(file_name)
        normal = [src[c] for c in ANSI]
        bright = [src["bright" + c[0].upper() + c[1:]] for c in ANSI]
        schemes.append({"name": display, "background": src["background"], "normal": normal, "bright": bright})
    OUT.write_text(json.dumps({"source": f"iTerm2-Color-Schemes@{COMMIT}", "schemes": schemes}, indent=1, ensure_ascii=False) + "\n")
    print(f"wrote {len(schemes)} schemes to {OUT}")


if __name__ == "__main__":
    main()

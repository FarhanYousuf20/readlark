# SPDX-License-Identifier: GPL-3.0-or-later
"""Builds docs/privacy/index.html, the page the app and the Play listing link to
(https://farhanyousuf20.github.io/readlark/privacy/), from docs/store/PRIVACY_POLICY.md.
Run it after every change to the policy: python3 scripts/make-privacy-page.py
Handles the Markdown the policy uses: headings, paragraphs, lists, a table, bold and links."""
import html
import pathlib
import re

ROOT = pathlib.Path(__file__).resolve().parent.parent
SOURCE = ROOT / "docs/store/PRIVACY_POLICY.md"
TARGET = ROOT / "docs/privacy/index.html"


def inline(text):
    text = html.escape(text, quote=False)
    text = re.sub(r"\*\*(.+?)\*\*", r"<strong>\1</strong>", text)
    return re.sub(r"\[([^\]]+)\]\((https?://[^)]+)\)", r'<a href="\2">\1</a>', text)


def convert(markdown):
    out, para, items, table = [], [], [], []

    def flush():
        if para:
            out.append("<p>" + inline(" ".join(para)) + "</p>")
            para.clear()
        if items:
            out.append("<ul>" + "".join("<li>" + inline(i) + "</li>" for i in items) + "</ul>")
            items.clear()
        if table:
            rows = [r for r in table if not re.fullmatch(r"\|[\s|:-]+\|", r)]
            cells = [[c.strip() for c in r.strip("|").split("|")] for r in rows]
            head = "".join("<th>" + inline(c) + "</th>" for c in cells[0])
            body = "".join("<tr>" + "".join("<td>" + inline(c) + "</td>" for c in r) + "</tr>" for r in cells[1:])
            out.append(f"<table><thead><tr>{head}</tr></thead><tbody>{body}</tbody></table>")
            table.clear()

    for line in markdown.splitlines():
        if not line.strip():
            flush()
        elif line.startswith("# "):
            flush()
            out.append("<h1>" + inline(line[2:]) + "</h1>")
        elif line.startswith("## "):
            flush()
            out.append("<h2>" + inline(line[3:]) + "</h2>")
        elif line.startswith("- "):
            items.append(line[2:])
        elif line.startswith("|"):
            table.append(line)
        else:
            para.append(line.strip())
    flush()
    return "\n".join(out)


PAGE = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Readlark privacy policy</title>
<style>
  body {{ margin: 0; background: #F3F6F6; color: #0B2125; font: 17px/1.6 system-ui, -apple-system, "Segoe UI", Roboto, sans-serif; }}
  main {{ max-width: 720px; margin: 0 auto; padding: 32px 20px 64px; }}
  h1 {{ color: #0E3B41; font-size: 30px; line-height: 1.2; }}
  h2 {{ color: #0E3B41; font-size: 21px; margin-top: 32px; }}
  a {{ color: #0E5A63; }}
  table {{ border-collapse: collapse; width: 100%; margin: 12px 0; }}
  th, td {{ text-align: left; vertical-align: top; padding: 8px 10px; border-bottom: 1px solid #D5E0E0; }}
  th {{ background: #E4ECEC; }}
  @media (prefers-color-scheme: dark) {{
    body {{ background: #071A1D; color: #EAF6F5; }}
    h1, h2 {{ color: #EAF6F5; }}
    a {{ color: #7FD3CB; }}
    th {{ background: #0F2A2E; }}
    th, td {{ border-color: #1E3D42; }}
  }}
</style>
</head>
<body>
<main>
{body}
</main>
</body>
</html>
"""

TARGET.parent.mkdir(parents=True, exist_ok=True)
TARGET.write_text(PAGE.format(body=convert(SOURCE.read_text(encoding="utf-8"))), encoding="utf-8")
print("wrote", TARGET.relative_to(ROOT))

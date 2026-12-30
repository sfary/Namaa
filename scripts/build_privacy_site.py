#!/usr/bin/env python3
"""Builds the public privacy-policy website from the app's string resources.

The in-app Privacy Policy screen and the web page share one source of text:
app/src/main/res/values/strings_privacy.xml (English) and values-ar/strings_privacy.xml (Arabic).

Usage: python3 scripts/build_privacy_site.py OUTPUT_DIR
Writes OUTPUT_DIR/index.html and OUTPUT_DIR/privacy-policy/index.html. Fails if the two languages
do not have the same sections, so an incomplete translation is never published.
"""
import html
import pathlib
import re
import sys
import xml.etree.ElementTree as ET

ROOT = pathlib.Path(__file__).resolve().parent.parent
RES = ROOT / "app" / "src" / "main" / "res"


def android_unescape(text: str) -> str:
    text = text.strip()
    if len(text) >= 2 and text[0] == '"' and text[-1] == '"':
        text = text[1:-1]
    out, i = [], 0
    while i < len(text):
        c = text[i]
        if c == "\\" and i + 1 < len(text):
            n = text[i + 1]
            out.append({"n": "\n", "t": "\t"}.get(n, n))
            i += 2
        else:
            out.append(c)
            i += 1
    return "".join(out)


def load(path: pathlib.Path) -> dict:
    strings = {}
    for el in ET.parse(path).getroot().iter("string"):
        strings[el.get("name")] = android_unescape("".join(el.itertext()))
    return strings


def sections(strings: dict) -> list:
    numbers = sorted({int(m.group(1)) for k in strings if (m := re.fullmatch(r"privacy_s(\d+)_title", k))})
    return [(strings[f"privacy_s{n}_title"], strings[f"privacy_s{n}_body"]) for n in numbers]


URL = re.compile(r"https://[^\s<]+[^\s<.,)]")


def inline(text: str) -> str:
    escaped = html.escape(text)
    return URL.sub(lambda m: f'<a href="{m.group(0)}">{m.group(0)}</a>', escaped)


def body_html(body: str) -> str:
    parts = []
    for block in body.split("\n\n"):
        lines = [l for l in block.split("\n") if l.strip()]
        items = [l for l in lines if l.startswith("• ")]
        if items and len(items) == len(lines):
            parts.append("<ul>" + "".join(f"<li>{inline(l[2:])}</li>" for l in items) + "</ul>")
        else:
            parts.append("<p>" + "<br>".join(inline(l) for l in lines) + "</p>")
    return "\n".join(parts)


def article(lang: str, s: dict) -> str:
    direction = "rtl" if lang == "ar" else "ltr"
    secs = "\n".join(
        f"<section><h2>{html.escape(t)}</h2>\n{body_html(b)}</section>" for t, b in sections(s)
    )
    return (
        f'<article id="{lang}" lang="{lang}" dir="{direction}">\n'
        f"<h1>{html.escape(s['privacy_policy_title'])}</h1>\n"
        f'<p class="updated">{html.escape(s["privacy_last_updated"])}</p>\n'
        f"<p>{inline(s['privacy_intro'])}</p>\n{secs}\n</article>"
    )


STYLE = """
:root{--navy:#0B1F3A;--blue:#1E6BFF;--grey:#5B6472;--bg:#F7F9FC;--card:#FFFFFF}
@media (prefers-color-scheme:dark){:root{--navy:#E6ECF5;--blue:#7FA8FF;--grey:#A9B2C0;--bg:#0E1420;--card:#161E2D}}
*{box-sizing:border-box}
body{margin:0;background:var(--bg);color:var(--navy);font:16px/1.65 system-ui,-apple-system,"Segoe UI",Roboto,"Noto Sans Arabic",Tahoma,sans-serif}
header{padding:28px 20px 8px;text-align:center}
header .brand{font-size:26px;font-weight:700;letter-spacing:.5px}
header .sub{color:var(--grey)}
nav{text-align:center;margin:8px 0 0}
nav a{display:inline-block;margin:4px 6px;padding:6px 14px;border:1px solid var(--blue);border-radius:999px;color:var(--blue);text-decoration:none}
main{max-width:820px;margin:0 auto;padding:12px 16px 40px}
article{background:var(--card);border-radius:14px;padding:22px 24px;margin:18px 0;box-shadow:0 1px 3px rgba(0,0,0,.08)}
h1{margin:0 0 4px;font-size:26px}
h2{margin:26px 0 6px;font-size:19px;color:var(--blue)}
.updated{color:var(--grey);margin-top:0}
a{color:var(--blue);overflow-wrap:anywhere}
ul{padding-inline-start:22px}
footer{text-align:center;color:var(--grey);font-size:14px;padding:0 16px 32px}
"""


def page(en: dict, ar: dict) -> str:
    return f"""<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Tadbeer Life | تدبير حياتي – {html.escape(en['privacy_policy_title'])} | {html.escape(ar['privacy_policy_title'])}</title>
<meta name="description" content="Privacy Policy of the Tadbeer Life | تدبير حياتي – Personal Life Center Android app by Mohammed Ali Hamad.">
<style>{STYLE}</style>
</head>
<body>
<header>
<div class="brand">Tadbeer Life | تدبير حياتي</div>
<div class="sub">Personal Life Center · مركز الحياة الشخصية</div>
<nav><a href="#en">English</a><a href="#ar" lang="ar">العربية</a></nav>
</header>
<main>
{article("en", en)}
{article("ar", ar)}
</main>
<footer>© 2026 Mohammed Ali Hamad</footer>
</body>
</html>
"""


INDEX = """<!DOCTYPE html>
<html lang="en">
<head>
<meta charset="utf-8">
<meta name="viewport" content="width=device-width, initial-scale=1">
<title>Tadbeer Life | تدبير حياتي</title>
<meta http-equiv="refresh" content="0; url=privacy-policy/">
<link rel="canonical" href="privacy-policy/">
</head>
<body><p><a href="privacy-policy/">Tadbeer Life privacy policy · سياسة خصوصية تدبير حياتي</a></p></body>
</html>
"""


def main() -> int:
    if len(sys.argv) != 2:
        print(__doc__)
        return 2
    en = load(RES / "values" / "strings_privacy.xml")
    ar = load(RES / "values-ar" / "strings_privacy.xml")
    en_n, ar_n = len(sections(en)), len(sections(ar))
    missing = [k for k in en if k.startswith("privacy_") and k not in ar]
    if en_n == 0 or en_n != ar_n or missing:
        print(f"Policy text incomplete: English sections={en_n}, Arabic sections={ar_n}, missing in Arabic={missing}")
        return 1
    out = pathlib.Path(sys.argv[1])
    (out / "privacy-policy").mkdir(parents=True, exist_ok=True)
    (out / "privacy-policy" / "index.html").write_text(page(en, ar), encoding="utf-8")
    (out / "index.html").write_text(INDEX, encoding="utf-8")
    (out / ".nojekyll").write_text("", encoding="utf-8")
    print(f"Privacy policy site written to {out} ({en_n} sections in English and Arabic)")
    return 0


if __name__ == "__main__":
    sys.exit(main())

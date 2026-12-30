#!/usr/bin/env python3
"""Exports the adhkar texts from AdhkarContent.kt to a review document (Markdown), so the exact
texts the app shows can be checked against a printed source.

Usage: python3 scripts/export_adhkar.py docs/adhkar/ADHKAR-TEXTS.md
"""
import pathlib, re, sys

SRC = pathlib.Path(__file__).resolve().parent.parent / "app/src/main/java/com/sfary/namaa/adhkar/AdhkarContent.kt"
code = SRC.read_text(encoding="utf-8")
names = {}

def literal(s):
    return s.encode("utf-8").decode("unicode_escape").encode("latin-1").decode("utf-8") if "\\" in s else s

def evaluate(expr):
    out = []
    for tok in re.findall(r'"((?:[^"\\]|\\.)*)"|\$\{?([A-Za-z_][A-Za-z0-9_]*)\}?|([A-Za-z_][A-Za-z0-9_]*)', expr):
        lit, tmpl, ident = tok
        if lit or (tok == ("", "", "")):
            # string literal, possibly containing $NAME templates
            s = re.sub(r"\$([A-Z_][A-Z0-9_]*)", lambda m: names[m.group(1)], literal(lit))
            out.append(s)
        elif ident:
            out.append(names[ident])
    return "".join(out)

for m in re.finditer(r"private (?:const )?val ([A-Za-z_][A-Za-z0-9_]*) = (.*?)(?=\n\s*private |\n\s*val |\n\s*fun |\n\})", code, re.S):
    try:
        names[m.group(1)] = evaluate(m.group(2))
    except KeyError:
        pass  # not a text constant (e.g. a lookup map)

def items(block_name):
    block = re.search(rf"val {block_name}: List<AdhkarItem> = listOf\((.*?)\n    \)", code, re.S).group(1)
    for m in re.finditer(r'AdhkarItem\("([a-z0-9_]+)",\s*(.*?),\s*(\d+)(?:,\s*"([^"]*)")?\),\n', block + "\n", re.S):
        yield m.group(1), evaluate(m.group(2)), int(m.group(3)), m.group(4)

def counter():
    block = re.search(r"val counter: List<BuiltInDhikr> = listOf\((.*?)\n    \)", code, re.S).group(1)
    for m in re.finditer(r'BuiltInDhikr\(\s*"([a-z_]+)",\s*(.*?)\s*,?\s*\)', block, re.S):
        yield m.group(1), evaluate(m.group(2))

lines = ['<div dir="rtl">', "", "# نصوص الأذكار في تطبيق تدبير حياتي (للمراجعة)", "",
         "هذا الملف مُستخرَج آلياً من شيفرة التطبيق (`AdhkarContent.kt`)، فهو مطابق حرفياً لما يعرضه التطبيق.",
         "المصدر: حصن المسلم. كُتبت النصوص دون تشكيل عمداً. يُرجى مراجعتها مع مصدر مطبوع موثوق قبل النشر.", ""]
for title, block in (("أذكار الصباح", "morning"), ("أذكار المساء", "evening")):
    lst = list(items(block))
    lines += [f"## {title} ({len(lst)} ذكراً)", ""]
    for i, (key, text, rep, note) in enumerate(lst, 1):
        lines += [f"**{i}. التكرار: {rep}**" + (f" — {note}" if note else ""), "", text.replace("\n", "  \n"), ""]
c = list(counter())
lines += [f"## أذكار العدّاد ({len(c)} ذكراً، ويمكن للمستخدم إضافة ذكر خاص)", ""]
for i, (key, text) in enumerate(c, 1):
    lines += [f"{i}. {text}", ""]
lines += ["</div>", ""]
pathlib.Path(sys.argv[1]).write_text("\n".join(lines), encoding="utf-8")
print(f"Wrote {sys.argv[1]}: morning {len(list(items('morning')))}, evening {len(list(items('evening')))}, counter {len(c)}")

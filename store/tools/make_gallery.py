#!/usr/bin/env python3
"""Builds the review gallery page (index.html + small JPEG previews) for the marketing images.

Usage: python3 make_gallery.py ASSETS_DIR GALLERY_DIR POST_MD
"""
import html, pathlib, re, subprocess, sys

ASSETS = pathlib.Path(sys.argv[1]).resolve()
GAL = pathlib.Path(sys.argv[2]).resolve()
POST = pathlib.Path(sys.argv[3]).read_text(encoding="utf-8")
GAL.mkdir(parents=True, exist_ok=True)

sections = [
    ("أيقونة المتجر وصورة الغلاف", "Google Play: أيقونة 512×512، وصورة غلاف 1024×500 بالعربية والإنجليزية.",
     ["play/icon-512", "play/ar/feature-graphic", "play/en/feature-graphic"]),
    ("صور الشاشة لصفحة المتجر (العربية)", "8 صور بمقاس 1080×1920 من التطبيق الحقيقي، للنسخة العربية من صفحة المتجر.",
     [f"play/ar/screenshot-{i:02d}" for i in range(1, 9)]),
    ("صور الشاشة لصفحة المتجر (الإنجليزية)", "8 صور بمقاس 1080×1920 للنسخة الإنجليزية من صفحة المتجر.",
     [f"play/en/screenshot-{i:02d}" for i in range(1, 9)]),
    ("إعلانات فيسبوك", "مربع 1080×1080 للمنشورات، وعريض 1200×628 للروابط والغلاف.",
     ["facebook/ar/fb-square-main", "facebook/ar/fb-square-adhkar", "facebook/ar/fb-square-medications", "facebook/ar/fb-square-privacy",
      "facebook/ar/fb-landscape", "facebook/en/fb-square-main", "facebook/en/fb-landscape"]),
    ("حالة واتساب", "صور عمودية 1080×1920 لحالة واتساب (وتصلح لقصص فيسبوك وإنستغرام).",
     ["whatsapp/ar/wa-status-main", "whatsapp/ar/wa-status-features", "whatsapp/en/wa-status-main"]),
]

previews = []
for _, _, names in sections:
    for n in names:
        previews.append((ASSETS / f"{n}.png", GAL / "img" / f"{n.replace('/', '_')}.jpg"))
# One browser run converts every PNG into a light JPEG preview (max 640 px wide).
script = GAL / "convert.js"
script.write_text("""
const { chromium } = require('playwright'); const fs = require('fs');
const pairs = JSON.parse(process.argv[2]);
(async () => {
  const b = await chromium.launch(); const p = await b.newPage();
  for (const [src, dst] of pairs) {
    const buf = fs.readFileSync(src); const w = buf.readUInt32BE(16), h = buf.readUInt32BE(20);
    const scale = Math.min(1, 640 / w); const W = Math.round(w * scale), H = Math.round(h * scale);
    await p.setViewportSize({ width: W, height: H });
    await p.setContent(`<body style="margin:0"><img style="width:${W}px;height:${H}px;display:block" src="data:image/png;base64,${buf.toString('base64')}"></body>`);
    await p.waitForTimeout(50);
    fs.mkdirSync(require('path').dirname(dst), { recursive: true });
    await p.screenshot({ path: dst, type: 'jpeg', quality: 82 });
  }
  await b.close();
})();
""")
import json
subprocess.run(["node", str(script), json.dumps([[str(a), str(b)] for a, b in previews])], check=True)
script.unlink()

post_ar = re.search(r"## المنشور الرئيسي \(فيسبوك\)\n\n(.*?)\n---", POST, re.S).group(1).strip()
post_short = re.search(r"## نسخة قصيرة \(واتساب / الحالة\)\n\n(.*?)\n---", POST, re.S).group(1).strip()
post_en = re.search(r"## English version\n\n(.*?)\n---", POST, re.S).group(1).strip()
clean = lambda s: s.replace("**", "")

cards = []
for title, note, names in sections:
    figs = "".join(
        f'<figure><img loading="lazy" src="img/{n.replace("/", "_")}.jpg" alt="{html.escape(n)}"><figcaption>{html.escape(n.split("/")[-1])}</figcaption></figure>'
        for n in names)
    cards.append(f'<section class="band"><div class="wrap"><h2>{title}</h2><p class="note">{note}</p><div class="grid">{figs}</div></div></section>')

posts = "".join(
    f'<div class="post"><div class="row"><h3>{t}</h3><button type="button" data-copy="p{i}">نسخ</button></div><pre id="p{i}" dir="{d}">{html.escape(clean(txt))}</pre></div>'
    for i, (t, txt, d) in enumerate([("المنشور الرئيسي (فيسبوك)", post_ar, "rtl"), ("نسخة قصيرة (واتساب)", post_short, "rtl"), ("English version", post_en, "ltr")]))

page = f"""<!DOCTYPE html>
<html lang="ar" dir="rtl"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width, initial-scale=1">
<title>صور تدبير حياتي</title>
<meta name="claude:search" content="معرض لمراجعة صور متجر Google Play وإعلانات فيسبوك وحالة واتساب لتطبيق Android لإدارة الحياة الشخصية، مبنية من لقطات شاشة حقيقية للتطبيق بالعربية والإنجليزية. يتضمن نص منشور فيسبوك ونسخة قصيرة لواتساب مع زر نسخ. تصميم كحلي وأزرق من اليمين لليسار.">
<link href="https://fonts.googleapis.com/css2?family=IBM+Plex+Sans+Arabic:wght@400;500;700&family=Readex+Pro:wght@700&display=swap" rel="stylesheet">
<style>
:root{{color-scheme:light dark;--bg:light-dark(#f4f7fc,#0a1324);--ink:light-dark(#0b1f3a,#e6ecf5);--soft:light-dark(#4a5568,#a9b4c6);--card:light-dark(#fff,#111d33);--line:light-dark(#d9e2f0,#22324f);--blue:#1e6bff}}
:root[data-theme=light]{{color-scheme:light}}:root[data-theme=dark]{{color-scheme:dark}}
*{{box-sizing:border-box;min-width:0}}
body{{margin:0;background:var(--bg);color:var(--ink);font:16px/1.65 "IBM Plex Sans Arabic",Tahoma,sans-serif;overflow-x:clip}}
h1,h2{{font-family:"Readex Pro","IBM Plex Sans Arabic",sans-serif;line-height:1.15;margin:0}}
h1{{font-size:clamp(30px,5vw,46px)}}h2{{font-size:clamp(22px,3vw,30px)}}h3{{margin:0;font-size:18px}}
.band{{padding-block:clamp(22px,3.5vw,44px);padding-inline:max(5vw,16px)}}.wrap{{max-width:1240px;margin-inline:auto}}
.hero{{background:#0b1f3a;color:#fff}}.hero p{{color:#c9d6ea;max-width:70ch}}
.hero-imgs{{display:flex;gap:16px;margin-top:22px;overflow-x:auto;padding-bottom:6px}}.hero-imgs img{{height:min(46vh,420px);border-radius:14px;flex:none}}
.note{{color:var(--soft);margin:.4em 0 1em}}
.grid{{display:grid;grid-template-columns:repeat(auto-fill,minmax(200px,1fr));gap:14px}}
figure{{margin:0;background:var(--card);border:1px solid var(--line);border-radius:14px;padding:8px}}
figure img{{width:100%;display:block;border-radius:8px}}figcaption{{font-size:13px;color:var(--soft);padding-top:6px;direction:ltr;text-align:left}}
.post{{background:var(--card);border:1px solid var(--line);border-radius:16px;padding:16px;margin-bottom:14px}}
.row{{display:flex;justify-content:space-between;align-items:center;gap:12px}}
pre{{white-space:pre-wrap;font:16px/1.8 inherit;font-family:inherit;margin:10px 0 0}}
button{{font:700 15px inherit;font-family:inherit;min-height:44px;padding:0 20px;border-radius:12px;border:0;background:var(--blue);color:#fff;cursor:pointer}}
:focus-visible{{outline:3px solid #8db3ff;outline-offset:2px}}
</style></head><body>
<header class="band hero"><div class="wrap">
<h1>صور المتجر والإعلانات جاهزة</h1>
<p>كل الصور مبنية من لقطات شاشة حقيقية للتطبيق على محاكي أندرويد، ببيانات تجريبية واضحة. الملفات بالمقاسات الكاملة في ملف ZIP المرسل في المحادثة.</p>
<div class="hero-imgs"><img src="img/play_ar_screenshot-01.jpg" alt=""><img src="img/facebook_ar_fb-square-main.jpg" alt=""><img src="img/play_ar_screenshot-02.jpg" alt=""><img src="img/whatsapp_ar_wa-status-main.jpg" alt=""></div>
</div></header>
{''.join(cards)}
<section class="band"><div class="wrap"><h2>نص المنشور</h2><p class="note">لا يوجد رابط تحميل بعد، فالمنشور يقول «قريباً على Google Play». عند النشر ضع رابط صفحة التطبيق مكانه.</p>{posts}</div></section>
<script>{{document.querySelectorAll('button[data-copy]').forEach(b=>b.addEventListener('click',async()=>{{try{{await navigator.clipboard.writeText(document.getElementById(b.dataset.copy).textContent);b.textContent='تم النسخ'}}catch(e){{b.textContent='انسخ يدوياً'}}}}))}}</script>
</body></html>"""
(GAL / "index.html").write_text(page, encoding="utf-8")
print("gallery:", len(previews), "previews")

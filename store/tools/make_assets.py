#!/usr/bin/env python3
"""Builds the Google Play and social media images for Tadbeer Life from real app screenshots.

Usage: python3 make_assets.py SCREENSHOTS_DIR OUT_DIR
SCREENSHOTS_DIR contains ar/ and en/ with 01-home.png … 08-household.png (1080×2400, from CI).
Every image is an HTML page rendered by Playwright at its exact pixel size.
"""
import json, pathlib, subprocess, sys

SHOTS = pathlib.Path(sys.argv[1]).resolve()
OUT = pathlib.Path(sys.argv[2]).resolve()
HERE = pathlib.Path(__file__).resolve().parent
FONTS = (HERE.parent / "fonts" / "local.css").resolve()
HELM = (HERE / "helm.svg").read_text()

NAVY, BLUE, SKY = "#0B1F3A", "#1E6BFF", "#8DB3FF"

TEXT = {
    "ar": {
        "name": "تدبير حياتي", "tag": "نظّم حياتك. أدِر مستقبلك.", "dir": "rtl", "lang": "ar",
        "soon": "قريباً على Google Play",
        "features": ["المالية", "المهام", "الأذكار", "الأدوية", "الاشتراكات", "العائلة", "المنزل"],
        "privacy": "يعمل دون إنترنت · بياناتك على جهازك فقط",
        "shots": [
            ("حياتك كلها في شاشة واحدة", "المال والمهام والأذكار والأدوية والعائلة"),
            ("عدّاد أذكار بلمسة", "اضغط في أي مكان، ووِردك 10 أو 100 أو 1000"),
            ("أذكار الصباح والمساء", "من حصن المسلم، مع عدّاد لكل ذكر"),
            ("أموالك بوضوح", "حسابات وميزانيات وتقارير بكل العملات"),
            ("لا تنسَ دواءك", "تذكير بكل جرعة، وتنبيه قبل نفاد المخزون"),
            ("اشتراكاتك تحت السيطرة", "تذكير قبل كل تجديد، وتكلفتها شهرياً وسنوياً"),
            ("مناسبات العائلة في موعدها", "أعياد الميلاد والذكريات وأفكار الهدايا"),
            ("المنزل والتسوّق", "قوائم تسوّق، ومهام منزلية بالتناوب"),
        ],
    },
    "en": {
        "name": "Tadbeer Life", "tag": "Organize your life. Manage your future.", "dir": "ltr", "lang": "en",
        "soon": "Coming soon to Google Play",
        "features": ["Money", "Tasks", "Adhkar", "Medicines", "Subscriptions", "Family", "Home"],
        "privacy": "Works offline · your data stays on your phone",
        "shots": [
            ("Your whole life on one screen", "Money, tasks, adhkar, medicines and family"),
            ("A dhikr counter at a tap", "Tap anywhere; set your wird to 10, 100 or 1000"),
            ("Morning & evening adhkar", "From Hisn al-Muslim, with a counter for each"),
            ("Your money, clearly", "Accounts, budgets and reports in any currency"),
            ("Never miss a dose", "A reminder for every dose, an alert before it runs out"),
            ("Subscriptions under control", "A reminder before each renewal, monthly and yearly cost"),
            ("Family occasions on time", "Birthdays, anniversaries and gift ideas"),
            ("Home & shopping", "Shopping lists and chores shared in turns"),
        ],
    },
}
NAMES = ["01-home", "02-dhikr-counter", "03-morning-adhkar", "04-finance", "05-medications", "06-subscriptions", "07-family", "08-household"]

BASE_CSS = f"""
@import url('file://{FONTS}');
*{{box-sizing:border-box;margin:0;padding:0}}
html,body{{width:100%;height:100%}}
body{{font-family:'IBM Plex Sans Arabic','Readex Pro',sans-serif;color:#fff;overflow:hidden;
  background:radial-gradient(circle at 80% 8%, #1b3d73 0, rgba(27,61,115,0) 45%), radial-gradient(circle at 10% 95%, #12305e 0, rgba(18,48,94,0) 40%), {NAVY}}}
h1,h2,.name{{font-family:'Readex Pro','IBM Plex Sans Arabic',sans-serif;font-weight:700;line-height:1.15}}
.phone{{background:#04070d;border-radius:7.2%/3.3%;padding:2.2%;box-shadow:0 40px 80px rgba(0,0,0,.45), 0 0 0 2px #1d2b44 inset}}
.phone img{{display:block;width:100%;border-radius:5.8%/2.65%}}
.icon{{display:block}}
.icon svg{{width:100%;height:100%;display:block}}
.chips{{display:flex;flex-wrap:wrap;gap:12px}}
.chip{{border:2px solid rgba(141,179,255,.5);border-radius:999px;padding:8px 22px;font-weight:500;color:#dce6ff}}
.soon{{font-weight:700;color:{SKY}}}
"""

def phone(src, width):
    return f'<div class="phone" style="width:{width}px"><img src="file://{src}"></div>'

def icon(size, radius="22%"):
    return f'<div class="icon" style="width:{size}px;height:{size}px;border-radius:{radius};overflow:hidden">{HELM}</div>'

def page(t, w, h, body, extra=""):
    return f'<!DOCTYPE html><html lang="{t["lang"]}" dir="{t["dir"]}"><head><meta charset="utf-8"><style>{BASE_CSS}{extra}</style></head><body style="width:{w}px;height:{h}px">{body}</body></html>'

jobs = []  # (html, out_path, w, h)

def add(name, html, w, h):
    p = OUT / "html" / (name + ".html")
    p.parent.mkdir(parents=True, exist_ok=True)
    p.write_text(html, encoding="utf-8")
    jobs.append({"html": str(p), "png": str(OUT / (name + ".png")), "w": w, "h": h})

for code, t in TEXT.items():
    shots = [SHOTS / code / f"{n}.png" for n in NAMES]
    # ---- Google Play phone screenshots 1080×1920 ----
    for i, (title, sub) in enumerate(t["shots"]):
        extra_line = f'<p style="margin-top:22px;font-size:30px;color:{SKY};font-weight:500">{t["privacy"]}</p>' if i == 0 else ""
        body = f"""
<div style="position:absolute;inset:0;padding:110px 80px 0;text-align:center">
  <h1 style="font-size:{82 if code == 'ar' else 74}px">{title}</h1>
  <p style="margin-top:26px;font-size:38px;color:#c9d6ea;line-height:1.45">{sub}</p>{extra_line}
</div>
<div style="position:absolute;left:50%;transform:translateX(-50%);top:{560 if i == 0 else 520}px">{phone(shots[i], 760)}</div>"""
        add(f"play/{code}/screenshot-{i + 1:02d}", page(t, 1080, 1920, body), 1080, 1920)

    # ---- Feature graphic 1024×500 ----
    side = "right" if code == "ar" else "left"
    other = "left" if code == "ar" else "right"
    body = f"""
<div style="position:absolute;{side}:70px;top:0;bottom:0;width:560px;display:flex;flex-direction:column;justify-content:center;gap:18px">
  <div style="display:flex;align-items:center;gap:22px">{icon(104)}<div class="name" style="font-size:{58 if code == 'ar' else 52}px">{t['name']}</div></div>
  <div style="font-size:30px;color:#dce6ff;font-weight:500">{t['tag']}</div>
  <div class="chips" style="gap:8px;margin-top:6px">{''.join(f'<span class="chip" style="font-size:19px;padding:5px 14px">{x}</span>' for x in t['features'])}</div>
</div>
<div style="position:absolute;{other}:70px;top:46px;transform:rotate({-6 if code == 'en' else 6}deg)">{phone(shots[0], 250)}</div>"""
    add(f"play/{code}/feature-graphic", page(t, 1024, 500, body), 1024, 500)

    # ---- Facebook square 1080×1080: main ----
    body = f"""
<div style="position:absolute;inset:0;padding:70px 70px 0">
  <div style="display:flex;align-items:center;gap:22px">{icon(96)}<div class="name" style="font-size:52px">{t['name']}</div></div>
  <h1 style="margin-top:34px;font-size:{66 if code == 'ar' else 54}px;max-width:560px">{t['tag']}</h1>
  <div class="chips" style="margin-top:30px;max-width:540px">{''.join(f'<span class="chip" style="font-size:24px">{x}</span>' for x in t['features'])}</div>
  <p class="soon" style="position:absolute;bottom:64px;font-size:32px">{t['soon']}</p>
</div>
<div style="position:absolute;{other}:60px;top:120px;transform:rotate({-5 if code == 'en' else 5}deg)">{phone(shots[0], 360)}</div>"""
    add(f"facebook/{code}/fb-square-main", page(t, 1080, 1080, body), 1080, 1080)

    # ---- Facebook landscape 1200×628 (link / cover) ----
    body = f"""
<div style="position:absolute;{side}:70px;top:0;bottom:0;width:640px;display:flex;flex-direction:column;justify-content:center;gap:20px">
  <div style="display:flex;align-items:center;gap:22px">{icon(92)}<div class="name" style="font-size:52px">{t['name']}</div></div>
  <h2 style="font-size:{44 if code == 'ar' else 40}px">{t['tag']}</h2>
  <div style="font-size:26px;color:#c9d6ea">{t['privacy']}</div>
  <p class="soon" style="font-size:26px">{t['soon']}</p>
</div>
<div style="position:absolute;{other}:90px;top:60px;display:flex;gap:26px;align-items:flex-start">{phone(shots[1], 230)}<div style="margin-top:60px">{phone(shots[0], 230)}</div></div>"""
    add(f"facebook/{code}/fb-landscape", page(t, 1200, 628, body), 1200, 628)

    # ---- WhatsApp status 1080×1920: main ----
    body = f"""
<div style="position:absolute;inset:0;padding:150px 80px 0;text-align:center">
  <div style="display:flex;justify-content:center">{icon(150)}</div>
  <div class="name" style="margin-top:30px;font-size:84px">{t['name']}</div>
  <h1 style="margin-top:22px;font-size:{58 if code == 'ar' else 52}px;color:#dce6ff;font-weight:500">{t['tag']}</h1>
  <div class="chips" style="justify-content:center;margin-top:40px">{''.join(f'<span class="chip" style="font-size:30px">{x}</span>' for x in t['features'])}</div>
</div>
<div style="position:absolute;left:50%;transform:translateX(-50%);top:930px">{phone(shots[0], 600)}</div>
<div style="position:absolute;bottom:0;left:0;right:0;height:230px;background:linear-gradient(transparent, {NAVY} 55%)"></div>
<p class="soon" style="position:absolute;bottom:90px;width:100%;text-align:center;font-size:44px">{t['soon']}</p>"""
    add(f"whatsapp/{code}/wa-status-main", page(t, 1080, 1920, body), 1080, 1920)

# ---- Arabic-only feature ads ----
t = TEXT["ar"]
shots = [SHOTS / "ar" / f"{n}.png" for n in NAMES]
feature_ads = [
    ("fb-square-adhkar", "وِردك اليومي معك دائماً", ["أذكار الصباح والمساء", "عدّاد بلمسة في أي مكان", "أهداف يومية وشهرية وسنوية"], 1),
    ("fb-square-medications", "لا تنسَ دواءك بعد اليوم", ["تذكير في موعد كل جرعة", "زر «أخذتُ الجرعة» من الإشعار", "تنبيه قبل نفاد الدواء"], 4),
    ("fb-square-privacy", "خصوصيتك أولاً", ["يعمل دون إنترنت", "بدون حساب وبدون إعلانات", "بياناتك مشفّرة على جهازك"], 0),
]
for name, title, points, idx in feature_ads:
    body = f"""
<div style="position:absolute;right:70px;top:0;bottom:0;width:560px;display:flex;flex-direction:column;justify-content:center;gap:26px">
  <div style="display:flex;align-items:center;gap:18px">{icon(72)}<div class="name" style="font-size:38px">{t['name']}</div></div>
  <h1 style="font-size:64px">{title}</h1>
  <ul style="list-style:none;display:flex;flex-direction:column;gap:18px">{''.join(f'<li style="font-size:32px;display:flex;gap:16px;align-items:center"><span style="width:16px;height:16px;border-radius:50%;background:{BLUE};flex:none"></span>{p}</li>' for p in points)}</ul>
  <p class="soon" style="font-size:30px;margin-top:10px">{t['soon']}</p>
</div>
<div style="position:absolute;left:70px;top:90px">{phone(shots[idx], 380)}</div>"""
    add(f"facebook/ar/{name}", page(t, 1080, 1080, body), 1080, 1080)

# WhatsApp status: three phones collage
body = f"""
<div style="position:absolute;inset:0;padding:140px 70px 0;text-align:center">
  <h1 style="font-size:80px">كل شؤونك في تطبيق واحد</h1>
  <p style="margin-top:26px;font-size:40px;color:#c9d6ea">المال · الأذكار · الأدوية · العائلة · المنزل</p>
</div>
<div style="position:absolute;top:560px;left:0;right:0;display:flex;justify-content:center;gap:28px;align-items:flex-start">
  <div style="margin-top:120px">{phone(shots[4], 300)}</div>{phone(shots[1], 330)}<div style="margin-top:120px">{phone(shots[6], 300)}</div>
</div>
<div style="position:absolute;bottom:0;left:0;right:0;height:300px;background:linear-gradient(transparent, {NAVY} 50%)"></div>
<div style="position:absolute;bottom:110px;width:100%;text-align:center">
  <div class="name" style="font-size:60px">{t['name']}</div>
  <p class="soon" style="margin-top:14px;font-size:40px">{t['soon']}</p>
</div>"""
add("whatsapp/ar/wa-status-features", page(t, 1080, 1920, body), 1080, 1920)

# ---- Play icon 512×512 (full square; Play applies the rounded mask) ----
add("play/icon-512", page(TEXT["en"], 512, 512, f'<div style="width:512px;height:512px">{HELM}</div>'), 512, 512)

(OUT / "jobs.json").write_text(json.dumps(jobs))
subprocess.run(["node", str(HERE / "render.js"), str(OUT / "jobs.json")], check=True)
print(f"{len(jobs)} images in {OUT}")

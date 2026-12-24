#!/usr/bin/env python3
"""Render local editorial manuscripts; no Android tooling, network, or audio."""
import html
import json
import re
from pathlib import Path

SOURCE = Path(__file__).resolve().parent
ROOT = SOURCE.parents[2]
OUTPUT = ROOT / "output" / "content" / "ramayana-pilots"


def main():
    manifest = json.loads((SOURCE / "manifest.json").read_text(encoding="utf-8"))
    report, cards, articles = [], [], []
    assert len(manifest["stories"]) == 3
    assert len({item["id"] for item in manifest["stories"]}) == 3
    for story in manifest["stories"]:
        raw = (SOURCE / story["file"]).read_text(encoding="utf-8")
        heading, body = raw.split("\n", 1)
        assert heading == "# " + story["title"]
        body = body.strip()
        assert body and "\ufffd" not in body
        words = len(re.findall(r"\b[\w]+(?:['’–-][\w]+)*\b", body))
        estimate = [round(words * 60 / 150), round(words * 60 / 120)]
        target = manifest["durationTargetSeconds"]
        # Editorial length check only. Real TTS timing remains unmeasured.
        assert 590 <= words <= 620, (story["id"], words)
        assert estimate[0] >= target["minimum"] - 5
        assert estimate[1] <= target["maximum"] + 10
        report.append({
            "id": story["id"], "title": story["title"], "bodyWordCount": words,
            "planningSecondsAt150To120Wpm": estimate,
            "measuredPhoneDurationSeconds": None,
            "paragraphs": len(body.split("\n\n")),
            "maximumIdenticalParagraphCount": max(body.split("\n\n").count(p) for p in body.split("\n\n")),
        })
        assert report[-1]["maximumIdenticalParagraphCount"] == 1
        esc = html.escape
        key = f"episode-{story['episode']}"
        cards.append(f'''<a class="card" href="#{key}"><span class="episode">Episode {story['episode']:02}</span>
            <strong>{esc(story['title'])}</strong><span>{esc(story['setting'])}</span>
            <span class="read-link">Read story <span aria-hidden="true">↗</span></span></a>''')
        paragraphs = "\n".join(f"<p>{esc(p)}</p>" for p in body.split("\n\n"))
        articles.append(f'''<article id="{key}" aria-labelledby="title-{key}">
          <header class="story-header"><span class="episode">Ramayana · Episode {story['episode']:02}</span>
          <h2 id="title-{key}">{esc(story['title'])}</h2>
          <p class="meta">English · Working audience 6–10 · {words} words · Aim: 4–5 minutes</p>
          <p class="timing">Phone narration timing: not measured.</p></header>
          <details class="content-note"><summary>Content note</summary><p>{esc(story['contentNote'])}</p></details>
          <div class="story-body">{paragraphs}</div>
          <details class="editorial"><summary>Source and adaptation notes</summary>
            <p>{esc(manifest['credit'])}</p>
            <p>{esc(story['sourceLocation'])}</p>
            <ul>{''.join('<li>' + esc(note) + '</li>' for note in story['adaptationNotes'])}</ul>
            <p><a href="{esc(manifest['source']['catalogUrl'], quote=True)}">Historical source edition</a></p>
          </details><a class="back" href="#contents">↑ Back to the three stories</a>
        </article>''')
    page = '''<!doctype html>
<html lang="en"><head><meta charset="utf-8"><meta name="viewport" content="width=device-width,initial-scale=1">
<meta name="color-scheme" content="light"><title>BookBunny · Ramayana story pilots</title>
<style>
:root{--paper:#fffaf0;--ink:#263e3a;--teal:#23695d;--line:#d9dfd1;--reader-size:1.16rem}
*{box-sizing:border-box}html{scroll-padding-top:1.5rem}body{margin:0;background:var(--paper);color:var(--ink);font-family:system-ui,sans-serif;line-height:1.6}
a{color:var(--teal);text-underline-offset:.2em}a:focus-visible,button:focus-visible,summary:focus-visible{outline:3px solid #784ca5;outline-offset:4px}
.topbar{border-bottom:1px solid var(--line);padding:1rem max(1.1rem,calc((100vw - 1000px)/2));display:flex;gap:1rem;align-items:center;justify-content:space-between;flex-wrap:wrap}
.brand{font-weight:800;letter-spacing:-.03em;font-size:1.25rem}.badge{font-size:.8rem;background:#efe6f6;padding:.3rem .7rem;border-radius:2rem;color:#5b4374}
.intro,nav,.review-note{max-width:1040px;margin:auto;padding:1.2rem}.intro{padding-top:2.5rem}.intro h1{font-size:clamp(2rem,6vw,3.2rem);line-height:1.12;margin:.4rem 0 1rem;letter-spacing:-.04em}.intro p{max-width:68ch}
.episode{font-size:.78rem;letter-spacing:.09em;text-transform:uppercase;color:var(--teal);font-weight:700}
nav{display:grid;grid-template-columns:repeat(3,minmax(0,1fr));gap:1rem;padding-top:0}
.card{color:inherit;text-decoration:none;border:1px solid var(--line);border-radius:1.2rem;padding:1.35rem;background:#fffdf7;display:flex;flex-direction:column;gap:.7rem;min-width:0}
.card:nth-child(2){background:#f2edf7}.card:nth-child(3){background:#edf4ee}.card strong{font-family:Georgia,serif;font-size:1.5rem;line-height:1.2}.card>span:not(.episode){font-size:.9rem}.read-link{margin-top:auto;color:var(--teal);font-weight:700}
.review-note{font-size:.9rem;padding-top:0}.toolbar{max-width:740px;margin:1rem auto 0;padding:1rem 1.2rem;display:flex;gap:.7rem;align-items:center;flex-wrap:wrap}
button{font:inherit;border:1px solid #91a79a;color:var(--teal);background:transparent;border-radius:.65rem;padding:.4rem .8rem;min-height:44px;cursor:pointer}
article{max-width:740px;margin:0 auto 3rem;padding:2.4rem 1.2rem;border-top:1px solid var(--line);scroll-margin-top:1rem}
.story-header h2{font-family:Georgia,serif;font-size:clamp(2rem,6vw,2.7rem);line-height:1.15;letter-spacing:-.03em;margin:.6rem 0 1rem}.meta,.timing{font-size:.85rem;margin:.3rem 0;color:#52675d}
.content-note,.editorial{font-size:.9rem;margin:1.5rem 0;background:#f0f1e8;border-radius:.8rem;padding:.8rem 1rem}.editorial{background:transparent;border:1px solid var(--line)}summary{cursor:pointer;font-weight:650}
.story-body{font-family:Georgia,"Times New Roman",serif;font-size:var(--reader-size);line-height:1.85;overflow-wrap:break-word}.story-body p{margin:0 0 1.15em}.back{display:inline-block;margin-top:1rem;font-size:.9rem}
footer{max-width:740px;padding:1rem 1.2rem 3rem;margin:auto;font-size:.85rem;color:#52675d}
@media(max-width:700px){nav{grid-template-columns:1fr}.card{padding:1.1rem}.intro{padding-top:1.5rem}.story-body{line-height:1.75}article{padding-top:1.8rem}}
@media print{nav,.toolbar,.topbar,.back{display:none}body{background:white;color:black}article{break-before:page;max-width:none}.story-body{font-size:12pt;line-height:1.5}.editorial,.content-note{background:white}}
</style></head><body>
<div class="topbar"><span class="brand">BookBunny</span><span class="badge">Editorial drafts · 3 pilots</span></div>
<main><section class="intro" id="contents"><span class="episode">Ramayana · Selected stories</span>
<h1>A world to step into.</h1><p>Three story pilots with glimpses of city streets, village paths, forest homes and a garden beside the sea.</p>
<p>English first, for a working audience of ages 6–10. These are drafts for review; the four-to-five-minute target still needs phone narration timing.</p></section>
<nav aria-label="Choose a pilot story">__CARDS__</nav>
<p class="review-note">The dialogue and everyday-life details are imaginative adaptations of the story world, not verified reconstructions of ancient towns or villages. Each story has source and adaptation notes below it.</p>
<div class="toolbar" id="text-controls" hidden><span>Reading size</span><button type="button" id="smaller" aria-label="Decrease reading text size">A−</button><button type="button" id="larger" aria-label="Increase reading text size">A+</button></div>
__ARTICLES__</main><footer>Local reading preview. No audio, model, account or network connection is required. Marathi editions and app publication are pending.</footer>
<script>
let size=1.16;
document.getElementById('text-controls').hidden=false;
function resize(delta){size=Math.min(1.85,Math.max(1,size+delta));document.documentElement.style.setProperty('--reader-size',size+'rem');}
document.getElementById('smaller').addEventListener('click',()=>resize(-0.1));
document.getElementById('larger').addEventListener('click',()=>resize(0.1));
</script></body></html>'''.replace("__CARDS__", "\n".join(cards)).replace("__ARTICLES__", "\n".join(articles))
    assert "__CARDS__" not in page and "__ARTICLES__" not in page
    OUTPUT.mkdir(parents=True, exist_ok=True)
    (OUTPUT / "index.html").write_text(page, encoding="utf-8")
    (OUTPUT / "review-report.json").write_text(json.dumps({
        "batch": manifest["batch"], "status": manifest["status"],
        "timingMethod": manifest["durationMethod"], "stories": report,
    }, indent=2, ensure_ascii=False) + "\n", encoding="utf-8")
    print(json.dumps({"preview": str(OUTPUT / "index.html"), "stories": report}, indent=2))


if __name__ == "__main__":
    main()

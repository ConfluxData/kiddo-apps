# Ramayana: three editorial pilots

Three original English pilot editions for the proposed 30-episode BookBunny series, now included in the [v0.16 APK](../../../docs/ramayana-pilots-apk.md) for ages 6+. Working editorial audience: ages 6–10. Episodes 4, 15 and 24 test a joyful spectacle, sensitive loss and a tense conversation respectively. They are deliberately non-consecutive pilots; the intervening episodes have not been written here. Published wording is immutable: future revisions need new catalog identities.

| Episode | Manuscript | Setting |
|---|---|---|
| 4 | [Sita and the Great Bow](04-sita-and-the-great-bow.en.md) | Mithila's streets, surrounding villages/fields and Janaka's hall |
| 15 | [Jatayu's Courage](15-jatayus-courage.en.md) | Panchavati's forest home, river, canopy and paths |
| 24 | [Sita and the Ring](24-sita-and-the-ring.en.md) | Lanka's Ashoka grove and city sounds beyond its wall |

The user's 2026-12-24 direction adds occasional glimpses of cities, villages and the broader environment. They should be woven into movement, sound, tasks and character attention, rather than separate history lectures. Do not assert that an imaginative detail is a verified archaeological fact. No fixed date, exact urban plan or claim that all communities lived identically is supplied.

The [manifest](manifest.json) records the historical edition, individual canto references, invented framing, abridgments, content notes and pending checks. It retains the original manuscript draft identities and links the three separate published catalog IDs; it is not trusted playback eligibility metadata. No older bundled edition-1 text, saved story, profile, Drive data or audio has been replaced.

## Local reading preview

Run only this lightweight text renderer, with no Android tooling or dependencies:

```sh
python3 content/ramayana/pilots/build_preview.py
```

Open `output/content/ramayana-pilots/index.html` directly in a browser. It contains all three manuscripts, a contents menu, reading-size controls, content notes and source notes. It works as a local file with no server, fetch, audio or external assets. `review-report.json` contains body word counts and explicitly estimated timing.

## Duration and review

Target: 240–300 seconds at 1×. Approximately 600 English words is a planning starting point assuming 120–150 words/minute; word counts cannot validate actual installed voice rate, pauses or name pronunciation. The renderer checks length, UTF-8, unique IDs and repeated whole paragraphs; this is a static editorial check, not a quality/age/TTS test.

Manually compared the pilot's core beats with the cited historical passages; original dialogue, physical staging and everyday-life detail are listed as inventions. Independent literary/language/age review, child-interest feedback, release-territory rights/credits check and physical-phone voice timing remain pending. Jatayu's death requires particular audience review. The ancient marriage arrangement is story context, not an instruction for modern children.

Marathi is not yet written in this English pilot batch. APK integration/build/native checks completed exclusively in [GitHub CI](../../../docs/ramayana-pilots-apk.md); no local Android tooling, provider call, narration recording or paid resource was used. Actual phone narration remains unmeasured. The remaining 27 scripts and full-series bounded look-ahead/cache management are subsequent work; v0.16 improves incremental startup only.

## Applying setting detail across the eventual series

- Ayodhya/Mithila: gates and roads, carts arriving from settlements, courtyards, weaving/pottery, fields and the movement of messages. Avoid precise historical dates, unsupported crop lists or modern vehicles/technology.
- Forest episodes: carrying water, paths and seasonal weather, modest dwellings and the contrast between cultivated clearings and deeper forest. Describe practical life without treating forest residents as lesser people.
- Kishkindha/search: rocky slopes, caves, rain, water and distance as obstacles or orientation; do not use scenery to replace the search narrative.
- Lanka: busy ordinary urban life as well as walls/gardens/the sea. Ravana's wrongdoing does not make every resident evil.
- Return: show remembered places through changed characters and concrete actions. Avoid repeating the same market/flowers/sunset paragraph in every episode.

Recommended setting budget is a few short passages per story, roughly 10–20% of the text, adjusted for narrative purpose. It is editorial guidance, not a rigid quota or an accepted historical claim.

#!/usr/bin/env python3
"""Convert the pinned private Marathi editions to build-only Kotlin and provenance.

No model, network or Android tooling. Never commit the generated manuscripts.
"""
import argparse
import hashlib
import json
import os
import re
from pathlib import Path

ROOT = Path(__file__).resolve().parents[1]
SOURCE_COMMIT = "881d0c7a43e3a0278b8c6bb5c847611208c42288"


def quoted(text):
    return json.dumps(text, ensure_ascii=False).replace("$", "\\$")


def export(source, output, manifest, source_commit):
    assert source_commit == SOURCE_COMMIT, "Use the exact reviewed private source revision"
    assert source.is_dir() and not source.is_symlink(), "Use a regular source directory"
    files = sorted(source.rglob("*.json"))
    assert len(files) == 21, "The reviewed series must contain exactly 21 edition files"
    editions = []
    for path in files:
        assert not path.is_symlink() and path.resolve().is_relative_to(source.resolve())
        assert path.stat().st_size <= 48_000, "Oversized edition"
        item = json.loads(path.read_text(encoding="utf-8"))
        assert set(item) == {"schemaVersion", "editionId", "revision", "title", "body", "language", "ageRange", "lanes", "order", "credit"}
        assert item["schemaVersion"] == 1 and item["revision"] == 1
        assert re.fullmatch(r"[a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12}", item["editionId"])
        assert item["language"] == "mr-IN" and item["ageRange"] == [5, 10] and item["lanes"] == ["ramayana"]
        assert type(item["order"]) is int and 1 <= item["order"] <= 21
        assert isinstance(item["title"], str) and 1 <= len(item["title"]) <= 100
        assert isinstance(item["body"], str) and 100 <= len(item["body"]) <= 32_000
        assert isinstance(item["credit"], str) and "BookBunny" in item["credit"] and len(item["credit"]) <= 2000
        for key in ("title", "body", "credit"):
            assert all(ord(c) >= 32 or c in "\n\t" for c in item[key])
            item[key].encode("utf-8", errors="strict")
        editions.append(item)
    editions.sort(key=lambda item: item["order"])
    assert [item["order"] for item in editions] == list(range(1, 22))
    assert len({item["editionId"] for item in editions}) == 21
    for target in (output, manifest):
        if os.environ.get("GITHUB_ACTIONS") != "true":
            assert not target.resolve().is_relative_to(ROOT), "Private content may be injected into public checkout only inside private CI; use temporary paths locally"
    entries, hashes = [], []
    for item in editions:
        story_id = "publisher-" + item["editionId"] + "-r1"
        digest = hashlib.sha256(item["body"].encode("utf-8")).hexdigest()
        entries.append("        CatalogStory(" + quoted(story_id) + ', "ramayana", 5,\n' +
                       "            " + quoted(item["credit"]) + ", null, null,\n" +
                       "            CatalogEdition(" + quoted(item["title"]) + ", " + quoted(item["body"]) + "))")
        hashes.append("        " + quoted(story_id) + " to " + quoted(digest))
    kotlin = """package com.confluxdata.storyshelf

// Private CI-generated exact editions. Not for public source commits.
object PublisherRamayanaSeries {
    val language: StoryLanguage? = StoryLanguage.MARATHI
    const val sourceCommit: String = """ + quoted(source_commit) + "\n    val stories: List<CatalogStory> = listOf(\n" + ",\n".join(entries) + "\n    )\n    val bodyHashes: Map<String, String> = mapOf(\n" + ",\n".join(hashes) + "\n    )\n}\n"
    output.parent.mkdir(parents=True, exist_ok=True)
    output.write_text(kotlin, encoding="utf-8")
    provenance = {"schema": 1, "sourceCommit": source_commit, "language": "mr-IN", "count": 21,
                  "editionIds": [item["editionId"] for item in editions],
                  "bodySha256": [hashlib.sha256(item["body"].encode("utf-8")).hexdigest() for item in editions]}
    manifest.parent.mkdir(parents=True, exist_ok=True)
    manifest.write_text(json.dumps(provenance, indent=2) + "\n", encoding="utf-8")
    print("Prepared 21 exact Marathi editions and SHA-256 provenance. No source text logged.")


if __name__ == "__main__":
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--source", type=Path, required=True)
    parser.add_argument("--output", type=Path, required=True)
    parser.add_argument("--manifest", type=Path, required=True)
    parser.add_argument("--source-commit", required=True)
    args = parser.parse_args()
    export(args.source, args.output, args.manifest, args.source_commit)

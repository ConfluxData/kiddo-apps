#!/usr/bin/env python3
"""Verify a private release ZIP and prepare bounded APK assets. No extraction or inference."""
import argparse
import hashlib
import json
import os
import zipfile
from pathlib import Path
from catalog_zip import verify

ROOT = Path(__file__).resolve().parents[1]

def import_catalog(source, output):
    manifest = verify(source)
    if os.environ.get('GITHUB_ACTIONS') != 'true':
        assert not output.resolve().is_relative_to(ROOT), 'Private assets may enter the public checkout only on private CI'
    with zipfile.ZipFile(source) as archive:
        catalog = json.loads(archive.read('catalog.json'))
        documents = [json.loads(archive.read(x['path'])) for x in manifest['files'] if x['path'].startswith('editions/')]
        bundle = {'schemaVersion': 1, 'catalogVersion': manifest['version'],
                  'sourceCommit': manifest['sourceCommit'], 'builderCommit': manifest['builderCommit'],
                  'zipSha256': hashlib.sha256(source.read_bytes()).hexdigest(),
                  'lanes': catalog['lanes'], 'editions': documents,
                  'current': [f"{x['editionId']}:r{x['revision']}" for x in catalog['editions']]}
    raw = json.dumps(bundle, ensure_ascii=False, separators=(',', ':')).encode('utf-8')
    assert len(raw) <= 20 * 1024 * 1024
    output.mkdir(parents=True, exist_ok=True)
    (output / 'catalog.json').write_bytes(raw)
    # Safe provenance for CI; never logs story text.
    info = {'version': manifest['version'], 'source': manifest['sourceCommit'],
            'zipSha256': bundle['zipSha256'], 'revisions': len(documents), 'current': len(bundle['current'])}
    print(json.dumps(info))
    return bundle

if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--zip', required=True, type=Path)
    parser.add_argument('--output', required=True, type=Path)
    args = parser.parse_args()
    import_catalog(args.zip, args.output)

#!/usr/bin/env python3
"""Deterministic catalog ZIP writer/verifier. Standard library; never extracts files."""
import argparse
import hashlib
import json
import re
import stat
import zipfile
from pathlib import Path

LIMIT = 16 * 1024 * 1024
EDITION = re.compile(r'editions/([a-f0-9]{8}-(?:[a-f0-9]{4}-){3}[a-f0-9]{12})/r([1-9][0-9]{0,3})\.json')
VERSION = re.compile(r'20\d{2}\.(?:0[1-9]|1[0-2])\.[1-9]\d{0,2}')

def digest(data):
    return hashlib.sha256(data).hexdigest()

def pairs(items):
    result = {}
    for key, value in items:
        if key in result:
            raise ValueError('Duplicate JSON key')
        result[key] = value
    return result

def document(data):
    return json.loads(data.decode('utf-8'), object_pairs_hook=pairs,
                      parse_constant=lambda _: (_ for _ in ()).throw(ValueError('Invalid JSON number')))

def verify(path, allow_test=False):
    if not __debug__:
        raise ValueError('Run verification without Python optimization flags')
    if Path(path).stat().st_size > LIMIT + 1024 * 1024:
        raise ValueError('Oversized ZIP')
    with zipfile.ZipFile(path) as archive:
        entries = archive.infolist()
        assert 3 <= len(entries) <= 1002, 'Invalid file count'
        assert len({x.filename for x in entries}) == len(entries), 'Duplicate ZIP entry'
        assert sum(x.file_size for x in entries) <= LIMIT + 1024 * 1024, 'Oversized catalog'
        for entry in entries:
            assert entry.filename in ('manifest.json', 'catalog.json') or EDITION.fullmatch(entry.filename), 'Unsafe ZIP path'
            assert not entry.is_dir() and not entry.flag_bits & 1, 'Unsupported ZIP entry'
            assert stat.S_IFMT(entry.external_attr >> 16) in (0, stat.S_IFREG), 'Links are not allowed'
            assert entry.file_size <= (1024 * 1024 if entry.filename in ('manifest.json', 'catalog.json') else 48000), 'Oversized file'
        assert archive.testzip() is None, 'Corrupt ZIP'
        manifest = document(archive.read('manifest.json'))
        assert set(manifest) == {'schemaVersion', 'purpose', 'channel', 'version', 'sourceCommit', 'builderCommit', 'reviewBaseline', 'reviewEvidence', 'editionCount', 'activeEditionCount', 'files'}, 'Unsupported manifest'
        assert manifest['schemaVersion'] == 1 and manifest['purpose'] == 'bookbunny-catalog-v1'
        assert manifest['channel'] == 'production' or allow_test and manifest['channel'] == 'test', 'Test catalog is not a production release'
        assert VERSION.fullmatch(manifest['version']), 'Invalid version'
        assert all(re.fullmatch('[a-f0-9]{40}', manifest[k]) for k in ('sourceCommit', 'builderCommit', 'reviewBaseline'))
        assert isinstance(manifest['reviewEvidence'], list) and manifest['reviewEvidence'], 'Missing merged-PR evidence'
        for evidence in manifest['reviewEvidence']:
            assert set(evidence) == {'pr', 'head', 'merge', 'approval', 'mergedBy', 'mergedById'} and type(evidence['pr']) is int and evidence['pr'] > 0
            assert all(re.fullmatch('[a-f0-9]{40}', evidence[k]) for k in ('head', 'merge'))
            assert evidence['approval'] == 'merged-pr' and re.fullmatch(r'[\w\[\]-]{1,100}', evidence['mergedBy'])
            assert type(evidence['mergedById']) is int and evidence['mergedById'] > 0
        records = manifest['files']
        assert isinstance(records, list) and len(records) == len(entries) - 1
        assert {x['path'] for x in records} == {x.filename for x in entries} - {'manifest.json'}
        for record in records:
            assert set(record) == {'path', 'bytes', 'sha256'}
            raw = archive.read(record['path'])
            assert len(raw) == record['bytes'] and digest(raw) == record['sha256'], 'File digest mismatch'
        catalog = document(archive.read('catalog.json'))
        assert set(catalog) == {'schemaVersion', 'lanes', 'editions'} and catalog['schemaVersion'] == 1
        lanes = catalog['lanes']
        assert isinstance(lanes, list) and 1 <= len(lanes) <= 100
        lane_ids = {x['id'] for x in lanes}
        assert len(lane_ids) == len(lanes) and all(re.fullmatch('[a-z0-9-]{1,80}', x) for x in lane_ids)
        latest, identities, slots = {}, set(), set()
        count = 0
        for entry in entries:
            match = EDITION.fullmatch(entry.filename)
            if not match:
                continue
            d = document(archive.read(entry.filename));count += 1
            assert set(d) == {'schemaVersion', 'editionId', 'revision', 'title', 'body', 'language', 'ageRange', 'lanes', 'order', 'credit'}
            assert d['schemaVersion'] == 1 and d['editionId'] == match[1] and type(d['revision']) is int and d['revision'] == int(match[2])
            assert d['language'] in ('en-IN', 'hi-IN', 'mr-IN')
            ages = d['ageRange'];assert len(ages) == 2 and all(type(x) is int for x in ages) and 0 <= ages[0] <= ages[1] <= 17
            assert type(d['order']) is int and 1 <= d['order'] <= 1000
            assert isinstance(d['lanes'], list) and 1 <= len(d['lanes']) <= 5 and len(set(d['lanes'])) == len(d['lanes']) and set(d['lanes']) <= lane_ids
            for name, minimum, maximum in [('title', 1, 160), ('body', 100, 32000), ('credit', 1, 2000)]:
                value = d[name];assert isinstance(value, str) and minimum <= len(value) <= maximum and value.strip()
                value.encode('utf-8');assert all(ord(c) >= 32 or c in '\n\r\t' for c in value)
            identity = (d['editionId'], d['revision']);assert identity not in identities;identities.add(identity)
            old = latest.get(d['editionId']);assert not old or old['language'] == d['language']
            if not old or old['revision'] < d['revision']:
                latest[d['editionId']] = d
        assert count == manifest['editionCount'] and 1 <= count <= 1000
        derived = []
        for d in sorted(latest.values(), key=lambda x: x['editionId']):
            assert all((d['editionId'], r) in identities for r in range(1, d['revision'] + 1)), 'Missing earlier revision'
            for lane in d['lanes']:
                slot = (lane, d['language'], d['order']);assert slot not in slots, 'Duplicate lane slot';slots.add(slot)
            derived.append({**{k: d[k] for k in ('editionId', 'revision', 'title', 'language', 'ageRange', 'lanes', 'order')},
                            'path': f"editions/{d['editionId']}/r{d['revision']}.json", 'bodySha256': digest(d['body'].encode('utf-8'))})
        assert catalog['editions'] == derived and len(derived) == manifest['activeEditionCount'], 'Catalog index mismatch'
        return manifest

def pack(source, output):
    root = Path(source).resolve()
    paths = sorted(root.rglob('*'))
    assert all(not p.is_symlink() and p.resolve().is_relative_to(root) for p in paths), 'Unsafe source path'
    with zipfile.ZipFile(output, 'w', zipfile.ZIP_DEFLATED, compresslevel=9) as archive:
        for path in paths:
            if path.is_file():
                info = zipfile.ZipInfo(path.relative_to(root).as_posix(), (1980, 1, 1, 0, 0, 0))
                info.create_system = 3;info.external_attr = 0o100644 << 16;info.compress_type = zipfile.ZIP_DEFLATED
                archive.writestr(info, path.read_bytes(), compress_type=zipfile.ZIP_DEFLATED, compresslevel=9)

if __name__ == '__main__':
    parser = argparse.ArgumentParser();parser.add_argument('action', choices=['pack', 'verify'])
    parser.add_argument('path');parser.add_argument('--output');parser.add_argument('--allow-test', action='store_true')
    args = parser.parse_args()
    try:
        if args.action == 'pack':
            assert args.output;pack(args.path, args.output);path = args.output
        else:
            path = args.path
        data = verify(path, args.allow_test)
        print(json.dumps({'version': data['version'], 'channel': data['channel'], 'editions': data['editionCount'], 'sha256': digest(Path(path).read_bytes())}))
    except (AssertionError, ValueError, KeyError, TypeError, UnicodeError, OSError, zipfile.BadZipFile) as error:
        parser.exit(1, 'Catalog verification failed: ' + (str(error) or 'invalid metadata') + '\n')

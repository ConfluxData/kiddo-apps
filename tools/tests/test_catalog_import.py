import hashlib
import importlib.util
import json
import os
from pathlib import Path
import sys
import tempfile
import unittest

TOOLS = Path(__file__).resolve().parents[1]
sys.path.insert(0, str(TOOLS))
from catalog_zip import pack
spec = importlib.util.spec_from_file_location('catalog_import', TOOLS / 'import-catalog.py')
module = importlib.util.module_from_spec(spec); spec.loader.exec_module(module)

class CatalogImportTest(unittest.TestCase):
    def fixture(self, root):
        source = root / 'source'; source.mkdir()
        uuid = '00000000-0000-4000-8000-000000000001'
        editions = []
        for revision in [1, 2]:
            d = {'schemaVersion': 1, 'editionId': uuid, 'revision': revision, 'title': f'Lantern {revision}',
                 'body': 'A rabbit carried a lantern into the garden. Together with a kind friend, the rabbit found a comfortable place to read a book. The evening ended with a smile.\r\n\r\n'+str(revision),
                 'language': 'en-IN', 'ageRange': [3, 6], 'lanes': ['animal-tales'], 'order': 1, 'credit': 'BookBunny fictional fixture'}
            name = f'editions/{uuid}/r{revision}.json'; path = source / name; path.parent.mkdir(parents=True, exist_ok=True); path.write_text(json.dumps(d))
            editions.append(d)
        latest = editions[-1]
        catalog = {'schemaVersion': 1, 'lanes': [{'id': 'animal-tales', 'title': 'Animal tales'}], 'editions': [
            {**{k: latest[k] for k in ['editionId', 'revision', 'title', 'language', 'ageRange', 'lanes', 'order']},
             'path': f'editions/{uuid}/r2.json', 'bodySha256': hashlib.sha256(latest['body'].encode()).hexdigest()}]}
        (source / 'catalog.json').write_text(json.dumps(catalog))
        records = [{'path': str(p.relative_to(source)), 'bytes': p.stat().st_size, 'sha256': hashlib.sha256(p.read_bytes()).hexdigest()} for p in sorted(source.rglob('*.json'))]
        manifest = {'schemaVersion': 1, 'purpose': 'bookbunny-catalog-v1', 'channel': 'production', 'version': '2027.01.1',
                    'sourceCommit': 'a'*40, 'builderCommit': 'b'*40, 'reviewBaseline': 'c'*40,
                    'reviewEvidence': [{'pr': 1, 'head': 'd'*40, 'merge': 'a'*40, 'approval': 'merged-pr', 'mergedBy': 'fictional', 'mergedById': 42}],
                    'editionCount': 2, 'activeEditionCount': 1, 'files': records}
        (source / 'manifest.json').write_text(json.dumps(manifest))
        target = root / 'catalog.zip'; pack(source, target)
        return target, editions

    def test_import_keeps_every_revision_and_literal_text(self):
        with tempfile.TemporaryDirectory() as directory:
            root = Path(directory); archive, editions = self.fixture(root)
            bundle = module.import_catalog(archive, root / 'asset')
            self.assertEqual(editions, bundle['editions'])
            self.assertEqual(['00000000-0000-4000-8000-000000000001:r2'], bundle['current'])
            self.assertEqual(bundle, json.loads((root / 'asset/catalog.json').read_text()))

    def test_private_content_cannot_be_written_to_public_checkout_locally(self):
        with tempfile.TemporaryDirectory() as directory:
            archive, _ = self.fixture(Path(directory))
            prior = os.environ.pop('GITHUB_ACTIONS', None)
            try:
                with self.assertRaises(AssertionError): module.import_catalog(archive, module.ROOT / 'output/forbidden-import')
            finally:
                if prior is not None: os.environ['GITHUB_ACTIONS'] = prior

if __name__ == '__main__': unittest.main()

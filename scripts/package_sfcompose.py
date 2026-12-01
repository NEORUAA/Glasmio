#!/usr/bin/env python3
"""Package SFCompose static vector assets for Glasmio's string-based API."""

import argparse
import gzip
import hashlib
import json
import os
from pathlib import Path
import re
import shutil
import tempfile
import zipfile

from generate_sf_symbol_catalog import EXCLUDED_DIRECTORIES, read_entries


INDEX = 'symbols/index.json'
SELECTION = 'symbols/resource-selection.json.sfgz'
SHARD_SIZE = 1024 * 1024
# Same fields excluded by SFCompose's BuildSymbolAssets for non-Animated entries.
ANIMATION_KEYS = frozenset((
    'systemAnchors', 'systemDynamicAnchorSource', 'systemAttachmentSource',
    'clipStrokeKeyframes', 'clipStrokeKeyframeSets', 'data-clipstroke-keyframes',
    '-sfsymbols-clipstroke-attachments',
))
LITERAL = re.compile(r'"([a-z0-9.]+)"')
XML_TEXT = re.compile(r'>\s*([a-z0-9.]+)\s*<')


def source_names(roots, font_catalog):
    def walk(root):
        for directory, children, files in os.walk(root):
            children[:] = [name for name in children if name not in EXCLUDED_DIRECTORIES]
            yield from (Path(directory) / name for name in files)

    names = set()
    for root in roots:
        if not root.exists():
            raise ValueError(f'Source root does not exist: {root}')
        for path in [root] if root.is_file() else walk(root):
            if path.suffix not in ('.kt', '.java', '.xml') or path.resolve() == font_catalog:
                continue
            source = path.read_text(encoding='utf-8')
            names.update(LITERAL.findall(source))
            if path.suffix == '.xml':
                names.update(XML_TEXT.findall(source))
    return names


def resolve_names(canonical, codepoints):
    names = {name: name for name in canonical}
    by_address = {}
    for name in sorted(canonical & codepoints.keys()):
        address = codepoints[name]
        if address in by_address:
            # A shared address only identifies a canonical entry when it is unambiguous.
            by_address[address] = None
        else:
            by_address[address] = name
    for alias, address in codepoints.items():
        if alias not in names and by_address.get(address):
            names[alias] = by_address[address]
    return names


def static_fields(fields):
    for key in ANIMATION_KEYS.intersection(fields):
        del fields[key]
    return fields


def compress(data):
    return gzip.compress(data, compresslevel=6, mtime=0)


def encode(document):
    return compress(json.dumps(document, separators=(',', ':'), ensure_ascii=False).encode('utf-8'))


class AssetShards:
    """Coalesce the small compressed documents without changing their logical paths or bytes."""

    def __init__(self, directory):
        directory.mkdir(parents=True, exist_ok=True)
        self.directory = directory
        self.buffer = bytearray()
        self.number = 0
        self.records = []
        self.payload_bytes = 0

    def flush(self):
        if self.buffer:
            (self.directory / f'{self.number}.sfc').write_bytes(self.buffer)
            self.buffer.clear()
            self.number += 1

    def append(self, path, data):
        if not 0 < len(data) <= SHARD_SIZE:
            raise ValueError(f'SFCompose payload exceeds shard bounds: {path} ({len(data)} bytes)')
        if len(self.buffer) + len(data) > SHARD_SIZE:
            self.flush()
        self.records.append(f'{path}\t{self.number}\t{len(self.buffer)}\t{len(data)}')
        self.buffer.extend(data)
        self.payload_bytes += len(data)

    def finish(self):
        self.flush()
        index = compress(('GSFC1\n' + '\n'.join(self.records)).encode('utf-8'))
        (self.directory / 'index.sfc').write_bytes(index)
        return self.payload_bytes + len(index)


def package(args, directory):
    with zipfile.ZipFile(args.catalog) as archive:
        index = json.loads(gzip.decompress(archive.read('index.json.gz')))
        if index['format'] != 'sfcompose-build-data-v1':
            raise ValueError(f'Unsupported SFCompose catalog format: {index["format"]}')
        # The Maven archive stores one large binary. ZipExtFile.seek on its stored entry
        # repeatedly reads from offset zero. Buffer it once and slice individual documents.
        payloads = archive.read('payloads.bin')

    symbols = index['symbols']
    canonical = set(symbols)
    codepoints = read_entries(args.font_catalog)
    names = resolve_names(canonical, codepoints)
    missing = set(args.keep) - names.keys() - codepoints.keys()
    if missing:
        raise ValueError('Unknown retained symbol names: ' + ', '.join(sorted(missing)))
    if args.source:
        used = source_names(args.source, args.font_catalog.resolve()) | set(args.keep)
        selected = sorted({names[name] for name in used if name in names})
    else:
        selected = sorted(canonical)
    if not selected:
        raise ValueError('No matching SFCompose symbols in the selected sources')

    def read(digest):
        start, size = index['blobs'][digest]
        data = payloads[start:start + size]
        if hashlib.sha256(data).hexdigest() != digest:
            raise ValueError(f'SFCompose payload hash mismatch: {digest}')
        return data

    def metadata(paths, key):
        return json.loads(gzip.decompress(read(paths[key])))

    first = symbols[selected[0]]
    catalog = metadata(first, INDEX)
    selection = metadata(first, SELECTION)
    for key in ('packedFor', 'packedFiles'):
        catalog.pop(key, None)
    selection.pop('packedFor', None)
    flippable = set()
    counterparts = {}
    paths = {}
    for name in selected:
        closure = symbols[name]
        selected_variants = metadata(closure, SELECTION)
        flippable.update(selected_variants['flippableVariants'])
        counterparts.update(selected_variants['rightToLeftNames'])
        for path, digest in closure.items():
            if path in (INDEX, SELECTION):
                continue
            if paths.setdefault(path, digest) != digest:
                raise ValueError(f'Conflicting SFCompose payload for {path}')

    shards = AssetShards(directory)
    for path, digest in sorted(paths.items()):
        data = read(digest)
        if data.startswith(b'\x1f\x8b'):
            document = json.loads(gzip.decompress(data), object_hook=static_fields)
            document.pop('catalogEntry', None)
            data = encode(document)
        shards.append(path, data)

    catalog['symbols'] = selected
    selection['flippableVariants'] = sorted(flippable)
    selection['rightToLeftNames'] = dict(sorted(counterparts.items()))
    shards.append(INDEX, encode(catalog))
    shards.append(SELECTION, encode(selection))
    retained = set(selected)
    lookup = '\n'.join(name if name == target else f'{name}\t{target}'
                       for name, target in sorted(names.items()) if target in retained)
    names_data = compress(lookup.encode('utf-8'))
    (directory / 'names.sfc').write_bytes(names_data)
    size = shards.finish() + len(names_data)
    print(f'Packaged {len(selected)} SFCompose names ({len(paths)} payloads, '
          f'{shards.number} shards, {size:,} bytes).')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--catalog', type=Path, required=True)
    parser.add_argument('--font-catalog', type=Path, required=True)
    parser.add_argument('--output', type=Path, required=True)
    parser.add_argument('--source', type=Path, action='append', default=[])
    parser.add_argument('--keep', action='append', default=[])
    args = parser.parse_args()
    if not args.font_catalog.is_file():
        parser.error(f'Font address catalog does not exist: {args.font_catalog}')
    namespace = args.output / 'glasmio'
    namespace.mkdir(parents=True, exist_ok=True)
    with tempfile.TemporaryDirectory(prefix='.sfcompose-', dir=namespace) as temporary:
        staging = Path(temporary) / 'sfcompose'
        package(args, staging)
        installed = namespace / 'sfcompose'
        if installed.exists():
            shutil.rmtree(installed)
        staging.rename(installed)


if __name__ == '__main__':
    main()

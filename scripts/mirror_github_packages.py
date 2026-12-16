#!/usr/bin/env python3
"""Mirror a published Glasmio release to its GitHub Packages Maven repository."""

import argparse
import base64
import hashlib
import os
import re
from pathlib import Path
from tempfile import TemporaryDirectory
from time import sleep
from urllib.error import HTTPError, URLError
from urllib.request import Request, urlopen
from zipfile import BadZipFile, ZipFile


GITHUB = 'https://maven.pkg.github.com/neoruaa/glasmio'
GROUP_PATH = 'io/github/neoruaa/glasmio'
MODULES = ('core', 'icons', 'glass', 'ui', 'preference', 'scaffold')
SUFFIXES = ('.aar', '.pom', '.module', '-sources.jar', '-javadoc.jar')
CHUNK_SIZE = 1024 * 1024
ATTEMPTS = 4


class MirrorError(RuntimeError):
    pass


def open_with_retries(request):
    for attempt in range(ATTEMPTS):
        try:
            return urlopen(request, timeout=120)
        except HTTPError as error:
            if error.code not in (429, 500, 502, 503, 504) or attempt == ATTEMPTS - 1:
                raise
            error.close()
        except (URLError, TimeoutError):
            if attempt == ATTEMPTS - 1:
                raise
        sleep(2 ** attempt)


def authorized_request(url, authorization, **kwargs):
    request = Request(url, **kwargs)
    request.add_unredirected_header('Authorization', authorization)
    return request


def unpack_artifact(bundle, relative_path, destination):
    sha256 = hashlib.sha256()
    with bundle.open(relative_path) as upstream, destination.open('wb') as output:
        while chunk := upstream.read(CHUNK_SIZE):
            output.write(chunk)
            sha256.update(chunk)
    if destination.stat().st_size == 0:
        raise MirrorError(f'Empty release bundle file {destination.name}')
    digest = sha256.hexdigest()
    if relative_path.endswith('.asc'):
        with destination.open('rb') as signature:
            if signature.readline().strip() != b'-----BEGIN PGP SIGNATURE-----':
                raise MirrorError(f'Invalid PGP signature file {destination.name}')
    else:
        checksum_file = bundle.getinfo(relative_path + '.sha256')
        if checksum_file.file_size != 64 or bundle.read(checksum_file) != digest.encode('ascii'):
            raise MirrorError(f'Release bundle SHA-256 mismatch for {destination.name}')
    return digest


def unpack_bundle(version, bundle_path, directory):
    artifacts = []
    try:
        with ZipFile(bundle_path) as bundle:
            members = bundle.namelist()
            if len(members) != len(set(members)):
                raise MirrorError('The Maven Central bundle contains duplicate entries.')
            for module in MODULES:
                artifact = f'glasmio-{module}'
                base = f'{GROUP_PATH}/{artifact}/{version}'
                for suffix in SUFFIXES:
                    for extension in (suffix, suffix + '.asc'):
                        name = f'{artifact}-{version}{extension}'
                        relative_path = f'{base}/{name}'
                        source = Path(directory, name)
                        digest = unpack_artifact(bundle, relative_path, source)
                        artifacts.append((relative_path, source, digest))
    except KeyError as error:
        raise MirrorError(f'Missing release bundle entry: {error}') from None
    except (BadZipFile, OSError) as error:
        raise MirrorError(f'Unable to read Maven Central bundle: {error}') from None
    return artifacts


def registry_digest(url, authorization):
    request = authorized_request(url, authorization)
    digest = hashlib.sha256()
    try:
        with open_with_retries(request) as response:
            while chunk := response.read(CHUNK_SIZE):
                digest.update(chunk)
    except HTTPError as error:
        if error.code != 404:
            raise
        error.close()
        return None
    return digest.hexdigest()


def mirror_artifact(relative_path, source, expected_digest, authorization):
    url = f'{GITHUB}/{relative_path}'
    existing_digest = registry_digest(url, authorization)
    if existing_digest == expected_digest:
        return 'already verified'
    if existing_digest is not None:
        raise MirrorError(f'GitHub Packages has different bytes for immutable file {source.name}')

    try:
        with source.open('rb') as payload:
            request = authorized_request(
                url,
                authorization,
                data=payload,
                method='PUT',
                headers={
                    'Content-Type': 'application/octet-stream',
                    'Content-Length': str(source.stat().st_size),
                },
            )
            with urlopen(request, timeout=120):
                pass
    except HTTPError as error:
        if error.code not in (409, 422):
            raise
        error.close()
        if registry_digest(url, authorization) == expected_digest:
            return 'already verified'
        raise MirrorError(f'GitHub Packages rejected {source.name} (HTTP {error.code})') from None

    for attempt in range(ATTEMPTS):
        received = registry_digest(url, authorization)
        if received == expected_digest:
            return 'mirrored and verified'
        if received is not None:
            break
        sleep(2 ** attempt)
    raise MirrorError(f'GitHub Packages readback mismatch for {source.name}')


def mirror(version, bundle_path, authorization):
    with TemporaryDirectory(prefix='glasmio-packages-') as directory:
        artifacts = unpack_bundle(version, bundle_path, directory)
        print(f'Preflight verified {len(artifacts)} signed release bundle files for {version}.', flush=True)
        for relative_path, source, digest in artifacts:
            status = mirror_artifact(relative_path, source, digest, authorization)
            print(f'{source.name}: {status}', flush=True)
        print(f'Verified {len(MODULES)} Glasmio {version} modules on GitHub Packages.', flush=True)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('version', help='Published version, such as 0.1.7')
    parser.add_argument('bundle', type=Path, help='Signed Maven Central bundle from the Release workflow')
    args = parser.parse_args()
    if not re.fullmatch(r'(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)\.(0|[1-9][0-9]*)', args.version):
        parser.error('version must be a numeric Maven release, such as 0.1.7')
    actor = os.environ.get('GITHUB_ACTOR')
    token = os.environ.get('GITHUB_TOKEN')
    if not actor or not token:
        parser.error('GITHUB_ACTOR and GITHUB_TOKEN are required')
    authorization = 'Basic ' + base64.b64encode(f'{actor}:{token}'.encode()).decode()
    try:
        mirror(args.version, args.bundle, authorization)
    except HTTPError as error:
        # Print neither request headers nor registry bodies.
        raise SystemExit(f'HTTP {error.code} for {error.url.split("?", 1)[0]}') from None
    except (MirrorError, URLError, TimeoutError) as error:
        if not isinstance(error, MirrorError):
            raise SystemExit('A Maven repository request failed. Re-run to resume verified files.') from None
        raise SystemExit(str(error)) from None


if __name__ == '__main__':
    main()

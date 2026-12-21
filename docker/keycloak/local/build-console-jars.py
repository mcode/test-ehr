#!/usr/bin/env python3
"""Replace the generated UI resources in the two original Keycloak console JARs."""

import argparse
import json
from pathlib import Path
from tempfile import TemporaryDirectory
from xml.etree import ElementTree
from zipfile import ZIP_DEFLATED, ZipFile, ZipInfo


def build_jar(source, rebuilt, console, theme_version):
    resource_path = Path('theme', theme_version, console, 'resources')
    output = rebuilt / 'js' / 'apps' / f'{console}-ui' / 'target' / 'classes' / resource_path
    files = {file.relative_to(output).as_posix(): file for file in output.rglob('*') if file.is_file()}
    browser_manifest = json.loads(files['.vite/manifest.json'].read_text())
    for entry in browser_manifest.values():
        for asset in (entry['file'], *entry.get('css', []), *entry.get('assets', [])):
            if asset not in files:
                raise ValueError(f'{console} manifest references a missing generated asset: {asset}')

    prefix = f'{resource_path.as_posix()}/'
    with TemporaryDirectory(dir=source.parent) as staging, ZipFile(source) as original:
        if prefix + '.vite/manifest.json' not in original.namelist():
            raise ValueError(f'{source.name} does not contain the expected generated UI')
        if any(name.upper().endswith(('.SF', '.RSA', '.DSA', '.EC'))
               for name in original.namelist() if name.upper().startswith('META-INF/')):
            raise ValueError(f'{source.name} is signed and cannot be repacked')
        archive = Path(staging) / source.name
        with ZipFile(archive, 'w') as result:
            retained = [item for item in original.infolist() if not item.filename.startswith(prefix)]
            for item in retained:
                result.writestr(item, original.read(item))
            for name, file in sorted(files.items()):
                entry = ZipInfo(prefix + name)
                entry.compress_type = ZIP_DEFLATED
                entry.external_attr = 0o100644 << 16
                result.writestr(entry, file.read_bytes(), compresslevel=9)
        archive.replace(source.with_name(f'rebuilt-{source.name}'))

    print(f'{console} console packaged {len(files)} generated files')


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('source', type=Path, help='Keycloak source root with the built UI assets')
    parser.add_argument('original_jars', type=Path, help='Directory containing the original JARs')
    args = parser.parse_args()
    version = ElementTree.parse(args.source / 'pom.xml').findtext('{*}version')
    if not version:
        parser.error('Could not read the Keycloak version from the source POM')
    for console, theme_version in [('account', 'keycloak.v3'), ('admin', 'keycloak.v2')]:
        jar = args.original_jars / f'org.keycloak.keycloak-{console}-ui-{version}.jar'
        build_jar(jar, args.source, console, theme_version)


if __name__ == '__main__':
    main()

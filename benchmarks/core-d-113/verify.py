"""Refuse stale builds, wrong substitutions or different runtime libraries."""
from pathlib import Path
import os, hashlib, sys, zipfile

out = Path(sys.argv[1])
v = dict(line.split('=') for line in Path('versions.sh').read_text().splitlines())
analyzer = 'org/openflexo/foundation/fml/parser/FMLCompilationUnitSemanticsAnalyzer.class'
node = 'org/openflexo/p2pp/P2PPNode.class'
dependencies = None
for name, c, p in [('base', 'C0', 'P0'), ('p2pp', 'C0', 'P1'), ('both', 'C1', 'P1')]:
    cp = [Path(s) for s in Path('classpaths', name+'.cp').read_text().split(os.pathsep)]
    jars = [a for a in cp if a.suffix == '.jar']
    libs = {}
    locations = {node: [], analyzer: []}
    for path in cp:
        if path in jars:
            with zipfile.ZipFile(path) as jar:
                for key in locations:
                    if key in jar.namelist():
                        locations[key].append((path, jar.read(key)))
            if 'openflexo-core-'+v[c] not in path.parts and 'p2pp-'+v[p] not in path.parts:
                libs[path.name] = hashlib.sha256(path.read_bytes()).hexdigest()
        elif path.is_dir():
            for key in locations:
                if (path/key).is_file():
                    locations[key].append((path, (path/key).read_bytes()))
    for key, folder, expected in [(node, 'p2pp-'+v[p], p == 'P1'),
                                  (analyzer, 'openflexo-core-'+v[c], c == 'C1')]:
        [(path, data)] = locations[key]
        if folder not in path.parts or (b'withMappedFragmentIndex' in data) != expected:
            raise SystemExit(f'Unexpected code in {name}: {path}')
    if dependencies is not None and libs != dependencies:
        raise SystemExit('Different third-party dependencies, check Gradle resolution')
    dependencies = libs
    (out/(name+'.jars')).write_text(''.join(hashlib.sha256(j.read_bytes()).hexdigest()
        + '  ' + j.name + '\n' for j in jars))

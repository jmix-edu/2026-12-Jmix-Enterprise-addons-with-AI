#!/usr/bin/env python3
"""Граф железнодорожных путей для стенда: пути railway=rail из OpenStreetMap.

Приложение ищет по этому графу путь между станциями (экраны «Расчёт прогона» и
«Порожний пробег»). Граф строится один раз, офлайн от приложения; результат кладётся
в ресурсы стенда:

    python3 -m venv venv && venv/bin/pip install osmium
    venv/bin/python -I tools/rail-graph/build_rail_graph.py \\
        --out src/main/resources/com/company/wagonrepair/data/rail-graph.bin.gz

Источник - выгрузки geofabrik трёх федеральных округов (Центральный, Северо-Западный,
Приволжский, ~2,3 ГБ), в них лежат все учебные станции и депо. geofabrik отдаёт
~240 КБ/с на соединение, поэтому файл качается кусками в несколько потоков. Выгрузки
сохраняются в --cache (в git не попадает), повторный запуск их переиспользует.
Публичные серверы Overpass для этой задачи не годятся: на декабрь 2026 они не отдают
данные скриптам.

Как строится граф:
- берутся пути railway=rail в рамке lon 28,5-46, lat 53-61,5;
- вес ребра - километры; подъездные пути дороже (service=yard|siding x3, spur x4),
  чтобы кратчайший путь не срезал через парки и подъездные;
- узел помечается «главным», если лежит на пути без тега service: к таким узлам
  приложение привязывает станции;
- в файл идёт только крупнейшая компонента связности.

Формат (gzip, внутри big-endian, читается DataInputStream):
    int magic 0x57524731, UTF заголовок,
    int n; n x (float lon, float lat); n x byte main,
    int m; m x (int a, int b, float weightKm, float lengthKm)  - неориентированные рёбра.

Данные OpenStreetMap - под лицензией ODbL, «© OpenStreetMap contributors».
"""
import argparse
import gzip
import math
import struct
import sys
import threading
import time
import urllib.request
from collections import deque
from pathlib import Path

import osmium

REGIONS = ['central', 'northwestern', 'volga']
URL = 'https://download.geofabrik.de/russia/{}-fed-district-latest.osm.pbf'
W, S, E, N = 28.5, 53.0, 46.0, 61.5
PENALTY = {'yard': 3.0, 'siding': 3.0, 'spur': 4.0, 'crossover': 1.0}
MAGIC = 0x57524731


def resolve(url):
    """Ссылка latest ведёт редиректом на файл с датой: качаем именно его, чтобы куски были из одного файла."""
    req = urllib.request.Request(url, method='HEAD')
    with urllib.request.urlopen(req, timeout=60) as r:
        return r.geturl(), int(r.headers['Content-Length'])


def download(url, out, threads):
    real, size = resolve(url)
    if out.exists() and out.stat().st_size == size:
        print(f'{out.name}: в кэше', flush=True)
        return real
    chunk = (size + threads - 1) // threads
    parts = [out.with_name(f'{out.name}.part{i}') for i in range(threads)]
    errors = []

    def fetch(i):
        a, b = i * chunk, min(size, (i + 1) * chunk) - 1
        for attempt in range(5):
            try:
                req = urllib.request.Request(real, headers={'Range': f'bytes={a}-{b}'})
                with urllib.request.urlopen(req, timeout=120) as r, open(parts[i], 'wb') as f:
                    while block := r.read(1 << 20):
                        f.write(block)
                if parts[i].stat().st_size == b - a + 1:
                    return
            except OSError:
                time.sleep(3)
        errors.append(i)

    t = time.time()
    pool = [threading.Thread(target=fetch, args=(i,)) for i in range(threads)]
    for p in pool:
        p.start()
    for p in pool:
        p.join()
    if errors:
        sys.exit(f'{out.name}: не скачались куски {errors}')
    with open(out, 'wb') as f:
        for p in parts:
            f.write(p.read_bytes())
            p.unlink()
    print(f'{out.name}: {size >> 20} МБ за {time.time() - t:.0f} с', flush=True)
    return real


def km(a, b):
    p = math.radians((a[1] + b[1]) / 2)
    return math.hypot((b[0] - a[0]) * 111.32 * math.cos(p), (b[1] - a[1]) * 110.57)


def extract(pbfs):
    tracker = osmium.IdTracker()
    ways = {}
    for pbf in pbfs:
        for w in osmium.FileProcessor(str(pbf), osmium.osm.WAY).with_filter(osmium.filter.KeyFilter('railway')):
            if w.tags.get('railway') != 'rail':
                continue
            ids = [n.ref for n in w.nodes]
            ways[w.id] = (ids, w.tags.get('service', ''))
            for i in ids:
                tracker.add_node(i)
    loc = {}
    for pbf in pbfs:
        for n in osmium.FileProcessor(str(pbf), osmium.osm.NODE).with_filter(tracker.id_filter()):
            lon, lat = n.location.lon, n.location.lat
            if W <= lon <= E and S <= lat <= N:
                loc[n.id] = (lon, lat)
    return list(ways.values()), loc


def build(ways, loc):
    index, coords, main = {}, [], []
    edges = {}

    def node(osm_id, is_main):
        i = index.get(osm_id)
        if i is None:
            i = index[osm_id] = len(coords)
            coords.append(loc[osm_id])
            main.append(False)
        main[i] = main[i] or is_main
        return i

    for ids, service in ways:
        k = PENALTY.get(service, 1.0)
        for a, b in zip(ids, ids[1:]):
            if a in loc and b in loc and a != b:
                ia, ib = node(a, not service), node(b, not service)
                length = km(loc[a], loc[b])
                key = (min(ia, ib), max(ia, ib))
                if key not in edges or edges[key][0] > length * k:
                    edges[key] = (length * k, length)
    # крупнейшая компонента связности
    adj = [[] for _ in coords]
    for a, b in edges:
        adj[a].append(b)
        adj[b].append(a)
    comp = [-1] * len(coords)
    sizes = []
    for s in range(len(coords)):
        if comp[s] >= 0:
            continue
        c, q, size = len(sizes), deque([s]), 0
        comp[s] = c
        while q:
            v = q.popleft()
            size += 1
            for u in adj[v]:
                if comp[u] < 0:
                    comp[u] = c
                    q.append(u)
        sizes.append(size)
    big = max(range(len(sizes)), key=sizes.__getitem__)
    keep = [i for i in range(len(coords)) if comp[i] == big]
    remap = {old: new for new, old in enumerate(keep)}
    nodes = [(coords[i], main[i]) for i in keep]
    out_edges = [(remap[a], remap[b], w, l) for (a, b), (w, l) in edges.items() if a in remap]
    return nodes, out_edges, len(sizes)


def write(path, header, nodes, edges):
    path.parent.mkdir(parents=True, exist_ok=True)
    with gzip.open(path, 'wb', compresslevel=9) as f:
        h = header.encode('utf-8')
        f.write(struct.pack('>iH', MAGIC, len(h)) + h)
        f.write(struct.pack('>i', len(nodes)))
        f.write(b''.join(struct.pack('>ff', lon, lat) for (lon, lat), _ in nodes))
        f.write(bytes(1 if m else 0 for _, m in nodes))
        f.write(struct.pack('>i', len(edges)))
        f.write(b''.join(struct.pack('>iiff', a, b, w, l) for a, b, w, l in edges))


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument('--cache', default=str(Path(__file__).parent / 'cache'))
    ap.add_argument('--out', required=True)
    ap.add_argument('--threads', type=int, default=16)
    args = ap.parse_args()
    cache = Path(args.cache)
    cache.mkdir(parents=True, exist_ok=True)
    t = time.time()
    pbfs, sources = [], []
    for region in REGIONS:
        out = cache / f'{region}.osm.pbf'
        sources.append(download(URL.format(region), out, args.threads).rsplit('/', 1)[-1])
        pbfs.append(out)
    ways, loc = extract(pbfs)
    print(f'путей railway=rail: {len(ways)}, точек в рамке: {len(loc)}', flush=True)
    nodes, edges, comps = build(ways, loc)
    print(f'компонент: {comps}, в крупнейшей узлов: {len(nodes)}, рёбер: {len(edges)}', flush=True)
    header = (f'Граф путей railway=rail, © OpenStreetMap contributors, ODbL; '
              f'geofabrik: {", ".join(sources)}; рамка lon {W}-{E}, lat {S}-{N}')
    write(Path(args.out), header, nodes, edges)
    print(f'{args.out}: {Path(args.out).stat().st_size >> 10} КБ, всего {time.time() - t:.0f} с')


if __name__ == '__main__':
    main()

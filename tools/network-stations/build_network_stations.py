#!/usr/bin/env python3
"""Справочник станций сети для стенда: список станций + координаты из OpenStreetMap.

Список станций (код ЕСР, название, дорога, операции) берётся из CSV с разделителем «;»
и колонками "name";"operations";"railroadName";"code". Координаты - из OpenStreetMap
через Overpass API: у станций РЖД там есть тег esr:user с тем же кодом ЕСР. Сопоставление
по коду, не по названию: названия в двух источниках пишутся по-разному.

Запуск один раз, офлайн от приложения; результат кладётся в ресурсы стенда:

    python3 tools/network-stations/build_network_stations.py \\
        --source stations.csv \\
        --out src/main/resources/com/company/wagonrepair/data/network-stations.csv

Ответ Overpass (~5 МБ) сохраняется рядом со скриптом (--cache, в git не попадает),
повторный запуск его переиспользует.
Данные OpenStreetMap - под лицензией ODbL, на карте указывается «© OpenStreetMap contributors».
Только стандартная библиотека Python 3.
"""
import argparse
import csv
import json
import re
import sys
import time
import urllib.parse
import urllib.request
from pathlib import Path

# Все узлы на территории России с кодом ЕСР. Публичные серверы Overpass бывают
# перегружены, поэтому несколько адресов и повторы.
QUERY = ('[out:json][timeout:600];'
         'area["ISO3166-1"="RU"][admin_level=2]->.ru;'
         'node["esr:user"](area.ru);'
         'out;')
ENDPOINTS = [
    'https://overpass-api.de/api/interpreter',
    'https://overpass.private.coffee/api/interpreter',
    'https://overpass.kumi.systems/api/interpreter',
]
# Если на один код несколько узлов: станция важнее остановочного пункта
RAILWAY_RANK = {'station': 0, 'halt': 1, 'stop': 2}


def fetch_overpass(rounds=5, pause=60):
    data = urllib.parse.urlencode({'data': QUERY}).encode()
    for attempt in range(1, rounds + 1):
        for url in ENDPOINTS:
            try:
                req = urllib.request.Request(url, data=data,
                                             headers={'User-Agent': 'network-stations-builder'})
                with urllib.request.urlopen(req, timeout=900) as resp:
                    body = resp.read()
                parsed = json.loads(body)
                if len(parsed.get('elements', [])) > 1000:
                    print(f'Overpass: {url}, {len(parsed["elements"])} узлов', file=sys.stderr)
                    return parsed
            except Exception as e:  # сервер занят, отдал HTML с ошибкой, оборвал связь
                print(f'Overpass: {url} не ответил ({e.__class__.__name__})', file=sys.stderr)
        print(f'попытка {attempt} из {rounds} не удалась, жду {pause} с', file=sys.stderr)
        time.sleep(pause)
    raise SystemExit('Overpass недоступен, повторите позже')


def osm_coordinates(overpass):
    """Код ЕСР (6 цифр) -> (широта, долгота)."""
    best = {}
    for el in overpass['elements']:
        tags = el.get('tags', {})
        code = tags.get('esr:user', '').strip()
        if not code.isdigit():
            continue
        code = code.zfill(6)
        rank = RAILWAY_RANK.get(tags.get('railway'), 9)
        if code not in best or rank < best[code][0]:
            best[code] = (rank, el['lat'], el['lon'])
    return {code: (lat, lon) for code, (_, lat, lon) in best.items()}


def clean(value):
    """Пробелы схлопнуть, кавычки - в «ёлочки»: справочник пишется без кавычек CSV,
    и импорт в приложении делит строку по «;» без разбора кавычек."""
    value = ' '.join((value or '').split())
    value = re.sub(r'"+([^"]*?)"+', r'«\1»', value).replace('"', '')
    if ';' in value:
        raise SystemExit(f'«;» в значении: {value}')
    return value


def read_source(path):
    """Станции из исходного CSV; код ЕСР дополняется ведущими нулями до 6 цифр."""
    stations = {}
    with open(path, encoding='utf-8', newline='') as f:
        for row in csv.DictReader(f, delimiter=';'):
            code = (row.get('code') or '').strip()
            if not code.isdigit():
                continue
            code = code.zfill(6)
            if code in stations:
                continue
            stations[code] = {
                'code': code,
                'name': clean(row.get('name')),
                'railroad': clean(row.get('railroadName')),
                'operations': clean(row.get('operations')),
            }
    return stations


def main():
    ap = argparse.ArgumentParser(description=__doc__.splitlines()[0])
    ap.add_argument('--source', required=True, help='CSV со списком станций')
    ap.add_argument('--out', required=True, help='куда записать справочник')
    ap.add_argument('--cache', default=str(Path(__file__).with_name('overpass-cache.json')),
                    help='сохранённый ответ Overpass')
    args = ap.parse_args()

    cache = Path(args.cache)
    if cache.exists():
        overpass = json.loads(cache.read_text(encoding='utf-8'))
    else:
        overpass = fetch_overpass()
        cache.write_text(json.dumps(overpass, ensure_ascii=False), encoding='utf-8')

    coords = osm_coordinates(overpass)
    stations = read_source(args.source)

    matched = 0
    with open(args.out, 'w', encoding='utf-8', newline='') as f:
        w = csv.writer(f, delimiter=';', lineterminator='\n', quoting=csv.QUOTE_NONE)
        w.writerow(['code', 'name', 'railroad', 'operations', 'latitude', 'longitude'])
        for code in sorted(stations):
            s = stations[code]
            lat, lon = coords.get(code, ('', ''))
            matched += lat != ''
            w.writerow([code, s['name'], s['railroad'], s['operations'], lat, lon])

    print(f'станций в списке: {len(stations)}, с координатами из OSM: {matched} '
          f'({matched * 100 // max(len(stations), 1)}%), узлов OSM с кодом ЕСР: {len(coords)}',
          file=sys.stderr)


if __name__ == '__main__':
    main()

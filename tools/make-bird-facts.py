"""Makes the two lists behind "Bird of prey" and "Usual route" on a bird's page.

    python tools/make-bird-facts.py <AVONET Supplementary dataset 1.xlsx> <ne_110m_admin_0_countries.geojson>

Needs: pip install numpy openpyxl ai-edge-litert. Run "npm run sync-web" in server afterwards.

app/src/main/assets/facts/facts.txt    code|kind|food|migration
    From AVONET (Tobias et al. 2022, Ecology Letters, CC BY 4.0, doi.org/10.6084/m9.figshare.16586228).
    kind       P bird of prey, H hunts animals but is no bird of prey, N neither
    food       place in the list "foods" of strings.xml
    migration  1 stays, 2 some travel, 3 most travel, 0 unknown because the sources disagree

app/src/main/assets/birdnet/routes.txt    code|part of the world|part of the world|...
    From BirdNET's location model, so under its licence, CC BY-NC-SA 4.0. Each part looks like
    "30:12 values", where 30 is the longitude in its middle and every value is "lat,lng,region" of one
    month, or empty when too little is known about that month. "30:?" means the bird lives there and the
    route is unknown. The part where the bird is most common comes first.

How a route is found: the model gives the chance to meet a bird at a place in a week. In places where
nobody watches birds it is wrong, but wrong in the same way all year. So only the change counts: what a
month has more than the bird's poorest month at that place. The middle of all that is where the
travelling birds are. Compared with records from GBIF in December 2026, the direction was right for 60
of 61 birds of which most travel. It was wrong for 3 of 22 where only some do, so those get no route.
The countries (Natural Earth, public domain) only give the names of the regions.
"""
import collections
import json
import pathlib
import sys

import numpy as np
import openpyxl
from ai_edge_litert.interpreter import Interpreter

ASSETS = pathlib.Path(__file__).resolve().parent.parent / 'app/src/main/assets'
STEP = 2.0  # degrees between two places

# The same order as the list "regions" in strings.xml.
REGIONS = ['north', 'usa', 'Central America', 'Caribbean', 'south_america_n', 'south_america_s',
           'Northern Europe', 'Western Europe', 'Southern Europe', 'Eastern Europe', 'Northern Africa',
           'Western Africa', 'Middle Africa', 'Eastern Africa', 'Southern Africa', 'Western Asia',
           'Central Asia', 'Southern Asia', 'Eastern Asia', 'South-Eastern Asia', 'siberia',
           'Australia and New Zealand', 'Melanesia']
# The same order as the list "foods" in strings.xml.
FOODS = ['Vertivore', 'Invertivore', 'Aquatic predator', 'Scavenger', 'Omnivore', 'Frugivore',
         'Granivore', 'Nectarivore', 'Herbivore terrestrial', 'Herbivore aquatic']
BIRDS_OF_PREY = {'Accipitriformes', 'Falconiformes', 'Strigiformes', 'Cathartiformes'}
# Birds of the open sea, where hardly anybody counts birds.
SEABIRDS = {'Procellariiformes', 'Sphenisciformes', 'Phaethontiformes'}
SEABIRD_FAMILIES = {'Alcidae', 'Stercorariidae', 'Sulidae', 'Fregatidae'}
# The parts of the world, each named after the longitude in its middle. None lies in an ocean.
MIDDLES = [-120, -90, -60, 0, 30, 60, 90, 120, 150]


def region_of(country, x, y):
    name, part = country['ADMIN'], country['SUBREGION']
    if name in ('Canada', 'Greenland') or name.startswith('United States of') and y > 50:
        return 'north'
    if name.startswith('United States of'):
        return 'usa'
    if name == 'Russia':
        return 'siberia' if x > 60 or x < -160 else 'Eastern Europe'
    if name == 'Iran':
        return 'Western Asia'
    if name in ('Georgia', 'Armenia', 'Azerbaijan'):
        return 'Eastern Europe'  # Nobody would look for the Caucasus in the Middle East.
    if part == 'South America':
        return 'south_america_n' if y > -20 else 'south_america_s'
    return part


def inside(ring, x, y):
    ring = np.asarray(ring)
    result = np.zeros(x.shape, bool)
    for (x1, y1), (x2, y2) in zip(ring[:-1], ring[1:]):
        if y1 != y2:
            result ^= ((y1 > y) != (y2 > y)) & (x < (x2 - x1) * (y - y1) / (y2 - y1) + x1)
    return result


def places(countries):
    """Every place on land: latitude, longitude, how much land, and its region."""
    lats, lngs = np.arange(-59, 84, STEP), np.arange(-179, 180, STEP)
    parts = np.array([-1, 0, 1]) * STEP / 3
    x, y = np.meshgrid((lngs[:, None] + parts).ravel(), (lats[:, None] + parts).ravel())
    x, y = x.ravel(), y.ravel()
    names = np.full(x.shape, '', dtype=object)
    for country in countries:
        shape = country['geometry']
        for polygon in [shape['coordinates']] if shape['type'] == 'Polygon' else shape['coordinates']:
            edge = np.asarray(polygon[0])
            near = np.nonzero((x >= edge[:, 0].min()) & (x <= edge[:, 0].max())
                              & (y >= edge[:, 1].min()) & (y <= edge[:, 1].max()))[0]
            hit = inside(polygon[0], x[near], y[near])
            for hole in polygon[1:]:
                hit &= ~inside(hole, x[near], y[near])
            for i in near[hit]:
                names[i] = region_of(country['properties'], x[i], y[i])
    names = names.reshape(len(lats), 3, len(lngs), 3).transpose(0, 2, 1, 3).reshape(len(lats), len(lngs), 9)
    found = []
    for i, lat in enumerate(lats):
        for j, lng in enumerate(lngs):
            land = [n for n in names[i, j] if n in REGIONS]
            if land:
                found.append((lat, lng, len(land) / 9 * np.cos(np.radians(lat)),
                              REGIONS.index(collections.Counter(land).most_common(1)[0][0])))
    return np.array(found, 'f4')


def chances(where, batch=256):
    """The chance to meet each bird: species x month x place."""
    model = Interpreter(str(ASSETS / 'birdnet/location_model.tflite'), num_threads=4)
    entry, answer = model.get_input_details()[0]['index'], model.get_output_details()[0]['index']
    model.resize_tensor_input(entry, [batch, 3])
    model.allocate_tensors()
    count = model.get_output_details()[0]['shape'][1]
    result = np.zeros((count, 12, len(where)), 'f2')
    question = np.zeros((batch, 3), 'f4')
    for month in range(12):
        for start in range(0, len(where), batch):
            part = where[start:start + batch, :2]
            total = 0
            for week in range(1, 5):
                question[:len(part), :2] = part
                question[:, 2] = month * 4 + week
                model.set_tensor(entry, question)
                model.invoke()
                total = total + model.get_tensor(answer)[:len(part)]
            result[:, month, start:start + len(part)] = (total / 4).T
    return result


def americas(lng):
    return (lng > -170) & (lng < -30)


def moving(chance, where):
    """Which part of the birds comes and goes with the seasons, from 0 to 1, where most of them live."""
    best = max((americas(where[:, 1]), ~americas(where[:, 1])),
               key=lambda side: (chance * where[:, 2] * side).sum())
    more = chance - chance.min(0)
    land = where[:, 2] * best
    return (np.where(more < .1, 0, more) * land).sum(1).max() / max(
        1e-6, (np.where(chance < .1, 0, chance) * land).sum(1).max())


def route(chance, where, middle):
    """The route in the part of the world around a longitude: 12 months, None if unknown, or '' if the
    bird does not live there."""
    turn = (where[:, 1] - middle + 180) % 360 - 180
    # The Americas and the rest of the world are never mixed.
    side = americas(where[:, 1]) == americas(middle)
    here = (np.abs(turn) <= 30) & side
    if (np.where(chance.max(0) >= .1, where[:, 2], 0) * here).sum() < 3:
        return '', 0
    size = float((chance * where[:, 2] * here).sum())
    for width in (30, 60, 90):  # Some birds fly far to the east or west, out of a narrow part.
        area = (np.abs(turn) <= width) & side
        more = (chance - chance.min(0)) * area
        more[more < max(.1, .25 * more.max())] = 0
        more = more * where[:, 2]
        weight = more.sum(1)
        months = []
        for month in range(12):
            if weight[month] < max(1, .08 * weight.max()):
                months.append(None)
                continue
            share = more[month] / weight[month]
            shares = np.bincount(where[:, 3].astype(int), share, len(REGIONS))
            lat, away = float((share * where[:, 0]).sum()), float((share * turn).sum())
            # The region at that point, so that the words fit the map. If only few of them are there,
            # because they live on two sides of it, the region where most of them are.
            at = int(where[np.where(side, (where[:, 0] - lat) ** 2 + (turn - away) ** 2, np.inf).argmin(), 3])
            region = at if shares[at] >= .15 else int(shares.argmax())
            months.append((lat, middle + away, region, float(shares.max())))
        known = [m for m in months if m]
        # Without the middle of summer or winter, they were probably somewhere outside of this area.
        if len(known) < 10 or not all(months[m] for m in (0, 5, 6, 11)):
            continue
        north, south = max(known), min(known)
        winter = [months[m][0] for m in (11, 0, 1) if months[m]]
        summer = [months[m][0] for m in (5, 6, 7) if months[m]]
        # Both ends have to be known, in different regions, and each mostly in one region. All over the
        # world birds are farther north in July than in January. Where the model does not see that
        # clearly, for example with barnacle geese, it is wrong.
        if (np.mean(summer) - np.mean(winter) < 8
                or north[2] == south[2] or min(north[3], south[3]) < .3):
            continue
        return months, size
    return None, size


def main(avonet, countries):
    sheet = openpyxl.load_workbook(avonet, read_only=True)['AVONET2_eBird'].iter_rows(values_only=True)
    head = next(sheet)
    traits = {row[0]: dict(zip(head, row)) for row in sheet}
    species = [line.split('|') for line in
               (ASSETS / 'birdnet/species.txt').read_text('utf8').rstrip('\n').split('\n')]
    where = places(json.loads(pathlib.Path(countries).read_text('utf8'))['features'])
    chance = chances(where)

    facts, routes, count = [], [], collections.Counter()
    for line, (code, scientific, *_) in enumerate(species):
        if not code:
            continue
        bird = traits[scientific]
        food = FOODS.index(bird['Trophic.Niche'])
        kind = 'P' if bird['Order2'] in BIRDS_OF_PREY else 'H' if food == 0 else 'N'
        migration = int(bird['Migration'])
        sea = (bird['Order2'] in SEABIRDS or bird['Family2'] in SEABIRD_FAMILIES
               or bird['Family2'] == 'Laridae' and bird['Habitat'] in ('Marine', 'Coastal'))
        parts = []
        for middle in MIDDLES:
            months, size = route(chance[line].astype('f4'), where, middle)
            if months != '':
                parts.append((size, middle, None if sea else months))
        parts.sort(key=lambda part: -part[0])
        if migration == 1:
            # The model sees many of them come and go where AVONET says "stays", for example with the
            # rufous hummingbird. One of the two is wrong, so the app says that it does not know.
            if moving(chance[line].astype('f4'), where) > .25:
                migration = 0
        # Where only some of the birds travel, real records often disagreed with the route.
        elif migration == 3 and any(months for _, _, months in parts):
            routes.append('|'.join([code] + [f'{middle}:' + ('?' if not months else ';'.join(
                '' if not m else f'{m[0]:.0f},{(m[1] + 180) % 360 - 180:.0f},{m[2]}' for m in months))
                for _, middle, months in parts]))
        count[kind, 'migration', migration] += 1
        facts.append(f'{code}|{kind}|{food}|{migration}')
    (ASSETS / 'facts').mkdir(exist_ok=True)
    (ASSETS / 'facts/facts.txt').write_text('\n'.join(facts) + '\n', 'utf8', newline='\n')
    (ASSETS / 'birdnet/routes.txt').write_text('\n'.join(routes) + '\n', 'utf8', newline='\n')
    print(len(where), 'places,', len(facts), 'birds,', len(routes), 'with a route')
    print(dict(count))


if __name__ == '__main__':
    main(*sys.argv[1:])

#!/usr/bin/env python3
"""
Builds app/src/main/assets/stations_in.dat: the offline fuel & EV station pack.

Data: OpenStreetMap contributors (ODbL), via the Overpass API.
Usage:
    python3 tools/build_station_pack.py                 # fetch India in bbox tiles (slow, polite)
    python3 tools/build_station_pack.py --input a.json  # build from saved Overpass JSON file(s)
Re-run every few months to refresh the bundled data, then rebuild the app.
"""
import argparse, datetime, gzip, json, os, sys, time, urllib.parse, urllib.request

ENDPOINTS = [
    "https://overpass-api.de/api/interpreter",
    "https://maps.mail.ru/osm/tools/overpass/api/interpreter",
]
LICENSE_HEADER = '#license\tThis database contains information from OpenStreetMap (https://www.openstreetmap.org), made available under the Open Database License v1.0 (https://opendatacommons.org/licenses/odbl/1-0/). This derived database is itself made available under the ODbL v1.0.\n#columns\tid lat lon name brand fuels(P=petrol D=diesel C=CNG E=EV L=LPG) inferred hours phone operator address\n#builder\ttools/build_station_pack.py (filters amenity=fuel / amenity=charging_station and infers fuel types from tags, name and brand)\n'

UA = "PumpKhoj-dataset-builder/1.0 (offline pack, runs a few times a year)"
BBOX = (6.0, 68.0, 37.5, 97.5)  # India + immediate neighbours
STEP = 4.0
OUT = os.path.join(os.path.dirname(__file__), "..", "app", "src", "main", "assets", "stations_in.dat")

CNG_BRANDS = ["cng", "igl", "indraprastha gas", "mgl", "mahanagar gas", "adani", "gujarat gas", "gail",
              "torrent gas", "think gas", "megha", "agp", "hpcl cng", "green gas", "bhagyanagar", "aavantika"]


OIL_BRANDS = ["petrol", "pump", "indian oil", "iocl", "ioc", "hindustan petroleum", "hpcl", "hp ", "bharat petroleum",
              "bpcl", "reliance", "jio-bp", "jio bp", "nayara", "essar", "shell"]


def query(bbox):
    s, w, n, e = bbox
    q = f"""[out:json][timeout:180];
(node["amenity"="fuel"]({s},{w},{n},{e});way["amenity"="fuel"]({s},{w},{n},{e});
 node["amenity"="charging_station"]({s},{w},{n},{e}););out center tags;"""
    data = urllib.parse.urlencode({"data": q}).encode()
    for attempt in range(6):
        ep = ENDPOINTS[attempt % len(ENDPOINTS)]
        try:
            req = urllib.request.Request(ep, data=data, headers={"User-Agent": UA})
            with urllib.request.urlopen(req, timeout=240) as r:
                body = r.read().decode("utf-8")
            if body.lstrip().startswith("{"):
                return json.loads(body)["elements"]
        except Exception as ex:  # noqa: BLE001
            print(f"  retry {attempt + 1} ({ep}): {ex}", file=sys.stderr)
        time.sleep(10 * (attempt + 1))
    raise RuntimeError(f"tile {bbox} failed")


def fetch_all():
    els = []
    lat = BBOX[0]
    while lat < BBOX[2]:
        lon = BBOX[1]
        while lon < BBOX[3]:
            tile = (lat, lon, min(lat + STEP, BBOX[2]), min(lon + STEP, BBOX[3]))
            got = query(tile)
            print(f"tile {tile}: {len(got)}", file=sys.stderr)
            els += got
            time.sleep(3)
            lon += STEP
        lat += STEP
    return els


def yes(v):
    return bool(v) and v != "no"


def infer(tags, text):
    if tags.get("amenity") == "charging_station":
        return "E", 0
    f = ""
    keys = tags.keys()
    if any(yes(tags[k]) for k in keys if k.startswith("fuel:octane") or k in ("fuel:petrol", "fuel:e10", "fuel:e20")):
        f += "P"
    if any(yes(tags[k]) for k in keys if k.startswith("fuel:diesel") or k == "fuel:HGV_diesel"):
        f += "D"
    if yes(tags.get("fuel:cng")) or yes(tags.get("fuel:biogas")):
        f += "C"
    if yes(tags.get("fuel:lpg")):
        f += "L"
    if yes(tags.get("fuel:electricity")):
        f += "E"
    if f:
        return f, 0
    if any(b in text for b in CNG_BRANDS):
        return ("PDC", 1) if any(o in text for o in OIL_BRANDS) else ("C", 1)
    if "lpg" in text or "auto gas" in text or "autogas" in text:
        return "L", 1
    return "PD", 1


def clean(s):
    return (s or "").replace("\t", " ").replace("\n", " ").strip()


def main():
    ap = argparse.ArgumentParser()
    ap.add_argument("--input", nargs="*")
    a = ap.parse_args()
    if a.input:
        els = []
        for p in a.input:
            with open(p) as fh:
                els += json.load(fh)["elements"]
    else:
        els = fetch_all()
    seen, rows = set(), []
    for e in els:
        key = f"{e['type']}:{e['id']}"
        if key in seen:
            continue
        seen.add(key)
        lat = e.get("lat", (e.get("center") or {}).get("lat"))
        lon = e.get("lon", (e.get("center") or {}).get("lon"))
        if lat is None or lon is None:
            continue
        t = e.get("tags", {})
        name = t.get("name") or t.get("name:en") or ""
        brand = t.get("brand") or t.get("operator") or ""
        fuels, inferred = infer(t, f"{name} {brand}".lower())
        if not name:
            name = "EV charging point" if t.get("amenity") == "charging_station" else (brand or "Fuel station")
        addr = ", ".join(x for x in (t.get("addr:housenumber"), t.get("addr:street"), t.get("addr:suburb"), t.get("addr:city")) if x)
        rows.append("\t".join([key, f"{lat:.6f}", f"{lon:.6f}", clean(name), clean(brand), fuels, str(inferred),
                               clean(t.get("opening_hours")), clean(t.get("phone") or t.get("contact:phone")),
                               clean(t.get("operator")), clean(addr)]))
    with gzip.open(OUT, "wt", encoding="utf-8") as fh:
        fh.write(f"#date\t{datetime.date.today().isoformat()}\n#source\tOpenStreetMap contributors (ODbL)\n")
        fh.write(LICENSE_HEADER)
        fh.write("\n".join(rows) + "\n")
    print(f"wrote {len(rows)} stations -> {OUT} ({os.path.getsize(OUT) // 1024} KB)")


if __name__ == "__main__":
    main()

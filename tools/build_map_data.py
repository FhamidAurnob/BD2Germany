"""Build map.json for the interactive Germany map (website + Android app).

Reads both universities.json files, finds the coordinates of each university's
city in GeoNames (via the `geonamescache` package, CC BY 4.0), adds the curated
student places and city guides below, and writes:
    docs/data/map.json
    app/src/main/assets/map.json

Usage:
    pip install geonamescache
    python tools/build_map_data.py

University pins sit on their city centre, not on the exact campus.
Nothing in universities.json is changed: cities missing there are filled in
from CITY_FOR_UNI below, only inside map.json.
"""
import json
import math
import re
import sys
import unicodedata
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
UNI_FILES = [ROOT / "docs/data/universities.json", ROOT / "app/src/main/assets/universities.json"]
OUT_FILES = [ROOT / "docs/data/map.json", ROOT / "app/src/main/assets/map.json"]

# GeoNames admin1 codes for Germany
STATES = {
    "01": "Baden-Württemberg", "02": "Bavaria", "03": "Bremen", "04": "Hamburg", "05": "Hesse",
    "06": "Lower Saxony", "07": "North Rhine-Westphalia", "08": "Rhineland-Palatinate", "09": "Saarland",
    "10": "Schleswig-Holstein", "11": "Brandenburg", "12": "Mecklenburg-Vorpommern", "13": "Saxony",
    "14": "Saxony-Anhalt", "15": "Thuringia", "16": "Berlin",
}
STATE_ALIASES = {
    "bayern": "02", "bavaria": "02", "hessen": "05", "hesse": "05", "niedersachsen": "06", "lower saxony": "06",
    "nordrhein-westfalen": "07", "north rhine-westphalia": "07", "rheinland-pfalz": "08", "rhineland-palatinate": "08",
    "sachsen": "13", "saxony": "13", "sachsen-anhalt": "14", "saxony-anhalt": "14", "thuringen": "15", "thuringia": "15",
    "baden-wurttemberg": "01", "bremen": "03", "hamburg": "04", "saarland": "09", "schleswig-holstein": "10",
    "brandenburg": "11", "mecklenburg-vorpommern": "12", "berlin": "16",
}

# Main campus city for universities whose city is empty in universities.json.
CITY_FOR_UNI = {
    "augustana-hochschule-neuendettelsau": "Neuendettelsau",
    "bits-business-and-information-technology-school-ggmbh": "Iserlohn",
    "deutsch-ordens-fachhochschule-riedlingen-hochschule-fur-wirt": "Riedlingen",
    "diploma-fachhochschule-olsnitz-vogtland": "Bad Sooden-Allendorf",
    "duale-hochschule-baden-wurttemberg": "Stuttgart",
    "duale-hochschule-baden-wurttemberg-center-for-advanced-studi": "Heilbronn",
    "ebs-universitat": "Oestrich-Winkel",
    "europa-fachhochschule-fresenius": "Idstein",
    "europa-universitat-viadrina": "Frankfurt (Oder)",
    "european-business-school-schlo-reichartshausen": "Oestrich-Winkel",
    "european-college-of-liberal-arts": "Berlin",
    "european-management-school": "Mainz",
    "europaische-betriebswirtschafts-akademie": "Munich",
    "europaische-fachhochschule": "Brühl|07",
    "evangelische-fachhochschule-fur-religionspadagogik-und-gemei": "Moritzburg",
    "evangelische-fachhochschule-rheinland-westfalen-lippe": "Bochum",
    "fachhochschule-der-wirtschaft": "Paderborn",
    "fachhochschule-des-mittelstandes-fhm": "Bielefeld",
    "fachhochschule-furtwangen-hochschule-fur-technik-und-wirtsch": "Furtwangen",
    "fachhochschule-fur-die-wirtschaft": "Paderborn",
    "fachhochschule-fur-oekonomie-und-management-fom": "Essen",
    "fachhochschule-lausitz": "Senftenberg",
    "fachhochschule-lippe": "Lemgo",
    "fachhochschule-niederrhein": "Krefeld",
    "fachhochschule-nordostniedersachsen": "Lüneburg",
    "fachhochschule-und-berufskollegs-nta-prof-dr-grubler-gemein-": "Isny",
    "fachhochschule-weihenstephan": "Freising",
    "fachhochschule-westkuste-hochschule-fur-wirtschaft-und-techn": "Heide|10",
    "freie-kunst-studienstatte-ottersberg": "Ottersberg",
    "gustav-siewerth-akademie": "Weilheim|01",
    "hertie-school-of-governance": "Berlin",
    "hochschule-fur-bankwirtschaft-hfb-private-fachhochschule-der": "Frankfurt am Main",
    "hochschule-fur-internationales-management": "Heidelberg",
    "hochschule-fur-musik-carl-maria-von-weber": "Dresden",
    "hochschule-fur-politik-hfp": "Munich",
    "hochschule-fur-technik-und-wirtschaft-des-saarlandes": "Saarbrücken",
    "hochschule-harz-hochschule-fur-angewandte-wissenschaften-fh": "Wernigerode",
    "hochschule-rheinmain": "Wiesbaden",
    "hwp-hamburger-universitat-fur-wirtschaft-und-politik": "Hamburg",
    "international-university-in-germany": "Bruchsal",
    "ist-hochschule-fur-management": "Düsseldorf",
    "iu-internationale-hochschule-gmbh": "Erfurt",
    "karl-schiller-berufskolleg-ksbk": "Dortmund",
    "karlshochschule-international-university": "Karlsruhe",
    "katholische-fachhochschule-norddeutschland": "Osnabrück",
    "katholische-fachhochschule-nordrhein-westfalen": "Cologne",
    "katholische-universitat-eichstatt": "Eichstätt",
    "kirchliche-hochschule-bethel": "Bielefeld",
    "kunstakademie-dusseldorf": "Düsseldorf",
    "muthesius-hochschule-fachhochschule-fur-kunst-und-gestaltung": "Kiel",
    "nordakademie-staatlich-anerkannte-private-fachhochschule-mit": "Elmshorn",
    "ostfalia-hochschule-fur-angewandte-wissenschaften": "Wolfenbüttel",
    "philosophisch-theologische-hochschule-der-salesianer-don-bos": "Benediktbeuern",
    "philosophisch-theologische-hochschule-sankt-georgen": "Frankfurt am Main",
    "philosophisch-theologische-hochschule-vallendar-der-gesellsc": "Vallendar",
    "popakademie-baden-wurttemberg": "Mannheim",
    "private-hanseuniversitat": "Rostock",
    "srh-university-of-applied-sciences": "Berlin",
    "staatlich-anerkannte-fachhochschule-fur-kunsttherapie": "Nürtingen",
    "staatliche-hochschule-fur-musik": "Trossingen",
    "technische-fachhochschule-wildau": "Wildau",
    "technische-hochschule-mittelhessen": "Gießen",
    "theologische-hochschule-friedensau": "Möckern|14",
    "westphalian-university-of-applied-sciences": "Gelsenkirchen",
    "whu-otto-beisheim-school-of-management": "Vallendar",
}

# Universities whose city in universities.json is wrong for the map.
CITY_FIX = {"biberach-university-of-applied-sciences": "Biberach an der Riß"}

# Curated places. Coordinates are approximate (building level); the app links
# to Google Maps / OpenStreetMap with the address for exact directions.
PLACES = [
    # Offices and embassies
    {"id": "bd-embassy-berlin", "category": "office", "name": "Embassy of Bangladesh in Germany", "city": "Berlin",
     "lat": 52.5197, "lon": 13.3223, "address": "Dovestraße 1, 10587 Berlin",
     "details": "Your embassy in Germany: passport renewal, attestation, emergency help and consular services for Bangladeshi citizens. Book or call ahead before visiting."},
    {"id": "de-embassy-dhaka", "category": "office", "name": "German Embassy Dhaka", "city": "Dhaka",
     "lat": 23.7948, "lon": 90.4153, "address": "178 Gulshan Avenue, Gulshan 2, Dhaka 1212, Bangladesh",
     "website": "https://dhaka.diplo.de",
     "details": "Where your student visa journey starts. Appointments and applications go through the Consular Services Portal (CSP); see the visa guide in this app."},
    {"id": "uni-assist-berlin", "category": "office", "name": "uni-assist e.V.", "city": "Berlin",
     "lat": 52.4826, "lon": 13.3654, "address": "Geneststraße 5, 10829 Berlin", "website": "https://www.uni-assist.de",
     "details": "Checks international applications (and issues the VPD) for many German universities. Almost everything is done online through the My assist portal; documents are posted to this address."},
    {"id": "lea-berlin", "category": "office", "name": "Landesamt für Einwanderung (Berlin immigration office)", "city": "Berlin",
     "lat": 52.5378, "lon": 13.3546, "address": "Friedrich-Krause-Ufer 24, 13353 Berlin", "website": "https://www.berlin.de/einwanderung/",
     "details": "Berlin's Ausländerbehörde: residence permits for students living in Berlin. In other cities, use the \"Find Ausländerbehörde\" button on the city card."},
    {"id": "daad-bonn", "category": "office", "name": "DAAD headquarters", "city": "Bonn",
     "lat": 50.7007, "lon": 7.1513, "address": "Kennedyallee 50, 53175 Bonn", "website": "https://www.daad.de",
     "details": "German Academic Exchange Service: scholarships and the official International Programmes database."},
    # Airports
    {"id": "fra", "category": "airport", "name": "Frankfurt Airport (FRA)", "city": "Frankfurt am Main", "lat": 50.0379, "lon": 8.5622,
     "details": "Germany's largest airport and a common arrival point from Dhaka (via Doha, Dubai, Istanbul and others). Long-distance trains leave from the airport's own station."},
    {"id": "muc", "category": "airport", "name": "Munich Airport (MUC)", "city": "Munich", "lat": 48.3538, "lon": 11.7861,
     "details": "Second-largest hub. S-Bahn lines S1 and S8 go to Munich city centre in about 40 minutes."},
    {"id": "ber", "category": "airport", "name": "Berlin Brandenburg Airport (BER)", "city": "Berlin", "lat": 52.3667, "lon": 13.5033,
     "details": "Berlin's airport. Airport Express FEX and regional trains reach Berlin Hbf in about 30 minutes."},
    {"id": "dus", "category": "airport", "name": "Düsseldorf Airport (DUS)", "city": "Düsseldorf", "lat": 51.2895, "lon": 6.7668,
     "details": "Main airport for the Rhine-Ruhr region (Cologne, Essen, Dortmund, Bochum, Duisburg)."},
    {"id": "ham", "category": "airport", "name": "Hamburg Airport (HAM)", "city": "Hamburg", "lat": 53.6304, "lon": 9.9882,
     "details": "S-Bahn S1 reaches Hamburg Hbf in about 25 minutes."},
    {"id": "cgn", "category": "airport", "name": "Cologne Bonn Airport (CGN)", "city": "Cologne", "lat": 50.8659, "lon": 7.1427,
     "details": "Close to Cologne and Bonn, with its own train station."},
    {"id": "str", "category": "airport", "name": "Stuttgart Airport (STR)", "city": "Stuttgart", "lat": 48.6899, "lon": 9.2220,
     "details": "S-Bahn S2 and S3 go to Stuttgart Hbf in under 30 minutes."},
    {"id": "lej", "category": "airport", "name": "Leipzig/Halle Airport (LEJ)", "city": "Leipzig", "lat": 51.4239, "lon": 12.2364,
     "details": "Serves Leipzig and Halle, with fast trains to both city centres."},
    {"id": "nue", "category": "airport", "name": "Nuremberg Airport (NUE)", "city": "Nuremberg", "lat": 49.4987, "lon": 11.0780,
     "details": "U-Bahn U2 reaches Nuremberg Hbf in about 12 minutes; close to Erlangen."},
    {"id": "haj", "category": "airport", "name": "Hannover Airport (HAJ)", "city": "Hanover", "lat": 52.4611, "lon": 9.6851,
     "details": "S-Bahn S5 to Hannover Hbf in under 20 minutes."},
    {"id": "drs", "category": "airport", "name": "Dresden Airport (DRS)", "city": "Dresden", "lat": 51.1328, "lon": 13.7672,
     "details": "S-Bahn S2 to Dresden Hbf in about 25 minutes."},
    {"id": "bre", "category": "airport", "name": "Bremen Airport (BRE)", "city": "Bremen", "lat": 53.0475, "lon": 8.7867,
     "details": "Tram line 6 goes to Bremen Hbf and the university."},
    # Main railway stations
    {"id": "berlin-hbf", "category": "station", "name": "Berlin Hauptbahnhof", "city": "Berlin", "lat": 52.5251, "lon": 13.3694},
    {"id": "hamburg-hbf", "category": "station", "name": "Hamburg Hauptbahnhof", "city": "Hamburg", "lat": 53.5530, "lon": 10.0069},
    {"id": "muenchen-hbf", "category": "station", "name": "München Hauptbahnhof", "city": "Munich", "lat": 48.1402, "lon": 11.5586},
    {"id": "frankfurt-hbf", "category": "station", "name": "Frankfurt (Main) Hauptbahnhof", "city": "Frankfurt am Main", "lat": 50.1070, "lon": 8.6633},
    {"id": "koeln-hbf", "category": "station", "name": "Köln Hauptbahnhof", "city": "Cologne", "lat": 50.9430, "lon": 6.9586},
    {"id": "stuttgart-hbf", "category": "station", "name": "Stuttgart Hauptbahnhof", "city": "Stuttgart", "lat": 48.7840, "lon": 9.1817},
    {"id": "duesseldorf-hbf", "category": "station", "name": "Düsseldorf Hauptbahnhof", "city": "Düsseldorf", "lat": 51.2200, "lon": 6.7942},
    {"id": "dresden-hbf", "category": "station", "name": "Dresden Hauptbahnhof", "city": "Dresden", "lat": 51.0404, "lon": 13.7320},
    {"id": "leipzig-hbf", "category": "station", "name": "Leipzig Hauptbahnhof", "city": "Leipzig", "lat": 51.3455, "lon": 12.3820},
    {"id": "hannover-hbf", "category": "station", "name": "Hannover Hauptbahnhof", "city": "Hanover", "lat": 52.3767, "lon": 9.7410},
    {"id": "nuernberg-hbf", "category": "station", "name": "Nürnberg Hauptbahnhof", "city": "Nuremberg", "lat": 49.4459, "lon": 11.0823},
    {"id": "dortmund-hbf", "category": "station", "name": "Dortmund Hauptbahnhof", "city": "Dortmund", "lat": 51.5178, "lon": 7.4593},
    {"id": "essen-hbf", "category": "station", "name": "Essen Hauptbahnhof", "city": "Essen", "lat": 51.4513, "lon": 7.0142},
    {"id": "bremen-hbf", "category": "station", "name": "Bremen Hauptbahnhof", "city": "Bremen", "lat": 53.0833, "lon": 8.8136},
    {"id": "aachen-hbf", "category": "station", "name": "Aachen Hauptbahnhof", "city": "Aachen", "lat": 50.7678, "lon": 6.0912},
    {"id": "karlsruhe-hbf", "category": "station", "name": "Karlsruhe Hauptbahnhof", "city": "Karlsruhe", "lat": 48.9935, "lon": 8.4020},
    {"id": "mannheim-hbf", "category": "station", "name": "Mannheim Hauptbahnhof", "city": "Mannheim", "lat": 49.4794, "lon": 8.4699},
    {"id": "darmstadt-hbf", "category": "station", "name": "Darmstadt Hauptbahnhof", "city": "Darmstadt", "lat": 49.8725, "lon": 8.6297},
    {"id": "magdeburg-hbf", "category": "station", "name": "Magdeburg Hauptbahnhof", "city": "Magdeburg", "lat": 52.1301, "lon": 11.6273},
]
STATION_TEXT = ("Main railway station (Hauptbahnhof). Regional trains are covered by the Deutschlandticket "
                "(often included in or discounted with the semester ticket); ICE/IC trains need a separate ticket.")

# Rough monthly rent for a room in a shared flat (WG), in euros, 2025/26.
# Estimates from public student-housing surveys; real offers vary a lot.
CITY_GUIDES = {
    "Munich": (750, "Top technical universities (TUM, LMU) and big industry; the most expensive student city."),
    "Frankfurt am Main": (680, "Finance hub with Goethe University and Frankfurt UAS; Germany's biggest airport is 15 minutes away."),
    "Berlin": (650, "The capital: huge choice of universities, startups and English-speaking jobs; flats are hard to find, start early."),
    "Hamburg": (620, "Port city with TU Hamburg, University of Hamburg and HAW; strong logistics and media jobs."),
    "Stuttgart": (610, "Car and engineering industry (Bosch, Mercedes, Porsche) around University of Stuttgart."),
    "Cologne": (600, "Lively Rhine city with the University of Cologne and TH Köln; well connected to the whole Ruhr area."),
    "Heidelberg": (560, "Germany's oldest university; small, historic and research-heavy."),
    "Darmstadt": (570, "TU Darmstadt and h_da; IT and engineering, close to Frankfurt."),
    "Freiburg im Breisgau": (560, "Sunny, green university town near France and Switzerland."),
    "Düsseldorf": (550, "State capital of NRW with fashion, telecom and Japanese business community."),
    "Bonn": (530, "Former capital with the University of Bonn, the DAAD and many UN offices."),
    "Mainz": (520, "Johannes Gutenberg University; easy trips to Frankfurt and Wiesbaden."),
    "Karlsruhe": (520, "KIT, one of Germany's strongest technical universities; affordable for the south."),
    "Münster": (520, "Classic bicycle-filled student city with a large university."),
    "Nuremberg": (500, "Technische Hochschule Nürnberg and a short ride to FAU Erlangen."),
    "Erlangen": (480, "FAU Erlangen-Nürnberg and Siemens Healthineers; compact student town."),
    "Ulm": (480, "University of Ulm and THU; medicine, physics and engineering."),
    "Hanover": (480, "Leibniz University Hannover and Hochschule Hannover; trade-fair city."),
    "Aachen": (470, "RWTH Aachen, a top engineering school, on the border with Belgium and the Netherlands."),
    "Bremen": (450, "University of Bremen, Jacobs/Constructor University and aerospace industry."),
    "Würzburg": (450, "Julius-Maximilians University; wine region in northern Bavaria."),
    "Göttingen": (450, "Georg-August University; a typical small German university town."),
    "Kiel": (430, "Kiel University and maritime research on the Baltic Sea."),
    "Dresden": (420, "TU Dresden (excellence university) and microchip industry; affordable for a big city."),
    "Leipzig": (420, "Fast-growing, creative and still fairly affordable; Leipzig University and HTWK."),
    "Dortmund": (420, "TU Dortmund and FH Dortmund; part of the Ruhr area with cheap rents."),
    "Passau": (400, "Small university town on three rivers at the Austrian border."),
    "Bochum": (400, "Ruhr University Bochum; cheap living in the Ruhr area."),
    "Essen": (400, "University of Duisburg-Essen; central Ruhr location."),
    "Duisburg": (380, "University of Duisburg-Essen; one of the cheapest big cities in the west."),
    "Jena": (400, "Friedrich Schiller University and optics/photonics industry (Zeiss)."),
    "Rostock": (400, "University of Rostock, near the Baltic Sea."),
    "Saarbrücken": (400, "Saarland University, known for computer science; next to France."),
    "Kaiserslautern": (380, "RPTU Kaiserslautern-Landau and Hochschule Kaiserslautern; low costs."),
    "Paderborn": (380, "Paderborn University, strong in computer engineering."),
    "Siegen": (370, "University of Siegen; quiet and affordable."),
    "Magdeburg": (340, "Otto von Guericke University; popular with international engineering students for low costs."),
    "Cottbus": (320, "BTU Cottbus-Senftenberg; very affordable, close to Berlin."),
    "Chemnitz": (300, "TU Chemnitz; among the cheapest university cities in Germany."),
    "Ilmenau": (300, "TU Ilmenau; small technical university town in Thuringia."),
    "Clausthal-Zellerfeld": (300, "TU Clausthal in the Harz mountains; small and quiet."),
}
# Towns missing from the GeoNames cities500 list: (lat, lon, admin1 code, population)
EXTRA_COORDS = {"Oestrich-Winkel": (50.0064, 8.0189, "05", 11500)}
NAME_ALIASES = {"Munich": "München", "Cologne": "Köln", "Nuremberg": "Nürnberg", "Hanover": "Hannover"}


def norm(s: str) -> str:
    s = unicodedata.normalize("NFKD", s).encode("ascii", "ignore").decode().lower()
    return re.sub(r"[^a-z0-9]+", " ", s).strip()


def state_code(name):
    return STATE_ALIASES.get(unicodedata.normalize("NFKD", (name or "")).encode("ascii", "ignore").decode().lower().strip())


def main():
    try:
        import geonamescache  # noqa: F401
        from importlib.resources import files
        cities_file = files("geonamescache") / "data" / "cities500.json"
    except ImportError:
        sys.exit("pip install geonamescache")
    all_cities = json.loads(cities_file.read_text(encoding="utf-8"))
    de = [c for c in all_cities.values() if c["countrycode"] == "DE"]
    index = {}
    for c in de:
        keys = {norm(c["name"])} | {norm(a) for a in c.get("alternatenames", []) if a}
        for k in keys - {""}:
            index.setdefault(k, []).append(c)

    def find(city, state=None):
        if "|" in city:
            city, state_hint = city.split("|")
        else:
            state_hint = state_code(state)
        if city in EXTRA_COORDS:
            lat, lon, code, pop = EXTRA_COORDS[city]
            return city, {"geonameid": city, "latitude": lat, "longitude": lon, "admin1code": code, "population": pop}
        cands = index.get(norm(city)) or (index.get(norm(NAME_ALIASES[city])) if city in NAME_ALIASES else None) or []
        # Exact main-name matches first, then same state, then the biggest place.
        cands = sorted(cands, key=lambda c: (norm(c["name"]) != norm(city) and norm(c["name"]) != norm(NAME_ALIASES.get(city, "")),
                                             state_hint is not None and c["admin1code"] != state_hint,
                                             -c["population"]))
        return city, (cands[0] if cands else None)

    # Cities are keyed by GeoNames place so "Köln" and "Cologne" become one pin.
    cities, names, uni_loc, missing = {}, {}, {}, []

    def add_city(name, geo):
        key = geo.get("geonameid") or name
        if key not in cities:
            cities[key] = {"name": name, "state": STATES.get(geo["admin1code"], ""),
                           "lat": round(geo["latitude"], 4), "lon": round(geo["longitude"], 4),
                           "population": geo["population"], "universities": 0}
        names.setdefault(key, []).append(name)
        return key

    def locate(raw, state):
        name, geo = find(raw, state)
        if not geo:
            # "Wedel (Holstein)", "Merseburg / Saale", "Weiden in der Oberpfalz"
            simple = re.split(r"\s*[(/]|\s+(?:in der|in|am|an der)\s+", raw.split("|")[0])[0].strip()
            if simple != raw:
                name, geo = find(simple, state)
        return name, geo

    seen = set()
    for f in UNI_FILES:
        for u in json.loads(f.read_text(encoding="utf-8"))["universities"]:
            raw = CITY_FIX.get(u["id"]) or u.get("city") or CITY_FOR_UNI.get(u["id"])
            if not raw:
                missing.append(u["name"])
                continue
            name, geo = locate(raw, u.get("state"))
            if not geo:
                missing.append(f"{u['name']} ({raw})")
                continue
            key = add_city(name, geo)
            if u["id"] not in seen:
                seen.add(u["id"])
                cities[key]["universities"] += 1
            uni_loc[u["id"]] = key

    for name, (rent, about) in CITY_GUIDES.items():
        _, geo = find(name)
        if not geo:
            missing.append(f"guide city {name}")
            continue
        key = add_city(name, geo)
        cities[key]["rent"] = rent
        cities[key]["about"] = about

    # Display name: the guide's English name if there is one, else the most used spelling.
    for key, c in cities.items():
        options = names[key]
        guide = [n for n in options if n in CITY_GUIDES]
        c["name"] = guide[0] if guide else max(set(options), key=options.count)
    uni_loc = {uid: cities[key]["name"] for uid, key in uni_loc.items()}
    cities = {c["name"]: c for c in cities.values()}

    for p in PLACES:
        if p["category"] == "station":
            p.setdefault("details", STATION_TEXT)

    out = {
        "note": ("University pins sit on the city centre, not the exact campus. Place coordinates are approximate; "
                 "use the directions button for the exact address. Rents are rough 2025/26 estimates for a room in a shared flat."),
        "attribution": "City coordinates: GeoNames (CC BY 4.0). Map tiles: © OpenStreetMap contributors (ODbL).",
        "cities": sorted(cities.values(), key=lambda c: c["name"]),
        "universityCity": dict(sorted(uni_loc.items())),
        "places": PLACES,
    }
    text = json.dumps(out, ensure_ascii=False, indent=1) + "\n"
    for path in OUT_FILES:
        path.write_text(text, encoding="utf-8")
    print(f"{len(cities)} cities, {len(uni_loc)} universities located, {len(PLACES)} places")
    if missing:
        print("Not located:", *missing, sep="\n  ")


if __name__ == "__main__":
    main()

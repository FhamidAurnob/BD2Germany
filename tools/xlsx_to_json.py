"""Convert tools/programs_template.xlsx into app/src/main/assets/programs.json.

Usage (from the project folder):  python tools/xlsx_to_json.py
Needs: pip install openpyxl
"""
import json
import sys
from pathlib import Path

from openpyxl import load_workbook

ROOT = Path(__file__).resolve().parent.parent
SRC = ROOT / "tools" / "programs_template.xlsx"
OUT = ROOT / "app" / "src" / "main" / "assets" / "programs.json"
REQUIRED = ["id", "university", "city", "state", "uniType", "name", "degree", "field", "language", "intakes",
            "uniAssist", "tuitionPerSemester", "semesterContribution", "durationSemesters", "ects", "requirements", "website"]


def blank(v):
    return v is None or (isinstance(v, str) and not v.strip())


def main():
    ws = load_workbook(SRC, data_only=True)["Programs"]
    rows = list(ws.iter_rows(values_only=True))
    header = [str(h).strip() for h in rows[0]]
    programs, errors, ids = [], [], set()
    for n, row in enumerate(rows[2:], start=3):  # row 2 holds column descriptions
        r = dict(zip(header, row))
        if all(blank(v) for v in r.values()):
            continue
        missing = [k for k in REQUIRED if blank(r.get(k))]
        if missing:
            errors.append(f"Row {n}: missing {', '.join(missing)}")
            continue
        pid = str(r["id"]).strip()
        if pid in ids:
            errors.append(f"Row {n}: duplicate id {pid}")
            continue
        ids.add(pid)
        intakes = [i.strip() for i in str(r["intakes"]).split(",") if i.strip()]
        if not set(intakes) <= {"Winter", "Summer"} or r["degree"] not in ("Bachelor", "Master"):
            errors.append(f"Row {n}: intakes must be Winter/Summer and degree Bachelor/Master")
            continue
        num = lambda k: None if blank(r.get(k)) else float(r[k])
        programs.append({
            "id": pid, "university": r["university"], "city": r["city"], "state": r["state"], "uniType": r["uniType"],
            "name": r["name"], "degree": r["degree"], "field": r["field"], "language": r["language"], "intakes": intakes,
            "winterDeadline": None if blank(r.get("winterDeadline")) else str(r["winterDeadline"]),
            "summerDeadline": None if blank(r.get("summerDeadline")) else str(r["summerDeadline"]),
            "ieltsMin": num("ieltsMin"),
            "germanLevel": None if blank(r.get("germanLevel")) else str(r["germanLevel"]),
            "competitiveGrade": num("competitiveGrade"),
            "uniAssist": str(r["uniAssist"]).strip().upper() in ("TRUE", "1", "YES"),
            "tuitionPerSemester": int(float(r["tuitionPerSemester"])),
            "semesterContribution": int(float(r["semesterContribution"])),
            "durationSemesters": int(float(r["durationSemesters"])),
            "ects": int(float(r["ects"])),
            "requirements": str(r["requirements"]).strip(),
            "website": str(r["website"]).strip(),
            "lastChecked": None if blank(r.get("lastChecked")) else str(r["lastChecked"])[:10],
        })
    if errors:
        print("Not converted. Fix these rows first:\n" + "\n".join(errors))
        sys.exit(1)
    note = ("Compiled from universities' own websites. Deadlines, fees and requirements change every year: "
            "always confirm on the official page.")
    OUT.write_text(json.dumps({"note": note, "programs": programs}, ensure_ascii=False, indent=1), encoding="utf-8")
    print(f"Wrote {len(programs)} programs to {OUT}")


if __name__ == "__main__":
    main()

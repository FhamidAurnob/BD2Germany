<div align="center">

# 🇧🇩 ✈️ 🇩🇪 BD2Germany

**Your pocket guide from Bangladesh to a German university.**

Search programs, check requirements, calculate your VPD, match your ECTS, track your applications
and translate German on the spot: all in one free Android app.

![Version](https://img.shields.io/badge/version-0.3.0-0A7E3E?style=for-the-badge)
![Platform](https://img.shields.io/badge/platform-Android%208.0%2B-3DDC84?style=for-the-badge&logo=android&logoColor=white)
![Kotlin](https://img.shields.io/badge/Kotlin-2.1-7F52FF?style=for-the-badge&logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-4285F4?style=for-the-badge&logo=jetpackcompose&logoColor=white)
![ML Kit](https://img.shields.io/badge/ML%20Kit-on--device-FF6F00?style=for-the-badge&logo=google&logoColor=white)
![Status](https://img.shields.io/badge/status-pilot-F4B400?style=for-the-badge)

*Made by Fhamid*

[Features](#-features) · [Website](#-website) · [Screenshots](#-screenshots) · [Getting started](#-getting-started) · [Data & sources](#-data--sources) · [Project structure](#-project-structure) · [Roadmap](#-roadmap)

</div>

---

## 📖 About

Thousands of students from Bangladesh apply to German universities every year, and most of them piece the process
together from Facebook groups, blogs and dozens of browser tabs. **BD2Germany** puts the whole journey in one place,
for **bachelor's and master's** applicants in **every subject**, from engineering and business to law, psychology,
public health and the humanities.

- 🆓 **Free** and works **offline** for almost everything
- 🔒 **Private**: accounts, saved programs and applications stay on the phone
- 🇧🇩 **Built for Bangladesh**: Bangladeshi grading (CGPA /4, GPA /5, percentage), credits and Bangla translations

---

## ✨ Features

### 🎓 Plan your studies

| | Feature | What it does |
|---|---|---|
| 🔎 | **Find programs** | 2266 starter programs at 212 universities in 21 fields. Filter by degree, winter/summer intake, field and tuition-free; save favourites and open a detail page for each. |
| 🏛️ | **Universities** | Directory of 321 German higher-education institutions with city, state, type and website, linked to their programs. |
| 🗺️ | **Germany map** | Interactive OpenStreetMap of every university city, the Bangladesh embassy, uni-assist, immigration office, airports and main stations, with your GPS position, a public transport layer (bus, tram, U-Bahn, S-Bahn and train lines from ÖPNVKarte), "How to get there" routes by public transport, nearest universities, city rent estimates with a budget filter, and one-tap search for the Ausländerbehörde, Bürgeramt, halal food and more. |
| 🧮 | **VPD calculator** | Converts your grade to the German scale with the modified Bavarian formula, shown on an animated gauge. |
| 📐 | **ECTS matcher** | Converts Bangladeshi credits to ECTS and checks them against a program's subject requirements. |
| 📊 | **Admission chances** | A transparent, rule-based estimate for each master's program, so you can see *why* a chance is high or low. |
| 🌐 | **DAAD search** | Opens the official DAAD International Programmes database in an in-app browser. |

### 🧭 Get through the process

| | Feature | What it does |
|---|---|---|
| 📚 | **Step-by-step guides** | 10 guides: roadmap, bachelor's route, master's route, uni-assist, language tests, blocked account, visa, the CSP visa portal and arrival. |
| ✅ | **Document checklist** | Tick off documents as you collect them; your ticks are remembered. |
| 🗂️ | **My applications** | Your own tracker: favourites, status (shortlisted → admitted), a 9-step checklist, deadline and notes per application. |

### 🗣️ Live in Germany

| | Feature | What it does |
|---|---|---|
| 📷 | **Live translator** | German → English or Bangla by **typing**, **listening** (speech recognition) or **camera / photo** (text recognition). Runs on-device with Google ML Kit: a ~30 MB language pack downloads once, then it works offline. |
| 💬 | **German for daily life** | 166 everyday phrases in 17 situations (hotel, flat hunting, offices, bank, university, job interview, doctor, emergencies and more), each with pronunciation, English, Bangla and a 🔊 speaker button. |

### 👤 And also

- ✈️ **Animated start screen**: a plane flies from Bangladesh to Germany across a twinkling night sky
- 🔐 **Login / register** with salted and hashed passwords stored on the phone, or continue as a **guest**
- ℹ️ **About** screen with credits, data sources, privacy notes and the disclaimer

---

## 🌐 Website

BD2Germany also runs in the browser, with the same features: program search, universities, VPD and ECTS
calculators, admission chances, guides and checklists, German phrases, the translator and My applications.

- **Code:** [`docs/`](docs/): plain HTML, CSS and JavaScript, no build step. Data is in `docs/data/`.
- **Hosting:** free on [Netlify](https://www.netlify.com/). `netlify.toml` tells Netlify to publish the `docs/`
  folder with no build step. Connect the repository once (*Add new site → Import an existing project → GitHub →
  BD2Germany*), keep the detected settings and deploy; every push to `main` then updates the site.
  GitHub Pages works too (*Settings → Pages → branch `main`, folder `/docs`*).
- **Try it locally:** run `python -m http.server` inside `docs/` and open http://localhost:8000.
- **Translator on the web:** Chrome's on-device Translator where the browser supports it, otherwise the free
  MyMemory service (limited per day). Voice input uses the browser's speech recognition (Chrome or Edge);
  camera and photo text reading uses Tesseract.js in the browser.
- **Your data:** saved programs, checklist ticks and applications are kept in the browser's local storage. There are no accounts.
- The website uses only the starter program list (176 programs) and the Hipolabs/GeoNames university list; it links
  to the DAAD database but contains no DAAD data. When you update program data, copy the new file to `docs/data/programs.json`.

---

## 📱 Screenshots

> 🚧 Screenshots are coming soon. To add them, save PNGs in `docs/screenshots/` with the names below
> and replace each placeholder cell with `<img src="docs/screenshots/NAME.png" width="220">`.

| Splash | Home | Find programs | Program detail |
|:---:|:---:|:---:|:---:|
| `splash.png` | `home.png` | `programs.png` | `program-detail.png` |
| **VPD calculator** | **Admission chances** | **Translator** | **Phrasebook** |
| `vpd.png` | `chances.png` | `translator.png` | `phrases.png` |

---

## 🚀 Getting started

### Requirements

| Tool | Version |
|---|---|
| Android Studio | Ladybug (2024.2) or newer |
| JDK | 17 |
| Android SDK | compileSdk / targetSdk 35 |
| Device | Android 8.0 (API 26) or newer, phone or emulator |

The Gradle wrapper (Gradle 8.11.1, AGP 8.7.3) is included, so you don't need to install Gradle.

### Build and run

**Android Studio (easiest)**

1. `File → Open` and pick the project folder.
2. Wait for the Gradle sync to finish.
3. Choose a device or emulator and press ▶ **Run**.

**Command line**

```bash
git clone https://github.com/FhamidAurnob/BD2Germany.git
cd BD2Germany

# Windows
gradlew.bat assembleDebug
# macOS / Linux
./gradlew assembleDebug

# Install on a connected phone (USB debugging on)
./gradlew installDebug
```

The debug APK ends up in `app/build/outputs/apk/debug/app-debug.apk`.

### Run the tests

```bash
./gradlew test
```

Unit tests for the grade converter, ECTS calculator and chance estimator live in `app/src/test/`.

> 💡 The translator needs Google Play services on the device and an internet connection the first time,
> to download the ML Kit language packs.

---

## 🗃️ Data & sources

> ⚠️ **Please read before relying on the data.**
> The program list is a set of **unverified starter estimates**. Requirements, deadlines, fees and intakes change
> every year. **Always confirm the details on the university's own website** before you apply.

| File | Contents | Source |
|---|---|---|
| `app/src/main/assets/programs.json` | 176 programs, 67 universities, 21 fields | Starter estimates, **not verified** |
| `app/src/main/assets/universities.json` | 321 institutions with city, state, type, website | [Hipolabs university-domains-list](https://github.com/Hipo/university-domains-list) (MIT) + [GeoNames](https://www.geonames.org/) (CC BY 4.0). Cities are matched from names automatically, so a few are missing. |
| `app/src/main/assets/map.json` | City coordinates, student places, rent estimates (also `docs/data/map.json`) | City coordinates from [GeoNames](https://www.geonames.org/) (CC BY 4.0); places and rents curated, approximate. Rebuild with `python tools/build_map_data.py`. Map tiles © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors; public transport tiles by [ÖPNVKarte](https://www.öpnvkarte.de) / memomaps.de (CC BY-SA). |
| `app/src/main/assets/phrases.json` | 166 phrases in 17 situations | Written for this app |

**About DAAD:** BD2Germany does **not** use, store or copy any data from the DAAD database. The app only **links** to
the official [DAAD International Programmes](https://www.daad.de/international-programmes) search, which opens in an
in-app browser.

### ✏️ Updating the program list

You can maintain programs in a spreadsheet instead of editing JSON by hand:

1. Fill in `tools/programs_template.xlsx` (sheet **Programs**; row 2 explains each column).
2. Convert it:
   ```bash
   pip install openpyxl
   python tools/xlsx_to_json.py
   ```
3. The script checks required fields and duplicate IDs, then writes `app/src/main/assets/programs.json`.

---

## 🏗️ Project structure

```text
app/src/main/
├── assets/                    # programs.json, universities.json, phrases.json
└── java/com/bd2germany/app/
    ├── data/                  # repositories: programs, universities, phrases, guides,
    │                          #   applications, auth, translation engine
    ├── domain/                # GradeConverter (VPD), EctsCalculator, ChanceEstimator
    ├── navigation/            # AppNavGraph
    └── ui/                    # one package per screen (splash, auth, home, programs,
                               #   universities, vpd, ects, chances, guides, applications,
                               #   translator, phrases, web, about) + components & theme
tools/                         # programs_template.xlsx + xlsx_to_json.py
```

### Tech stack

| Layer | Choice |
|---|---|
| Language | Kotlin 2.1 |
| UI | Jetpack Compose, Material 3, Navigation Compose |
| Architecture | ViewModels + repositories, data bundled as JSON assets |
| Translation | Google ML Kit Translate + Text Recognition, Android speech recognition |
| Speech | Android Text-to-Speech (German) |
| Map | osmdroid (app) and Leaflet (website) with OpenStreetMap tiles; no API key |
| Storage | On-device only; no backend, no tracking |

---

## 🗺️ Roadmap

- [x] Program search, university directory, VPD and ECTS calculators
- [x] Guides, document checklist and CSP visa portal walkthrough
- [x] On-device translator (text, voice, camera)
- [x] Admission chance checker and My applications tracker
- [x] German daily-life phrasebook
- [ ] Verify the program data with official university sources
- [ ] Pilot with Bangladeshi students and collect feedback
- [ ] Optional cloud sync for accounts
- [ ] Bangla interface

---

## ⚖️ Disclaimer

BD2Germany is an independent student project. It is **not affiliated** with DAAD, uni-assist, the German Embassy in
Dhaka or any university. The information is provided to help with planning and may be out of date or incomplete;
official sources always take priority. Admission chance estimates are a rough guide, not a prediction.

<div align="center">

---

Made with ❤️ for Bangladeshi students by **Fhamid**

⭐ If this app helps you, star the repo!

</div>

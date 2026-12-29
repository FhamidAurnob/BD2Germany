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
- 🔒 **Private**: works without an account, and then everything stays on the phone; an optional account syncs it with the website
- 🇧🇩 **Built for Bangladesh**: Bangladeshi grading (CGPA /4, GPA /5, percentage), credits and Bangla translations

---

## ✨ Features

### 🎓 Plan your studies

| | Feature | What it does |
|---|---|---|
| 🔎 | **Find programs** | 2266 starter programs at 212 universities in 21 fields. Filter by degree, winter/summer intake, field and tuition-free; save favourites and open a detail page for each. |
| 🧭 | **Programme finder** | Enter your CGPA, credits and IELTS or TOEFL score and see which programs' stated requirements you meet, what is missing and what is unknown. Filter by subject, semester, public or private, and tuition. |
| ⏰ | **Deadline tracker** | Opening dates, uni-assist and direct deadlines for non-EU applicants, with countdown, month calendar and reminders (phone notifications in the app, a calendar file on the website). |
| 🏛️ | **Universities** | Directory of 321 German higher-education institutions with city, state, type and website, linked to their programs. |
| 🗺️ | **Germany map** | Interactive OpenStreetMap of every university city, the Bangladesh embassy, uni-assist, immigration office, airports and main stations, with your GPS position, a public transport layer (bus, tram, U-Bahn, S-Bahn and train lines from ÖPNVKarte), "How to get there" routes by public transport, nearest universities, city rent estimates with a budget filter, and one-tap search for the Ausländerbehörde, Bürgeramt, halal food and more. |
| 🧮 | **VPD calculator** | Converts your grade to the German scale with the modified Bavarian formula, shown on an animated gauge. |
| 📐 | **ECTS matcher** | Converts Bangladeshi credits to ECTS and checks them against a program's subject requirements. |
| 📊 | **Admission chances** | A transparent, rule-based estimate for each master's program, so you can see *why* a chance is high or low. |
| 💶 | **Germany cost calculator** | Full budget in taka and euros: applications, uni-assist, visa, blocked account, insurance, flight, first accommodation and semester contribution. Every amount can be changed, and each official fee links its source. |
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

- **Code:** [`docs/`](docs/): plain HTML, CSS and JavaScript. Data is in `docs/data/`.
- **Hosting:** free on [Netlify](https://www.netlify.com/). `netlify.toml` tells Netlify to publish the `docs/`
  folder after the build steps listed there. It needs the environment variable `DATA_KEY`. Connect the repository once (*Add new site → Import an existing project → GitHub →
  BD2Germany*), keep the detected settings and deploy; every push to `main` then updates the site.
  GitHub Pages doesn't work, because only the Netlify build can unlock the lists.
- **Pages for Google:** Netlify also runs `tools/build_seo_pages.mjs`, which writes `/programs/<id>/` for each programme
  and `sitemap.xml`. Programmes without a checked official source are labelled "Not verified yet", and DAAD listings show their source and leave unknown details blank.
- **Accounts:** optional sign-in and sync with Firebase. The project's web config is in
  `docs/js/firebase-config.js`; after changing the rules, publish `firebase/firestore.rules` in the Firebase console. The rules decide who may read and
  write what; `cd firebase && npm install && npm test` checks them (needs Java 25). `docs/js/account.js` is the sign-in page, `docs/js/sync.js` how two devices are combined.
  The Android app uses the same accounts and data (`app/.../data/account`, `data/auth/OnlineAuthRepository.kt`, rules in `domain/SyncRules.kt`);
  change `sync.js` and `SyncRules.kt` together. "Continue with Google" in the app works only for APKs whose signing key is registered:
  Firebase console > Project settings > Your apps > Android app `com.bd2germany.app` > SHA-1 fingerprint. Add the new SHA-1 there if the signing key ever changes.
- **Admin dashboard (`#/admin`):** admins edit, add or hide programmes and answer students' mistake reports. An admin is an account
  with a document `admins/<user id>`, added by hand in the Firebase console. Edits are saved as drafts in Firestore and laid over
  `programs.json` and `program-details.json` during the Netlify build once published (`tools/apply_admin_edits.mjs`), so they reach the site
  and the app's data without changing the files in this repository. An edited programme keeps the admin's version even if the
  file changes later; "Remove my changes" goes back to the file.
- **Look:** colours, light and dark mode are variables at the top of `docs/css/style.css`; the menu is `docs/js/nav.js`; shared
  parts (icons, page header, long lists) are in `docs/js/ui.js`. When you replace a data file, set its date in
  `docs/data/updated.json`, which the homepage shows as "Updated".
- **The app has the same look:** its colours are in `app/src/main/java/com/bd2germany/app/ui/theme/Color.kt`, a copy of the
  variables in `style.css`, and follow the phone's light or dark mode. Change both together.
- **Try it locally:** unlock the lists (`node tools/data_lock.mjs unlock`), run `python -m http.server` inside `docs/` and open http://localhost:8000.
- **Translator on the web:** Chrome's on-device Translator where the browser supports it, otherwise the free
  MyMemory service (limited per day). Voice input uses the browser's speech recognition (Chrome or Edge);
  camera and photo text reading uses Tesseract.js in the browser.
- **Your data:** saved programs, checklist ticks and applications are kept in the browser's local storage. Students who sign in also have them in their account.
- The website lists 126 starter programs with estimated details, plus 2,140 program names and links from the DAAD
  International Programmes database, and the Hipolabs/GeoNames university list. It is free for everyone. The lists are encrypted in this repository, see [Locked lists](#-locked-lists).

---

### Study assistant

The assistant page (`docs/js/assistant.js`) calls `/api/assistant`, a Netlify Function in `netlify/functions/`.

- **Confirmed vs guidance:** the AI only picks facts from `docs/data/official-facts.json`. The page prints the stored fact
  with its source and date, so the AI can't word a "confirmed" requirement itself. Everything else is marked as guidance.
- **Turn on the AI:** in Netlify, open *Project configuration → Environment variables* and add `CLOUDFLARE_ACCOUNT_ID` and
  `CLOUDFLARE_AI_TOKEN` (a token with only the Workers AI permission), then redeploy. `BD2G_GROQ_KEY` (Groq) also works,
  alone or as a backup. **Never put a key in this repository.** Without a key, the page shows matching facts and guides.
  Open `/api/assistant` on the site to see whether it is on and which setting is missing.
- **In the app:** the assistant screen (`ui/assistant/`) uses the same `/api/assistant`. Its search and privacy rules are a copy of
  `docs/js/assistant-core.js` in `domain/AssistantSearch.kt`; change both together.
- **Update a fact:** read its source page, edit the text in `docs/data/official-facts.json` and change `checked` to today's date.
  Netlify sends the file to installed apps too. Copy it to `app/src/main/assets/` so that new installs start with it.
- **Programmes:** DAAD programmes are used with DAAD's agreement: always name DAAD as the source and link its database. Entries from mygermanuniversity.com are never sent to the AI.
- **Tests:** `node tools/data_lock.mjs unlock`, then `node --test tools/*.test.mjs`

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
| `programs.json` 🔒 | 176 starter programs, plus names and links from DAAD | Starter estimates, **not verified** |
| `program-details.json` 🔒 | Checked deadlines, fees and requirements, each with a source link and the date it was read | University pages, read by hand; entries with `"origin": "daad"` come from DAAD via `tools/collect_daad.mjs` |
| `universities.json` 🔒 | 321 institutions with city, state, type, website | [Hipolabs university-domains-list](https://github.com/Hipo/university-domains-list) (MIT) + [GeoNames](https://www.geonames.org/) (CC BY 4.0). Cities are matched from names automatically, so a few are missing. |
| `map.json` 🔒 | City coordinates, student places, rent estimates | City coordinates from [GeoNames](https://www.geonames.org/) (CC BY 4.0); places and rents curated, approximate. Rebuild with `python tools/build_map_data.py`. Map tiles © [OpenStreetMap](https://www.openstreetmap.org/copyright) contributors; public transport tiles by [ÖPNVKarte](https://www.öpnvkarte.de) / memomaps.de (CC BY-SA). |
| `app/src/main/assets/phrases.json` | 166 phrases in 17 situations | Written for this app |
| `app/src/main/assets/guides.json` | The step-by-step guides (visa, CSP, money, transport, ...) | Written for this app; each guide links its official source |
| `app/src/main/assets/costs.json` | Exchange rate, official fees and estimates for the cost calculator (app **and** website) | Each line names its source, link and the date it was checked |
| `app/src/main/assets/official-facts.json` | Official facts for the study assistant (copy of `docs/data/official-facts.json`, edit that one) | Each fact names its source, link and the date it was read |

**About DAAD:** 2,140 of the listed programs carry names and links from the official
[DAAD International Programmes](https://www.daad.de/international-programmes) database, used with DAAD's permission. Keep the DAAD
credit and link wherever these programs are shown. BD2Germany is free for everyone and is not affiliated with DAAD. The app and website also link to the DAAD search itself.

### 🔒 Locked lists

The files marked 🔒 are in this repository only as encrypted copies in `data/locked/`. The Netlify build, the Release APK
workflow and Android Studio open them with a key. The website and the app still show the lists to everyone who uses them;
this only hides the files on GitHub.

- **The key** is 44 characters. It is saved as `DATA_KEY` in two places: GitHub (*Settings > Secrets and variables > Actions*) and
  Netlify (*Project configuration > Environment variables*). On your PC, save it as `data-key.txt` in the project folder; Git ignores
  that file. **Never commit or post the key, and keep a backup:** without it the locked files can't be opened.
- **To edit a list** (needs [Node.js](https://nodejs.org/)):
  ```bash
  node tools/data_lock.mjs unlock   # writes the readable files to docs/data/ and tools/
  # edit them
  node tools/data_lock.mjs lock     # updates data/locked/; commit that folder and push
  ```
  The readable files are in `.gitignore`, so they can't be committed by accident. After `git pull`, run `unlock` again.
- **Pull requests** that touch the lists are checked on GitHub with the key (`.github/workflows/check-lists.yml`).
- **Without the key** the Netlify deploy and the app release stop with a message, and the website and app stay as they were.

### 💶 Updating fees and the exchange rate

Edit `app/src/main/assets/costs.json` on GitHub and commit to `main`. Netlify copies it to the website
(`docs/data/costs.json`) and sends it to installed apps, so no new APK is needed.

- `rate.bdtPerEur` is the exchange rate; `amount` and `count` on each line are the suggested values.
- `first` is a different price for the first unit (uni-assist), `base` a one-off fee on top (blocked account set-up).
- When you change an official amount, check the page in `url` and update `checked` and the `updated` date at the top.

### ✏️ Updating the program list

You can maintain programs in a spreadsheet instead of editing JSON by hand:

1. Unlock the lists (see above) and fill in `tools/programs_template.xlsx` (sheet **Programs**; row 2 explains each column).
2. Convert it:
   ```bash
   pip install openpyxl
   python tools/xlsx_to_json.py
   ```
3. The script checks required fields and duplicate IDs, then writes `docs/data/programs.json`. This **replaces the whole list**
   with the spreadsheet's rows, so check the result before you lock and commit it.

### ✏️ Updating deadlines, fees and requirements

The programme finder and the deadline tracker read `program-details.json`. Anything missing there is shown as unknown.

- **By hand:** unlock the lists, edit `docs/data/program-details.json`, set `source` and `lastChecked`, and lock again.
  `lastChecked` is the day someone read the live page, and students see it as "Checked", so change it only after opening the page.
  If you could only read a saved copy (a search or archive copy), add `"savedCopy": true`; the site then says so instead of "Checked".
  Dates are `MM-DD`; `year` is the year the semester starts and is only set when the university's page names that intake.
- **From DAAD:** `node tools/collect_daad.mjs` reads the pages of all DAAD programs (about an hour). Unlock before and lock afterwards. It never
  changes entries checked by hand, and writes nothing if DAAD is offline or its pages have changed. Try `--limit 20 --dry-run` first.
- **Check** (with the lists unlocked)**:** `node --test tools/*.test.mjs`

---

### 📈 Usage and errors

`docs/js/usage.js` counts page views and errors on the live website with [GoatCounter](https://www.goatcounter.com): free, no cookies.
The numbers are at [bd2germany.goatcounter.com](https://bd2germany.goatcounter.com); set `SITE_CODE` to `null` to stop counting. Errors appear in the page list as
`error: <what happened> (<file>:<line>)`. The admin page, search words and anything students type are never sent.
Build errors are in Netlify's deploy log, and the assistant's errors under *Logs > Functions*.

### ✉️ Reminder emails

Signed-in students can get an email 30, 14, 7 and 1 days before their deadlines. `.github/workflows/reminder-emails.yml` runs
`tools/reminders/send.mjs` every morning (08:17 in Bangladesh). Until the secrets below exist it does nothing. One-time setup:

1. **Gmail:** create a Gmail account only for BD2Germany, turn on 2-Step Verification, then create an
   [app password](https://myaccount.google.com/apppasswords). Gmail allows 500 emails a day.
2. **Database key:** in [Google Cloud > Service accounts](https://console.cloud.google.com/iam-admin/serviceaccounts?project=bd2germany)
   create an account named `reminder-emails` with only the roles **Cloud Datastore Viewer** and **Firebase Authentication Viewer**.
   Open it, then *Keys > Add key > Create new key > JSON*. This key can read every student's data, so never share or commit it.
3. **Secrets:** in *Settings > Secrets and variables > Actions* on GitHub add `GMAIL_ADDRESS`, `GMAIL_APP_PASSWORD` and
   `FIREBASE_SERVICE_ACCOUNT` (the whole content of the JSON file). Then delete the downloaded file.
4. **Test:** on the Actions tab open *Reminder emails > Run workflow*. It sends one test email to the Gmail account itself.
5. `REMINDER_EMAILS` in `docs/js/firebase-config.js` shows the switch on the account page (on since the test in December 2026).

The log of each run is public and shows only counts. GitHub pauses scheduled jobs after 60 days without activity in the
repository; the Actions tab then has a button to turn the job on again.

## 🔄 Updates without a new APK

The app updates itself in two ways.

### 1. Data updates (automatic)

Programs, universities and map places are the locked lists in `data/locked/`; phrases, guides and costs live in
`app/src/main/assets/*.json`. When you push a change to `main`, Netlify runs `tools/build_app_data.mjs`, which copies those files to
`https://bd2germany.netlify.app/app-data/` with a `manifest.json` of their SHA-256 hashes. When students open the app
(at most every 3 hours, or with **About → Check for updates**), it downloads only the files that changed, checks each
download against its hash, makes sure it parses, and then uses it. Offline, it keeps the last good copy or the one
inside the APK. If a JSON file is broken, the Netlify deploy fails instead of sending it to students.

So to fix a deadline or add a program, edit the [locked lists](#-locked-lists); for a guide or phrase, **edit the JSON in
`app/src/main/assets/`, commit, push to `main`.** (The website's own copies of the phrases, `docs/data/phrases.json`, and guides,
`docs/js/guides.js`, are separate; update them too if the website should change.)

New screens, features or code changes still need a new APK (below). The website address and GitHub repository the app
uses are in `app/src/main/java/com/bd2germany/app/update/UpdateConfig.kt`.

### 2. App updates (GitHub Releases)

The app checks the repository's latest GitHub release (at most every 12 hours, or from About). If its version is
newer, students see **Update available**, tap **Update now**, and the APK downloads and opens Android's installer.
The first time, Android asks them to allow BD2Germany to install apps. Their account and saved data stay.

**Automatic releases (the normal way)**

Every change to the app's code that lands on `main` (a merged pull request or a push) is released by itself:
the **Release APK** workflow (`.github/workflows/release-apk.yml`) raises `versionCode` and the last number of
`versionName` (0.5.3 → 0.5.4), commits that to `main`, builds the APK, and publishes release `v0.5.4` with
`BD2Germany-0.5.4.apk` attached and the commit titles as "what's new". Within 12 hours every student who opens the
app is offered the update. Watch it under the repository's **Actions** tab.

- Changes only to data files in `app/src/main/assets/` or `data/locked/` don't build an APK: students get those as data updates
  (section 1). Website, docs and README changes don't either.
- For a bigger jump, set `versionName` yourself (e.g. `0.6.0`) in the same change; the workflow keeps it.
- To release without a code change, open **Actions → Release APK → Run workflow**.
- After a release, run `git pull` on your PC so it has the new version number.

**One-time setup: give GitHub your signing key.** The workflow signs the APK with the same key as the APKs students
already have (your PC's debug key, see *Signing* below). Without it, nothing is released.

1. On your PC, in PowerShell, copy the key as text:
   `[Convert]::ToBase64String([IO.File]::ReadAllBytes("$env:USERPROFILE\.android\debug.keystore")) | Set-Clipboard`
2. On GitHub: **Settings → Secrets and variables → Actions → New repository secret**. Name it
   `SIGNING_KEYSTORE_BASE64`, paste, and press **Add secret**.

The workflow compares every APK with the certificate of 0.5.0 to 0.5.2 (`SIGNING_CERT_SHA256`) and publishes nothing if
it differs. Versions 0.5.3 to 0.8.0 were each signed with a throwaway key by mistake, so students who have one of them must
uninstall it once. Google sign-in in the app needs the same key's SHA-1 in Firebase (*Project settings → Your apps*).

**Publishing an update by hand (only if the workflow can't be used)**

1. In `app/build.gradle.kts` raise `versionCode` (e.g. 4 → 5) and `versionName` (e.g. `0.4.0` → `0.5.0`).
2. Build the APK the same way as before, on the same PC (see *Signing* below):
   `gradlew.bat assembleDebug` → `app/build/outputs/apk/debug/app-debug.apk`.
3. Rename it to exactly `BD2Germany-<versionName>.apk`, e.g. `BD2Germany-0.5.0.apk`. When GitHub's API limits a
   student's network (60 checks an hour per IP, common on mobile data), the app finds the APK by this name.
4. On GitHub: **Releases → Draft a new release → Choose a tag → type `v0.5.0` → Create new tag**. The tag must be
   `v` + `versionName`. Add a title and a few lines of "what's new" (students see them), attach the `.apk`, and
   press **Publish release** (not pre-release, not draft).
5. Commit and push the raised version numbers, so the next automatic release continues from them.

**Signing (important)**

Android only installs an update over the existing app when both APKs are signed with the **same key**.

- *Debug builds* are signed with the debug key on your PC (`C:\Users\<you>\.android\debug.keystore`). As long as you
  build on the same PC, updates work. **Back that file up**: if it's lost, students must uninstall and reinstall once.
- *Release key (recommended before a wider launch)*: create one in Android Studio (**Build → Generate Signed
  Bundle / APK → Create new**), then create `keystore.properties` next to `settings.gradle.kts`:
  ```properties
  storeFile=bd2germany-release.jks
  storePassword=...
  keyAlias=bd2germany
  keyPassword=...
  ```
  `gradlew.bat assembleRelease` then signs with it. Both files are in `.gitignore`; never commit them, and keep a
  backup. Students who have a debug-signed version must uninstall it once when you switch to the release key.
  (The automatic workflow builds debug APKs with the `SIGNING_KEYSTORE_BASE64` key; it would need changing too.)

> The "install unknown apps" permission is only for sideloaded APKs. If BD2Germany moves to the Play Store, remove
> `REQUEST_INSTALL_PACKAGES` from the manifest and use Play's in-app updates instead.

---

## 🏗️ Project structure

```text
app/src/main/
├── assets/                    # phrases.json, guides.json, costs.json, official-facts.json
└── java/com/bd2germany/app/
    ├── data/                  # repositories: programs, universities, phrases, guides,
    │                          #   applications, auth, translation engine
    ├── domain/                # GradeConverter (VPD), EctsCalculator, ChanceEstimator
    ├── navigation/            # AppNavGraph
    └── ui/                    # one package per screen (splash, auth, home, programs,
                               #   universities, vpd, ects, chances, guides, applications,
                               #   translator, phrases, web, about) + components & theme
data/locked/                   # encrypted programme and university lists
tools/                         # data_lock.mjs, xlsx_to_json.py, collect_daad.mjs, tests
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
- [x] Optional cloud sync for accounts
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

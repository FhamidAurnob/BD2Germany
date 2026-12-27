package com.bd2germany.app.update

/** Where the app looks for updates. Change these if the website or GitHub repository moves. */
object UpdateConfig {
    const val WEBSITE = "https://bd2germany.netlify.app"

    /** The study assistant's server side (netlify/functions/assistant.mjs). */
    const val ASSISTANT_URL = "$WEBSITE/api/assistant"

    /** Folder on the website with the latest data files and manifest.json (built by tools/build_app_data.mjs). */
    const val DATA_BASE_URL = "$WEBSITE/app-data/"

    /** GitHub repository whose Releases hold new APKs. */
    const val GITHUB_REPO = "FhamidAurnob/BD2Germany"

    /** Page students can open to download the newest APK by hand if the in-app check fails. */
    const val RELEASES_PAGE_URL = "https://github.com/$GITHUB_REPO/releases/latest"

    /** How often the app checks by itself; the About screen's button checks right away. */
    const val DATA_CHECK_INTERVAL_MS = 3L * 60 * 60 * 1000
    const val APP_CHECK_INTERVAL_MS = 12L * 60 * 60 * 1000
}

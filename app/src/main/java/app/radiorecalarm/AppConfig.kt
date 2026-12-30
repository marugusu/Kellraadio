package app.radiorecalarm

object AppConfig {

    // --- 1. API URL-id ja SEADED ---
    object Api {
        // Sinu jaamade nimekiri GitHubis
        const val STATIONS_LIST_BASE_URL = "https://gist.githubusercontent.com/marugusu/e886795e2e2ae5df7b9573bd3f84333b/raw/"

        // Radio Browser API
        const val RADIO_BROWSER_BASE_URL = "https://de1.api.radio-browser.info/"

        // Muusika info API-d
        const val LRCLIB_BASE_URL = "https://lrclib.net/"
        const val ITUNES_BASE_URL = "https://itunes.apple.com/"
        const val MUSICBRAINZ_BASE_URL = "https://musicbrainz.org/ws/2/"
        const val SPOTIFY_ACCOUNTS_BASE_URL = "https://accounts.spotify.com/"
        const val SPOTIFY_API_BASE_URL = "https://api.spotify.com/v1/"
        const val SPOTIFY_REDIRECT_URI = "kellraadio://spotify-callback"
        const val SPOTIFY_PREFS_NAME = "SpotifyPrefs"
        const val SPOTIFY_SCOPES = "user-library-read user-library-modify playlist-read-private playlist-read-collaborative playlist-modify-public playlist-modify-private"

        // GitHub Releases API (äpisisene uuendus)
        const val GITHUB_API_BASE_URL = "https://api.github.com/"
        const val GITHUB_REPO_OWNER = "marugusu"
        const val GITHUB_REPO_NAME = "Kellraadio"

        // Veebipäringute User-Agent
        const val USER_AGENT = "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Safari/537.36"
    }

    // --- 2. METAANDMETE FILTREERIMINE ---
    object Metadata {
        // Sõnad, mille puhul me EI otsi lisainfot (laulusõnu, pilti)
        val IGNORE_TERMS = listOf(
            "Otseeeter",      // Eesti
            "Live Stream",    // Inglise
            "Live Broadcast", // Inglise alt
            "Otse",           // Liivi
            "생방송",          // Korea
            "Saatepaus",      // ERR
            "Uudised",        // ERR
            "Reklaam",        // Üldine
            "Sport",
            "Lil Saade",
            "Lill Slim",
            "Ilmateade",
            "CoolFM"

        )

        // Jaamad, mis saadavad infot valepidi: "Pealkiri - Esitaja" (mitte "Esitaja - Pealkiri")
        // Peab olema täpne jaama nimi, nagu see on sinu JSON failis/äpis
        val REVERSED_STATIONS = listOf(
            "Star FM 80s",
            "Star FM 90s"
        )
    }

    // --- 3. UI JA DISAIN (Lühendid ja logod) ---
    object UI {
        // Peagruppide soovitud järjekord (riigid)
        val PREFERRED_COUNTRY_ORDER = listOf("EE")

        // Eesti jaamade alamjaotuste (teine rida) soovitud järjekord
        val ESTONIAN_SUB_CATEGORY_ORDER = listOf("My", "ERR", "Duo", "Sky", "TV3")

        // Erandid jaamade lühendite genereerimisel (Logo asendaja)
        // Võti peab olema VÄIKETÄHTEDEGA!
        val STATION_INITIALS_EXCEPTIONS = mapOf(
            "raadio 2" to "R2",
            "raadio 4" to "R4",
            "sky plus" to "SKY+",
            "klassikaraadio" to "KLAS",
            "vikerraadio" to "VIKR",
            "yle radio 1" to "YLE1",
            "heart 70s" to "70",
            "heart 80s" to "80",
            "heart 90s" to "90",
            "retro disco" to "DISC",
            "retro love" to "LOVE",
            "retro fm jõulud" to "JÕUL",
            "ida" to "IDA",
            "star fm 80s" to "80",
            "star fm 90s" to "90",
            "talksport 2" to "SPOR",
            "talksport" to "SPOR",
            "raadio duo" to "DUO",
            "myhits rock" to "MHRO",
            "myhits dance" to "MHDA",
            "myhits k-pop" to "KPOP"
        )

        // Sõnad, mida me lühendite tegemisel ignoreerime
        val NOISE_WORDS = listOf(
            "raadio", "radio", "fm", "eesti", "onair", "channel", "klara",
            "live", "est", "fin", "the", "hits", "love", "duo", "elmari", "elmar"
        )

        object Layout {
            // Kui ekraani kõrgus on sellest suurem, näitame suurt infopaneeli (mitte nuppu)
            const val HEIGHT_THRESHOLD_LARGE_LANDSCAPE_DP = 480

            // Kui ekraan on sellest laiem, teeme vasaku veeru kitsamaks (et pilt poleks hiiglaslik)
            const val WIDTH_THRESHOLD_WIDE_SCREEN_DP = 500

            // Vasaku veeru (Player) laiuse osakaal
            const val PLAYER_WEIGHT_NORMAL = 0.5f
            const val PLAYER_WEIGHT_WIDE = 0.5f

            // Seadmepõhised kuvaseaded (ADR-0014: välistatud BackupData varundusest)
            const val PREF_LANDSCAPE_PLAYER_ON_RIGHT = "landscape_player_on_right"
            const val PREF_SHOW_CLOCK = "show_clock"
            const val PREF_CLOCK_TIME_FORMAT = "clock_time_format"
        }
    }

    // --- 4. RAADIO MÄNGIJA SEADED ---
    object Player {
        // Kui kaua hoiame teenust elus, kui on PAUS (30 minutit)
        const val IDLE_TIMEOUT_MS = 30 * 60 * 1000L
    }

    // --- 5. ÄRATUSE SEADED JA WAKELOCK ---
    object Alarm {
        // Tag WakeLocki identifitseerimiseks süsteemis ja logides
        const val WAKELOCK_TAG = "kellraadio::AlarmReceiverWakeLock"
        // Turvalimiit (30 sekundit), et vältida aku tühjenemist vea korral
        const val WAKELOCK_TIMEOUT_MS = 30_000L
    }

    // --- 5b. VÄLJUNDSEADME-PÕHINE HELITUGEVUSE MÄLU ---
    object Audio {
        const val VOLUME_PREFS_NAME = "AudioRouteVolumePrefs"
        const val ROUTE_SETTLING_WINDOW_MS = 1500L
        const val AVRCP_VERIFY_DELAY_MS = 500L
        const val PROGRAMMATIC_WRITE_GUARD_MS = 500L
        const val MAX_STORED_ROUTES = 64
    }

    // --- 6. SALVESTAMISE SEADED ---
    object Recording {
        const val MIN_DURATION_SECONDS = 15L
        const val MAX_TRACK_DURATION_SECONDS = 600L // Üle 10 min kestev salvestis liigitatakse saateks (ADR-0006)
        const val ENRICHMENT_TIMEOUT_MS = 2000L
        const val PRE_ROLL_SECONDS = 10L
        const val POST_ROLL_SECONDS = 5L
        const val MIN_DURATION_MAX_SECONDS = 60L
        const val PRE_ROLL_MAX_SECONDS = 30L
        const val POST_ROLL_MAX_SECONDS = 30L
        const val DIR_MUSIC = "Music"
        const val DIR_BROADCASTS = "Broadcasts"
        const val DIR_UNKNOWN_ALBUM = "Unknown Album"
        const val DEFAULT_AUDIO_DIR = "Recordings"
        const val PREF_CONTINUOUS_RECORDING = "continuous_recording"
        const val PREF_MIN_DURATION_SECONDS = "recording_min_duration_seconds"
        const val PREF_PRE_ROLL_SECONDS = "recording_pre_roll_seconds"
        const val PREF_POST_ROLL_SECONDS = "recording_post_roll_seconds"
        const val PREF_LEGACY_OVERLAP_MARGIN_SECONDS = "recording_overlap_margin_seconds"
        const val MIN_FREE_STORAGE_BYTES = 500L * 1024L * 1024L // 500 MB (ADR-0005)

        internal fun resolveMarginSeconds(
            key: String,
            defaultSeconds: Long,
            maxSeconds: Long,
            readLongOrNull: (String) -> Long?
        ): Long {
            val raw = readLongOrNull(key)
                ?: readLongOrNull(PREF_LEGACY_OVERLAP_MARGIN_SECONDS)
                ?: defaultSeconds
            return raw.coerceIn(0L, maxSeconds)
        }

        fun resolvePreRollSeconds(prefs: android.content.SharedPreferences): Long =
            resolveMarginSeconds(
                key = PREF_PRE_ROLL_SECONDS,
                defaultSeconds = PRE_ROLL_SECONDS,
                maxSeconds = PRE_ROLL_MAX_SECONDS,
                readLongOrNull = { k -> if (prefs.contains(k)) prefs.getLong(k, 0L) else null }
            )

        fun resolvePostRollSeconds(prefs: android.content.SharedPreferences): Long =
            resolveMarginSeconds(
                key = PREF_POST_ROLL_SECONDS,
                defaultSeconds = POST_ROLL_SECONDS,
                maxSeconds = POST_ROLL_MAX_SECONDS,
                readLongOrNull = { k -> if (prefs.contains(k)) prefs.getLong(k, 0L) else null }
            )
    }
}

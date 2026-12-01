# 03: Adaptiivne põhimängija, Pala vs Saade reeglid, Laulusõnad ja rõhtpaigutus

**What to build:** **Täisekraanmängija** kohandub nii portree- kui ka rõhtekraaniga ning käsitleb **Pala**, **Saadet** ja peatatud olekut visuaalselt selgelt sõltumata väliste API-de tulemustest. Portreevaates skaleerub kangelaspilt ekraani kõrguse järgi nii, et kogu põhimängija (kaanepilt/logo, pealkiri/esitaja, metaandmete kiibid, transpordi- ja raadionupud ning välistegevused) mahub esimesele ekraanile ilma kerimiseta, samas kui **Laulusõnad** asuvad kohe allpool keritava kaardina. Tuvastatud **Pala** korral (esitaja ja pealkiri olemas) on **Spotify**, **Salvesta Spotify'sse**, **YouTube**, **Jaga** ja sõnade otsing alati saadaval; **Saate** või tühja metainfo korral peidetakse Spotify/YouTube/sõnade plokid ning kuvatakse puhas jaama/saate vaade koos **Jaga** nupu ja raadiojuhtimisega. Peatatud olekus on kangelaspilt rahulikuma/tuhmima tooniga, otsingu ajal kuvatakse diskreetne edenemismärge ning **Jaama** või **Pala** vahetumisel jääb **Täisekraanmängija** avatuks ja uueneb sujuva *crossfade*-üleminekuga; rõhtpaigutuses kuvatakse kaheveerulist **Täisekraanmängijat**.

**Blocked by:** 02: Servast-servani Täisekraanmängija kest ja raadio juhtimine

**Status:** completed (branch feature/always-on-info-bar)

- [x] Portreevaates mahub **Täisekraanmängija** kogu põhijuhtimine (kangelaspilt, identiteet, kiibid, transpordi-/raadionupud ja välistegevused) esimesel ekraanil ilma kerimiseta ning **Laulusõnad** paiknevad allpool keritava sektsioonina.
- [x] **Pala** ja **Saate**/tühja metainfo reegel toimib korrektselt: puuduva esitaja/pealkirja korral on Spotify, YouTube ja laulusõnade sektsioon peidetud, **Jaga** ja raadio juhtnupud jäävad nähtavale.
- [x] Välise kaanepildi puudumisel ja peatatud olekus rakendub rahulikum visuaal ning API-otsingu ajal kuvatakse diskreetne otsingutähis ilma eksitavate veateadeteta.
- [x] **Täisekraanmängija** sees **Eelmine/Järgmine Jaam** vajutamisel või uue loo saabumisel jääb mängija avatuks ning vahetab pildi, *ambient*-tausta ja info sujuva *crossfade*-iga.
- [x] Rõhtpaigutuses kuvatakse kohandatud kaheveerulist **Täisekraanmängijat**; **Pala** vs **Saade** nähtavusreeglid on kaetud JVM-i ühiktestidega ning rõht-/püstvaated `@Preview` eelvaadetega.

## Comments

Verified against `FullscreenPlayer.kt`, `FullscreenPlayerContract.kt`, `SongInfoSheet.kt`, `MainViewModel.kt`, and `FullscreenPlayerContractTest.kt` (9/9 tests passed via `./gradlew testDebugUnitTest --rerun-tasks`). Visual proportions and swipe/gesture feel remain recommended for a quick on-device look.

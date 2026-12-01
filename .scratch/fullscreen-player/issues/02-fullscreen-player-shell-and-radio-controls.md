# 02: Servast-servani Täisekraanmängija kest ja raadio juhtimine

**What to build:** **Mängija infokaardilt**, **Inforibalt** või kõrge rõhtpaigutuse paneelist avaneb aktiivse raadio jaoks senise osalise hüpiklehe asemel servast-servani **Täisekraanmängija**, mis libiseb sujuvalt alt üles, peidab alumise navigeerimisriba ning sulgub allaviipamise, ülanupu ja süsteemi *Back*-nupuga. Mängija ülaribal on näha aktiivse **Jaama** nimi, helikvaliteet ja elav `REC` loendur; kesksel kohal kangelaspilt (või selle puudumisel stiilne **Jaamalogo** kaart koos jaamavärvi *ambient*-taustaga ja suurendatava eelvaatega); ning allpool raadio täielikud juhtnupud: **Play/Pause**, **Eelmine / Järgmine Jaam** ning **Lemmik**, **Salvestus**, Unetaimeri ja Äratuse nupud koos elava loenduri/äratusajaga ja otsese dialoogi avamisega. Taasesitusjuhtimise kiht eraldatakse vaate kestast vahetatava kontraktina, et **Salvestised** saaksid järgmises etapis sama **Täisekraanmängija** üle võtta, jäädes praegu senise infokaardi peale.

**Blocked by:** 01: Alati nähtav Inforiba ja Mängija infokaardi avamine

**Status:** completed (branch feature/always-on-info-bar)

- [x] **Täisekraanmängija** avaneb servast-servani ülekattena alt üles liikumisega, peidab alumise navigeerimisriba ning sulgub allaviipamise, ülemise sulgemisnupu ja süsteemi *Back*-nupuga.
- [x] Raadioteenus ja ViewModel toetavad UI-st käivitatavat **Eelmise / Järgmise Jaama** vahetust aktiivse jaamanimekirja alusel (koos ühiktestidega).
- [x] Mängija taasesitusjuhtimine on eraldatud liidese/olekumudelina, mis ei seo **Täisekraanmängija** kesta jäigalt ainult otseraadioga.
- [x] Mängijas töötavad otse **Play/Pause**, **Eelmine / Järgmine Jaam**, **Lemmik**, **Salvestus** (koos vilkuva `REC` taimeriga ülaribal), Unetaimer (elava loenduriga ja dialoogi avamisega) ning Äratus (järgmise äratuse ajaga ja dialoogi avamisega).
- [x] Kõik uued kasutajale nähtavad tekstid on lisatud kõigisse keelefailidesse ning vaade on kaetud `@Preview` eelvaadetega; **Salvestised** ja **Laulude ajalugu** avavad jätkuvalt senise kompaktse infokaardi.

## Comments

Verified against `FullscreenPlayer.kt`, `FullscreenPlayerContract.kt`, `StationNavigationPolicy.kt`, `MainActivity.kt`, `MainViewModel.kt`, `RadioService.kt`, `RecordingsScreen.kt`, all four `strings.xml` locales, `StationNavigationPolicyTest.kt` (7/7), `FullscreenPlayerContractTest.kt` (9/9), and `StringResourcesParityTest` (1/1) via `./gradlew testDebugUnitTest --rerun-tasks`.

# 01: Alati nähtav Inforiba ja Mängija infokaardi avamine

**What to build:** Kui kasutajal on valitud või aktiivne vähemalt üks **Jaam**, peavad nii **Mängija infokaart**, alumine **Inforiba** (põhivaate `Raadio` vahelehel ja tavalises rõhtpaigutuses) kui ka kõrge rõhtpaigutuse vasak alumpaneel olema alati nähtavad ja klikitavad — sõltumata sellest, kas välised API-d leiavad **Pala lisainfot**, kas eetris on **Saade** või kas taasesitus on peatatud. Ilma välise lisainfota kuvab **Inforiba** vasakul **Jaamalogo**, esireal käimasoleva **Pala** (`Esitaja – Pealkiri`), **Saate** pealkirja või **Jaama** nime ning teisel real jaama nime koos taasesituse olekuga; puudutamisel avaneb vaade ka siis, kui väline lisainfo puudub. Ühtegi jaama valimata jäävad need sisenemispunktid passiivseks; **Salvestised** ja **Laulude ajalugu** jäävad selles etapis muutmata.

**Blocked by:** None (can start immediately)

**Status:** completed (branch feature/always-on-info-bar)

- [x] **Mängija infokaart** on klikitav ja näitab paremal noolt alati, kui mõni **Jaam** on valitud või aktiivne, jäädes mitteaktiivseks vaid jaama puudumisel.
- [x] **Inforiba** on `Raadio` vahelehel ja tavalises rõhtpaigutuses nähtav alati valitud/aktiivse **Jaamaga**, ka siis, kui väline API ei leia andmeid, eetris on **Saade** või taasesitus on peatatud.
- [x] Välise **Pala lisainfo** puudumisel kuvab **Inforiba** **Jaamalogo**, korrektset varuteksti (`Esitaja – Pealkiri`, saate pealkiri või jaama nimi) ja jaama olekuinfot ning avab puudutusel info-/mängijavaate ilma tühja oleku tõrketa.
- [x] Kõrges rõhtpaigutuses püsib vasaku veeru alumine infopaneel alati nähtavana ka ilma välise API vasteta ning avab klõpsuga täisvaate.
- [x] Varutekstide ja olekute vormindusloogika on kaetud deterministlike JVM-i ühiktestidega ning uuendatud Compose'i eelvaadetega (`@Preview`).

## Comments

Verified against `PlayerControls.kt`, `SongInfoTeaser.kt`, `SongInfoFormatting.kt`, `SongInfoSheet.kt`, `MainActivity.kt`, and `SongInfoFormattingTest.kt` (7/7 tests passed via `./gradlew testDebugUnitTest --rerun-tasks`).

# 0014. TV-sõbralik rõhtpaigutus, kellakuva ja seadmepõhiste kuvaseadete erand

Status: accepted

Rõhtpaigutuses on Kellraadio ajalooliselt hoidnud mängijapaneeli vasakul kohe `NavigationRail`-i kõrval ja aktiivset vahelehte (**Jaamad**, Äratused, **Salvestised**, Lisa, Seaded) paremal, kuvamata reaalajas kellaaega. Android TV-s teeb see puldi (D-padi) navigeerimise kohmakaks, sest **Jaamade** nimekirja jõudmiseks tuleb liikuda üle mängija juhtnuppude, ning teleri ekraanil puudub kaugelt loetav kellraadio kellakuva.

Otsustasime lisada **Seaded → Välimus ja paigutus** sektsiooni kaks sõltumatut lülitit, mis on nähtavad kõigil seadmetel, kuid mille vaikeväärtus sõltub seadme vormitegurist (`isTv(context)`): Android TV-s on mõlemad vaikimisi **SEES**, telefonis ja tahvlis **VÄLJAS**.

1. **Mängija paremal**: sisselülitamisel jääb `NavigationRail` vasakusse serva ja kaks 50/50 rõhtpaigutuse veergu vahetuvad kõigil viiel vahelehel (`[NavigationRail] | [Sisupaneel] | [Mängijapaneel]`). Püstpaigutus ja **Täisekraanmängija** ([ADR-0012](0012-fullscreen-player-and-always-on-info-bar.md)) jäävad muutmata.
2. **Kuva kella**: sisselülitamisel kuvatakse puhtalt informatiivset, mitte-klikitavat ja mitte-fokuseeritavat digikella (vaikimisi süsteemi 12h/24h vorming, kella sisselülitamisel seadistatav ka **Süsteem** / **24h** / **12h**, ilma sekunditeta ja stabiilse laiusega numbritega, koos lokaadipõhise lühikese nädalapäeva ja kuupäevaga) kompaktses üherealises titaan-kaardis otse **Mängija infokaardi** kohal põhivaates (nii rõht- kui püstpaigutuses) ning **Täisekraanmängija** ülariba paremas servas (aktiivse **Salvestuse** korral `REC`-märgi kõrval), muutmata [ADR-0012](0012-fullscreen-player-and-always-on-info-bar.md) kangelaspildi ja juhtnuppude geomeetriat. Kella värskendamine toimub üksnes siis, kui rakendus on aktiivselt ekraanil (`RESUMED`).
3. **Teadlik erand [ADR-0010](0010-backup-and-migration.md) reeglist**: kõik seadmepõhised kuvaseaded (mõlemad lülitid ning kellaaja vorming `clock_time_format`) jäetakse tahtlikult **Varundusfailist** (`BackupData`) välja, et telefoni või tahvli varunduse taastamine TV-s (ja vastupidi) ei kirjutaks üle sihtseadme loomulikke vaikeväärtusi ega lokaalset eelistust.

### Kaalutud alternatiivid (Considered Options)

* **Lisada mõlemad lülitid `BackupData` varundusse nagu `colsPortrait`/`colsLandscape`**: tagasi lükatud, kuna telefoni-ja-TV vaheline kolimine lülitaks sihtseadmes vaikimisi ergonoomika märkamatult välja või sisse.
* **Liigutada `NavigationRail` paremale või vahetada veerud ainult Jaamade vahelehel**: tagasi lükatud, sest vasakusse serva ankurdatud `NavigationRail` tagab kõigil viiel vahelehel ühtlase D-padi liikumise (`NavigationRail` → sisupaneel → mängijapaneel).
* **Paigutada kell Mängija infokaardi sisse või näidata sekundeid**: tagasi lükatud, kuna eraldi üherealine kaart **Mängija infokaardi** kohal on TV ekraanilt kaugelt selgem ega suru metaandmeid kokku; sekundite väljajätmine väldib pidevat visuaalset müra.

### Tagajärjed (Consequences)

* Seadmetevaheline **Varundusfaili** taastamine säilitab sihtseadme lokaalse paigutuse ja kellakuva eelistuse (ning uuel TV paigaldusel jäävad kehtima TV vaikeväärtused).
* TV D-padi fookus liigub `NavigationRail`-ist otse **Jaamade** nimekirja ning ei jää kunagi kinni informatiivsele kellakaardile.
* Mõlemad seaded jäävad kättesaadavaks ka telefoni ja tahvli kasutajatele, kes soovivad rõhtpaigutuses mängijat paremale või kella põhivaatesse ja **Täisekraanmängijasse**.

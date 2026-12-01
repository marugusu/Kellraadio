# Kellraadio

Raadiokuulamise ja raadioäratuse rakenduse domeenisõnastik. Määratleb ühtse keele jaamade, allikate, rühmitamise ja äratuste kirjeldamiseks.

## Language

**Jaam (Station)**:
Üks konkreetne raadiojaam koos oma nime ja striimiaadressiga, mida saab kuulata või äratuseks määrata.
_Avoid_: Kanal, raadiokanal, voog

**Allikas (Source)**:
Jaama päritolu, mis määrab, kas tegu on rakenduse kureeritud nimekirjast pärit jaamaga või kasutaja enda lisatud jaamaga.
_Avoid_: Kategooria "My" kui päritolu

**Minu jaamad (User Stations)**:
Kasutaja enda käsitsi või otsingu kaudu lisatud jaamade kogu, mida kasutaja saab ise muuta ja kustutada.
_Avoid_: Oma kanalid

**Kureeritud jaamad (Curated Stations)**:
Keskse jaamade nimekirja kaudu pakutavad jaamad, mida uuendatakse serverist.
_Avoid_: Serveri kanalid, kaugjaamad

**Riik (Country)**:
Jaama päritoluriik ISO kahetähelise koodina, mille alusel jaamad peagruppidesse koonduvad.
_Avoid_: Riigitunnus, lokaat

**Alamgrupp (Subgroup)**:
Jaama täpsustav rühm riigi sees — Eesti jaamadel meediaettevõte või pakkuja (nt ERR, Duo, Sky, TV3), välisjaamadel teema või žanr.
_Avoid_: Kategooria, alamfilter kui omadus

**Lemmik (Favorite)**:
Kasutaja poolt esiletõstetud jaam, mis kuulub püsiva järjekorraga kiirvaliku vaatesse.
_Avoid_: Lemmikkanal

**Jaamakaart (Station Card)**:
Ühe **Jaama** valiku- ja olekuelement jaamade nimekirjas või ruudustikus (rearežiimis ja kaardirežiimis).
_Avoid_: Jaamanupp, nupp, plaat

**Jaamalogo (Station Logo)**:
**Jaama** visuaalne tunnusmärk pildina või selle puudumisel initsiaalidega asendusmärgina.
_Avoid_: Jaama ikoon, brändimärk

**Salvestus (Recording)**:
Raadio helivoo reaalajas talletamine failisüsteemi bit-perfect helifailina, mis jätkab väliste helikatkestuste (Bluetoothi lahtiühendamine, kõne, teise äpi audiofookus) korral tööd vaigistatult taustal kuni kasutaja selle ise peatab.
_Avoid_: Audio rip, striimitõmmis

**Pala (Track)**:
Tuvastatud esitaja ja pealkirjaga muusikateos kestusega kuni 10 minutit, millele päritakse laiendatud metaandmed ja kaanepilt.
_Avoid_: Lugu, laul kui tehniline salvestis

**Pala lisainfo (Track Info)**:
Tuvastatud **Pala** laiendatud metaandmed (kaanepilt, album, aasta, žanr, kestus, laulusõnad) koos allikakonteksti ja välistegevustega (Spotify, YouTube, jagamine), mida mitte-muusikalisele **Saatele** ei pärita.
_Avoid_: Loo lisaaken, lauluinfo hüpik

**Täisekraanmängija (Full-screen Player)**:
Aktiivse **Jaama** (või tulevikus **Salvestise**) täisekraaniline juhtimis- ja infoekraan, mis kuvab alati kehtiva meediaandmestiku, visuaali ja taasesituse juhtnupud sõltumata väliste API-de vastustest.
_Avoid_: Suur palainfo, täisvaate hüpik

**Inforiba (Info Bar)**:
Põhivaate alumises servas (või rõhtpaigutuses mängija all) paiknev kompaktne riba, mis kuvab käimasoleva **Pala** või **Saate** lühivaadet ja avab **Täisekraanmängija**.
_Avoid_: Teaser, allriba, palariba

**Mängija infokaart (Player Info Card)**:
Mängija juhtpaneeli ülaosas paiknev **Jaama** ja käimasoleva eetrimetaandmete kaart, mis kuvab taasesituse, äratuse ja taimeri olekut ning avab **Täisekraanmängija**.
_Avoid_: Ülemine kast, status box

**Saade (Broadcast)**:
Mitte-muusikaline raadioprogramm, uudiste- või teenusteade, üheosalise metainfoga ülekanne, äratusega salvestatud programm või üle 10 minuti kestev salvestis.
_Avoid_: Otseeeter kui failitüüp, jutt, Show

**Kõrvafail (Sidecar File)**:
Helifailiga kaasas käiv struktureeritud `.json` metaandmefail koos kaanepildiga (`cover.jpg`) hilisemaks sildistamiseks.
_Avoid_: Info fail, txt fail, nfo

**Automaatne tükeldus (Auto-splitting)**:
Salvestusvoo poolitamine uueks **Palaks** või **Saateks** jaama metainfo muutumisel, rakendades **Paladele** kahepoolset ülekatet (**Eelvaru** ja **Järelvaru**), et algus ega lõpp ei läheks kaduma.
_Avoid_: Segmentimine, lõikamine

**Äratuse salvestus (Alarm Recording)**:
Äratuse käivitumisel automaatselt algav salvestus, mis talletab kogu sessiooni ühe tükeldamata ja kärpimata saatena.
_Avoid_: Äratusripp, automaatsalvesti äratusel

**Pidev salvestus (Continuous Recording)**:
Rakenduse üldseadistus, mille sisselülitamisel käivitub salvestus automaatselt iga jaama mängimisel; see juhib automaatset käivitust ega tähenda iseseisvalt väljundseadme kadumise eiramist (häiringukindlus kehtib igale aktiivsele salvestusele).
_Avoid_: Taustaripp, lausripp

**Eelvaru (Pre-roll)**:
Salvestamise ajal mälupuhvris hoitav lühike eelnev heliaken, mis lisatakse uue **Pala** faili algusesse, et hilinenud metainfo korral algus kaduma ei läheks.
_Avoid_: Viivepuhver, eelpuhvri fail, ajanihe kui objekt

**Järelvaru (Post-roll)**:
Lõppeva **Pala** faili lõppu pärast metainfo muutust salvestatav lühike järelaken, mis hoiab ära lõpu kadumise varajase metainfo või üleminekute korral.
_Avoid_: Lõpuviive, saba

**Vahekõll (Interstitial Jingle)**:
Tavasalvestuse lühike vahesegment (tunnusheli, reklaam või lühiteade), mis jääb alla miinimumkestuse lävendi ja kustutatakse sõltumata metainfo tüübist, kuigi selle heli võib jääda naaberpalade kattuvatesse otstesse (erandiks **Äratuse salvestus**).
_Avoid_: Prügiklipp, jingle

**Salvestised (Recordings)**:
Rakenduse põhivaade, mis koondab ja korraldab failisüsteemi talletatud **Palad** ja **Saated** ning pakub teise alamvahelehena **Laulude ajalugu**.
_Avoid_: Ajalugu (kui põhivaate nimi), Salvestuste ajalugu

**Laulude ajalugu (Song History)**:
Raadioeetris kuulatud ja metainfona tuvastatud lugude ajaline logi, mis ei sõltu helifaili salvestamisest.
_Avoid_: Salvestiste ajalugu

**Varundusfail (Backup File)**:
Kasutaja poolt eksporditav kolimisfail, mis koondab **Minu jaamad**, **Lemmikud**, äratused ja rakenduse püsiseaded uude seadmesse või paigaldusse taastamiseks.
_Avoid_: Täiskoopia, andmebaasitõmmis

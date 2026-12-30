# 0015. Ühe riigi kureeritud jaamade valik ja sektsioonidega üheleheline vaade (C1)

Status: accepted

Kellraadio koondab **Kureeritud jaamad** mitmest **Riigist** (`EE`, `DE`, `FI`, `GB`, `US`), mistõttu on põhivaates ajalooliselt kaks eraldi filtririba: ülemine riikide ja allikate tuuneri-riba (`HorizontalPager`) ning alumine **Alamgruppide** kapsliriba. Kasutajale, kes kuulab igapäevaselt ainult ühe **Riigi** (nt Eesti) jaamu, tekitab kahetasandiline navigeerimine tarbetut vertikaalset ruumikulu, liigset horisontaalset kerimist ja soovimatuid riigivahetusi külgsuunas viibates.

Otsustasime asendada **Seaded → Raadio ja kanalid** sektsioonis senise *Peida kureeritud jaamad* lüliti ühtse **Kureeritud jaamade** ulatuse valikuga ning lülitada ühe **Riigi** režiimis põhivaate ümber ühelehelisele sektsioonidega vaatele (C1):

1. **Ühtne seade „Kureeritud jaamad”**: kasutaja valib ühe kolmest olekust — **Kõik riigid** (vaikimisi), **üks konkreetne Riik** (dünaamiliselt kureeritud nimekirjast) või **Peidetud (ainult Minu jaamad)**. Valik rakendub ühtse nähtavusfiltrina põhivaatele, uue äratuse jaamavalijale ja Edasi/Tagasi navigeerimisele (sh roolinupud ja **Täisekraanmängija**).
2. **Allikate ja Lemmikute piir**: riigivalik filtreerib üksnes **Kureeritud jaamu** — kasutaja enda lisatud **Minu jaamad** jäävad alati alles. Teiste riikide kureeritud **Lemmikud** peidetakse mittekustutavalt (andmebaasi `isFavorite` ja järjestus säilivad), olemasolevad äratused ja käimasolev taasesitus ei katke ning **Lisa**-vahelehe ülemaailmne otsing jääb sõltumatuks.
3. **Üheleheline sektsioonivaade (C1) ühe Riigi režiimis**: kaob teine filtririba ja riikidevaheline `HorizontalPager`. Ülaribale jääb **üks rida** kiirhüppe-chippe (`⭐ Lemmikud`, valitud riigi **Alamgrupid** ning olemasolul `🔖 Minu jaamad`) koos Lemmikute järjestamisnupu (`↕`) ja veergude valijaga (`1–6`). All paikneb üks keritav ruudustik selgete sektsioonipealkirjadega (`⭐ LEMMIKUD`, **Alamgrupid**, olemasolul `🔖 MINU JAAMAD`). Chipile vajutamine kerib sujuvalt vastava sektsiooni juurde ja käsitsi kerimine tõstab ülal esile aktiivse grupi. Korduvad riigilipud peidetakse **Jaamakaartidelt** automaatselt, kui sektsioonis on ainult ühe riigi jaamad.
4. **Varundusfail ja tagasiühilduvus ([ADR-0010](0010-backup-and-migration.md))**: kuna tegu on kasutaja sisueelistusega (mitte seadmepõhise ekraanipaigutusega nagu [ADR-0014](0014-tv-landscape-layout-and-clock-display.md)), salvestatakse valik käsitsi **Varundusfaili**, säilitades tagasiühilduvuse senise `hide_remote_stations` eelistuse ja vanemate varundusfailidega.

### Kaalutud alternatiivid (Considered Options)

* **Tõsta Alamgrupid lihtsalt `HorizontalPager`-i vahelehtedeks (Variant A)**: tagasi lükatud, kuna 6–10 horisontaalselt kerivat vahelehte ei anna sama suurt ülevaatlikkuse ja kasutusmugavuse hüpet kui pealkirjadega koondvaade.
* **Hoida alles 2 rida: kompaktsed vahelehed + mitmikvalikuga alamfiltri chipid (Variant B)**: tagasi lükatud, kuna teine filtririba võtaks endiselt vertikaalset ruumi.
* **Eraldi Lemmikute vaheleht (Variant C2) või chipid filtrina kiirhüppe asemel**: tagasi lükatud, kuna üheleheline C1 koos sujuva kiirhüppega hoiab kõik grupid alati vabalt keritavana ega tekita „filtri lõksu”.
* **Jätta eraldi „Peida kureeritud jaamad” lüliti alles ja lisada selle alla teine riigivaliku rida**: tagasi lükatud, kuna kõik kolm olekut (`Kõik riigid` / `<Üks riik>` / `Peidetud`) on üksteist välistavad sama dimensiooni valikud.

### Tagajärjed (Consequences)

* Kõigi riikide ja peidetud režiim säilitavad muutmata kujul senise kahetasandilise paigutuse.
* Ühe riigi režiimis võib sama **Jaam** olla nähtav nii `⭐ LEMMIKUD` sektsioonis kui ka oma **Alamgrupi** sektsioonis, mistõttu peavad ruudustiku võtmed olema sektsioonipõhiselt unikaalsed ning Lemmikute ümberjärjestamine (`↕`) isoleerib järjestamise ajaks ainult **Lemmikute** ruudustiku.
* Edasi/Tagasi jaamavahetus (sh auto roolinupud) liigub ühe riigi režiimis duplikaatideta — kas **Lemmikute** sees (kui jaam valiti Lemmikutest) või kogu vaate sektsioonide järjekorras.

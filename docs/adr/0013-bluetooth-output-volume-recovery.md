# 0013. Väljundseadme-põhine helitugevuse taastamine ja Bluetoothi üleminekute haldus

Status: accepted

Androidi mitme Bluetooth-seadmega üleminekutel (nt kõrvaklapid ↔ auto) kandub väljuva seadme meediahelitugevus (`STREAM_MUSIC`) sageli uuele seadmele üle, mistõttu hakkab heli autost lahkudes kõrvaklappides valjult mängima või jääb autosse sisenedes vaikseks. Lisaks võib rakenduse sisemine mängijahelitugevus jääda kinni summutatud tasemele (`0.2f`), kui lühikesele `CAN_DUCK` sündmusele järgneb ajutine fookusekaotus (`AUDIOFOCUS_LOSS_TRANSIENT`), ning auto lahtiühendamine jätkuvalt ühendatud kõrvaklappide taustal võib käivitada eksliku `AUDIO_BECOMING_NOISY` pausi või **Salvestuse** vaigistamise.

Otsustasime lisada `RadioService`'i juurde automaatse väljundseadme-põhise `STREAM_MUSIC` helitugevuse mälu (`AudioRouteVolumeCoordinator` koos kitsa `AudioVolumeGateway` abstraktsiooniga) ilma eraldi lülitita Seadetes: süsteem jätab meelde stabiilses olekus (pärast 1500 ms rahunemisakent) kasutatud taseme seadme kohta, taastab selle üleminekul **kohe** ja teeb ühe ~500 ms järelkontrolli hilinenud Bluetooth AVRCP ülekirjutuste vastu, ent ei tee midagi (no-op), kui Android ise juba õige taseme taastas. Lisaks garanteerib `RecordingInterruptionPolicy` / `RadioService` alati `player.volume = 1.0f` taastamise pärast ajutise katkestuse lõppu või kasutaja jätkamisvajutust ning eristab Bluetooth → Bluetooth üleminekut tegelikust kõlarisse kukkumisest kooskõlas [ADR-0006](0006-resilient-recording-and-show-classification.md) reeglitega.

### Kaalutud alternatiivid (Considered Options)

* **Jätta `STREAM_MUSIC` haldus täielikult Androidile**: ei lahenda kasutaja tegelikku probleemi, kuna mitme Bluetooth-seadme A2DP/AVRCP üleminekutel ei taasta Android seadmete tasemeid usaldusväärselt.
* **Lisada Seadetesse käsitsi sisse-/väljalülitatav säte**: lisaks kasutajaliidese müra ja tõlkekoormust ilma reaalse vajaduseta, sest no-op kaitse (`currentVolume == savedVolume`) hoiab ära konflikti telefonidega, kus operatsioonisüsteem ise õige helitugevuse taastab.
* **Oodata 500 ms enne helitugevuse alandamist**: tekitaks kõrvaklappides ~500 ms pikkuse valju paugu enne vaiksemaks keeramist; kohene taastamine koos ühekordse ~500 ms järelkontrolliga väldib pauku ja püüab kinni ka hilinenud AVRCP ülekirjutused.

### Tagajärjed (Consequences)

* Uusi Bluetoothi käitusajalubasid (nt `BLUETOOTH_CONNECT`) ei ole vaja — marsruudi jälgimine tugineb `AudioDeviceCallback` / `AudioDeviceInfo` ja `AudioManager` liidestele.
* `RadioService` ei muuda kunagi `STREAM_MUSIC` helitugevust peatatud/ooterežiimis ega lülita heli sisse tahtlikult vaigistatud **Salvestuse** ajal ([ADR-0006](0006-resilient-recording-and-show-classification.md)).
* Kogu otsustusloogika on isoleeritud ja testitav puhaste JVM üksustestidena (`AudioRouteVolumeCoordinator` ja `RecordingInterruptionPolicy`), ilma füüsilisel seadmel instrumentatsiooniteste käivitamata.

# Fejlesztői specifikáció – vázlat (1–4. fázis)

> Vázlat: a GUI-s fázisok (5–7) és a hardening után bővítendő, a végleges dokumentum nyelve magyar.

## 1. Csomagszerkezet

| Csomag | Felelősség |
|---|---|
| `p2pchat` | `Config` (állandók), `Log` (egyszerű naplózás stderr-re) |
| `p2pchat.model` | `Message`, `Contact`, `ContactList`, `ChatHistory`, `Username` – tiszta adatmodell, nem függ a hálózattól és a GUI-tól |
| `p2pchat.storage` | `ContactStorage`: a kontaktlista mentése/betöltése Gson-nal |
| `p2pchat.protocol` | `ProtocolMessage`, `MessageType`, `Protocol`: üzenetek JSON-sorrá alakítása és értelmezése |
| `p2pchat.network` | `ConnectionManager`: kapcsolat felépítése, üzenetváltás, bontás; a GUI felé `ConnectionListener` |
| `p2pchat.console` | `ConsoleMain`: konzolos kliens, GUI nélkül kipróbálható vele az összes funkció (hálózat, kontaktok, előzmények) |

## 2. Adatmodell

- `Username`: 1–10 karakter, csak betű/szám (a név a fájlnévben is szerepel, így biztonságos).
- `Contact`: név, host, port (1–65535). A konstruktor ellenőriz; a Gson viszont megkerüli, ezért van `isValid()`.
- `ContactList`: a nevek egyediek, kis- és nagybetű között nem tesz különbséget. A `getAll()` módosíthatatlan másolatot ad.
- `ChatHistory`: az üzenetek időrendben; `getAll()` módosíthatatlan másolat, `clear()`.

## 3. Tárolás

Fájl: `contacts_<felhasználónév>.json`, kontaktok tömbje (`name`, `host`, `port`).

- Hiányzó fájl → üres lista, hiba nélkül.
- Sérült fájl (nem JSON, nem tömb, üres, hibás elem, ismétlődő név, érvénytelen UTF-8) → `StorageException`; a hívó hibaüzenetet mutat és üres listával folytat.
- Sérült fájl betöltése után az első mentés felülírja a sérült fájlt.

## 4. Hálózati protokoll

Soronként egy JSON objektum (UTF-8, `\n` lezárással), `type` mezővel:

```
{"type":"hello","username":"alice","timestamp":1732180000000}
{"type":"chat","username":"alice","content":"szia!","timestamp":1732180005000}
{"type":"bye","timestamp":1732180100000}
```

- Kötelező mezők: `hello` → `username`; `chat` → `username`, `content`; `bye` → nincs. Az ismeretlen extra mezőket figyelmen kívül hagyjuk.
- Hibás sor (nem JSON, ismeretlen `type`, hiányzó mező, túl hosszú sor > 8192 karakter) → eldobjuk, a kapcsolat marad.
- A `timestamp` már most része az üzenetnek (az O2 opcionális funkcióhoz).
- A szöveg legfeljebb 1000 karakter lehet; az újsor `\n`-ként escape-elődik, így a „soronként egy üzenet" szabály mindig teljesül.

## 5. Kapcsolatkezelés (`ConnectionManager`)

Állapotok: `DISCONNECTED` → `LISTENING` (host) vagy `CONNECTING` (kliens, illetve host a kézfogás alatt) → `CONNECTED`.

**Szálak:** a hívó (GUI) szál; host módban egy *accept* szál; kliens módban egy *connect* szál. Mindkettő a kapcsolat felépülése után olvasó szállá válik, külön olvasó szál nincs.

**Kézfogás:** mindkét fél azonnal küld egy `hello`-t, majd a másikét várja (időkorlát: 5 mp; a hibás sorokat eldobja, az első érvényes üzenetnek `hello`-nak kell lennie).

**Szabályok, amelyek a hibákat megelőzik:**
1. Egy zár (`lock`) védi az állapotot és az aktuális kapcsolatot; a listener hívásai a zárón kívül történnek.
2. Minden lezárási út (felhasználói bontás, `bye`, olvasási/írási hiba, sikertelen kézfogás) az `endSession`-ön megy át, amely kapcsolatonként legfeljebb egyszer fut le → az `onDisconnected` pontosan egyszer hívódik.
3. A bontás oka: `PEER_LEFT` (`bye` érkezett), `CONNECTION_LOST` (lezárás `bye` nélkül vagy I/O hiba), `LOCAL_CLOSE` (mi zártuk). A saját lezárás okozta socket-kivételt nem jelezzük hibaként.
4. A „Várakozás" megszakítása a `ServerSocket` bezárásával történik; a `disconnect()` megvárja az accept szál kilépését, így a port azonnal újra használható.
5. Szabályos bontásnál `bye` után `shutdownOutput`, és legfeljebb 500 ms-ig megvárjuk, hogy a másik fél is lezárja a kapcsolatot. Olvasatlan adattal lezárt TCP kapcsolat RST-t küldhet, ami a `bye`-t elveszíthetné.
6. Az írások szinkronizáltak (a GUI szál és az olvasó szál is írhat).
7. A végtelen hosszú sorok ellen a `LineReader` korlátozza a sorhosszt.

**Hibák kezelése:** a port foglalt (`ConnectionException`, azonnal), sikertelen csatlakozás és sikertelen kézfogás (`onError`), már él kapcsolat (`ConnectionException`), küldés kapcsolat nélkül (`ConnectionException`), váratlan megszakadás (`CONNECTION_LOST`).

## 6. Tesztelés

196 JUnit 5 teszt (ebből 46 a GUI logikára): modell, tárolás (hibás fájlokkal), protokoll (hibás bemenetekkel), `LineReader`, a `ConsoleMain` nem hálózati parancsai, és a `ConnectionManager` valódi localhost socketekkel (kézfogás, kétirányú chat, szabályos és váratlan bontás, foglalt port, elutasított csatlakozás, megszakítás várakozás/kézfogás közben, hibás sorok, egyszerre bontás). A hálózati teszteket 40-szer egymás után futtatva sem volt hiba.

## 7. Grafikus felület (`p2pchat.gui`)

Indítás: Windowson `build.bat gui [felhasználónév]` (JDK 21+ kell; első alkalommal `build.bat libs`), WSL-ből `./build.sh gui [felhasználónév]` (ez a Windowsos `java.exe`-vel indítja az ablakot, a WSLg-t nem használja). A név csak előtölti a belépő mezőt, így két példány gyorsan indítható; a `gui` parancs szándékosan nem törli az `out` mappát, hogy a második példány ne törölje az első osztályait.

**Szerkezet.** A logika Swing nélküli osztályokban van, ezért kijelző nélkül tesztelhető: `InputChecks` (felhasználónév, port, cím ellenőrzése, felhasználónak szóló hibaüzenetekkel), `Texts` (állapot- és bontási szövegek, időformátum), `ContactBook` (kontaktlista + fájl; minden módosítás azonnal mentődik, sikertelen mentésnél a módosítás visszavonódik). A widgetek vékonyak: `LoginPanel`, `StatusBar`, `ContactsPanel`, `ConnectPanel`, `WaitingPanel`, `ChatView`, `InputBar`. A `ChatScene` köti össze őket a `ConnectionManager`-rel, az `AppFrame` az ablak (F11 teljes képernyő, Esc kilép belőle).

**Nézetek.** Belépés → chat jelenet. A fő panel a kapcsolat állapotától függően három oldal között vált: *host/join* (`DISCONNECTED`), *várakozás* (`LISTENING`/`CONNECTING`, Mégse gombbal), *chat* (`CONNECTED`).

**Szálkezelés.** A `ConnectionManager.swingListener` minden visszahívást az EDT-n ad át, így a GUI kódban nincs külön szinkronizáció. A `ChatScene` az utoljára kért kapcsolatot (host/join) magának jegyzi meg, mert a háttérréteg a partner címét nem adja ki.

**Ismert korlát.** Host módban a partner címe nem ismert, ezért a „Save as contact" gomb csak csatlakozás (join) után jelenik meg.

**Tesztelés.** A rajzolt részeket kézzel ellenőriztem; kijelző nélkül képfájlba renderelve (`paint` `BufferedImage`-re) és két `ChatScene` példánnyal localhoston (host, join, üzenetváltás, elutasított csatlakozás, bontás).


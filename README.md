# Matuta

*Früher hieß die App „Daily Briefing“, davor „Morgenbriefing“.*

**Dein Tag auf einen Blick:** das Wetter vor der Tür und die Nachrichten aus deinen Themen –
aus jedem Land, in deiner Sprache, **werbefrei in der App gelesen**. Alles läuft auf deinem
Handy: kein Konto, kein Server, keine Cloud, keine KI, keine Tokens.

*Matuta is a free Android news and weather app: follow categories and sub-topics (e.g.
Finance → Stock market, Trading, Crypto), search any subject, follow the local news of any place
on earth, and read full articles inside the app without ads. Interface in English, German,
French, Spanish and Italian; news about 22 countries in 11 languages, region and language
chosen independently.*

Android-App (Kotlin, Jetpack Compose, Material 3), ab **Android 7.0** (API 24). Früher hieß sie
„Morgenbriefing“.

---

## Was die App kann

| | |
|---|---|
| **Heute** | Oben ein animierter Himmel passend zu Wetter und Tageszeit, darunter das Wetter als **eine kompakte Karte** – Temperatur, Ort, Zustand und eine Zeile „5° – 10° · trocken · Jacke“; antippen klappt sie auf: die nächsten 24 Stunden als Leiste zum Wischen (Uhrzeit, Wetter, Temperatur auf einer Linie, Regen), die kommenden Tage, die Messwerte als Kacheln (gefühlt, Regen, Wind, Luftfeuchte, UV, Sonne) und was du anziehen solltest. Warnungen stehen immer darunter. Dann eine Leiste mit **Suche** und den Tabs **„Für dich“** (je Thema eine Karte: die erste Meldung groß, dann kompakte Zeilen, „Alle →“ öffnet das Thema), **„Neueste“** (alles chronologisch) und einem Tab pro Thema mit einer **endlosen Liste** – am Ende lädt die App ältere Meldungen nach, so weit du willst. Die Leiste bleibt oben stehen; „＋“ öffnet **„Deine Themen“** (sortieren, entfernen, entdecken, Ort hinzufügen). Zuhören, Teilen und mehr stecken im ⋮ jeder Meldung (oder lange drücken). |
| **Themen entdecken** | **12 Kategorien mit 47 Unterthemen**, jede mit eigenem Icon und eigener Farbe: Schlagzeilen · Politik (Inland, Wahlen, EU, USA, Sicherheit) · Welt (Europa, Amerika, Asien, Nahost, Afrika) · Wirtschaft & Finanzen (Börse & Märkte, Trading & Anlegen, Krypto, Konjunktur & Zinsen, Unternehmen, Verbraucher & Finanzen, Immobilien, Start-ups) · Tech & KI · Wissenschaft · Gesundheit · Klima & Energie · Sport · Kultur & Unterhaltung · Auto & Mobilität · Region. Du folgst einer ganzen Kategorie oder nur den Unterthemen, die dich interessieren; jede Kategorie zeigt vorab die neuesten Schlagzeilen. |
| **Suche** | Beliebige Begriffe – „Midterms“, „Rheinmetall Aktie“, „Champions League“, Ticker wie „SLV ETF“ (exakt) – in deiner Ausgabe und auf Englisch (US, UK), **nach Relevanz** sortiert (oder neueste zuerst), Kurs- und Forenseiten raus, mit endlos nachladenden Ergebnissen, letzten Suchen und „Gerade wichtig“. **„Diesem Thema folgen“** macht aus einer Suche ein eigenes Thema im Feed. |
| **Sprache & Region** | Drei Dinge, die du unabhängig voneinander wählst: die **App-Sprache** (wie das Handy, Deutsch, English, Français, Español, Italiano), die **Nachrichten-Region** (22 Länder, z. B. Deutschland, Österreich, Schweiz, USA, Großbritannien, Frankreich, Spanien, Italien …) und die **Nachrichten-Sprache** (11 Sprachen). Jede Region geht mit jeder Sprache: die USA auf Deutsch, Deutschland auf Englisch, eine deutsche App mit englischen Nachrichten oder umgekehrt. Wo Google News für ein Land keine Ausgabe in der gewählten Sprache hat, sucht die App die Meldungen über das Land in dieser Sprache – die Einstellungen sagen das dazu. **Lokale Nachrichten** gibt es für jeden Ort der Welt, in deiner Nachrichten-Sprache: in Deutschland wohnen und Washington, D.C. folgen bringt Meldungen über Washington auf Deutsch; gibt es über einen Ort zu wenig in deiner Sprache, kommen die Lokalnachrichten in der Sprache seines Landes dazu. Für Deutschland auf Deutsch kommt das Thema „Region“ zusätzlich von den Sendern deines Bundeslandes. |
| **Artikel lesen** | Ein Tipp öffnet den Artikel **in der App**: Bild, Überschrift und der ganze Text – ohne Werbung, Cookie-Banner, Navigation und ohne doppelte Absätze (Lesemodus nach Mozillas Readability). Die App lädt sichtbare Artikel auf Wunsch vorab (Standard: nur im WLAN), damit sie sofort und offline aufgehen; ein kleines „Volltext“-Zeichen zeigt, dass ein Artikel komplett lesbar ist. Seiten mit Bezahlschranke, Cookie-Wand oder Bot-Sperre erkennt sie. Mit **„Nur vollständige Artikel“** (Standard an) prüft die App jeden Artikel, bevor sie ihn zeigt – in „Für dich“, „Neueste“, den Themenlisten, „Themen entdecken“ und den Schlagzeilen der Morgen-Benachrichtigung: nur was komplett in der App lesbar ist, erscheint; Bezahlschranken, bloße Anrisse, Video- und Startseiten bleiben weg. Dafür lädt sie die nächsten Artikel vorab, auch über mobile Daten; offline zeigt sie nur schon geprüfte. „Zuhören“ liest den ganzen Artikel vor. |
| **Quellen** | Rund 100 geprüfte Feeds von Redaktionen (deutschsprachig: tagesschau, SPIEGEL, DLF, DW, heise, taz, Handelsblatt, Spektrum, Sportschau …; englisch: BBC, Guardian, NPR, CNBC, The Verge, Ars Technica, NASA …) plus Google News je Ausgabe für Unterthemen, Suche und Lokales. Jede Quelle ist einzeln abschaltbar; eigene Feeds und eigene Themen (Name, Icon, Farbe, Feeds oder Suchbegriff) kommen dazu. |
| **Einstellungen** | Hell, Dunkel oder wie das System; Akzentfarben; **Effekte** (automatisch je nach Handy, voll oder sparsam – auch einfache Handys wie ein Galaxy A13 laufen flüssig); Meldungen pro Thema; Zeitraum; Bilder; Vorladen; **Vorlesen** (eine Stimmwahl je Sprache mit Probehören: natürliche Online-Stimmen, Stimmen auf dem Gerät, von denen eine deutsche in der App steckt und weitere zum Laden bereitstehen, und die Sprachausgabe des Handys; „Nur offline vorlesen“; Tempo 0,5×–2×, auch per Chip im Mini-Player, und Tonhöhe; Sprache automatisch oder fest); Wetterblöcke; Orte fürs Wetter; Uhrzeit der Morgen-Benachrichtigung; Akku-Optimierung; Updates. |
| **Morgen-Benachrichtigung** | Ein exakter Alarm (Standard 6:30) holt Wetter und Nachrichten und zeigt eine Benachrichtigung mit Wetter, Kleidungstipp und den Top-Schlagzeilen – in deiner App-Sprache. |
| **Updates in der App** | Die App sieht selbst nach, ob es auf GitHub eine neuere Version gibt, lädt sie herunter, prüft die Signatur und startet die Installation. |

Randlos (Edge-to-Edge), sauber mit **Gesten- und 3-Tasten-Navigation**, inklusive Predictive Back.

## So funktioniert's

```
Beim Öffnen / Herunterziehen / morgens (AlarmManager, exakt)
  ├─ Open-Meteo: Wetter live für deine Orte (ohne Schlüssel)
  ├─ je gefolgtem Thema: Redaktions-Feeds der Ausgabe + Google News (Rubrik, Suche, Ort)
  │     → zusammengeführt, gleiche Meldungen raus, neueste zuerst
  │     → als JSON im App-Speicher (offline da); am Listenende ältere Zeiträume nachladen
  ├─ Artikel: Seite der Redaktion laden → Lesemodus (nur Text und Bilder) → Cache
  └─ Benachrichtigung mit Wetter, Kleidung, Schlagzeilen
```

Mehr dazu: [Architektur](docs/ARCHITECTURE.md) · [Design](docs/DESIGN.md)

---

## Einrichtung

### 1. App installieren

1. Unter **[Releases](https://github.com/CedrickGD/Daily-Briefing/releases)** die neueste
   `Matuta-vX.Y.Z.apk` herunterladen.
2. Die Datei öffnen. Fragt Android nach „Unbekannte Apps installieren“, für Browser bzw.
   „Eigene Dateien“ **Zulassen** wählen und die Installation bestätigen.
3. Beim ersten Start **App-Sprache**, **Nachrichten-Region** und **Nachrichten-Sprache** wählen, **Benachrichtigungen
   erlauben** (ab Android 13) und **deinen Ort** wählen.

Spätere Versionen findet die App selbst (siehe [Updates](#updates)). Wer noch das alte
„Morgenbriefing“ installiert hat, bekommt Matuta als normales Update, alle
Einstellungen bleiben erhalten.

> Lieber den neuesten Entwicklungsstand? Jeder Build auf `main` legt unter **Actions → Android →
> Artefakt `matuta-debug-apk`** eine Debug-Version ab. Sie heißt
> `com.cedrickgd.morgenbriefing.debug` und lässt sich parallel zur normalen App installieren.

### 2. Themen und Quellen anpassen

- **Deine Themen** („＋“ am Ende der Tabs auf „Heute“): sortieren per Ziehen, ✕ entfernt ein
  Thema, „Themen entdecken“ und „Ort hinzufügen“ führen weiter.
- **Themen entdecken** (über „Deine Themen“ oder Einstellungen → Deine Themen): Kategorie
  antippen, der ganzen Kategorie oder einzelnen Unterthemen folgen. In den Einstellungen
  legst du außerdem **eigene Themen** an.
- **Suche** (Suchfeld über den Tabs auf „Heute“): Begriff eingeben, „Diesem Thema folgen“.
- **Einstellungen → Sprache & Region:** App-Sprache, Nachrichten-Region, Nachrichten-Sprache, Bundesland, lokale Orte.
- **Einstellungen → Quellen:** je Thema alle Feeds mit Schalter; **„Eigene Quelle“** nimmt eine
  Feed-Adresse oder die Website einer Redaktion und sucht den Feed selbst.

### 3. Samsung: Akku nicht einschränken

Damit One UI die App morgens nicht schlafen legt:

**Einstellungen → Apps → Matuta → Akku → „Nicht eingeschränkt“**

Die App bietet unter **Einstellungen** zusätzlich „Akku-Optimierung aus“ an (System-Dialog).

### Updates

Neue Versionen veröffentlichst du mit **`scripts/release.ps1`** (PowerShell): Das Skript erhöht
`MB_VERSION_CODE` und `MB_VERSION_NAME` in `gradle.properties`, baut die mit deinem
Release-Schlüssel signierte APK und legt sie als GitHub-Release ab. Aufruf und Optionen stehen im
Kopf des Skripts. Die App prüft daraufhin von selbst (und auf Wunsch in den Einstellungen), ob es
eine neuere Version gibt, und bietet das Update an. Dafür muss das Repo öffentlich sein (die App
liest GitHub Releases ohne Anmeldung). Weil jede Version mit demselben Schlüssel signiert ist und
die Paket-Id gleich bleibt, bleiben alle Einstellungen beim Update erhalten.

---

## Entwicklung

### Voraussetzungen

- **JDK 17** (z. B. Temurin; Android Studio bringt eines mit)
- **Android SDK** mit Plattform **36** und Build-Tools – Android Studio installiert sie; sonst
  `ANDROID_HOME` setzen oder `sdk.dir` in `local.properties` eintragen

### Bauen und testen

```bash
./gradlew assembleDebug        # → app/build/outputs/apk/debug/
./gradlew testDebugUnitTest    # Unit-Tests (Parser, Feed-Katalog, Wetter, Einstellungen …)
./gradlew installDebug         # aufs angeschlossene Gerät oder den Emulator
./gradlew assembleRelease      # Release (signiert, wenn keystore.properties existiert)
```

Unter Windows ohne Git Bash: `gradlew.bat …`

Die eingebauten Feeds lassen sich von Hand prüfen, z. B. mit `curl -sI <url>`; die Unit-Tests
stellen sicher, dass jede Quelle eine eindeutige Id, eine https-Adresse und ein bekanntes Thema
hat. Der RSS-Parser läuft in den Tests mit derselben kXML-Implementierung wie auf Android.

### Emulator und Gerät

- Zwei virtuelle Geräte lohnen sich: ein aktuelles (API 36) und ein altes mit **API 24**
  (Android 7.0), um die Kompatibilität zu prüfen.
- Zwischen **3-Tasten- und Gesten-Navigation** umschalten:
  ```bash
  adb shell cmd overlay enable com.android.internal.systemui.navbar.threebutton
  adb shell cmd overlay enable com.android.internal.systemui.navbar.gestural
  ```
- Dunkelmodus: `adb shell cmd uimode night yes` (bzw. `no`)
- Große Schrift: `adb shell settings put system font_scale 1.3` (zurück mit `1.0`)
- Eigenes Handy: **Einstellungen → Telefoninfo → Softwareinformationen** → 7× auf
  **Buildnummer** tippen, dann unter **Entwickleroptionen** **USB-Debugging** oder
  **Wireless Debugging** (`adb pair …`, `adb connect …`) einschalten.

### Release

Der bequeme Weg ist **`scripts/release.ps1`** (siehe [Updates](#updates)): Version erhöhen,
signiert bauen, als GitHub-Release veröffentlichen – die App bietet das Update dann selbst an.

Alternativ über CI: Version in `gradle.properties` (`MB_VERSION_CODE`, `MB_VERSION_NAME`) erhöhen,
committen, Tag setzen und pushen:

```bash
git tag v2.0.0
git push origin v2.0.0
```

Der Workflow **Android** testet, baut die signierte APK und veröffentlicht
`Matuta-v2.0.0.apk` als GitHub-Release, aber nur, wenn die Signatur-Secrets hinterlegt
sind (eine anders signierte APK ließe sich nicht als Update installieren). Tags mit Bindestrich
(`v2.1.0-beta1`) werden als Vorabversion markiert.

**Signaturschlüssel (einmalig):** Updates lassen sich nur über eine Version mit *demselben*
Schlüssel installieren.

```bash
keytool -genkeypair -v -keystore morgenbriefing-release.jks -alias morgenbriefing \
  -keyalg RSA -keysize 4096 -validity 10000
```

Den Keystore samt Passwörtern sicher aufbewahren – ohne ihn gibt es keine Updates mehr. Für
CI-Releases im Repo unter **Settings → Secrets and variables → Actions** anlegen:

| Secret | Inhalt |
|---|---|
| `MB_KEYSTORE_BASE64` | der Keystore als Base64: `base64 -w0 morgenbriefing-release.jks` (PowerShell: `[Convert]::ToBase64String([IO.File]::ReadAllBytes("morgenbriefing-release.jks"))`) |
| `MB_KEYSTORE_PASSWORD` | Passwort des Keystores |
| `MB_KEYSTORE_ALIAS` | `morgenbriefing` |
| `MB_KEYSTORE_KEY_PASSWORD` | Passwort des Schlüssels |

Lokal signierst du über eine `keystore.properties` im Projektordner (steht in `.gitignore`):

```properties
FILE=morgenbriefing-release.jks
PASSWORD=…
ALIAS=morgenbriefing
KEY_PASSWORD=…
```

### Projektstruktur

```
app/                 Android-App (Kotlin, Jetpack Compose, Material 3)
docs/                Architektur und Designsprache
scripts/             Release-Skript (Version erhöhen, signiert bauen, veröffentlichen)
.github/workflows/   Build und Tests, Releases
```

| Workflow | Wann | Was |
|---|---|---|
| **Android** | Push/PR auf `main`, Tags `v*` | Unit-Tests, Debug-APK; bei Tags signiertes Release |

## Quellen

Die Nachrichten stammen aus den öffentlichen RSS-/Atom-Feeds der Redaktionen und aus den
öffentlichen RSS-Feeds von Google News (für den persönlichen Feedreader-Gebrauch). Den Artikel
lädt die App beim Lesen direkt von der Seite der Redaktion und zeigt dessen Text und Bilder;
Bezahlschranken umgeht sie nicht – solche Artikel öffnest du über „Im Browser öffnen“. Alle Rechte
an den Inhalten liegen bei den Verlagen und Sendern. Wer eine Quelle nicht sehen möchte, schaltet
sie in den Einstellungen ab.

## Datenschutz

- **Wetter:** Open-Meteo bekommt nur die Koordinaten deiner Orte und für die Ortssuche den
  eingegebenen Namen – kein Konto, kein Schlüssel.
- **Nachrichten:** Die App ruft die Feeds direkt bei den Redaktionen ab, wie ein Feedreader.
  **Google News** erhält dabei die Ausgabe (Land/Sprache), die Suchbegriffe deiner Themen und
  Suchen – wo es für deine Region keine Ausgabe in deiner Sprache gibt, auch den Namen des Landes –
  sowie die Namen deiner lokalen Orte; die App schickt Googles Cookie für „Alle ablehnen“
  mit, kein Konto, keine Kennung. Um einen Google-News-Link in den Artikel der Redaktion
  aufzulösen, fragt sie Google News einmal pro Artikel (das Ergebnis bleibt gespeichert).
- **Artikel und Bilder** lädt die App nur über https direkt vom jeweiligen Verlag – beim Lesen, mit
  „Nur vollständige Artikel“ vorab für die nächsten Meldungen der Listen (zum Prüfen), sonst, wenn
  „Artikel vorladen“ an ist, vorab für die Meldungen auf dem Bildschirm.
- **Standort:** „Mein Standort“ fragt den Standort einmalig ab und wandelt ihn mit Androids
  Geocoder in einen Ortsnamen um; gespeichert werden nur Name und Koordinaten des Orts.
- **Updates:** Die App fragt GitHub nach der neuesten Veröffentlichung dieses Repos.
- **Suchvorschläge:** Bei jedem Start holt die App den öffentlichen RSS-Feed von Google Trends für
  das Land deiner Ausgabe. Google erfährt dabei nur dieses Land.
- **Vorlesen mit Online-Stimmen:** Solange eine Online-Stimme liest (Standard, wenn das Handy
  Netz hat), schickt die App den Text, den sie vorliest, an **Microsoft**: an den Vorlesedienst
  des Edge-Browsers („Laut vorlesen“), Satz für Satz, ohne Konto und ohne Kennung von dir.
  Microsoft sieht dabei wie jeder Server deine IP-Adresse. Die Schnittstelle ist **inoffiziell**:
  Microsoft kann sie jederzeit ändern oder schließen; dann liest eine Offline-Stimme weiter.
  **„Nur offline vorlesen“** in Einstellungen › Vorlesen schaltet das ganz ab: dann verlässt kein
  vorgelesener Text das Handy.
- **Stimmen auf dem Gerät:** Die deutsche Stimme „Thorsten“ steckt in der App. Lädst du eine
  weitere, kommt sie aus den GitHub-Releases von sherpa-onnx (k2-fsa). Ohne Download wird dafür
  nichts abgerufen.
- Es gibt keine Konten, keine Analyse-Dienste, keine Werbung und keine Server des Entwicklers.
  Einstellungen, gespeicherte Meldungen und Artikel bleiben auf dem Handy.

## Lizenz

Matuta steht ab Version 3.6.0 unter der **GNU General Public License v3.0** (siehe
[LICENSE](LICENSE)). Grund: Die natürlichen Stimmen laufen über sherpa-onnx 1.13.8, und dessen
Sprachbibliothek enthält espeak-ng, das unter GPL-3.0 steht. Der vollständige Quellcode jeder
Version liegt in diesem Repo.

Die Stimmen auf dem Gerät sind eigene Werke mit eigener Lizenz (CC0, Public Domain, CC BY), auch
die mitgelieferte (Thorsten-Voice, CC0); die App nennt sie unter Einstellungen › Vorlesen ›
Quellen & Lizenzen.

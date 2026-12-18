# Timer

Schlanke, werbefreie Timer-App für Android: Presets mit einem Tipp starten, Countdown bis zu einer
Uhrzeit, Pomodoro – und ein Alarm, der auch bei gesperrtem Handy, im Energiesparmodus und nach
einem Neustart zuverlässig klingelt. Komplett offline, ohne Tracking und ohne Account.

<p>
<img src="docs/screenshots/home.png" width="200">
<img src="docs/screenshots/home_ringing.png" width="200">
<img src="docs/screenshots/until.png" width="200">
<img src="docs/screenshots/pomodoro.png" width="200">
</p>
<p>
<img src="docs/screenshots/widget_large.png" width="300">
<img src="docs/screenshots/widget_small.png" width="250">
</p>

Anforderungen und Umsetzungsstand: [docs/anforderungen.md](docs/anforderungen.md)

## Funktionen

- **Presets** als Kacheln (Name, Dauer in h/min, Emoji, Farbe, Ton, Vibration); Tippen startet, lange drücken bearbeitet, Reihenfolge per Drag & Drop
- **Schnell-Timer** ohne Speichern, Dauer per Scrollrad (Stunden / Minuten, Minuten endlos drehbar)
- **Bis Uhrzeit**: zeigt vor dem Start „noch 18 min – bis 09:00“; liegt die Uhrzeit heute schon zurück, läuft der Countdown bis morgen (mit Hinweis)
- **Mehrere Timer gleichzeitig**, je mit Pause / Weiter / +1 min / Stopp, großer Anzeige mit Fortschrittsring
- **Benachrichtigung** pro Timer mit Live-Countdown und Buttons, auch auf dem Sperrbildschirm
- **Alarm**: exakt per `setAlarmClock()`, Vollbild über dem Sperrbildschirm, Ton über die Wecker-Lautstärke, Stopp / +1 / +5 min, automatisches Beenden nach X Minuten; System-Töne oder eigene Audiodatei
- **Pomodoro**: Arbeit / kurze Pause / lange Pause nach n Runden (alles einstellbar), automatischer Übergang oder mit Bestätigung, „Pomodoro 3/4“, Tagesstatistik
- **Homescreen-Widget**: laufende Timer mit Live-Restzeit, darunter die beim Platzieren gewählten Presets als Kacheln (ein Tipp startet); frei in der Größe ziehbar, je nach Größe mehr oder weniger Kacheln. Mehrere Widgets mit unterschiedlicher Auswahl möglich; ab Android 12 per langem Drücken neu einrichtbar
- Material You und Dark Mode nach Systemeinstellung

## Installation über F-Droid

Die App steht im eigenen F-Droid-Repo [mohnstollen/fdroid](https://github.com/mohnstollen/fdroid)
(Adresse: `https://mohnstollen.github.io/fdroid/repo`). Das Repo übernimmt die APK aus jedem
GitHub-Release (`timer-*.apk`), das Icon kommt aus [`fdroid/timer-icon.png`](fdroid/timer-icon.png).
Damit Updates über F-Droid klappen, muss jedes Release mit dem festen Release-Schlüssel signiert
sein (siehe unten). Ist im Repo das Secret `FDROID_REPO_TOKEN` hinterlegt (Fine-grained Token
nur für `mohnstollen/fdroid`, *Contents: Read and write*), stößt der Release-Workflow das
F-Droid-Repo sofort an; sonst kommt das Update beim nächsten Lauf (alle 3 Stunden).

## Installation (Sideload)

1. In GitHub unter **Actions → Build** den letzten Lauf öffnen und das Artefakt `timer-apk` herunterladen
   (oder bei einem Release unter **Releases** die APK laden).
2. APK auf dem Handy öffnen, „Aus dieser Quelle installieren“ erlauben.
3. Beim ersten Start Benachrichtigungen erlauben. Falls oben ein roter Hinweis erscheint
   (z. B. Vollbild-Alarm), auf **Erlauben** tippen.

Ein Release mit APK-Download entsteht, wenn ein Tag `v*` gepusht wird:

```bash
git tag v1.0.0
```

```bash
git push origin v1.0.0
```

### Eigener Signatur-Schlüssel (empfohlen)

Android installiert ein Update nur, wenn es mit demselben Schlüssel signiert ist. Ohne eigenen Schlüssel
signiert jeder CI-Lauf mit einem neuen Debug-Schlüssel – dann muss die App vor jedem Update
deinstalliert werden (Presets gehen dabei verloren). Einmalig einrichten:

```bash
keytool -genkeypair -v -keystore timer-release.jks -alias timer -keyalg RSA -keysize 4096 -validity 36500
```

```bash
base64 -w0 timer-release.jks
```

Dann im Repo unter **Settings → Secrets and variables → Actions** anlegen:

| Secret | Inhalt |
|---|---|
| `TIMER_KEYSTORE_BASE64` | Ausgabe von `base64 -w0 …` |
| `TIMER_KEYSTORE_PASSWORD` | Keystore-Passwort |
| `TIMER_KEY_ALIAS` | `timer` |
| `TIMER_KEY_PASSWORD` | Schlüssel-Passwort |

Die `.jks`-Datei gut aufheben und **nicht** ins Repo committen (steht in `.gitignore`).

## Lokal bauen

Voraussetzung: JDK 17+ und Android SDK (Platform 36).

```bash
./gradlew testDebugUnitTest assembleDebug
```

Die Debug-Variante hat die App-ID `io.github.mohnstollen.timer.debug` und kann parallel zur Release-Version installiert sein.

Screenshots der Bildschirme (Robolectric, landen in `app/build/screenshots`):

```bash
./gradlew testDebugUnitTest -Dscreenshots=true --tests '*ScreenshotTest*'
```

## Aufbau

| Pfad | Inhalt |
|---|---|
| `data/` | Modelle, JSON-Speicher (`Store`) in SharedPreferences |
| `logic/` | Reine Logik: Uhrzeit-Berechnung, Formatierung, Pomodoro-Phasen |
| `alarm/TimerEngine.kt` | Alle Zustandsänderungen; gleicht danach Alarme, Benachrichtigungen und Klingel-Service ab |
| `alarm/AlarmScheduler.kt` | `AlarmManager.setAlarmClock()` |
| `alarm/AlarmService.kt` | Foreground-Service, nur während es klingelt (Ton über Alarm-Kanal, Vibration, Auto-Stopp) |
| `alarm/Receivers.kt` | Ablauf, Benachrichtigungs-Buttons, Neustart/Update/Zeitänderung |
| `widget/` | Homescreen-Widget (RemoteViews, Chronometer für die Restzeit) und Einrichtungs-Dialog |
| `AlarmActivity.kt` | Vollbild-Alarm über dem Sperrbildschirm |
| `ui/` | Compose-Oberfläche |

Laufende Timer brauchen keinen dauerhaft laufenden Service: Gespeichert wird die Endzeit, die
Benachrichtigung zählt über den System-Chronometer selbst herunter, und der AlarmManager weckt die
App genau zum Ablauf. Nach einem Neustart stellt der `BootReceiver` alles wieder her; verpasste
Abläufe klingeln sofort.

# Timer-App für Android – Anforderungen

Stand: 04.12.2026 · Status: **MVP umgesetzt** (siehe Spalte „Stand“)

Legende Stand: ✅ umgesetzt · ⏳ offen (v1.1 / Später)

## 1. Ziel

Eine schlanke, werbefreie Timer-App für den eigenen Gebrauch. Sie bietet:

- schnell startbare **Presets** (Tee, Pomodoro …)
- einen **Countdown bis zu einer Uhrzeit** („bis 9:00 Uhr“)
- einen Alarm, der **zuverlässig** auslöst, auch bei gesperrtem Handy, im Energiesparmodus und nach einem Neustart

Prioritäten: **MVP** = erste Version · **v1.1** = kurz danach · **Später** = Ideen-Pool

## 2. Presets (MVP)

| Nr. | Anforderung | Stand |
|---|---|---|
| P1 | Preset anlegen, bearbeiten, löschen: **Name**, **Dauer** (h/min per Scrollrad, keine Sekunden), optional **Farbe/Emoji** | ✅ |
| P2 | Startbildschirm zeigt alle Presets als Kacheln: **ein Tipp startet den Timer** | ✅ |
| P3 | Reihenfolge per Drag & Drop änderbar | ✅ |
| P4 | Mitgelieferte Standard-Presets: 3 min Tee · 10 min · 25 min Pomodoro | ✅ |
| P5 | Pro Preset einstellbar: **Ton**, **Vibration** an/aus | ✅ |
| P6 | Zusätzlich ein freier **Schnell-Timer** (Dauer per Scrollrad wählen → Start), ohne ihn zu speichern | ✅ |
| P7 | *(v1.1)* „Als Preset speichern“ direkt aus einem laufenden Schnell-Timer | ⏳ |

## 3. Countdown bis Uhrzeit (MVP)

| Nr. | Anforderung | Stand |
|---|---|---|
| U1 | Uhrzeit wählen (Time-Picker), die App zählt die Restzeit bis dahin herunter. Beispiel: jetzt 8:42, Ziel 9:00 → **18:00 min** | ✅ |
| U2 | Vor dem Start werden die Restzeit und die Zielzeit angezeigt („noch 18 min – bis 09:00“) | ✅ |
| U3 | Liegt die Uhrzeit heute schon in der Vergangenheit → **morgen** annehmen, mit deutlichem Hinweis | ✅ |
| U4 | Optional mit Namen (z. B. „Bus“, „Meeting“) | ✅ |
| U5 | *(v1.1)* Häufig genutzte Uhrzeiten als Preset speichern (z. B. „bis 7:15 – Schule“) | ⏳ |
| U6 | *(v1.1)* **Vorwarnung**, z. B. 5 min vor der Zielzeit | ⏳ |

## 4. Laufende Timer (MVP)

| Nr. | Anforderung | Stand |
|---|---|---|
| L1 | **Mehrere Timer gleichzeitig** (z. B. Tee + Pomodoro) | ✅ |
| L2 | Steuerung: Pause / Fortsetzen / Stopp / **+1 min** | ✅ (Uhrzeit-Timer ohne Pause) |
| L3 | Große Restzeit-Anzeige mit Fortschrittsring | ✅ |
| L4 | **Dauerhafte Benachrichtigung** mit Restzeit und Buttons (Pause, +1 min, Stopp), auch auf dem Sperrbildschirm | ✅ |
| L5 | Timer laufen weiter, wenn die App geschlossen oder aus dem Speicher geworfen wird | ✅ |
| L6 | Timer überleben einen **Neustart** des Handys | ✅ |

## 5. Alarm bei Ablauf (MVP)

| Nr. | Anforderung | Stand |
|---|---|---|
| A1 | Auslösen exakt zur richtigen Zeit, auch im Doze-Modus | ✅ `setAlarmClock()` |
| A2 | **Vollbild-Alarm** auf dem Sperrbildschirm mit „Stopp“ und „+1 min / +5 min“ | ✅ |
| A3 | Ton läuft, bis er gestoppt wird, mit optionalem Auto-Stopp nach X Minuten | ✅ (Standard 10 min, einstellbar inkl. „nie“) |
| A4 | Lautstärke über den **Alarm-Kanal** | ✅ |
| A5 | Tonauswahl: System-Töne + eigene Datei | ✅ |
| A6 | *(v1.1)* Sanft lauter werdender Ton | ⏳ |
| A7 | *(Später)* Sprachansage per TTS („Tee ist fertig“) | ⏳ |

## 6. Pomodoro-Modus (vorgezogen ins MVP)

| Nr. | Anforderung | Stand |
|---|---|---|
| PO1 | Zyklus: 25 min Arbeit → 5 min Pause, nach 4 Runden lange Pause (alles einstellbar) | ✅ |
| PO2 | Automatischer Übergang zur nächsten Phase, optional mit Bestätigung | ✅ |
| PO3 | Anzeige der Runde („Pomodoro 3/4“) | ✅ |
| PO4 | Tagesstatistik: Anzahl Pomodoros / Fokuszeit | ✅ (heute + letzte 6 Tage) |

## 7. Weitere Feature-Ideen

**v1.1**
- **Homescreen-Widget** ✅ – laufende Timer mit Restzeit + frei wählbare Presets (Auswahl beim Platzieren), größenveränderbar
- **App-Shortcuts** (lange auf das App-Icon drücken → Tee-Timer) ⏳
- **Quick-Settings-Kachel** in der Benachrichtigungsleiste ⏳
- **Verlauf**: zuletzt genutzte Timer, Neustart mit einem Tipp ⏳
- **Dark Mode** / Material You (Systemfarben) ✅ (schon im MVP)
- **Export/Import** der Presets als JSON ⏳ (Speicherformat ist bereits JSON)

**Später**
- Intervall-/Sequenz-Timer, wiederholender Timer, Bildschirm anlassen, Wear OS, Home Assistant

## 8. Nicht-funktionale Anforderungen

- Komplett **offline**, keine Werbung, kein Tracking, kein Account (keine INTERNET-Berechtigung)
- Sprache Deutsch, alle Texte in `res/values/strings.xml` (Englisch: `values-en/strings.xml` ergänzen)
- Start der App < 1 s, Preset-Start mit 1 Tipp
- Sparsam mit dem Akku: kein Dauer-Wakelock, nur exakte Alarme

## 9. Technik (umgesetzt)

- **Kotlin + Jetpack Compose**, Material 3
- minSdk 26 (Android 8), targetSdk 36; Zielgerät Android 14
- Speicherung: JSON in SharedPreferences (Presets, laufende Timer, Einstellungen, Statistik).
  *Abweichung vom Vorschlag (Room + DataStore):* bei der kleinen Datenmenge spart das zwei Bibliotheken
  und einen Code-Generator; der spätere JSON-Export ist damit fast geschenkt.
- Laufende Timer: **kein** Dauer-Service. Die Benachrichtigung zählt über den System-Chronometer selbst
  herunter, der Ablauf kommt per `AlarmManager.setAlarmClock()`. Ein Foreground-Service (`specialUse`)
  läuft nur, solange ein Alarm klingelt.
- Neustart: `BOOT_COMPLETED`-Receiver stellt laufende Timer wieder her (gespeichert wird die Endzeit);
  verpasste Abläufe klingeln sofort nach.
- Berechtigungen: `POST_NOTIFICATIONS`, `USE_EXACT_ALARM` (bis Android 12: `SCHEDULE_EXACT_ALARM`),
  `USE_FULL_SCREEN_INTENT`, `FOREGROUND_SERVICE(_SPECIAL_USE)`, `RECEIVE_BOOT_COMPLETED`, `VIBRATE`, `WAKE_LOCK`
- **Build über GitHub Actions** → APK als Artefakt bzw. Release-Download (Tag `v*`), Installation per Sideload

## 10. Entscheidungen (ehemals offene Fragen)

1. **Uhrzeit in der Vergangenheit** → automatisch morgen, mit deutlichem Hinweis.
2. **Mehrere Timer gleichzeitig** → ja.
3. **Pomodoro** → schon in der ersten Version.
4. **Sekunden** bei Presets → nein, nur ganze Minuten.
5. **Name / Konto** → App „Timer“, Repository `mohnstollen/timer`.
6. **Android-Version** → Android 14.

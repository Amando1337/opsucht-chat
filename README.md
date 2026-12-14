# OPSUCHT Chat

[Deutsch](#deutsch) · [English](#english)

---

## Deutsch

LabyMod-4-Addon mit einem Chat mit Reitern für den deutschsprachigen Minecraft-Server
**OPSUCHT.net**. Das Addon ist **nur für OPSUCHT.net gedacht**: Standardmäßig ist der Tab-Chat
nur auf `opsucht.net` und dessen Subdomains aktiv, auf allen anderen Servern bleibt der normale
Chat unverändert.

**Unterstützte Minecraft-Versionen:** 1.21.11, 26.1, 26.1.1, 26.1.2, 26.3 und 26.4.

### Was das Addon macht

- **Chat mit Reitern** als HUD-Widget: Standard-Reiter OPSUCHT (alles Übrige), MSG
  (Privatnachrichten) und CLAN; weitere Reiter über „+“ aus Vorlagen (Alle, Freunde,
  Auktionshaus, Spieler-Chat, Eigener …), jeweils mit optionalem Regex zum Ein- und Ausschließen.
  Ungelesene Nachrichten werden am Reiter gezählt.
- **Eigenes Eingabefeld** mit Befehlsvorschlägen wie im normalen Chat, Tab-Vervollständigung für
  Spielernamen, Verlauf und einem Sende-Präfix pro Reiter (z. B. `@clan ` im CLAN-Reiter,
  `/msg ` im MSG-Reiter).
- **Klickbare Nachrichten**: Links, Befehle, Hover-Texte und Item-Vorschau wie im normalen Chat.
- **Werbe-Erinnerung** (abschaltbar): zeigt nach einer einstellbaren Zeit eine Zeile „Du kannst
  wieder Werbung machen“, optional mit Ton. Ein Klick schreibt nur `/werbung ` ins Eingabefeld.
- **Echte Namen**: Ein Klick auf einen Nick zeigt danach den echten Namen grau dahinter.
- **Normalen Chat ausblenden** (abschaltbar), leere Rahmenzeilen ausblenden, Zeitstempel, Uhr.

### Einstellungen und HUD-Editor

Alle Optionen stehen in den LabyMod-Addon-Einstellungen unter „OPSUCHT Chat“. Dort lässt sich
das Addon auch **vollständig abschalten**. Über das Zahnrad im Chat, eine frei belegbare Taste
oder den Button in den Einstellungen öffnet sich der **HUD-Editor**: Position, Größe,
Transparenz, Eckenradius, Ausblenden nach Zeit, Zeitstempel, Uhr, Reiter und deren Schalter
(System-Nachrichten, Geld-Meldungen, Freundschafts- und TPA-Anfragen, echte Namen …).
Änderungen sind sofort sichtbar.

### Regeln und Datenschutz

- Das Addon **sendet niemals selbst Nachrichten oder Befehle**: keine Auto-Antworten, keine
  Makros. Gesendet wird nur, wenn du Enter drückst oder selbst auf einen Befehl in einer
  Nachricht klickst – genau wie im normalen Chat.
- Der **Chat wird nicht gespeichert**: Der Verlauf liegt nur im Arbeitsspeicher, nichts davon
  wird auf die Festplatte geschrieben. Gespeichert werden nur die Einstellungen (dazu gehört
  der Name des letzten Privatnachrichten-Partners für den Präfix-Platzhalter `{last}`).
- Leert ein Teammitglied den Chat, vergisst das Addon alle älteren Nachrichten in jedem Reiter.
- Reines Anzeige-Addon, kein Cheat.

### Bauen

Voraussetzung: JDK 25.

```
./gradlew build createReleaseJar
```

Die fertige Addon-Datei liegt unter `build/libs/opsuchtchat-release.jar`. Die Store-Prüfung läuft
mit `./gradlew checkAddon`, die Filter-Prüfung mit `./gradlew :core:checkFilters` (läuft bei
`build` mit). Für den LabyMod-Addon-Store baut GitHub Actions die Datei
(`.github/workflows/build.yml`, entspricht der offiziellen LabyMod-Vorlage).

### Lizenz

Noch keine Lizenz festgelegt – alle Rechte vorbehalten.

---

## English

LabyMod 4 addon with a tabbed chat for the German Minecraft server **OPSUCHT.net**. The addon is
**meant for OPSUCHT.net only**: by default the tabbed chat is active only on `opsucht.net` and its
subdomains; on every other server the normal chat stays untouched.

**Supported Minecraft versions:** 1.21.11, 26.1, 26.1.1, 26.1.2, 26.3 and 26.4.

### What the addon does

- **Tabbed chat** as a HUD widget: default tabs OPSUCHT (everything else), MSG (private messages)
  and CLAN; more tabs via "+" from templates (All, Friends, Auction house, Player chat, Custom …),
  each with an optional include and exclude regex. Unread messages are counted on the tab.
- **Own input line** with command suggestions like the normal chat, tab completion of player
  names, history and a send prefix per tab (e.g. `@clan ` in the CLAN tab, `/msg ` in the MSG
  tab).
- **Clickable messages**: links, commands, hover texts and item previews like the normal chat.
- **Advert reminder** (can be turned off): after a configurable time it shows a line saying you
  can advertise again, optionally with a sound. Clicking it only puts `/werbung ` into the input
  line.
- **Real names**: clicking a nick shows the real name greyed out behind it.
- **Hide the normal chat** (optional), hide empty frame lines, timestamps, clock.

### Settings and HUD editor

All options are in the LabyMod addon settings under "OPSUCHT Chat", where the addon can also be
**turned off completely**. The gear in the chat, an assignable key or the button in the settings
opens the **HUD editor**: position, size, transparency, corner radius, fade-out, timestamps,
clock, tabs and their switches (system messages, money messages, friend and teleport requests,
real names …). Changes show immediately.

### Rules and privacy

- The addon **never sends messages or commands on its own**: no auto replies, no macros.
  Something is sent only when you press Enter or click a command in a message yourself – just like
  the normal chat.
- The **chat is not stored**: the history lives in memory only; nothing of it is written to disk.
  Only the settings are saved (including the name of the last private-message partner for the
  prefix placeholder `{last}`).
- When a staff member clears the chat, the addon forgets all older messages in every tab.
- A display-only addon, not a cheat.

### Building

Requires JDK 25.

```
./gradlew build createReleaseJar
```

The addon file is `build/libs/opsuchtchat-release.jar`. Run the store check with
`./gradlew checkAddon` and the filter check with `./gradlew :core:checkFilters` (also part of
`build`). For the LabyMod addon store the file is built by GitHub Actions
(`.github/workflows/build.yml`, matching the official LabyMod template).

### License

No license chosen yet – all rights reserved.

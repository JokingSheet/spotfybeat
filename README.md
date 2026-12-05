# Spotify Sync - Music Experience (Fabric, Minecraft 1.21.11)

Client-Mod, die Minecraft mit Spotify synchronisiert: Lyrics als Partikel, Beat-Effekte,
Chorus-/Drop-Explosionen und ein Cinematic Mode, der Minecraft wie ein Musikvideo filmt.

## Bauen

**Per GitHub Actions (empfohlen):** Repo pushen, unter *Actions -> build -> Artifacts* liegt die JAR
(`build/libs/spotify-sync-2.0.0.jar`, **nicht** die `-sources`-JAR).

**Lokal:** JDK 25 (wie im Fabric-Beispielprojekt fuer 1.21.11), dann
`./gradlew build` (Windows: `gradlew.bat build`). Die JAR liegt danach in `build/libs/`.

Voraussetzungen im Spiel: Fabric Loader >= 0.20.1, Fabric API (0.141.6+1.21.11), Java 21+.
JAR in den `mods`-Ordner legen. Die Mod ist rein clientseitig und laeuft auch auf Servern.

> Hinweis: Der Code wurde ohne Zugriff auf die Minecraft-Jars geschrieben und konnte daher
> nicht kompiliert werden. Falls der Build Fehler meldet (am ehesten Mojang-Mapping-Namen bei
> Kamera, Keybind-Kategorie oder GUI), den Log an den Entwickler schicken.

## Neu in V2
- **Eigene Partikel** (glow, star, dot, ring) mit eigenen Texturen unter `assets/spotifysync/textures/particle/`.
- **Lesbare Lyrics:** Stil `READABLE` zeigt die ganze Zeile gross und ruhig vor dir (1-2 Zeilen). Stile `FLOAT` und `AURA` im Menue umschaltbar.
- **Neue Effekte:** Equalizer-Saeulen (16 Frequenzbaender), Laser-Show, Helix, Licht-Saeulen, Halo-Puls bei Beats, Feuerwerk bei Chorus/Drop, Preset-spezifische Ambient-Effekte (Galaxy-Sterne, Cyberpunk-Neonstreifen, Festival-Konfetti).

## Spotify verbinden

1. https://developer.spotify.com/dashboard -> *Create app*.
2. Redirect URI exakt: `http://127.0.0.1:8888/callback`, API: *Web API*.
3. Client-ID kopieren, im Spiel mit **RSHIFT** das Menue oeffnen, ID eintragen, *Verbinden* klicken.
4. Im Browser anmelden. Es wird nur ein Refresh-Token lokal in `config/spotifysync_token.json` gespeichert.

Ohne Login nutzt die Mod einen **Fallback**: Windows liest den Spotify-Fenstertitel (Titel + Kuenstler),
macOS AppleScript, Linux `playerctl`. Dann fehlen teils Album, Position und Dauer.
Alle Abfragen laufen in Hintergrund-Threads, nie im Render-Thread.

## Lyrics

Quelle: LRCLIB (https://lrclib.net), offene API fuer synchronisierte Lyrics, kein Scraping.
Gibt es keine Lyrics, werden die Partikel automatisch inaktiv. Chorus-Beginn wird aus
wiederholten Zeilen erkannt.

## Beat Detection

FFT-Analyse (Bass/Mitten/Hoehen, adaptive Beat-Schwelle, Drop-Erkennung) auf einem
**Loopback-Eingang** (Windows: "Stereo Mix" aktivieren; Linux: Monitor-Quelle). Java kann System-Audio
nicht direkt abgreifen. Ohne Loopback laeuft eine **Simulation** auf Basis von `simulatedBpm`
(Config), solange Spotify spielt. Das Menue zeigt die aktive Quelle.

## Keybinds (im Steuerungsmenue aenderbar)

| Taste | Funktion |
|---|---|
| RSHIFT | Mod-Menue |
| F8 | Cinematic Mode |
| F9 | Lyrics an/aus |
| F10 | Effektmodus (Preset) wechseln |
| F11 | Alle visuellen Effekte aus (kollidiert mit Vollbild: ggf. umbelegen) |

## Presets
Chill, Epic, Cyberpunk, Galaxy, Festival, Cinematic (Farben, Intensitaet, Dichte, Kamera, Wackeln).

## Performance
Partikel-Budget pro Tick, Dichte-Regler, FPS-Modus `AUTO` (reduziert Effekte bei niedrigen FPS), `LOW`, `OFF`.

## Bekannte Grenzen
- Kein Albumcover im HUD (noch nicht umgesetzt).
- Lyrics-Partikel nutzen Java2D; fehlt es, zeigt das HUD die Zeile als Text.
- Im Cinematic Mode wird die Hand evtl. weiterhin gerendert.
- Config: `config/spotifysync.json`.

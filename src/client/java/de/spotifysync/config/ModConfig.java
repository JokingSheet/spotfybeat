package de.spotifysync.config;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;

/** Alle Einstellungen der Mod. Wird als JSON unter config/spotifysync.json gespeichert. */
public final class ModConfig {
    private static final Logger LOGGER = LoggerFactory.getLogger("spotifysync");
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static ModConfig instance;

    // Spotify
    public String spotifyClientId = "";

    // Module (jedes Feature einzeln abschaltbar)
    public boolean lyricsEnabled = true;
    public boolean explosionsEnabled = true;
    public boolean beatDetectionEnabled = true;
    public boolean cameraShake = true;
    public boolean screenFlash = true;
    public boolean auraMode = false;           // veraltet, ersetzt durch lyricStyle
    public boolean equalizerEnabled = true;
    public boolean lasersEnabled = true;
    public boolean fireworksEnabled = true;
    public String lyricStyle = "READABLE";    // READABLE, FLOAT, AURA

    // HUD
    public boolean hudEnabled = true;
    public boolean hudProgress = true;
    public boolean hudLyricLine = true;

    // Regler
    public float effectIntensity = 1.0f;  // 0.1 - 2.0
    public float particleDensity = 1.0f;  // 0.1 - 2.0
    public float cameraSpeed = 1.0f;      // 0.2 - 3.0
    public float lyricSpeed = 1.0f;       // 0.3 - 3.0
    public int lyricCount = 6;            // gleichzeitige Woerter
    public int lyricDistance = 6;         // Spawn-Distanz in Bloecken
    public int simulatedBpm = 120;        // nur wenn kein Loopback-Audio verfuegbar ist

    // Auswahl
    public String preset = "EPIC";        // CHILL, EPIC, CYBERPUNK, GALAXY, FESTIVAL, CINEMATIC
    public String colorMode = "PRESET";   // PRESET, RAINBOW, CYAN, MAGENTA, GOLD, GREEN
    public String fpsMode = "AUTO";       // OFF, AUTO, LOW

    public static synchronized ModConfig get() {
        if (instance == null) instance = load();
        return instance;
    }

    private static Path path() {
        return FabricLoader.getInstance().getConfigDir().resolve("spotifysync.json");
    }

    private static ModConfig load() {
        Path p = path();
        try {
            if (Files.exists(p)) {
                ModConfig c = GSON.fromJson(Files.readString(p, StandardCharsets.UTF_8), ModConfig.class);
                if (c != null) return c;
            }
        } catch (Exception e) {
            LOGGER.warn("Config konnte nicht gelesen werden, nutze Standardwerte: {}", e.toString());
        }
        ModConfig c = new ModConfig();
        c.save();
        return c;
    }

    public synchronized void save() {
        try {
            Files.writeString(path(), GSON.toJson(this), StandardCharsets.UTF_8);
        } catch (IOException e) {
            LOGGER.warn("Config konnte nicht gespeichert werden: {}", e.toString());
        }
    }
}

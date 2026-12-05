package de.spotifysync.gui;

import de.spotifysync.RuntimeFlags;
import de.spotifysync.SpotifySyncClient;
import de.spotifysync.camera.CinematicCamera;
import de.spotifysync.config.ModConfig;
import de.spotifysync.effects.Preset;
import de.spotifysync.music.MusicState;
import de.spotifysync.music.TrackInfo;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.function.Consumer;
import java.util.function.Supplier;

/** Mod-Menue (RSHIFT). Spielt im Hintergrund weiter (Spiel wird nicht pausiert). */
public final class SyncScreen extends Screen {
    private static final String[] COLORS = {"PRESET", "RAINBOW", "CYAN", "MAGENTA", "GOLD", "GREEN"};
    private static final String[] FPS = {"OFF", "AUTO", "LOW"};
    private static final String[] STYLES = {"READABLE", "FLOAT", "AURA"};

    private final ModConfig cfg = ModConfig.get();
    private int left, top;

    public SyncScreen() {
        super(Component.literal("Spotify Sync"));
    }

    @Override
    protected void init() {
        int bw = 104, gap = 4, rowH = 21;
        int total = bw * 3 + gap * 2;
        left = (this.width - total) / 2;
        top = Math.max(4, (this.height - 262) / 2);
        int y = top + 68;

        // Client-ID + Verbinden
        EditBox id = new EditBox(this.font, left, top + 44, total - bw - gap, 18, Component.literal("Client-ID"));
        id.setMaxLength(64);
        id.setValue(cfg.spotifyClientId == null ? "" : cfg.spotifyClientId);
        id.setHint(Component.literal("Spotify Client-ID"));
        id.setResponder(v -> cfg.spotifyClientId = v.trim());
        addRenderableWidget(id);
        addRenderableWidget(Button.builder(Component.literal("Verbinden"), b -> {
            cfg.save();
            if (SpotifySyncClient.spotify() != null) SpotifySyncClient.spotify().connect();
        }).bounds(left + total - bw, top + 43, bw, 20).build());

        // Reihe 1: Module
        toggle(left, y, bw, "Lyrics", () -> cfg.lyricsEnabled, v -> cfg.lyricsEnabled = v);
        toggle(left + bw + gap, y, bw, "Explosionen", () -> cfg.explosionsEnabled, v -> cfg.explosionsEnabled = v);
        toggle(left + 2 * (bw + gap), y, bw, "Beat Detection", () -> cfg.beatDetectionEnabled, v -> cfg.beatDetectionEnabled = v);
        y += rowH;
        // Reihe 2
        addRenderableWidget(label(left, y, bw, "Cinematic", () -> CinematicCamera.INSTANCE.isWanted(),
                () -> CinematicCamera.INSTANCE.toggle()));
        toggle(left + bw + gap, y, bw, "Kamera-Wackeln", () -> cfg.cameraShake, v -> cfg.cameraShake = v);
        cycle(left + 2 * (bw + gap), y, bw, () -> "Lyrics: " + cfg.lyricStyle, () -> cfg.lyricStyle = next(STYLES, cfg.lyricStyle));
        y += rowH;
        // Reihe 3: HUD
        toggle(left, y, bw, "HUD", () -> cfg.hudEnabled, v -> cfg.hudEnabled = v);
        toggle(left + bw + gap, y, bw, "Fortschritt", () -> cfg.hudProgress, v -> cfg.hudProgress = v);
        toggle(left + 2 * (bw + gap), y, bw, "Bildschirm-Blitz", () -> cfg.screenFlash, v -> cfg.screenFlash = v);
        y += rowH;
        // Reihe 3b: Show-Effekte
        toggle(left, y, bw, "Equalizer", () -> cfg.equalizerEnabled, v -> cfg.equalizerEnabled = v);
        toggle(left + bw + gap, y, bw, "Laser-Show", () -> cfg.lasersEnabled, v -> cfg.lasersEnabled = v);
        toggle(left + 2 * (bw + gap), y, bw, "Feuerwerk", () -> cfg.fireworksEnabled, v -> cfg.fireworksEnabled = v);
        y += rowH + 3;
        // Reihe 4: Regler
        addRenderableWidget(new Slider(left, y, bw, 20, "Intensitaet", 0.1f, 2f, cfg.effectIntensity, v -> cfg.effectIntensity = v));
        addRenderableWidget(new Slider(left + bw + gap, y, bw, 20, "Dichte", 0.1f, 2f, cfg.particleDensity, v -> cfg.particleDensity = v));
        addRenderableWidget(new Slider(left + 2 * (bw + gap), y, bw, 20, "Kamera", 0.2f, 3f, cfg.cameraSpeed, v -> cfg.cameraSpeed = v));
        y += rowH;
        addRenderableWidget(new Slider(left, y, bw, 20, "Lyric-Tempo", 0.3f, 3f, cfg.lyricSpeed, v -> cfg.lyricSpeed = v));
        addRenderableWidget(new Slider(left + bw + gap, y, bw, 20, "Lyric-Distanz", 3f, 16f, cfg.lyricDistance, v -> cfg.lyricDistance = Math.round(v)));
        addRenderableWidget(new Slider(left + 2 * (bw + gap), y, bw, 20, "Lyric-Anzahl", 1f, 12f, cfg.lyricCount, v -> cfg.lyricCount = Math.round(v)));
        y += rowH + 3;
        // Reihe 5: Auswahl
        cycle(left, y, bw, () -> "Preset: " + Preset.byName(cfg.preset).label, () -> cfg.preset = Preset.byName(cfg.preset).next().name());
        cycle(left + bw + gap, y, bw, () -> "Farbe: " + cfg.colorMode, () -> cfg.colorMode = next(COLORS, cfg.colorMode));
        cycle(left + 2 * (bw + gap), y, bw, () -> "FPS-Modus: " + cfg.fpsMode, () -> cfg.fpsMode = next(FPS, cfg.fpsMode));
        y += rowH;
        // Reihe 6: Aktionen
        addRenderableWidget(Button.builder(Component.literal("Test-Explosion"), b -> {
            if (SpotifySyncClient.effects() != null) SpotifySyncClient.effects().triggerTest(Minecraft.getInstance());
        }).bounds(left, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Alle Effekte aus"), b -> {
            RuntimeFlags.effectsDisabled = !RuntimeFlags.effectsDisabled;
            b.setMessage(Component.literal(RuntimeFlags.effectsDisabled ? "Effekte: AUS" : "Alle Effekte aus"));
        }).bounds(left + bw + gap, y, bw, 20).build());
        addRenderableWidget(Button.builder(Component.literal("Fertig"), b -> onClose())
                .bounds(left + 2 * (bw + gap), y, bw, 20).build());
    }

    private void toggle(int x, int y, int w, String name, Supplier<Boolean> get, Consumer<Boolean> set) {
        Button[] holder = new Button[1];
        holder[0] = Button.builder(Component.literal(name + ": " + (get.get() ? "AN" : "AUS")), b -> {
            set.accept(!get.get());
            b.setMessage(Component.literal(name + ": " + (get.get() ? "AN" : "AUS")));
        }).bounds(x, y, w, 20).build();
        addRenderableWidget(holder[0]);
    }

    private Button label(int x, int y, int w, String name, Supplier<Boolean> get, Runnable action) {
        return Button.builder(Component.literal(name + ": " + (get.get() ? "AN" : "AUS")), b -> {
            action.run();
            b.setMessage(Component.literal(name + ": " + (get.get() ? "AN" : "AUS")));
        }).bounds(x, y, w, 20).build();
    }

    private void cycle(int x, int y, int w, Supplier<String> text, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(text.get()), b -> {
            action.run();
            b.setMessage(Component.literal(text.get()));
        }).bounds(x, y, w, 20).build());
    }

    private static String next(String[] arr, String cur) {
        for (int i = 0; i < arr.length; i++) if (arr[i].equals(cur)) return arr[(i + 1) % arr.length];
        return arr[0];
    }

    @Override
    public void renderBackground(GuiGraphics g, int mx, int my, float delta) {
        super.renderBackground(g, mx, my, delta);
        g.fill(left - 8, top - 4, left + 104 * 3 + 8 + 8, this.height - Math.max(0, top - 2), 0xC0101018);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float delta) {
        super.render(g, mx, my, delta);
        MusicState st = SpotifySyncClient.state();
        g.drawString(this.font, "SPOTIFY SYNC - Music Experience", left, top, 0xFF00E5FF);
        if (st != null) {
            TrackInfo t = st.track;
            String song = t == null ? "Kein Song erkannt" : t.artist() + " - " + t.title();
            g.drawString(this.font, trim(song, 322), left, top + 12, 0xFFFFFFFF);
            g.drawString(this.font, trim(st.status + " | Quelle: " + st.source, 322), left, top + 23, 0xFFB0B8C8);
            String audio = SpotifySyncClient.audio() == null ? "-" : SpotifySyncClient.audio().sourceName();
            g.drawString(this.font, trim("Audio: " + audio + " | Lyrics: " + st.lyricsStatus, 322), left, top + 33, 0xFF8890A0);
        }
        g.drawString(this.font, "Redirect-URI im Spotify Dashboard: http://127.0.0.1:8888/callback", left, this.height - Math.max(0, top - 2) - 12, 0xFF6A7080);
    }

    private String trim(String s, int w) {
        if (this.font.width(s) <= w) return s;
        String out = s;
        while (out.length() > 1 && this.font.width(out + "...") > w) out = out.substring(0, out.length() - 1);
        return out + "...";
    }

    @Override
    public boolean isPauseScreen() { return false; }

    @Override
    public void onClose() {
        cfg.save();
        super.onClose();
    }

    private static final class Slider extends AbstractSliderButton {
        private final String label;
        private final float min, max;
        private final Consumer<Float> setter;

        Slider(int x, int y, int w, int h, String label, float min, float max, float cur, Consumer<Float> setter) {
            super(x, y, w, h, Component.empty(), (cur - min) / (max - min));
            this.label = label;
            this.min = min;
            this.max = max;
            this.setter = setter;
            updateMessage();
        }

        private float v() { return (float) (min + (max - min) * this.value); }

        @Override
        protected void updateMessage() {
            if (label == null) return;
            setMessage(Component.literal(label + ": " + String.format("%.1f", v())));
        }

        @Override
        protected void applyValue() { setter.accept(v()); }
    }
}

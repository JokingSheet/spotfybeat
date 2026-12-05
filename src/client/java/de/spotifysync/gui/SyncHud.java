package de.spotifysync.gui;

import de.spotifysync.RuntimeFlags;
import de.spotifysync.SpotifySyncClient;
import de.spotifysync.camera.CinematicCamera;
import de.spotifysync.config.ModConfig;
import de.spotifysync.effects.Perf;
import de.spotifysync.music.MusicState;
import de.spotifysync.music.TrackInfo;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElement;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** HUD: Songinfo, Fortschrittsbalken, Modus, Lyrics-Zeile und Bildschirm-Blitz. */
public final class SyncHud implements HudElement {
    @Override
    public void render(GuiGraphics g, DeltaTracker tracker) {
        Perf.frame();
        Minecraft mc = Minecraft.getInstance();
        ModConfig cfg = ModConfig.get();
        MusicState st = SpotifySyncClient.state();
        if (st == null || mc.player == null) return;
        int sw = mc.getWindow().getGuiScaledWidth();
        int sh = mc.getWindow().getGuiScaledHeight();

        // Blitz (abnehmend, auf 35 % Deckkraft begrenzt)
        float flash = SpotifySyncClient.effects() == null ? 0 : SpotifySyncClient.effects().consumeFlash(0.02f);
        if (flash > 0.01f && !RuntimeFlags.effectsDisabled) {
            int a = Math.min(90, (int) (flash * 255));
            g.fill(0, 0, sw, sh, (a << 24) | 0xFFFFFF);
        }

        if (!cfg.hudEnabled) return;
        TrackInfo t = st.track;
        int x = 8, y = 8, w = 190;
        boolean showLyric = cfg.hudLyricLine && SpotifySyncClient.effects() != null;
        String lyric = showLyric ? SpotifySyncClient.effects().lyrics().currentLine() : null;

        int h = 46 + (cfg.hudProgress ? 10 : 0);
        g.fill(x - 4, y - 4, x + w + 4, y + h, 0x99101018);
        g.fill(x - 4, y - 4, x - 2, y + h, 0xFF00E5FF);

        String title = t == null ? "Kein Song erkannt" : t.title();
        String artist = t == null ? st.status : t.artist();
        g.drawString(mc.font, trim(mc, title, w), x + 2, y, 0xFFFFFFFF);
        g.drawString(mc.font, trim(mc, artist, w), x + 2, y + 11, 0xFFB0B8C8);

        String mode = SpotifySyncClient.effects().preset().label
                + (CinematicCamera.INSTANCE.isActive() ? " | Cinematic" : "")
                + (RuntimeFlags.effectsDisabled ? " | Effekte AUS" : "")
                + (st.playing ? "" : " | pausiert");
        g.drawString(mc.font, trim(mc, mode, w), x + 2, y + 22, 0xFF00E5FF);

        int cy = y + 33;
        if (cfg.hudProgress && t != null) {
            long pos = st.positionMs();
            long dur = t.durationMs();
            g.fill(x + 2, cy, x + w, cy + 3, 0xFF2A2F3A);
            if (dur > 0) {
                int fill = (int) ((w - 2) * Math.min(1.0, (double) pos / dur));
                g.fill(x + 2, cy, x + 2 + fill, cy + 3, 0xFF00E5FF);
            }
            String time = fmt(pos) + (dur > 0 ? " / " + fmt(dur) : "");
            g.drawString(mc.font, time, x + 2, cy + 5, 0xFF8890A0);
        }

        // Eigene Textvisualisierung der aktuellen Lyrics-Zeile (Fallback, wenn Partikel nicht moeglich sind)
        if (lyric != null && (!SpotifySyncClient.effects().lyrics().available() || !cfg.lyricsEnabled)) {
            int tw = mc.font.width(lyric);
            g.drawString(mc.font, lyric, (sw - tw) / 2, sh - 70, 0xFFFFFFFF);
        }
    }

    private static String trim(Minecraft mc, String s, int w) {
        if (mc.font.width(s) <= w) return s;
        String out = s;
        while (out.length() > 1 && mc.font.width(out + "...") > w) out = out.substring(0, out.length() - 1);
        return out + "...";
    }

    private static String fmt(long ms) {
        long s = ms / 1000;
        return String.format("%d:%02d", s / 60, s % 60);
    }
}

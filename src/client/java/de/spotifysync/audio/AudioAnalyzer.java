package de.spotifysync.audio;

import de.spotifysync.config.ModConfig;
import de.spotifysync.music.MusicState;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.DataLine;
import javax.sound.sampled.Mixer;
import javax.sound.sampled.TargetDataLine;

/**
 * Echtzeit-Audioanalyse (FFT) in einem eigenen Thread.
 *
 * Live-Modus: liest von einem Loopback-Eingang ("Stereo Mix", "What U Hear", "Monitor of ..."), falls
 * das Betriebssystem einen solchen als Java-Mixer anbietet. Java kann System-Audio nicht direkt abgreifen.
 * Simulations-Modus: gibt es keinen Loopback, erzeugt die Mod einen BPM-basierten Puls
 * (Einstellung simulatedBpm), solange Spotify spielt.
 */
public final class AudioAnalyzer {
    private static final Logger LOGGER = LoggerFactory.getLogger("spotifysync");
    private static final float SAMPLE_RATE = 44100f;
    private static final int N = 2048;
    private static final int HOP = 1024;

    private final MusicState state;
    private final ModConfig cfg = ModConfig.get();
    private volatile AudioFeatures features = AudioFeatures.IDLE;
    private volatile boolean running;
    private volatile String sourceName = "-";
    private Thread thread;

    // Analyse-Zustand (nur im Analyse-Thread)
    private final FFT fft = new FFT(N);
    private final float[] re = new float[N];
    private final float[] im = new float[N];
    private final float[] hann = new float[N];
    private final float[] window = new float[N];
    private float peakBass = 4f, peakMid = 4f, peakHigh = 4f;
    private final float[] bassHist = new float[43];
    private int histIdx;
    private float prevBassN, levelFast, levelShort, levelSlow;
    private long lastBeatNs, beatId, climaxId, lastClimaxNs, calmSinceNs;
    private float lastBeatStrength;
    private final float[] bandPeak = new float[16];
    private final float[] spectrumSmooth = new float[16];

    public AudioAnalyzer(MusicState state) {
        this.state = state;
        for (int i = 0; i < N; i++) hann[i] = (float) (0.5 - 0.5 * Math.cos(2 * Math.PI * i / (N - 1)));
    }

    public AudioFeatures features() { return features; }
    public String sourceName() { return sourceName; }

    public void start() {
        if (running) return;
        running = true;
        thread = new Thread(this::run, "spotifysync-audio");
        thread.setDaemon(true);
        thread.start();
    }

    public void stop() {
        running = false;
        if (thread != null) thread.interrupt();
    }

    private void run() {
        while (running) {
            TargetDataLine line = null;
            try {
                line = openLoopback();
                if (line != null) runLive(line);
                else runSimulated();
            } catch (InterruptedException e) {
                return;
            } catch (Throwable t) {
                LOGGER.warn("Audioanalyse-Fehler, wechsle zur Simulation: {}", t.toString());
                try { runSimulated(); } catch (InterruptedException e) { return; }
            } finally {
                if (line != null) { try { line.stop(); line.close(); } catch (Exception ignored) { } }
            }
        }
    }

    private TargetDataLine openLoopback() {
        AudioFormat fmt = new AudioFormat(SAMPLE_RATE, 16, 1, true, false);
        DataLine.Info info = new DataLine.Info(TargetDataLine.class, fmt);
        String[] keys = {"stereo mix", "stereomix", "stereo-mix", "what u hear", "what you hear", "loopback", "monitor of", "wave out mix"};
        try {
            for (Mixer.Info mi : AudioSystem.getMixerInfo()) {
                String name = mi.getName().toLowerCase();
                boolean match = false;
                for (String k : keys) if (name.contains(k)) { match = true; break; }
                if (!match) continue;
                Mixer m = AudioSystem.getMixer(mi);
                if (!m.isLineSupported(info)) continue;
                TargetDataLine l = (TargetDataLine) m.getLine(info);
                l.open(fmt, HOP * 4);
                l.start();
                sourceName = "Live (" + mi.getName() + ")";
                LOGGER.info("Audio-Loopback gefunden: {}", mi.getName());
                return l;
            }
        } catch (Throwable t) {
            LOGGER.debug("Loopback nicht nutzbar: {}", t.toString());
        }
        return null;
    }

    private void runLive(TargetDataLine line) throws InterruptedException {
        byte[] buf = new byte[HOP * 2];
        while (running) {
            if (!cfg.beatDetectionEnabled) { features = AudioFeatures.IDLE; Thread.sleep(250); continue; }
            int read = 0;
            while (read < buf.length) {
                int r = line.read(buf, read, buf.length - read);
                if (r <= 0) throw new IllegalStateException("Audio-Lesefehler");
                read += r;
            }
            System.arraycopy(window, HOP, window, 0, N - HOP);
            for (int i = 0; i < HOP; i++) {
                int lo = buf[2 * i] & 0xFF;
                int hi = buf[2 * i + 1];
                window[N - HOP + i] = ((hi << 8) | lo) / 32768f;
            }
            analyze();
        }
    }

    private void analyze() {
        for (int i = 0; i < N; i++) { re[i] = window[i] * hann[i]; im[i] = 0; }
        fft.transform(re, im);
        float bass = band(1, 7), mid = band(8, 93), high = band(94, 372);
        peakBass = Math.max(Math.max(peakBass * 0.9995f, bass), N * 0.002f);
        peakMid = Math.max(Math.max(peakMid * 0.9995f, mid), N * 0.002f);
        peakHigh = Math.max(Math.max(peakHigh * 0.9995f, high), N * 0.002f);
        float bn = bass / peakBass, mn = mid / peakMid, hn = high / peakHigh;
        float silence = (bass + mid + high) < N * 0.003f ? 0f : 1f;
        float level = (0.6f * bn + 0.3f * mn + 0.1f * hn) * silence;
        float[] spec = new float[16];
        // 16 log-Baender ueber Bin 1..372 (ca. 43 Hz .. 16 kHz)
        for (int b = 0; b < 16; b++) {
            int lo = (int) Math.max(1, Math.round(Math.pow(372.0, b / 16.0)));
            int hi = (int) Math.max(lo, Math.round(Math.pow(372.0, (b + 1) / 16.0)) - 1);
            float e = band(lo, Math.min(hi, 372));
            bandPeak[b] = Math.max(Math.max(bandPeak[b] * 0.9995f, e), N * 0.002f);
            float v = Math.min(1f, e / bandPeak[b]) * silence;
            spectrumSmooth[b] += (v - spectrumSmooth[b]) * 0.45f;
            spec[b] = spectrumSmooth[b];
        }
        publish(bn * silence, mn * silence, hn * silence, level, System.nanoTime(), spec);
    }

    private float band(int lo, int hi) {
        float sum = 0;
        for (int i = lo; i <= hi; i++) sum += (float) Math.sqrt(re[i] * re[i] + im[i] * im[i]);
        return sum / (hi - lo + 1);
    }

    /** Gemeinsame Auswertung fuer Live- und Simulationsdaten. */
    private void publish(float bn, float mn, float hn, float level, long now, float[] spec) {
        levelFast += (level - levelFast) * 0.35f;
        levelShort += (level - levelShort) * 0.05f;
        levelSlow += (level - levelSlow) * 0.004f;

        float avg = 0;
        for (float v : bassHist) avg += v;
        avg /= bassHist.length;
        bassHist[histIdx] = bn;
        histIdx = (histIdx + 1) % bassHist.length;

        boolean beat = bn > avg * 1.3f + 0.05f && bn > prevBassN && bn > 0.25f && (now - lastBeatNs) > 230_000_000L;
        if (beat) {
            lastBeatNs = now;
            beatId++;
            float ratio = avg > 0.01f ? bn / avg : 2f;
            lastBeatStrength = Math.max(0.3f, Math.min(1f, 0.4f + (ratio - 1.3f) * 0.8f));
        }
        prevBassN = bn;

        boolean calm = levelSlow < 0.28f;
        if (calm) { if (calmSinceNs == 0) calmSinceNs = now; } else if (levelShort < 0.2f) { calmSinceNs = 0; }
        boolean calmLongEnough = calmSinceNs != 0 && (now - calmSinceNs) > 2_000_000_000L;
        boolean cooldown = (now - lastClimaxNs) > 12_000_000_000L;
        boolean drop = (calmLongEnough && levelShort > 0.55f) || (levelShort > 0.6f && levelShort > levelSlow * 1.8f);
        if (drop && cooldown) {
            climaxId++;
            lastClimaxNs = now;
            calmSinceNs = 0;
        }
        features = new AudioFeatures(beatId, lastBeatStrength, bn, mn, hn, levelFast, levelSlow, calm, climaxId, sourceName.startsWith("Live"), spec);
    }

    private void runSimulated() throws InterruptedException {
        sourceName = "Simuliert (" + cfg.simulatedBpm + " BPM)";
        long start = System.nanoTime();
        long lastBeat = start;
        int count = 0;
        float bassEnv = 0;
        while (running) {
            Thread.sleep(20);
            // Wenn ploetzlich ein Loopback verfuegbar wird, wuerde ein Neustart hier greifen - bewusst einfach gehalten.
            long now = System.nanoTime();
            if (!cfg.beatDetectionEnabled || !state.playing) {
                features = new AudioFeatures(beatId, 0, 0, 0, 0, 0, 0, true, climaxId, false, AudioFeatures.EMPTY);
                bassEnv = 0;
                continue;
            }
            long period = (long) (60_000_000_000.0 / Math.max(40, Math.min(240, cfg.simulatedBpm)));
            if (now - lastBeat >= period) {
                lastBeat += period;
                count++;
                bassEnv = (count % 4 == 1) ? 1.0f : 0.75f;
                beatId++;
                lastBeatStrength = bassEnv;
            }
            bassEnv *= 0.93f;
            double t = (now - start) / 1e9;
            float section = (float) (0.5 + 0.35 * Math.sin(2 * Math.PI * t / 40.0));
            float level = Math.min(1f, section * (0.5f + bassEnv * 0.6f));
            float[] spec = new float[16];
            for (int b = 0; b < 16; b++) {
                float shape = (float) (1.0 - b / 20.0);
                spec[b] = Math.min(1f, (bassEnv * shape + section * 0.35f) * (0.6f + 0.4f * (float) Math.abs(Math.sin(t * (1.3 + b * 0.37) + b))));
            }
            features = new AudioFeatures(beatId, lastBeatStrength, bassEnv, section * 0.6f, section * 0.4f,
                    level, section, section < 0.3f, climaxId, false, spec);
        }
    }
}

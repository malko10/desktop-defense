package desktopdefense.audio;

import java.util.Random;
import static desktopdefense.audio.GameAudio.Music;

/** Original 16-bar score. The pulse never restarts when the arrangement changes. */
final class ChipScore {
    // 22,050 samples/s. Four sixteenths per beat at 110.25 BPM.
    private static final int STEP = 3000, BAR = 16 * STEP;
    private static final int[][] CHORDS = {
            {45, 60, 64, 67, 69}, {41, 57, 60, 64, 65}, {36, 55, 60, 64, 67},
            {43, 59, 62, 67, 69}, {38, 57, 60, 62, 65}, {40, 56, 59, 62, 64}
    };
    private static final int[] CHANGES = {0, 1, 2, 3, 4, 0, 1, 5, 0, 1, 2, 3, 4, 1, 5, 5};
    private static final int[] ARP = {1, 3, 2, 4, 3, 2, 4, 2};
    // Eighth-note lead. Zero leaves space for the response from the arpeggio.
    private static final int[][] MELODY = {
            {76,0,0,72,74,76,0,79}, {77,0,76,72,0,69,0,0},
            {67,0,72,0,76,0,74,72}, {71,0,0,67,0,69,71,0},
            {74,0,77,76,0,74,72,0}, {72,0,0,69,0,64,0,0},
            {65,0,69,72,76,0,77,0}, {76,0,0,71,68,0,71,0},
            {69,72,76,0,81,0,79,76}, {77,0,0,72,74,0,76,0},
            {79,0,76,72,0,67,72,0}, {74,0,0,71,0,67,69,71},
            {69,0,74,0,77,0,76,74}, {72,0,69,65,0,69,72,0},
            {71,0,76,0,80,0,83,0}, {80,0,76,0,0,71,0,0}
    };
    private static final int[] PITCH = new int[96];
    private static final double[] PLUCK = new double[2048], BASS = new double[2048];
    private static final double[] KICK = new double[STEP], SNARE = new double[STEP], HAT = new double[STEP];
    static {
        for (int i = 0; i < PITCH.length; i++)
            PITCH[i] = (int)Math.round(0x1p32 * 440 * Math.pow(2, (i - 69) / 12.0) / 22050);
        for (int i = 0; i < PLUCK.length; i++) {
            double t = i * Math.PI * 2 / PLUCK.length;
            PLUCK[i] = .78 * Math.sin(t) + .21 * Math.sin(2*t) + .12 * Math.sin(3*t) + .05 * Math.sin(5*t);
            BASS[i] = .85 * Math.sin(t) - .13 * Math.sin(3*t) + .04 * Math.sin(5*t);
        }
        var noise = new Random(131);
        double prev = 0;
        for (int i = 0; i < STEP; i++) {
            double t = i / 22050.0, value = noise.nextDouble() * 2 - 1;
            KICK[i] = Math.sin(2 * Math.PI * (59 * t + 1.65 * (1 - Math.exp(-65*t)))) * Math.exp(-34*t);
            SNARE[i] = (.58 * value + .42 * Math.sin(2 * Math.PI * 194*t)) * Math.exp(-35*t);
            HAT[i] = (value - prev) * Math.exp(-98*t);
            prev = value;
        }
    }

    private int position;
    private double volume, beat, intensity;

    boolean idle() { return volume == 0; }
    void silence() { volume = 0; }

    private static double note(double[] wave, int pitch, int frame, int length) {
        if (pitch == 0) return 0;
        double decay = 1.0 - (double)frame / length;
        // Phase wraps at 2^32. Attack and decay reach zero at the note boundaries.
        return wave[(PITCH[pitch] * frame) >>> 21] * Math.min(1, frame / 96.0) * decay * decay;
    }

    void mix(int[] samples, Music track) {
        double level = track == Music.OFF ? 0 : track == Music.BREAK ? .66 : 1;
        for (int i = 0; i < samples.length; i++) {
            volume += Math.clamp(level - volume, -.00018, .00018);
            if (volume == 0) break;
            beat += Math.clamp((track == Music.BREAK ? 0 : 1) - beat, -.00008, .00008);
            intensity += Math.clamp((track == Music.BOSS ? 1 : 0) - intensity, -.00009, .00009);
            int bar = position / BAR, step = position % BAR / STEP, frame = position % STEP;
            int eighth = step / 2;
            int[] chord = CHORDS[CHANGES[bar]];
            double bass = note(BASS, chord[0], position % (4*STEP), 4*STEP);
            double arp = note(PLUCK, chord[ARP[eighth]], position % (2*STEP), 2*STEP);
            double lead = note(PLUCK, MELODY[bar][eighth], position % (2*STEP), 2*STEP);
            double echo = note(PLUCK, MELODY[eighth == 0 ? (bar + 15) % 16 : bar][(eighth + 7) % 8],
                    position % (2*STEP), 2*STEP);
            double rhythm = (step % 8 == 0 ? 1900 * KICK[frame] : 0)
                    + (step % 8 == 4 ? 1100 * SNARE[frame] : 0)
                    + (step % 4 == 2 ? 400 * HAT[frame] : 0);
            double rush = (step % 8 == 6 ? 1300 * KICK[frame] : 0)
                    + (step % 2 == 1 ? 750 * note(PLUCK, chord[ARP[7-eighth]] + 12, frame, STEP) : 0);
            samples[i] += (int)(volume * (1800*bass + 1020*arp + beat*(1950*lead + 430*echo + rhythm) + intensity*rush));
            if (++position == BAR * CHANGES.length) position = 0;
        }
    }
}

package desktopdefense.audio;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.IOException;
import java.util.Arrays;
import java.util.EnumMap;
import java.util.EnumSet;

/** Mixes the game's mono WAVs into a single output line, including on devices with few voices. */
final class CueMixer {
    static final AudioFormat FORMAT = new AudioFormat(22050, 16, 1, true, false);
    static final int FRAMES = 256;
    private final int[] sums = new int[FRAMES];
    private final EnumMap<SoundCue, Voice> bank = new EnumMap<>(SoundCue.class);
    private final EnumSet<SoundCue> playing = EnumSet.noneOf(SoundCue.class);
    private ChipScore score;

    private static final class Voice {
        final byte[] pcm;
        int offset;

        Voice(SoundCue cue) {
            byte[] samples;
            try (var stream = cue.samples()) {
                samples = FORMAT.matches(stream.getFormat()) ? stream.readAllBytes() : new byte[0];
            } catch (IOException | UnsupportedAudioFileException ex) {
                samples = new byte[0];
            }
            pcm = samples;
        }
    }

    boolean idle() { return playing.isEmpty() && (score == null || score.idle()); }
    void silence() {
        playing.clear();
        if (score != null) score.silence();
    }

    void start(SoundCue cue) {
        var voice = bank.computeIfAbsent(cue, Voice::new);
        if (voice.pcm.length > 0 && playing.add(cue)) voice.offset = 0;
    }

    int render(byte[] block) { return render(block, GameAudio.Music.OFF); }

    int render(byte[] block, GameAudio.Music track) {
        Arrays.fill(sums, 0);
        int count = 0;
        if (track != GameAudio.Music.OFF || score != null && !score.idle()) {
            if (score == null) score = new ChipScore();
            score.mix(sums, track);
            count = FRAMES;
        }
        for (var iterator = playing.iterator(); iterator.hasNext();) {
            var voice = bank.get(iterator.next());
            int frames = Math.min(FRAMES, (voice.pcm.length - voice.offset) / 2);
            for (int i = 0; i < frames; i++) {
                int offset = voice.offset + i * 2;
                sums[i] += (voice.pcm[offset] & 255) | (voice.pcm[offset + 1] << 8);
            }
            voice.offset += frames * 2;
            count = Math.max(count, frames);
            if (voice.offset == voice.pcm.length) iterator.remove();
        }
        for (int i = 0; i < count; i++) {
            int sample = sums[i];
            // Leave quiet sounds untouched and ease dense volleys into the 16-bit headroom.
            int excess = Math.abs(sample) - 24575;
            if (excess > 0) sample = Integer.signum(sample) * (24575 + (int)(8192L * excess / (8192L + excess)));
            block[i * 2] = (byte)sample;
            block[i * 2 + 1] = (byte)(sample >> 8);
        }
        return count * 2;
    }
}

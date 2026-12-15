package desktopdefense.audio;

import javax.sound.sampled.AudioFormat;
import java.util.Arrays;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SoundCueTest {
    @Test void musicChangesLayersOnTheSameClockFadesOutAndStopsImmediatelyOnMute() {
        var mixer = new CueMixer();
        var block = new byte[CueMixer.FRAMES * 2];
        var hashes = new HashSet<Integer>();
        for (var part : new GameAudio.Music[]{GameAudio.Music.WAVE, GameAudio.Music.BOSS, GameAudio.Music.BREAK}) {
            long energy = 0;
            for (int i = 0; i < 200; i++) {
                assertEquals(block.length, mixer.render(block, part));
                for (int j = 0; j < block.length; j += 2) {
                    int v = sample(block, j);
                    assertTrue(Math.abs(v) < 10000);
                    energy += (long)v * v;
                }
            }
            assertTrue(energy > 100_000_000L);
            assertTrue(hashes.add(Arrays.hashCode(block)));
        }
        for (int i = 0; i < 32; i++) mixer.render(block);
        assertTrue(mixer.idle());
        mixer.start(SoundCue.THUNDER);
        mixer.render(block, GameAudio.Music.BOSS);
        mixer.silence();
        assertEquals(0, mixer.render(block));
    }

    @Test void denseSoundsAndScoreStayInsideThePcmLimits() {
        var mixer = new CueMixer();
        var block = new byte[CueMixer.FRAMES * 2];
        for (var cue : SoundCue.values()) mixer.start(cue);
        int peak = 0;
        for (int i = 0; i < 120; i++) {
            mixer.render(block, GameAudio.Music.BOSS);
            for (int j = 0; j < block.length; j += 2) peak = Math.max(peak, Math.abs(sample(block, j)));
        }
        assertTrue(peak > 24575 && peak < 32767);
    }

    @Test void overlappingCuesMixWithoutRestartingAnActiveVoiceAndSilenceClearsTheTail() throws Exception {
        byte[] one, two;
        try (var first = SoundCue.BEAM.samples(); var second = SoundCue.HIT.samples()) {
            one = first.readAllBytes();
            two = second.readAllBytes();
        }
        var mixer = new CueMixer();
        byte[] block = new byte[2 * CueMixer.FRAMES];
        mixer.start(SoundCue.BEAM);
        assertEquals(block.length, mixer.render(block));
        assertArrayEquals(Arrays.copyOf(one, block.length), block);
        mixer.start(SoundCue.BEAM);
        mixer.start(SoundCue.HIT);
        assertEquals(block.length, mixer.render(block));
        for (int i = 0; i < block.length; i += 2)
            assertEquals(sample(one, i + block.length) + sample(two, i), sample(block, i));
        mixer.silence();
        assertTrue(mixer.idle());
        assertEquals(0, mixer.render(block));
        mixer.start(SoundCue.BEAM);
        int total = 0;
        while (!mixer.idle()) total += mixer.render(block);
        assertEquals(one.length, total);
    }

    private static int sample(byte[] pcm, int i) { return (pcm[i] & 255) | (pcm[i + 1] << 8); }

    @Test void allCuesContainDistinctPlayableMonoPcm() throws Exception {
        var hashes = new HashSet<Integer>();
        for (var cue : SoundCue.values()) {
            try (var stream = cue.samples()) {
                var fmt = stream.getFormat();
                assertEquals(AudioFormat.Encoding.PCM_SIGNED, fmt.getEncoding());
                assertEquals(22050f, fmt.getSampleRate());
                assertEquals(16, fmt.getSampleSizeInBits());
                assertEquals(1, fmt.getChannels());
                assertFalse(fmt.isBigEndian());
                byte[] pcm = stream.readAllBytes();
                assertEquals(stream.getFrameLength() * 2, pcm.length);
                assertTrue(stream.getFrameLength() > 1000);
                int peak = 0;
                for (int i = 0; i < pcm.length; i += 2)
                    peak = Math.max(peak, Math.abs((short)((pcm[i] & 255) | (pcm[i + 1] << 8))));
                assertTrue(peak > 1000 && peak < 26000, cue.name());
                assertTrue(hashes.add(Arrays.hashCode(pcm)));
            }
        }
    }
}

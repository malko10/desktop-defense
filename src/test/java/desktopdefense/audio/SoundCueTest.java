package desktopdefense.audio;

import javax.sound.sampled.AudioFormat;
import java.util.Arrays;
import java.util.HashSet;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class SoundCueTest {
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

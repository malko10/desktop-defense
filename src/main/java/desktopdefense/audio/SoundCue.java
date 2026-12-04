package desktopdefense.audio;

import javax.sound.sampled.*;
import java.io.*;
import java.util.Locale;

public enum SoundCue {
    SLASH, SHOT, HIT, DELETE, COIN, HURT, CORE, WAVE, CLEAR, BOSS, CAST, VICTORY, DEFEAT;

    AudioInputStream samples() throws IOException, UnsupportedAudioFileException {
        String path = "/audio/" + name().toLowerCase(Locale.ROOT) + ".wav";
        var file = SoundCue.class.getResource(path);
        if (file == null) throw new FileNotFoundException(path);
        return AudioSystem.getAudioInputStream(file);
    }
}

package desktopdefense.audio;

import javax.sound.sampled.*;
import java.io.*;
import java.util.Locale;

public enum SoundCue {
    SLASH, SHOT, HIT, DELETE, COIN, HURT, CORE, WAVE, CLEAR, BOSS, CAST, VICTORY, DEFEAT,
    EMBER_CHARGE, FLAME_WAVE, FORGE, EMBER_FADE, STORM_CHARGE, STORM_DASH, THUNDER,
    GRENADE_PIN, MAGNET_PULSE, BLAST, LASER_CHARGE, BEAM, RADIO, FLYBY, BOMB_IMPACT,
    LASER_SHOT, ROCKET_SHOT, RELOAD, REVIVE, DODGE;

    AudioInputStream samples() throws IOException, UnsupportedAudioFileException {
        String path = "/audio/" + name().toLowerCase(Locale.ROOT) + ".wav";
        var file = SoundCue.class.getResource(path);
        if (file == null) throw new FileNotFoundException(path);
        return AudioSystem.getAudioInputStream(file);
    }
}

package desktopdefense.audio;

import java.io.IOException;
import java.util.EnumMap;
import java.util.EnumSet;
import javax.sound.sampled.*;

/** All device I/O stays on one worker. Bursts of identical requests occupy one pending slot. */
public final class GameAudio implements AutoCloseable {
    private final EnumSet<SoundCue> pending = EnumSet.noneOf(SoundCue.class);
    private final EnumMap<SoundCue, Clip> clips = new EnumMap<>(SoundCue.class);
    private final EnumSet<SoundCue> unavailable = EnumSet.noneOf(SoundCue.class);
    private boolean muted, closed, stopRequested;
    private long generation;

    public GameAudio(boolean muted) {
        this.muted = muted;
        var thread = new Thread(this::run, "Desktop Defense audio");
        thread.setDaemon(true);
        thread.start();
    }

    public synchronized void play(SoundCue cue) {
        if (!closed && !muted && pending.add(cue)) notifyAll();
    }

    public synchronized void setMuted(boolean value) {
        muted = value;
        if (value) silence();
    }

    public synchronized void silence() {
        generation++;
        pending.clear();
        stopRequested = true;
        notifyAll();
    }

    @Override public synchronized void close() {
        closed = true;
        silence();
    }

    private void run() {
        try {
            while (true) {
                SoundCue cue = null;
                long requested;
                synchronized (this) {
                    while (!closed && !stopRequested && pending.isEmpty()) wait();
                    if (closed) return;
                    requested = generation;
                    if (stopRequested) stopRequested = false;
                    else {
                        cue = pending.iterator().next();
                        pending.remove(cue);
                    }
                }
                if (cue == null) {
                    for (Clip clip : clips.values()) clip.stop();
                    continue;
                }
                if (unavailable.contains(cue)) continue;
                var clip = clips.get(cue);
                if (clip == null) {
                    try (var pcm = cue.samples()) {
                        clip = AudioSystem.getClip();
                        clip.open(pcm);
                        clips.put(cue, clip);
                    } catch (IOException | UnsupportedAudioFileException | LineUnavailableException |
                             IllegalArgumentException | SecurityException ex) {
                        if (clip != null) clip.close();
                        unavailable.add(cue);
                        continue;
                    }
                }
                synchronized (this) {
                    if (closed || muted || requested != generation) continue;
                }
                if (!clip.isRunning()) {
                    clip.setFramePosition(0);
                    clip.start();
                }
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            for (var clip : clips.values()) clip.close();
        }
    }
}

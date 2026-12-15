package desktopdefense.audio;

import java.util.EnumSet;
import javax.sound.sampled.*;

/** All device I/O stays on one worker. Bursts of identical requests occupy one pending slot. */
public final class GameAudio implements AutoCloseable {
    public enum Music { OFF, BREAK, WAVE, BOSS }
    private Music music = Music.OFF;
    private final EnumSet<SoundCue> pending = EnumSet.noneOf(SoundCue.class);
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

    public synchronized void arrange(Music next) {
        if (closed || muted || next == music) return;
        music = next;
        notifyAll();
    }

    public synchronized void setMuted(boolean value) {
        muted = value;
        if (value) silence();
    }

    public synchronized void silence() {
        generation++;
        music = Music.OFF;
        pending.clear();
        stopRequested = true;
        notifyAll();
    }

    @Override public synchronized void close() {
        closed = true;
        silence();
    }

    private void run() {
        var mixer = new CueMixer();
        byte[] block = new byte[CueMixer.FRAMES * 2];
        var starting = EnumSet.noneOf(SoundCue.class);
        SourceDataLine line = null;
        long retryAt = 0;
        try {
            while (true) {
                boolean stop;
                Music track;
                long requested;
                synchronized (this) {
                    while (!closed && !stopRequested && pending.isEmpty() && mixer.idle() && music == Music.OFF) wait();
                    if (closed) return;
                    if (!stopRequested && line == null && retryAt != 0) {
                        long remaining = retryAt - System.nanoTime();
                        if (remaining > 0) {
                            pending.clear();
                            wait(1 + remaining / 1_000_000);
                            continue;
                        }
                    }
                    track = music;
                    requested = generation;
                    stop = stopRequested;
                    stopRequested = false;
                    starting.clear();
                    starting.addAll(pending);
                    pending.clear();
                }
                if (stop) {
                    mixer.silence();
                    if (line != null) {
                        line.stop();
                        line.flush();
                    }
                }
                if (line == null) {
                    if (starting.isEmpty() && track == Music.OFF) continue;
                    try {
                        line = AudioSystem.getSourceDataLine(CueMixer.FORMAT);
                        line.open(CueMixer.FORMAT, block.length * 4);
                    } catch (LineUnavailableException | IllegalArgumentException | SecurityException ex) {
                        if (line != null) line.close();
                        line = null;
                        retryAt = System.nanoTime() + 2_000_000_000L;
                        continue;
                    }
                }
                for (var cue : starting) mixer.start(cue);
                int bytes = mixer.render(block, track);
                if (bytes == 0) continue;
                synchronized (this) {
                    if (closed || muted || requested != generation) continue;
                }
                if (!line.isRunning()) line.start();
                line.write(block, 0, bytes);
            }
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            if (line != null) line.close();
        }
    }
}

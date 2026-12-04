package desktopdefense.core;

import javax.swing.Timer;

/** EDT-owned accumulator. Discard long stalls so a dragged window cannot fast-forward a fight. */
public final class GameLoop {
    private final Timer timer;
    private long last;
    private double pending;
    public GameLoop(Runnable step, Runnable paint) {
        timer = new Timer(8, event -> {
            long now = System.nanoTime();
            pending += Math.min((now - last) / 1_000_000_000.0, 0.10);
            last = now;
            if (pending < GameConfig.STEP) return;
            while (pending >= GameConfig.STEP) {
                step.run();
                pending -= GameConfig.STEP;
            }
            paint.run();
        });
        timer.setCoalesce(true);
    }
    public void start() {
        pending = 0;
        last = System.nanoTime();
        timer.start();
    }
    public void stop() { timer.stop(); }
}

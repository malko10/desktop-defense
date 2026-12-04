package desktopdefense.input;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.util.HashSet;
import java.util.Set;
import javax.swing.AbstractAction;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/** Swing supplies physical key edges, independently of the fixed-step simulation clock. */
public final class InputManager {
    private static final long DOUBLE_TAP_MS = 230;
    private final Set<Integer> held = new HashSet<>();
    private final Set<Integer> pressed = new HashSet<>();
    private int lastMoveKey, dashDirection;
    private long lastMoveTime;
    private boolean toggleRun;

    public void bind(JComponent component, Runnable activate, Runnable pause) {
        int[] keys = {KeyEvent.VK_A, KeyEvent.VK_D, KeyEvent.VK_LEFT, KeyEvent.VK_RIGHT,
                KeyEvent.VK_B, KeyEvent.VK_S, KeyEvent.VK_SHIFT, KeyEvent.VK_SPACE, KeyEvent.VK_J, KeyEvent.VK_K, KeyEvent.VK_L,
                KeyEvent.VK_ENTER, KeyEvent.VK_ESCAPE};
        var bindings = component.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        for (int key : keys) {
            for (boolean release : new boolean[]{false, true}) {
                var stroke = KeyStroke.getKeyStroke(key, 0, release);
                bindings.put(stroke, stroke);
                bindings.put(KeyStroke.getKeyStroke(key, InputEvent.SHIFT_DOWN_MASK, release), stroke);
                component.getActionMap().put(stroke, new AbstractAction() {
                    @Override public void actionPerformed(ActionEvent event) {
                        if (release) {
                            held.remove(key);
                        } else if (held.add(key)) {
                            pressed.add(key);
                            if (key == KeyEvent.VK_SHIFT) toggleRun = !toggleRun;
                            int direction = direction(key);
                            if (direction != 0) {
                                long when = event != null && event.getWhen() > 0 ? event.getWhen() : System.currentTimeMillis();
                                tap(key, direction, when);
                            }
                            if (key == KeyEvent.VK_ENTER) activate.run();
                            if (key == KeyEvent.VK_ESCAPE) pause.run();
                        }
                    }
                });
            }
        }
    }

    private static int direction(int key) {
        return switch (key) {
            case KeyEvent.VK_A, KeyEvent.VK_LEFT -> -1;
            case KeyEvent.VK_D, KeyEvent.VK_RIGHT -> 1;
            default -> 0;
        };
    }

    private void tap(int key, int direction, long when) {
        if (lastMoveKey == key && when >= lastMoveTime && when - lastMoveTime <= DOUBLE_TAP_MS) {
            dashDirection = direction;
            lastMoveKey = 0;
        } else {
            lastMoveKey = key;
            lastMoveTime = when;
        }
    }

    public Controls sample() {
        var result = new Controls(held.contains(KeyEvent.VK_A) || held.contains(KeyEvent.VK_LEFT),
                held.contains(KeyEvent.VK_D) || held.contains(KeyEvent.VK_RIGHT),
                pressed.contains(KeyEvent.VK_SPACE), held.contains(KeyEvent.VK_J) || pressed.contains(KeyEvent.VK_J),
                toggleRun, dashDirection, pressed.contains(KeyEvent.VK_B), held.contains(KeyEvent.VK_S), pressed.contains(KeyEvent.VK_K),
                pressed.contains(KeyEvent.VK_L));
        pressed.clear();
        toggleRun = false;
        dashDirection = 0;
        return result;
    }

    public void clear() {
        held.clear();
        pressed.clear();
        lastMoveKey = dashDirection = 0;
        toggleRun = false;
    }
}

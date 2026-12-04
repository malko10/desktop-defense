package desktopdefense.ui;

import desktopdefense.core.Game;
import desktopdefense.core.GameConfig;
import desktopdefense.input.InputManager;
import java.awt.Robot;
import javax.swing.JFrame;
import org.junit.jupiter.api.Tag;
import org.junit.jupiter.api.Test;
import static java.awt.event.KeyEvent.*;
import static org.junit.jupiter.api.Assertions.*;

@Tag("desktop")
class MovementKeyWindowTest extends DesktopWindowFixture {
    @Test void physicalShiftAndDoubleTapsReachTheGameView() throws Exception {
        var game = new Game(GameConfig.load());
        game.activate();
        var input = new InputManager();
        var window = edt(() -> {
            var view = new GameView(game);
            input.bind(view, () -> {}, () -> {});
            var frame = new JFrame();
            frame.setContentPane(view);
            frame.setSize(480, 240);
            frame.setLocationRelativeTo(null);
            frame.setAlwaysOnTop(true);
            frame.setVisible(true);
            frame.toFront();
            view.requestFocusInWindow();
            return frame;
        });
        var robot = new Robot();
        robot.setAutoDelay(12);
        try {
            var center = edt(() -> window.getContentPane().getLocationOnScreen());
            robot.mouseMove(center.x + 20, center.y + 20);
            robot.mousePress(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
            robot.mouseRelease(java.awt.event.InputEvent.BUTTON1_DOWN_MASK);
            await(() -> window.isFocused() && window.getContentPane().isFocusOwner() ? true : null);
            robot.keyPress(VK_SHIFT);
            robot.keyPress(VK_D);
            robot.waitForIdle();
            await(() -> {
                game.step(input.sample());
                return game.gait() == Game.Motion.RUN ? true : null;
            }, 35);
            robot.keyRelease(VK_SHIFT);
            robot.keyRelease(VK_D);
            robot.keyPress(VK_LEFT);
            robot.keyRelease(VK_LEFT);
            robot.keyPress(VK_LEFT);
            robot.keyRelease(VK_LEFT);
            robot.waitForIdle();
            edt(() -> { game.step(input.sample()); return null; });
            assertTrue(game.dashing());
            assertEquals(-1, game.facing());
            for (int i = 0; i < 10; i++) game.step(edt(input::sample));
            assertEquals(Game.Motion.IDLE, game.gait());
            robot.keyPress(VK_SHIFT);
            robot.keyRelease(VK_SHIFT);
            robot.keyPress(VK_A);
            robot.waitForIdle();
            edt(() -> { game.step(input.sample()); return null; });
            assertEquals(Game.Motion.WALK, game.gait());
        } finally {
            robot.keyRelease(VK_SHIFT);
            robot.keyRelease(VK_D);
            robot.keyRelease(VK_A);
            robot.keyRelease(VK_LEFT);
            edt(() -> { window.dispose(); return null; });
        }
    }
}

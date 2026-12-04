package desktopdefense.input;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import static java.awt.event.KeyEvent.*;
import static org.junit.jupiter.api.Assertions.*;

class InputManagerTest {
    private final InputManager input = new InputManager();
    private final JPanel panel = new JPanel();

    @BeforeEach void bind() { input.bind(panel, () -> {}, () -> {}); }

    private void key(int code, boolean release, boolean shift, long when) {
        var stroke = KeyStroke.getKeyStroke(code, shift ? InputEvent.SHIFT_DOWN_MASK : 0, release);
        var binding = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(stroke);
        assertNotNull(binding);
        panel.getActionMap().get(binding).actionPerformed(new ActionEvent(panel, 0, "", when, 0));
    }

    @Test void shiftTogglesOncePerPressAndModifiedMovementAndAttackCanRelease() {
        key(VK_SHIFT, false, true, 100);
        key(VK_SHIFT, false, true, 120);
        key(VK_D, false, true, 130);
        key(VK_J, false, true, 140);
        var step = input.sample();
        assertTrue(step.toggleRun() && step.right() && step.attack());
        assertFalse(input.sample().toggleRun());
        key(VK_D, true, true, 150);
        key(VK_SHIFT, true, false, 160);
        key(VK_J, true, false, 170);
        assertEquals(Controls.NONE, input.sample());
        key(VK_SHIFT, false, true, 200);
        assertTrue(input.sample().toggleRun());
    }

    @ParameterizedTest @CsvSource({"65,-1", "68,1", "37,-1", "39,1"})
    void doubleTapRequiresAReleaseAndSurvivesBothTapsBetweenTicks(int code, int direction) {
        key(code, false, false, 1000);
        key(code, false, false, 1020);
        assertEquals(0, input.sample().dashDirection());
        key(code, true, false, 1040);
        key(code, false, false, 1230);
        key(code, true, false, 1240);
        assertEquals(direction, input.sample().dashDirection());
        assertEquals(Controls.NONE, input.sample());
    }

    @Test void lRequestsOneUltimatePerPress() {
        var bindings = panel.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        assertNull(bindings.get(KeyStroke.getKeyStroke(VK_O, 0)));
        key(VK_L, false, false, 100);
        var controls = input.sample();
        assertTrue(controls.ultimate());
        assertFalse(controls.skill());
        key(VK_L, false, false, 120);
        assertFalse(input.sample().ultimate());
        key(VK_L, true, false, 140);
        key(VK_L, false, false, 150);
        assertTrue(input.sample().ultimate());
    }

    @Test void kRequestsOneSkillPerPressIndependentlyOfTheBasicAttack() {
        key(VK_K, false, false, 100);
        var first = input.sample();
        assertTrue(first.skill());
        assertFalse(first.attack());
        key(VK_K, false, false, 120);
        assertFalse(input.sample().skill());
        key(VK_K, true, true, 140);
        key(VK_K, false, true, 180);
        key(VK_K, true, false, 190);
        assertTrue(input.sample().skill());
        assertEquals(Controls.NONE, input.sample());
    }

    @Test void coreKeysDistinguishAnOpeningPressFromAHeldHeal() {
        key(VK_B, false, true, 100);
        key(VK_S, false, true, 101);
        var first = input.sample();
        assertTrue(first.shop() && first.heal());
        key(VK_B, false, true, 120);
        var held = input.sample();
        assertTrue(held.heal());
        assertFalse(held.shop());
        key(VK_S, true, false, 150);
        key(VK_B, true, false, 151);
        assertEquals(Controls.NONE, input.sample());
    }

    @Test void aliasesOppositeDirectionsSlowTapsAndFocusLossCancelThePair() {
        long when = 1000;
        for (int key : new int[]{VK_A, VK_LEFT, VK_D, VK_A}) {
            key(key, false, false, when);
            key(key, true, false, when + 10);
            when += 30;
            assertEquals(0, input.sample().dashDirection());
        }
        key(VK_A, false, false, when + 500);
        key(VK_A, true, false, when + 510);
        assertEquals(0, input.sample().dashDirection());
        input.clear();
        key(VK_A, false, false, when + 530);
        assertEquals(0, input.sample().dashDirection());
    }
}

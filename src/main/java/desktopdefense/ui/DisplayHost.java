package desktopdefense.ui;

import desktopdefense.platform.DesktopPlatform;
import javax.swing.*;
import java.awt.*;
import java.awt.event.WindowAdapter;
import java.awt.event.WindowEvent;
import static desktopdefense.core.GameConfig.*;

/** Owns native windows only. Changing presentation keeps the same view, game, inputs and save session. */
final class DisplayHost {
    private final GameView view;
    private final WindowAdapter events;
    private final Runnable resume, close;
    private final Timer screenChanges = new Timer(1500, e -> updateBounds());
    private DesktopPlatform platform = DesktopPlatform.detect();
    private JFrame frame, recovery;
    private boolean overlay, released;

    DisplayHost(GameView view, WindowAdapter events, Runnable resume, Runnable close) {
        this.view = view;
        this.events = events;
        this.resume = resume;
        this.close = close;
    }

    JFrame owner() { return released ? recovery : frame; }
    boolean isOpen() { return frame != null && frame.isDisplayable(); }
    boolean isCurrent(Window window) { return window == frame; }
    boolean isOverlay() { return overlay; }
    boolean isReleased() { return released; }

    void toggle() {
        if (overlay || platform.configuration() != null) showMode(!overlay);
    }

    void showMode(boolean preferOverlay) {
        if (preferOverlay && platform.configuration() != null) {
            JFrame candidate = null;
            try {
                candidate = new JFrame("Desktop Defense", platform.configuration());
                candidate.setUndecorated(true);
                candidate.setBackground(new Color(0, 0, 0, 0));
                candidate.getRootPane().setOpaque(false);
                candidate.getLayeredPane().setOpaque(false);
                candidate.setAlwaysOnTop(true);
                if (!candidate.isAlwaysOnTop()) throw new UnsupportedOperationException();
                candidate.setBounds(DesktopPlatform.workArea(platform.configuration()));
                install(candidate, true);
                screenChanges.start();
                return;
            } catch (UnsupportedOperationException | IllegalComponentStateException | SecurityException | AWTError ex) {
                if (candidate != null) candidate.dispose();
                platform = new DesktopPlatform(null, "투명 창 초기화 실패");
            }
        }
        screenChanges.stop();
        var regular = new JFrame("Desktop Defense");
        Rectangle area = DesktopPlatform.workArea(regular.getGraphicsConfiguration());
        double fit = Math.min(1, Math.min(area.width * .90 / WIDTH, area.height * .84 / HEIGHT));
        view.setPreferredSize(new Dimension((int)(WIDTH * fit), (int)(HEIGHT * fit)));
        install(regular, false);
    }

    private void install(JFrame candidate, boolean transparent) {
        var previous = frame;
        candidate.setIconImage(DialogStyle.ICON);
        candidate.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        candidate.addWindowFocusListener(events);
        candidate.addWindowListener(events);
        view.setDesktopMode(transparent, platform.fallbackReason());
        candidate.setContentPane(view);
        if (!transparent) {
            candidate.pack();
            candidate.setLocationRelativeTo(null);
        }
        // Ignore focus and disposal events from the outgoing peer.
        frame = candidate;
        try {
            candidate.setVisible(true);
        } catch (RuntimeException | AWTError ex) {
            frame = previous;
            throw ex;
        }
        overlay = transparent;
        if (previous != null) previous.dispose();
        view.requestFocusInWindow();
    }

    private void updateBounds() {
        if (!overlay || released) return;
        var primary = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        if (primary != platform.configuration().getDevice()) {
            platform = DesktopPlatform.detect();
            showMode(true);
            return;
        }
        Rectangle area = DesktopPlatform.workArea(platform.configuration());
        if (!frame.getBounds().equals(area)) frame.setBounds(area);
    }

    void minimizeWindow() { frame.setExtendedState(frame.getExtendedState() | Frame.ICONIFIED); }

    void release() {
        if (!overlay || released) return;
        released = true;
        screenChanges.stop();
        frame.setVisible(false);
        if (recovery == null) recovery = recoveryWindow();
        var area = DesktopPlatform.workArea(recovery.getGraphicsConfiguration());
        recovery.setLocation(area.x + Math.max(0, (area.width - recovery.getWidth()) / 2),
                area.y + Math.clamp((area.height - recovery.getHeight()) / 2 + (int)Math.round(view.panelDrop()),
                        0, Math.max(0, area.height - recovery.getHeight())));
        recovery.setExtendedState(Frame.NORMAL);
        recovery.setVisible(true);
    }

    private JFrame recoveryWindow() {
        var window = new JFrame("Desktop Defense · 게임 복귀");
        window.setIconImage(DialogStyle.ICON);
        window.setDefaultCloseOperation(WindowConstants.DO_NOTHING_ON_CLOSE);
        window.setAutoRequestFocus(false);
        window.setResizable(false);
        var panel = new JPanel(new BorderLayout(0, 10));
        DialogStyle.panel(panel);
        panel.add(DialogStyle.heading("게임이 일시정지되었습니다"), BorderLayout.NORTH);
        var actions = new JPanel(new FlowLayout(FlowLayout.LEADING, 4, 0));
        actions.setOpaque(false);
        var back = new JButton("게임 복귀");
        back.addActionListener(e -> restore(true));
        var regular = new JButton("일반 창으로 복귀");
        regular.addActionListener(e -> restore(false));
        var quit = new JButton("종료");
        quit.addActionListener(e -> close.run());
        DialogStyle.button(back, true);
        DialogStyle.button(regular, false);
        DialogStyle.button(quit, false);
        actions.add(back); actions.add(regular); actions.add(quit);
        panel.add(actions);
        window.setContentPane(panel);
        window.getRootPane().setDefaultButton(back);
        window.addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { close.run(); }
        });
        window.pack();
        return window;
    }

    private void restore(boolean preferOverlay) {
        if (!released) return;
        recovery.setVisible(false);
        released = false;
        if (preferOverlay) {
            updateBounds();
            frame.setExtendedState(Frame.NORMAL);
            frame.setVisible(true);
            frame.toFront();
            view.requestFocusInWindow();
            if (overlay) screenChanges.start();
        } else showMode(false);
        resume.run();
    }

    void dispose() {
        screenChanges.stop();
        var active = frame;
        frame = null;
        if (recovery != null) recovery.dispose();
        if (active != null) active.dispose();
    }
}

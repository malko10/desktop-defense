package desktopdefense.ui;

import desktopdefense.filesystem.IconCatalog;
import desktopdefense.filesystem.SourceFolders;
import desktopdefense.save.SaveData.Sources;
import java.awt.*;
import java.awt.event.*;
import java.nio.file.*;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.*;

/** Returns a new session selection only after Apply. Closing or cancelling preserves the current set. */
final class IconSetup extends JDialog {
    record Selection(Sources sources, IconCatalog icons) {}

    private final JCheckBox desktop = new JCheckBox("바탕화면"), downloads = new JCheckBox("다운로드");
    private final JTextField desktopPath = new JTextField(), downloadsPath = new JTextField(), custom = new JTextField();
    private final JButton browse = new JButton("찾아보기…"), apply = new JButton("선택 적용");
    private final JLabel status = new JLabel("기본 경로를 확인하는 중…");
    private SwingWorker<?, ?> worker;
    private SourceFolders sources;
    private Selection result;

    IconSetup(JFrame owner, List<Path> previous) {
        super(owner, "아이콘 폴더 설정", true);
        setDefaultCloseOperation(DISPOSE_ON_CLOSE);
        var panel = new JPanel(new GridBagLayout());
        DialogStyle.panel(panel);
        var c = new GridBagConstraints();
        c.anchor = GridBagConstraints.WEST;
        c.fill = GridBagConstraints.HORIZONTAL;
        c.insets = new Insets(3, 4, 3, 4);
        c.gridy = 0; c.gridwidth = 3;
        panel.add(DialogStyle.heading("파일 몬스터로 등장할 아이콘을 고르세요"), c);
        c.gridy++;
        var hint = new JLabel("바탕화면은 전체, 다른 폴더는 각각 최대 32개입니다. 파일은 변경하지 않습니다.");
        hint.setForeground(DialogStyle.MUTED);
        panel.add(hint, c);
        desktopPath.setEditable(false);
        downloadsPath.setEditable(false);
        for (var field : List.of(desktopPath, downloadsPath, custom)) DialogStyle.field(field);
        for (var check : List.of(desktop, downloads)) {
            check.setOpaque(false);
            check.setForeground(DialogStyle.TEXT);
        }
        desktopPath.setColumns(24);
        c.gridwidth = 1;
        addRow(panel, c, desktop, desktopPath);
        addRow(panel, c, downloads, downloadsPath);
        var customLabel = new JLabel("추가 폴더 (P)");
        customLabel.setForeground(DialogStyle.TEXT);
        customLabel.setDisplayedMnemonic(KeyEvent.VK_P);
        customLabel.setLabelFor(custom);
        addRow(panel, c, customLabel, custom);
        c.gridx = 2; c.weightx = 0;
        panel.add(browse, c);
        c.gridy++; c.gridx = 0; c.gridwidth = 3;
        status.setForeground(DialogStyle.GOLD);
        panel.add(status, c);

        var buttons = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        buttons.setOpaque(false);
        var cancel = new JButton("취소");
        var skip = new JButton("기본 아이콘 사용");
        for (var button : List.of(cancel, skip, browse, apply)) DialogStyle.button(button, button == apply);
        buttons.add(cancel); buttons.add(skip); buttons.add(apply);
        c.gridy++;
        panel.add(buttons, c);
        setContentPane(panel);
        getRootPane().setDefaultButton(apply);
        apply.setMnemonic(KeyEvent.VK_A);
        cancel.addActionListener(e -> dispose());
        skip.addActionListener(e -> { result = new Selection(Sources.of(List.of(), List.of()), IconCatalog.EMPTY); dispose(); });
        browse.addActionListener(e -> {
            var chooser = new JFileChooser();
            chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
            if (chooser.showOpenDialog(this) == JFileChooser.APPROVE_OPTION)
                custom.setText(chooser.getSelectedFile().getAbsolutePath());
        });
        apply.addActionListener(e -> scan());
        getRootPane().registerKeyboardAction(e -> dispose(), KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0),
                JComponent.WHEN_IN_FOCUSED_WINDOW);

        setControls(false);
        var detection = new SwingWorker<SourceFolders, Void>() {
            @Override protected SourceFolders doInBackground() { return SourceFolders.detect(); }
            @Override protected void done() {
                if (isCancelled() || !isDisplayable()) return;
                try { sources = get(); }
                catch (InterruptedException | ExecutionException ex) {
                    Path home = Path.of(System.getProperty("user.home"));
                    sources = new SourceFolders(home.resolve("Desktop"), home.resolve("Downloads"));
                }
                String paths = String.join("  +  ", sources.desktops().stream().map(Path::toString).toList());
                desktopPath.setText(paths);
                desktopPath.setCaretPosition(0);
                desktopPath.setToolTipText(paths);
                if (sources.desktops().size() > 1) desktop.setText("바탕화면 (개인·공용)");
                downloadsPath.setText(sources.downloads().toString());
                desktop.setSelected(previous.contains(sources.desktop()));
                downloads.setSelected(previous.contains(sources.downloads()));
                previous.stream().filter(p -> !sources.desktops().contains(p) && !p.equals(sources.downloads()))
                        .findFirst().ifPresent(p -> custom.setText(p.toString()));
                setControls(true);
                status.setText("선택한 항목이 없으면 기본 그림으로 플레이합니다.");
            }
        };
        worker = detection;
        pack();
        setLocationRelativeTo(owner);
        detection.execute();
    }

    private void addRow(JPanel panel, GridBagConstraints c, JComponent label, JTextField path) {
        c.gridy++; c.gridx = 0; c.weightx = 0;
        panel.add(label, c);
        c.gridx = 1; c.weightx = 1;
        panel.add(path, c);
    }

    private void setControls(boolean enabled) {
        desktop.setEnabled(enabled); downloads.setEnabled(enabled);
        custom.setEnabled(enabled); browse.setEnabled(enabled); apply.setEnabled(enabled);
    }

    private void scan() {
        var roots = new ArrayList<Path>();
        List<Path> desktops = desktop.isSelected() ? sources.desktops() : List.of();
        roots.addAll(desktops);
        if (downloads.isSelected()) roots.add(sources.downloads());
        if (!custom.getText().isBlank()) {
            try {
                Path path = Path.of(custom.getText().strip()).normalize();
                if (!path.isAbsolute() || path.getParent() == null) {
                    status.setText("추가 폴더는 드라이브 아래의 절대 경로를 선택하세요.");
                    return;
                }
                roots.add(path);
            } catch (InvalidPathException ex) {
                status.setText("추가 폴더 경로를 확인하세요.");
                return;
            }
        }
        setControls(false);
        status.setText("선택한 폴더의 아이콘을 불러오는 중…");
        var scan = new SwingWorker<IconCatalog, Void>() {
            @Override protected IconCatalog doInBackground() { return IconCatalog.scan(roots, desktops); }
            @Override protected void done() {
                if (isCancelled() || !isDisplayable()) return;
                try {
                    var catalog = get();
                    result = new Selection(Sources.of(roots, desktops), catalog);
                    dispose();
                } catch (InterruptedException | ExecutionException ex) {
                    status.setText("폴더를 읽지 못했습니다. 다시 선택하거나 기본 아이콘을 사용하세요.");
                    setControls(true);
                }
            }
        };
        worker = scan;
        scan.execute();
    }

    Selection choose() { setVisible(true); return result; }

    @Override public void dispose() {
        if (worker != null && !worker.isDone()) worker.cancel(true);
        super.dispose();
    }
}

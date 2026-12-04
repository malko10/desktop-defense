package desktopdefense.filesystem;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.nio.file.attribute.*;
import java.util.*;
import java.util.List;
import javax.swing.Icon;
import javax.swing.filechooser.FileSystemView;

import static java.nio.file.LinkOption.NOFOLLOW_LINKS;

/** Immutable session cache. Only copied pixels cross from the scanner to the renderer. */
public record IconCatalog(List<BufferedImage> images) {
    public static final IconCatalog EMPTY = new IconCatalog(List.of());
    static final int PER_FOLDER = 32, VISIT_LIMIT = 256, IMAGE_SIZE = 64;

    public IconCatalog { images = List.copyOf(images); }

    public BufferedImage forMonster(int id) {
        return images.isEmpty() ? null : images.get(Math.floorMod(id - 1, images.size()));
    }

    @FunctionalInterface
    interface Provider { Icon load(Path file) throws IOException; }

    public static IconCatalog scan(List<Path> selected) {
        return scan(selected, List.of());
    }

    public static IconCatalog scan(List<Path> selected, List<Path> desktopRoots) {
        var entries = collect(selected, desktopRoots);
        var shortcuts = entries.entrySet().stream().filter(e -> e.getValue().equals("LINK"))
                .map(Map.Entry::getKey).toList();
        return load(entries, path -> FileSystemView.getFileSystemView()
                .getSystemIcon(path.toFile(), IMAGE_SIZE, IMAGE_SIZE), WindowsShortcutIcons.read(shortcuts));
    }

    static IconCatalog scan(List<Path> selected, Provider provider) {
        return load(collect(selected, List.of()), provider, Map.of());
    }

    private static IconCatalog load(Map<Path, String> entries, Provider provider, Map<Path, BufferedImage> shortcuts) {
        var images = new ArrayList<BufferedImage>(entries.size());
        var defaults = new HashMap<String, BufferedImage>();
        for (var entry : entries.entrySet()) {
            if (Thread.currentThread().isInterrupted()) break;
            String type = entry.getValue();
            BufferedImage image = shortcuts.get(entry.getKey());
            if (!type.equals("LINK")) {
                try { image = copy(provider.load(entry.getKey())); }
                catch (IOException | RuntimeException ignored) { /* Use type art below. */ }
            }
            images.add(image != null ? image : defaults.computeIfAbsent(type, IconCatalog::fallback));
        }
        Collections.shuffle(images);
        return new IconCatalog(images);
    }

    static Map<Path, String> collect(List<Path> selected, List<Path> desktopRoots) {
        var found = new LinkedHashMap<Path, String>();
        var roots = new HashSet<Path>();
        for (Path selection : selected) {
            Path root = selection.toAbsolutePath().normalize();
            if (!roots.add(root) || Thread.currentThread().isInterrupted()) continue;
            try {
                boolean desktop = desktopRoots.contains(root);
                if (!safeDirectory(root, desktop)) continue;
                try (var entries = Files.newDirectoryStream(root)) {
                    int accepted = 0, visited = 0;
                    for (Path path : entries) {
                        if (Thread.currentThread().isInterrupted() || (!desktop && ++visited > VISIT_LIMIT)) break;
                        try {
                            var attrs = attributes(path);
                            if ((!attrs.isRegularFile() && !attrs.isDirectory()) || excluded(path, attrs)) continue;
                            found.put(path, typeOf(path, attrs.isDirectory()));
                            if (!desktop && ++accepted >= PER_FOLDER) break;
                        } catch (IOException | SecurityException ignored) { /* A disappearing entry is normal. */ }
                    }
                }
            } catch (IOException | DirectoryIteratorException | SecurityException ignored) {
                // Keep icons already collected from other selected folders.
            }
        }
        return found;
    }

    private static BasicFileAttributes attributes(Path path) throws IOException {
        if (path.getFileSystem().supportedFileAttributeViews().contains("dos"))
            return Files.readAttributes(path, DosFileAttributes.class, NOFOLLOW_LINKS);
        return Files.readAttributes(path, BasicFileAttributes.class, NOFOLLOW_LINKS);
    }

    private static boolean excluded(Path path, BasicFileAttributes attrs) throws IOException {
        return attrs.isSymbolicLink() || attrs.isOther() || path.getFileName().toString().startsWith(".")
                || Files.isHidden(path) || attrs instanceof DosFileAttributes dos && (dos.isSystem() || dos.isHidden());
    }

    private static boolean safeDirectory(Path root, boolean desktop) throws IOException {
        if (root.getParent() == null) return false;
        for (Path part = root; part.getParent() != null; part = part.getParent()) {
            var attrs = attributes(part);
            if (!attrs.isDirectory() || attrs.isSymbolicLink() || attrs.isOther()) return false;
            // The Windows common Desktop itself is hidden. Its children still use the normal filters.
            if (part.equals(root) && ((!desktop && excluded(part, attrs))
                    || attrs instanceof DosFileAttributes dos && dos.isSystem())) return false;
        }
        return true;
    }

    private static String typeOf(Path path, boolean folder) {
        String name = path.getFileName().toString().toLowerCase(Locale.ROOT);
        String ext = name.substring(name.lastIndexOf('.') + 1);
        if (folder) return ext.equals("app") ? "APP" : "DIR";
        return switch (ext) {
            case "url", "lnk", "desktop", "website" -> "LINK";
            case "exe", "msi", "jar" -> "APP";
            case "zip", "gz", "rar", "7z", "tar" -> "ZIP";
            case "txt", "md", "log" -> "TXT";
            case "jpg", "jpeg", "png", "gif", "bmp", "webp" -> "IMG";
            case "pdf" -> "PDF";
            default -> "FILE";
        };
    }

    private static BufferedImage copy(Icon icon) {
        if (icon == null) return null;
        int w = icon.getIconWidth(), h = icon.getIconHeight();
        if (w < 1 || h < 1) return null;
        double scale = IMAGE_SIZE / (double) Math.max(w, h);
        var image = new BufferedImage(Math.max(1, (int) Math.round(w * scale)),
                Math.max(1, (int) Math.round(h * scale)), BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
            g.scale(scale, scale);
            icon.paintIcon(null, g, 0, 0);
        } finally { g.dispose(); }
        return image;
    }

    private static BufferedImage fallback(String type) {
        var image = new BufferedImage(48, 48, BufferedImage.TYPE_INT_ARGB);
        var g = image.createGraphics();
        try {
            g.setColor(new Color(0x25364b));
            g.fillRoundRect(3, 2, 42, 44, 6, 6);
            g.setColor(type.equals("DIR") || type.equals("ZIP") ? new Color(0xffcc83) : new Color(0x98e2d1));
            g.fillRoundRect(6, 5, 36, 35, 4, 4);
            g.setColor(new Color(0x25364b));
            g.setFont(new Font(Font.MONOSPACED, Font.BOLD, 12));
            g.drawString(type, (48 - g.getFontMetrics().stringWidth(type)) / 2, 27);
        } finally { g.dispose(); }
        return image;
    }
}

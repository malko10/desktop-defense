package desktopdefense.filesystem;

import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.*;
import java.util.concurrent.*;
import javax.imageio.ImageIO;

/** One local icon-resource reader per scan. The fixed script receives paths as data on stdin. */
final class WindowsShortcutIcons {
    static Map<Path, BufferedImage> read(List<Path> entries) {
        if (entries.isEmpty() || !System.getProperty("os.name", "").startsWith("Windows")) return Map.of();
        var paths = entries.stream().filter(p -> {
            String name = p.getFileName().toString().toLowerCase(Locale.ROOT);
            return name.endsWith(".lnk") || name.endsWith(".url");
        }).toList();
        String root = System.getenv("SystemRoot");
        if (paths.isEmpty() || root == null || Thread.currentThread().isInterrupted()) return Map.of();
        Process process = null;
        try (var script = WindowsShortcutIcons.class.getResourceAsStream("/windows/shortcut-icons.ps1")) {
            if (script == null) return Map.of();
            var source = new String(script.readAllBytes(), StandardCharsets.UTF_8);
            var encoded = Base64.getEncoder().encodeToString(source.getBytes(StandardCharsets.UTF_16LE));
            var child = new ProcessBuilder(Path.of(root, "System32", "WindowsPowerShell", "v1.0",
                    "powershell.exe").toString(), "-NoProfile", "-NonInteractive", "-EncodedCommand", encoded)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            process = child;
            var reader = new FutureTask<>(() -> exchange(child, paths));
            Thread.startVirtualThread(reader);
            return reader.get(15L + paths.size(), TimeUnit.SECONDS);
        } catch (IOException | ExecutionException | TimeoutException | SecurityException ex) {
            return Map.of();
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            return Map.of();
        } finally {
            if (process != null && process.isAlive()) process.destroy();
        }
    }

    private static Map<Path, BufferedImage> exchange(Process process, List<Path> paths) throws IOException {
        var result = new HashMap<Path, BufferedImage>();
        try (var writer = process.outputWriter(StandardCharsets.US_ASCII);
             var reader = process.inputReader(StandardCharsets.US_ASCII)) {
            for (Path path : paths) {
                writer.write(Base64.getEncoder().encodeToString(path.toString().getBytes(StandardCharsets.UTF_8)));
                writer.newLine();
                writer.flush();
                String png = reader.readLine();
                if (png == null) break;
                if (!png.isEmpty()) {
                    var image = ImageIO.read(new ByteArrayInputStream(Base64.getDecoder().decode(png)));
                    if (image != null) result.put(path, image);
                }
            }
        }
        return result;
    }

    private WindowsShortcutIcons() {}
}

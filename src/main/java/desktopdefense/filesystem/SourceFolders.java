package desktopdefense.filesystem;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.Locale;
import java.util.List;
import java.util.concurrent.TimeUnit;

/** Resolve the two suggested folders. Enumerating their contents requires a separate user selection. */
public record SourceFolders(Path desktop, Path downloads, Path commonDesktop) {
    public SourceFolders(Path desktop, Path downloads) { this(desktop, downloads, null); }

    public List<Path> desktops() {
        return commonDesktop == null || commonDesktop.equals(desktop) ? List.of(desktop) : List.of(desktop, commonDesktop);
    }
    public static SourceFolders detect() {
        Path home = Path.of(System.getProperty("user.home")).toAbsolutePath();
        Path desktop = home.resolve("Desktop"), downloads = home.resolve("Downloads");
        String os = System.getProperty("os.name", "").toLowerCase(Locale.ROOT);
        if (os.startsWith("windows")) {
            return windowsFolders(desktop, downloads);
        }
        if (os.contains("linux")) {
            String config = System.getenv("XDG_CONFIG_HOME");
            Path file = (config == null || config.isBlank() ? home.resolve(".config") : Path.of(config))
                    .resolve("user-dirs.dirs");
            if (Files.isRegularFile(file, LinkOption.NOFOLLOW_LINKS)) {
                try (var reader = Files.newBufferedReader(file)) {
                    for (String line; (line = reader.readLine()) != null;) {
                        if (line.startsWith("XDG_DESKTOP_DIR=")) desktop = xdg(line, home, desktop);
                        if (line.startsWith("XDG_DOWNLOAD_DIR=")) downloads = xdg(line, home, downloads);
                    }
                } catch (IOException | SecurityException ignored) { }
            }
        }
        return new SourceFolders(desktop, downloads);
    }

    static Path xdg(String line, Path home, Path fallback) {
        String value = line.substring(line.indexOf('=') + 1).trim();
        if (!value.startsWith("\"") || !value.endsWith("\"") || value.length() < 2) return fallback;
        value = value.substring(1, value.length() - 1);
        if (value.equals("$HOME")) return home;
        try {
            if (value.startsWith("$HOME/")) return home.resolve(value.substring(6)).normalize();
            Path path = Path.of(value);
            return path.isAbsolute() ? path.normalize() : fallback;
        } catch (InvalidPathException ignored) { return fallback; }
    }

    private static SourceFolders windowsFolders(Path desktop, Path downloads) {
        // Read only these two known-folder values, including OneDrive and redirected Downloads.
        String systemRoot = System.getenv("SystemRoot");
        String shared = System.getenv("PUBLIC");
        Path publicDesktop = shared != null && Path.of(shared).isAbsolute() ? Path.of(shared, "Desktop") : null;
        var defaults = new SourceFolders(desktop, downloads, publicDesktop);
        if (systemRoot == null) return defaults;
        Process query = null;
        try {
            String script = "[Console]::OutputEncoding=[Text.UTF8Encoding]::new($false);"
                    + "[Console]::WriteLine([Environment]::GetFolderPath('DesktopDirectory'));"
                    + "[Console]::WriteLine([Microsoft.Win32.Registry]::GetValue("
                    + "'HKEY_CURRENT_USER\\Software\\Microsoft\\Windows\\CurrentVersion\\Explorer\\User Shell Folders',"
                    + "'{374DE290-123F-4565-9164-39C4925E467B}',''));"
                    + "[Console]::WriteLine([Environment]::GetFolderPath('CommonDesktopDirectory'))";
            query = new ProcessBuilder(Path.of(systemRoot, "System32", "WindowsPowerShell", "v1.0",
                    "powershell.exe").toString(), "-NoProfile", "-NonInteractive", "-Command", script)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start();
            if (!query.waitFor(4, TimeUnit.SECONDS) || query.exitValue() != 0) return defaults;
            try (var reader = query.inputReader(StandardCharsets.UTF_8)) {
                String first = reader.readLine(), second = reader.readLine(), common = reader.readLine();
                if (first != null && Path.of(first).isAbsolute()) desktop = Path.of(first);
                if (second != null && Path.of(second).isAbsolute()) downloads = Path.of(second);
                return new SourceFolders(desktop, downloads,
                        common != null && Path.of(common).isAbsolute() ? Path.of(common) : publicDesktop);
            }
        } catch (IOException | IllegalArgumentException | SecurityException ignored) {
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        } finally {
            if (query != null) query.destroy();
        }
        return defaults;
    }
}

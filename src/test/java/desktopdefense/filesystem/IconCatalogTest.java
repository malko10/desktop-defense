package desktopdefense.filesystem;

import java.awt.Color;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.atomic.AtomicInteger;
import javax.swing.ImageIcon;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.api.Assumptions;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;
import static org.junit.jupiter.api.Assertions.*;

class IconCatalogTest {
    @TempDir Path temp;

    @Test void copiesNativeIconOncePerPathAndKeepsAspectRatio() throws Exception {
        var file = Files.writeString(temp.resolve("local.txt"), "untouched");
        var source = new BufferedImage(24, 12, BufferedImage.TYPE_INT_ARGB);
        var g = source.createGraphics();
        g.setColor(Color.ORANGE); g.fillRect(0, 0, 24, 12); g.dispose();
        var calls = new AtomicInteger();
        var catalog = IconCatalog.scan(List.of(temp, temp), path -> {
            calls.incrementAndGet();
            return new ImageIcon(source);
        });
        assertEquals(1, calls.get());
        var icon = catalog.forMonster(1);
        assertEquals(64, icon.getWidth());
        assertEquals(32, icon.getHeight());
        assertEquals(Color.ORANGE.getRGB(), icon.getRGB(1, 1));
        source.setRGB(0, 0, Color.RED.getRGB());
        assertSame(icon, catalog.forMonster(40));
        assertEquals(Color.ORANGE.getRGB(), icon.getRGB(0, 0));
        assertEquals("untouched", Files.readString(file));
    }

    @Test void onlyDirectVisibleChildrenOfSelectedFoldersReachProvider() throws Exception {
        var root = Files.createDirectory(temp.resolve("selected"));
        var child = Files.createDirectory(root.resolve("inside"));
        Files.createFile(child.resolve("nested.txt"));
        Files.createFile(root.resolve(".hidden.txt"));
        Files.createFile(root.resolve("picture.png"));
        Files.createFile(temp.resolve("outside.pdf"));
        var seen = new HashSet<String>();
        var catalog = IconCatalog.scan(List.of(root), path -> {
            seen.add(path.getFileName().toString());
            return null;
        });
        assertEquals(Set.of("inside", "picture.png"), seen);
        assertEquals(2, catalog.images().size());
    }

    @Test void nativeErrorsAndShortcutsUseLocalTypedIcons() throws Exception {
        for (String name : List.of("one.zip", "two.zip", "program.lnk", "letter.pdf"))
            Files.createFile(temp.resolve(name));
        var seen = new HashSet<String>();
        var catalog = IconCatalog.scan(List.of(temp), path -> {
            seen.add(path.getFileName().toString());
            throw new IOException("unavailable");
        });
        assertEquals(Set.of("one.zip", "two.zip", "letter.pdf"), seen);
        assertEquals(4, catalog.images().size());
        assertEquals(3, new HashSet<>(catalog.images()).size());
    }

    @Test void emptyMissingAndNonDirectorySourcesWorkWithoutIcons() throws Exception {
        assertNull(IconCatalog.scan(List.of(temp)).forMonster(1));
        var file = Files.createFile(temp.resolve("not-a-folder"));
        assertTrue(IconCatalog.scan(List.of(file, temp.resolve("missing"))).images().isEmpty());
    }

    @Test void capsLargeFoldersWithoutPreventingAnotherSelection() throws IOException {
        var first = Files.createDirectory(temp.resolve("first"));
        var second = Files.createDirectory(temp.resolve("second"));
        for (int i = 0; i < 80; i++) Files.createFile(first.resolve("file" + i));
        Files.createFile(second.resolve("one"));
        assertEquals(IconCatalog.PER_FOLDER + 1, IconCatalog.scan(List.of(first, second), p -> null).images().size());
    }

    @Test void desktopIncludesEveryEligibleEntryPastBothLimitsAndOnlyFromSelectedRoots() throws IOException {
        Path personal = Files.createDirectory(temp.resolve("personal"));
        Path common = Files.createDirectory(temp.resolve("common"));
        Path downloads = Files.createDirectory(temp.resolve("downloads"));
        for (int i = 0; i < 280; i++) Files.createFile(personal.resolve(i + ".txt"));
        Files.createFile(common.resolve("shared.txt"));
        Files.createFile(common.resolve(".hidden.txt"));
        Files.createFile(downloads.resolve("outside.txt"));
        if (FileSystems.getDefault().supportedFileAttributeViews().contains("dos"))
            Files.setAttribute(common, "dos:hidden", true);
        var roots = new SourceFolders(personal, downloads, common).desktops();
        var files = IconCatalog.collect(roots, roots);
        assertEquals(281, files.size());
        assertTrue(files.containsKey(common.resolve("shared.txt")));
        assertFalse(files.containsKey(downloads.resolve("outside.txt")));
        assertEquals(280, IconCatalog.collect(List.of(personal), roots).size());
        assertEquals(List.of(personal), new SourceFolders(personal, downloads, personal).desktops());
    }

    @Test @EnabledOnOs(OS.WINDOWS)
    void windowsShortcutReaderUsesLocalIconsAndNeverNeedsTheUrlTarget() throws Exception {
        Path first = temp.resolve("사용자 링크.lnk");
        Path same = temp.resolve("같은 아이콘.url");
        Path other = temp.resolve("다른 아이콘.url");
        Path generic = temp.resolve("웹.url");
        Path dll = Path.of(System.getenv("SystemRoot"), "System32", "shell32.dll");
        String url = "[InternetShortcut]\r\nURL=https://example.invalid/never-open\r\n";
        Files.writeString(same, url + "IconFile=" + dll + "\r\nIconIndex=3\r\n");
        Files.writeString(other, url + "IconFile=" + dll + "\r\nIconIndex=0\r\n");
        Files.writeString(generic, url);
        var create = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                "$s=(New-Object -ComObject WScript.Shell).CreateShortcut($env:ICON_TEST_SHORTCUT);"
                + "$s.TargetPath=$env:ICON_TEST_DLL;$s.IconLocation=$env:ICON_TEST_DLL+',3';$s.Save()");
        create.environment().put("ICON_TEST_SHORTCUT", first.toString());
        create.environment().put("ICON_TEST_DLL", dll.toString());
        assertEquals(0, create.start().waitFor());
        var inputs = List.of(first, same, other, generic);
        byte[] before = Files.readAllBytes(first);
        var images = WindowsShortcutIcons.read(inputs);
        assertEquals(Set.copyOf(inputs), images.keySet());
        var png = images.get(first);
        int w = png.getWidth(), h = png.getHeight();
        var pixels = png.getRGB(0, 0, w, h, null, 0, w);
        assertArrayEquals(pixels, images.get(same).getRGB(0, 0, w, h, null, 0, w));
        assertFalse(Arrays.equals(pixels, images.get(other).getRGB(0, 0, w, h, null, 0, w)));
        assertArrayEquals(before, Files.readAllBytes(first));
        assertEquals(url, Files.readString(generic));
    }

    @Test void symlinkEntriesAndRootsAreSkippedWhenHostAllowsThem() throws IOException {
        var root = Files.createDirectory(temp.resolve("roots"));
        var other = Files.createDirectory(temp.resolve("elsewhere"));
        var sub = Files.createDirectory(other.resolve("sub"));
        Files.createFile(sub.resolve("private.txt"));
        Path link = root.resolve("linked");
        try { Files.createSymbolicLink(link, other); }
        catch (IOException | UnsupportedOperationException ex) { Assumptions.abort("Symbolic links unavailable"); }
        assertTrue(IconCatalog.scan(List.of(root, link, link.resolve("sub")), p -> fail()).images().isEmpty());
    }

    @Test @EnabledOnOs(OS.WINDOWS)
    void skipsWindowsJunctionsAndDosHiddenOrSystemEntries() throws Exception {
        Path root = Files.createDirectory(temp.resolve("allowed"));
        Path target = Files.createDirectory(temp.resolve("junction-target"));
        Path child = Files.createDirectory(target.resolve("sub"));
        Files.createFile(child.resolve("outside.txt"));
        Path junction = root.resolve("junction");
        var builder = new ProcessBuilder("powershell.exe", "-NoProfile", "-NonInteractive", "-Command",
                "New-Item -ItemType Junction -Path $env:ICON_TEST_LINK -Target $env:ICON_TEST_TARGET -ErrorAction Stop | Out-Null");
        builder.environment().put("ICON_TEST_LINK", junction.toString());
        builder.environment().put("ICON_TEST_TARGET", target.toString());
        assertEquals(0, builder.start().waitFor());
        Files.setAttribute(Files.createFile(root.resolve("hidden.txt")), "dos:hidden", true);
        Files.setAttribute(Files.createFile(root.resolve("system.txt")), "dos:system", true);
        assertTrue(IconCatalog.scan(List.of(root, junction, junction.resolve("sub")), path -> fail()).images().isEmpty());
    }

    @Test void parsesLocalizedXdgPathWithoutExecutingShellSyntax() {
        assertEquals(temp.resolve("내 바탕화면"), SourceFolders.xdg("XDG_DESKTOP_DIR=\"$HOME/내 바탕화면\"", temp, temp));
        assertEquals(temp, SourceFolders.xdg("XDG_DOWNLOAD_DIR=\"$(anything)\"", temp, temp));
    }
}

package desktopdefense.ui;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.io.TempDir;
import javax.swing.SwingUtilities;
import java.nio.file.Path;
import java.util.concurrent.Callable;
import java.util.concurrent.FutureTask;
import java.util.function.Supplier;

abstract class DesktopWindowFixture {
    @TempDir Path saves;
    private String oldSaveDirectory;

    @BeforeEach void useIsolatedSaves() {
        oldSaveDirectory = System.getProperty("desktopdefense.dataDir");
        System.setProperty("desktopdefense.dataDir", saves.toString());
    }

    @AfterEach void restoreSaveDirectory() {
        if (oldSaveDirectory == null) System.clearProperty("desktopdefense.dataDir");
        else System.setProperty("desktopdefense.dataDir", oldSaveDirectory);
    }

    static <T> T edt(Callable<T> action) throws Exception {
        var task = new FutureTask<>(action);
        SwingUtilities.invokeAndWait(task);
        return task.get();
    }

    static <T> T await(Supplier<T> lookup) throws Exception {
        return await(lookup, 200);
    }

    static <T> T await(Supplier<T> lookup, int attempts) throws Exception {
        for (int i = 0; i < attempts; i++) {
            T value = edt(lookup::get);
            if (value != null) return value;
            Thread.sleep(50);
        }
        throw new AssertionError("Timed out waiting for game UI");
    }
}

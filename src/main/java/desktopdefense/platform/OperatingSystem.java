package desktopdefense.platform;

import java.util.Locale;

public enum OperatingSystem {
    WINDOWS, LINUX, MACOS, UNKNOWN;

    public static OperatingSystem current() { return identify(System.getProperty("os.name", "")); }

    public static OperatingSystem identify(String name) {
        String os = name.toLowerCase(Locale.ROOT);
        if (os.startsWith("mac") || os.startsWith("darwin")) return MACOS;
        if (os.startsWith("windows")) return WINDOWS;
        if (os.equals("linux")) return LINUX;
        return UNKNOWN;
    }
}

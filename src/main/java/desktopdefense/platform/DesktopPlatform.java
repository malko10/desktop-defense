package desktopdefense.platform;

import java.awt.*;

/** AWT reports bounds and insets in the same user-space coordinates as Swing input. */
public record DesktopPlatform(GraphicsConfiguration configuration, String fallbackReason) {
    public static DesktopPlatform detect() {
        String reason = sessionRestriction(System.getProperty("os.name", ""), System.getenv("XDG_SESSION_TYPE"),
                System.getenv("WAYLAND_DISPLAY"));
        if (GraphicsEnvironment.isHeadless()) return new DesktopPlatform(null, "그래픽 화면 없음");
        var device = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice();
        if (reason != null) return new DesktopPlatform(null, reason);
        if (!Toolkit.getDefaultToolkit().isAlwaysOnTopSupported())
            return new DesktopPlatform(null, "창 고정 미지원");
        if (device.isWindowTranslucencySupported(GraphicsDevice.WindowTranslucency.PERPIXEL_TRANSLUCENT)) {
            var preferred = device.getDefaultConfiguration();
            if (preferred.isTranslucencyCapable()) return new DesktopPlatform(preferred, null);
            for (var gc : device.getConfigurations())
                if (gc.isTranslucencyCapable()) return new DesktopPlatform(gc, null);
        }
        return new DesktopPlatform(null, "투명 창 미지원");
    }

    static String sessionRestriction(String osName, String session, String waylandDisplay) {
        OperatingSystem os = OperatingSystem.identify(osName);
        if (os == OperatingSystem.WINDOWS || os == OperatingSystem.MACOS) return null;
        if (os != OperatingSystem.LINUX) return "미확인 운영체제";
        if ("x11".equalsIgnoreCase(session)) return null;
        if ("wayland".equalsIgnoreCase(session) || (waylandDisplay != null && !waylandDisplay.isBlank()))
            return "Wayland 세션";
        if (session != null && !session.isBlank()) return "미확인 화면 세션";
        return null;
    }

    public static Rectangle workArea(GraphicsConfiguration gc) {
        return workArea(gc.getBounds(), Toolkit.getDefaultToolkit().getScreenInsets(gc));
    }

    static Rectangle workArea(Rectangle bounds, Insets insets) {
        return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
                Math.max(1, bounds.width - insets.left - insets.right),
                Math.max(1, bounds.height - insets.top - insets.bottom));
    }
}

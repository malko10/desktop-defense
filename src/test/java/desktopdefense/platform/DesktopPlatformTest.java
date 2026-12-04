package desktopdefense.platform;

import org.junit.jupiter.api.Test;
import java.awt.*;
import static org.junit.jupiter.api.Assertions.*;

class DesktopPlatformTest {
    @Test void choosesFallbackForWaylandAndUnknownOperatingSystems() {
        assertNotNull(DesktopPlatform.sessionRestriction("Linux", "wayland", null));
        assertNotNull(DesktopPlatform.sessionRestriction("Linux", "", "wayland-0"));
        assertNotNull(DesktopPlatform.sessionRestriction("Linux", "mir", null));
        assertNull(DesktopPlatform.sessionRestriction("Linux", null, null));
        assertNotNull(DesktopPlatform.sessionRestriction("Other", null, null));
        assertNull(DesktopPlatform.sessionRestriction("Linux", "x11", null));
        assertNull(DesktopPlatform.sessionRestriction("Windows 11", null, null));
        assertNull(DesktopPlatform.sessionRestriction("Mac OS X", null, null));
    }

    @Test void usesTheMonitorsOwnOriginAndReservesEverySystemInset() {
        assertEquals(new Rectangle(-1570, -58, 1536, 978), DesktopPlatform.workArea(
                new Rectangle(-1600, -80, 1600, 1040), new Insets(22, 30, 40, 34)));
    }
}

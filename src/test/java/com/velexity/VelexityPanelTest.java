package com.velexity;

import java.awt.image.BufferedImage;
import org.junit.Test;
import static org.junit.Assert.*;

public class VelexityPanelTest {
    @Test public void namesMatchAcrossCaseAndSeparators() {
        assertEquals("im pandi", VelexityPanel.normalizeName(" IM_Pandi "));
        assertEquals("im pandi", VelexityPanel.normalizeName("IM-Pandi"));
        assertEquals("", VelexityPanel.normalizeName(null));
    }
    @Test public void missingGainsAreNotDisplayedAsZero() {
        assertEquals("XP: unavailable", VelexityPanel.formatGain("XP",null));
        assertEquals("XP: unavailable", VelexityPanel.formatGain("XP",Double.NaN));
        assertEquals("XP: +1,234", VelexityPanel.formatGain("XP",1234.0));
        assertEquals("Rank points: -12", VelexityPanel.formatGain("Rank points",-12.0));
    }
    @Test public void actualLogoIsBundledAndScalesToToolbar() throws Exception {
        BufferedImage logo = VelexityPanel.loadLogo();
        assertNotNull(logo);
        BufferedImage icon = VelexityPanel.scale(logo,24);
        assertEquals(24,icon.getWidth());
        assertEquals(24,icon.getHeight());
        boolean visible=false;
        for(int y=0;y<24;y++) for(int x=0;x<24;x++) {
            if ((icon.getRGB(x,y) >>> 24) > 0) visible=true;
        }
        assertTrue(visible);
    }
}

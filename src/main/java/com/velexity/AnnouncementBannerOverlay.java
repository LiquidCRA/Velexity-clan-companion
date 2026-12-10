package com.velexity;

import java.awt.Color;
import java.awt.Dimension;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.widgets.Widget;
import net.runelite.api.widgets.ComponentID;
import net.runelite.client.ui.FontManager;
import net.runelite.client.ui.overlay.Overlay;
import net.runelite.client.ui.overlay.OverlayLayer;
import net.runelite.client.ui.overlay.OverlayPosition;

final class AnnouncementBannerOverlay extends Overlay {
    private static final Color ANNOUNCEMENT_YELLOW = new Color(255, 255, 0);
    private final Client client;
    private final VelexityConfig config;
    private volatile Announcement current;

    @Inject AnnouncementBannerOverlay(Client client, VelexityConfig config) {
        this.client = client;
        this.config = config;
        setPosition(OverlayPosition.DETACHED);
        setLayer(OverlayLayer.ABOVE_WIDGETS);
        setMovable(true);
        setResizable(true);
        setMinimumSize(18);
    }

    void setAnnouncement(Announcement announcement) { current = announcement; }

    @Override public Dimension render(Graphics2D graphics) {
        if (!config.showBanner() || client.getGameState() != GameState.LOGGED_IN) return null;
        Announcement a = current;
        boolean preview = (a == null || !a.validAt(Instant.now())) && config.previewBanner();
        if (!preview && (a == null || !a.validAt(Instant.now()))) return null;
        String message = preview ? "[Velexity] Clan Bingo begins in 30 minutes! (Preview)" : "[Velexity] " + a.message;
        Dimension canvas = client.getRealDimensions();
        if (canvas.width < 18 || canvas.height < 18) return null;
        Rectangle anchor = null;
        boolean automatic = getPreferredLocation() == null && getPreferredPosition() == null;
        if (automatic) {
            Widget chat = client.getWidget(ComponentID.CHATBOX_PARENT);
            if (chat == null || chat.isHidden() || chat.getBounds().height <= 0) {
                chat = client.getWidget(ComponentID.CHATBOX_BUTTONS);
            }
            if (chat == null || chat.isHidden()) return null;
            anchor = chat.getBounds();
        }
        Dimension requested = getPreferredSize();
        Graphics2D g = (Graphics2D) graphics.create();
        try {
            Font base = FontManager.getRunescapeBoldFont();
            g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_OFF);
            int pad = 4;
            int availableWidth = anchor == null ? canvas.width - 4 : Math.min(anchor.width - 4, canvas.width - 4);
            int width = requested == null ? Math.max(18, availableWidth) : Math.max(18, Math.min(canvas.width, requested.width));
            FontMetrics baseMetrics = g.getFontMetrics(base);
            List<String> baseLines = wrap(message, baseMetrics, Math.max(1, width - 2 * pad));
            float size = base.getSize2D();
            int requestedHeight = requested == null ? 0 : Math.max(18, Math.min(canvas.height, requested.height));
            if (requested != null) {
                // Dragging a vertical edge/corner scales the font; horizontal edges control wrapping.
                size = Math.max(8f, Math.min(36f, size * (requestedHeight - 2f * pad)
                    / Math.max(1, baseLines.size() * baseMetrics.getHeight())));
            }
            Font font = base.deriveFont(size);
            FontMetrics metrics = g.getFontMetrics(font);
            List<String> lines = wrap(message, metrics, Math.max(1, width - 2 * pad));
            while (requested != null && size > 8f && lines.size() * metrics.getHeight() + 2 * pad > requestedHeight) {
                size = Math.max(8f, size - 1f);
                font = base.deriveFont(size);
                metrics = g.getFontMetrics(font);
                lines = wrap(message, metrics, Math.max(1, width - 2 * pad));
            }
            if (requested == null) {
                int widest = 0;
                for (String line : lines) widest = Math.max(widest, metrics.stringWidth(line));
                width = Math.min(width, Math.max(18, widest + 2 * pad));
            }
            int textHeight = lines.size() * metrics.getHeight();
            int height = Math.min(canvas.height, Math.max(18, Math.max(requestedHeight, textHeight + 2 * pad)));
            Rectangle bounds = getBounds();
            if (automatic) {
                int x = Math.max(0, Math.min(canvas.width - width, anchor.x + (anchor.width - width) / 2));
                int y = Math.max(0, Math.min(canvas.height - height, anchor.y - height - 3));
                // RuneLite has already translated graphics to the previous bounds.
                // Keep its hit-test rectangle aligned with our automatic chatbox anchor.
                g.translate(x - bounds.x, y - bounds.y);
                bounds.setLocation(x, y);
            }
            g.clipRect(0, 0, width, height);
            g.setFont(font);
            int firstBaseline = Math.max(pad, (height - textHeight) / 2) + metrics.getAscent();
            for (int i = 0; i < lines.size(); i++) {
                String line = lines.get(i);
                int baseline = firstBaseline + i * metrics.getHeight();
                int left = (width - metrics.stringWidth(line)) / 2;
                g.setColor(Color.BLACK);
                g.drawString(line, left + 1, baseline + 1);
                g.setColor(ANNOUNCEMENT_YELLOW);
                g.drawString(line, left, baseline);
            }
            // Nonempty bounds let RuneLite handle Alt-drag, resize and reset.
            // No background is painted; only RuneLite's editing outline appears while managing overlays.
            return new Dimension(width, height);
        } finally { g.dispose(); }
    }

    static List<String> wrap(String text, FontMetrics metrics, int maxWidth) {
        List<String> lines = new ArrayList<>();
        StringBuilder line = new StringBuilder();
        for (String word : text.split(" +")) {
            if (line.length() > 0 && metrics.stringWidth(line + " " + word) > maxWidth) {
                lines.add(line.toString());
                line.setLength(0);
            }
            if (line.length() > 0) line.append(' ');
            for (int i = 0; i < word.length();) {
                int cp = word.codePointAt(i);
                String ch = new String(Character.toChars(cp));
                if (line.length() > 0 && metrics.stringWidth(line + ch) > maxWidth) {
                    lines.add(line.toString());
                    line.setLength(0);
                }
                line.append(ch);
                i += Character.charCount(cp);
            }
        }
        if (line.length() > 0) lines.add(line.toString());
        return lines;
    }
}

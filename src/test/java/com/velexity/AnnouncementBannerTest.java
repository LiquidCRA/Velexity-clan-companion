package com.velexity;

import java.time.Instant;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnnouncementBannerTest {
    private static final Instant NOW = Instant.ofEpochSecond(1800000000L);
    private Announcement item(int n) {
        Announcement a = new Announcement();
        a.id = String.format("00000000-0000-0000-0000-%012d",n);
        a.category = "event"; a.message = "Bingo begins soon"; a.colour = "red";
        a.starts_at = NOW.minusSeconds(60).toString(); a.expires_at = NOW.plusSeconds(60).toString();
        return a;
    }
    @Test public void rotatesEveryFifteenSeconds() {
        Announcement a=item(1), b=item(2);
        Announcement[] feed={a,b};
        assertSame(a,AnnouncementBanner.select(feed,c->true,NOW));
        assertSame(a,AnnouncementBanner.select(feed,c->true,NOW.plusSeconds(14)));
        assertSame(b,AnnouncementBanner.select(feed,c->true,NOW.plusSeconds(15)));
        assertSame(a,AnnouncementBanner.select(feed,c->true,NOW.plusSeconds(30)));
    }
    @Test public void expiredAndScheduledMessagesExcluded() {
        Announcement a=item(1), b=item(2);
        a.expires_at=NOW.toString(); b.starts_at=NOW.plusSeconds(1).toString();
        assertNull(AnnouncementBanner.select(new Announcement[]{a,b},c->true,NOW));
    }
    @Test public void respectsCategorySettings() {
        assertNull(AnnouncementBanner.select(new Announcement[]{item(1)},c->false,NOW));
    }
    @Test public void seenInChatDoesNotHideBanner() {
        Announcement a=item(1);
        assertSame(a,AnnouncementBanner.select(new Announcement[]{a},c->true,NOW));
        assertSame(a,AnnouncementBanner.select(new Announcement[]{a},c->true,NOW.plusSeconds(15)));
    }
    @Test public void removedAnnouncementsDisappear() {
        assertNull(AnnouncementBanner.select(new Announcement[0],c->true,NOW));
    }
    @Test public void invalidMarkupExcluded() {
        Announcement a=item(1); a.message="<img=1>bad";
        assertNull(AnnouncementBanner.select(new Announcement[]{a},c->true,NOW));
    }
    @Test public void promotionsNeverAppearInFloatingText() {
        Announcement promotion=item(1); promotion.category="rank";
        Announcement normal=item(2);
        assertNull(AnnouncementBanner.select(new Announcement[]{promotion},c->true,NOW));
        assertSame(normal,AnnouncementBanner.select(new Announcement[]{promotion,normal},c->true,NOW));
    }
    @Test public void permanentAnnouncementRemainsActive() {
        Announcement permanent=item(1); permanent.expires_at=null;
        assertTrue(permanent.validAt(NOW.plusSeconds(365L*86400)));
        assertSame(permanent,AnnouncementBanner.select(new Announcement[]{permanent},c->true,NOW.plusSeconds(365L*86400)));
        assertNull(AnnouncementBanner.select(new Announcement[0],c->true,NOW.plusSeconds(365L*86400)));
    }
}

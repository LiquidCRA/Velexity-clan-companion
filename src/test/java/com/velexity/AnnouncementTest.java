package com.velexity;
import java.time.Instant;
import org.junit.Test;
import static org.junit.Assert.*;
public class AnnouncementTest {
    private final Instant now=Instant.parse("2026-12-10T00:00:00Z");
    private Announcement example() {
        Announcement a=new Announcement();
        a.id="00000000-0000-0000-0000-000000000001";
        a.category="event"; a.message="Bingo starts soon"; a.colour="red";
        a.starts_at=now.minusSeconds(1).toString(); a.expires_at=now.plusSeconds(60).toString();
        return a;
    }
    @Test public void acceptsActiveMessage() { assertTrue(example().validAt(now)); }
    @Test public void rejectsMarkup() { Announcement a=example(); a.message="<img=1>bad"; assertFalse(a.validAt(now)); }
    @Test public void rejectsExpired() { Announcement a=example(); a.expires_at=now.toString(); assertFalse(a.validAt(now)); }
    @Test public void rejectsFuture() { Announcement a=example(); a.starts_at=now.plusSeconds(1).toString(); assertFalse(a.validAt(now)); }
    @Test public void colourIsAllowlisted() { Announcement a=example(); a.colour="bad"; assertEquals("<col=b52222>[Velexity]</col> Bingo starts soon",a.formatted()); }
}

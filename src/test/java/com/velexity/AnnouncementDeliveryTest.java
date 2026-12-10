package com.velexity;

import com.google.gson.Gson;
import java.time.Instant;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import org.junit.Test;
import static org.junit.Assert.*;

public class AnnouncementDeliveryTest {
    private static final Instant NOW = Instant.parse("2026-12-10T04:38:00Z");
    private Announcement item(int n, String category) {
        Announcement a = new Announcement();
        a.id = String.format("00000000-0000-0000-0000-%012d",n);
        a.category = category; a.colour = "red"; a.message = "Bingo starts soon";
        a.starts_at = NOW.minusSeconds(30).toString(); a.expires_at = NOW.plusSeconds(60).toString();
        return a;
    }
    @Test public void actualPreviewResponseParsesAndFormats() {
        String json = "{\"id\":\"4f85bbd1-1b14-4701-a0aa-8d803f7325ce\",\"category\":\"announcement\",\"message\":\"QA ONLY: Velexity announcement connection test.\",\"colour\":\"red\",\"sound\":false,\"starts_at\":\"2026-12-10T04:37:35.845437+00:00\",\"expires_at\":\"2026-12-10T04:39:45.845437+00:00\"}";
        Announcement a = new Gson().fromJson(json,Announcement.class);
        List<Announcement> result = AnnouncementDelivery.select(new Announcement[]{a},Set.of(),c->true,NOW);
        assertEquals(1,result.size());
        assertEquals("<col=b52222>[Velexity]</col> QA ONLY: Velexity announcement connection test.",result.get(0).formatted());
        assertFalse(a.sound);
    }
    @Test public void duplicateInSameResponseOnlyOnce() {
        Announcement a=item(1,"event");
        assertEquals(1,AnnouncementDelivery.select(new Announcement[]{a,a},Set.of(),c->true,NOW).size());
    }
    @Test public void previouslySeenAndRestoredIdsSkipped() {
        Announcement a=item(1,"event");
        Set<String> seen=new HashSet<>();
        seen.add(a.id);
        assertTrue(AnnouncementDelivery.select(new Announcement[]{a},seen,c->true,NOW).isEmpty());
    }
    @Test public void disabledCategoriesNotDisplayed() {
        assertTrue(AnnouncementDelivery.select(new Announcement[]{item(1,"rank")},Set.of(),c->c.equals("event"),NOW).isEmpty());
    }
    @Test public void expiredScheduledAndInvalidMessagesSkipped() {
        Announcement expired=item(1,"event"); expired.expires_at=NOW.toString();
        Announcement future=item(2,"event"); future.starts_at=NOW.plusSeconds(1).toString();
        Announcement bad=item(3,"event"); bad.message="<img=1>bad";
        assertTrue(AnnouncementDelivery.select(new Announcement[]{expired,future,bad,null},Set.of(),c->true,NOW).isEmpty());
    }
    @Test public void fiveMessageLimitPreventsSpam() {
        Announcement[] many=new Announcement[12];
        for(int i=0;i<many.length;i++) many[i]=item(i,"event");
        assertEquals(5,AnnouncementDelivery.select(many,Set.of(),c->true,NOW).size());
    }
    @Test public void nextPollPicksUpRemainingMessages() {
        Announcement[] many=new Announcement[6];
        for(int i=0;i<many.length;i++) many[i]=item(i,"event");
        Set<String> seen=new HashSet<>();
        AnnouncementDelivery.select(many,seen,c->true,NOW).forEach(a->seen.add(a.id));
        assertEquals(1,AnnouncementDelivery.select(many,seen,c->true,NOW).size());
    }
    @Test public void oversizedOrMissingFeedRejected() {
        assertTrue(AnnouncementDelivery.select(new Announcement[201],Set.of(),c->true,NOW).isEmpty());
        assertTrue(AnnouncementDelivery.select(null,Set.of(),c->true,NOW).isEmpty());
    }
}

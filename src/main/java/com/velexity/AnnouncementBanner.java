package com.velexity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class AnnouncementBanner {
    private AnnouncementBanner() {}

    static Announcement select(Announcement[] announcements, Predicate<String> allowed, Instant now) {
        if (announcements == null || announcements.length > 200) return null;
        List<Announcement> active = new ArrayList<>();
        Set<String> ids = new HashSet<>();
        for (Announcement item : announcements) {
            if (item != null && item.validAt(now) && !"rank".equals(item.category) && allowed.test(item.category) && ids.add(item.id)) active.add(item);
        }
        if (active.isEmpty()) return null;
        return active.get(Math.floorMod(Math.floorDiv(now.getEpochSecond(), 15), active.size()));
    }
}

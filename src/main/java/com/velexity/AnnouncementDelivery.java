package com.velexity;

import java.time.Instant;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

final class AnnouncementDelivery {
    private AnnouncementDelivery() {}
    static List<Announcement> select(Announcement[] announcements, Set<String> seen,
                                      Predicate<String> allowed, Instant now) {
        List<Announcement> selected = new ArrayList<>();
        Set<String> known = new HashSet<>(seen);
        if (announcements == null || announcements.length > 200) return selected;
        for (Announcement a : announcements) {
            if (a == null || !a.validAt(now) || !allowed.test(a.category) || !known.add(a.id)) continue;
            selected.add(a);
            if (selected.size() == 5) break;
        }
        return selected;
    }
}

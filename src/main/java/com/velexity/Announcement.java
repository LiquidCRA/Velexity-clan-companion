package com.velexity;

import java.time.Instant;
import java.util.UUID;

final class Announcement {
    String id, category, message, colour, starts_at, expires_at;
    boolean sound;
    boolean validAt(Instant now) {
        try {
            return UUID.fromString(id).toString().equals(id)
                && message != null && !message.trim().isEmpty() && message.length() <= 180
                && message.chars().noneMatch(c -> c == '<' || c == '>' || Character.isISOControl(c))
                && category != null && !Instant.parse(starts_at).isAfter(now)
                && (expires_at == null || Instant.parse(expires_at).isAfter(now));
        } catch (RuntimeException e) { return false; }
    }
    String formatted() {
        String hex;
        switch (colour == null ? "" : colour) {
            case "gold": hex="946700"; break;
            case "blue": hex="246eac"; break;
            case "green": hex="268342"; break;
            case "purple": hex="8736a5"; break;
            case "orange": hex="bd641c"; break;
            default: hex="b52222";
        }
        return "<col="+hex+">[Velexity]</col> "+message;
    }
}

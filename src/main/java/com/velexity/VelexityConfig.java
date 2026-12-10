package com.velexity;
import net.runelite.client.config.Config;
import net.runelite.client.config.ConfigGroup;
import net.runelite.client.config.ConfigItem;

@ConfigGroup("velexity")
public interface VelexityConfig extends Config {
    @ConfigItem(keyName="welcome", name="Welcome message", description="Show welcome message in your local chatbox", position=0)
    default boolean welcome() { return true; }

    @ConfigItem(keyName="announcement", name="Staff announcements", description="Show staff announcements in your local chatbox", position=1)
    default boolean announcement() { return true; }

    @ConfigItem(keyName="event", name="Event reminders", description="Show event reminders in your local chatbox", position=2)
    default boolean event() { return true; }

    @ConfigItem(keyName="rank", name="Rank promotions", description="Show rank promotions in your local chatbox", position=3)
    default boolean rank() { return true; }

    @ConfigItem(keyName="result", name="Event results", description="Show event results in your local chatbox", position=4)
    default boolean result() { return true; }

    @ConfigItem(keyName="website", name="Website updates", description="Show website updates in your local chatbox", position=5)
    default boolean website() { return true; }

    @ConfigItem(keyName="seasonal", name="Seasonal messages", description="Show seasonal messages in your local chatbox", position=6)
    default boolean seasonal() { return true; }

    @ConfigItem(keyName="community", name="Community updates", description="Show community updates in your local chatbox", position=7)
    default boolean community() { return true; }

    @ConfigItem(keyName="notifications", name="Desktop notifications", description="Allow staff-requested notifications using your RuneLite notification settings", position=8)
    default boolean notifications() { return false; }

    @ConfigItem(keyName="clanTab", name="Show in Clan chat", description="Display local Velexity messages in the Clan and All chat tabs instead of Game chat. Does not send messages to the clan.", position=9)
    default boolean clanTab() { return true; }

    @ConfigItem(keyName="showBanner", name="Show announcement banner", description="Show active Velexity announcements above the chatbox", position=10)
    default boolean showBanner() { return true; }

    @ConfigItem(keyName="previewBanner", name="Preview announcement banner", description="Show a clearly labeled local sample when there are no active announcements", position=11)
    default boolean previewBanner() { return false; }
}

# Velexity Clan Companion

A free, opt-in RuneLite plugin for the Velexity OSRS clan. Displays public announcements in local chat and a floating banner, upcoming calendar events, clan ranking and recorded XP, boss KC and rank point gains. The News tab contains announcements. No website account is required.

## Network and privacy
The plugin connects over HTTPS to `velexityosrs.com` to retrieve three public read-only feeds. The website and its hosting provider receive standard HTTP connection information, including your IP address. Your character name is matched locally against the public clan statistics feed; the plugin does not upload your account name, game chat, loot or gameplay data. It does not send outgoing game chat or automate gameplay. Website and Discord links open only when clicked. Announcement IDs are stored in RuneLite configuration for duplicate prevention. Disable the plugin to stop its requests. See [Privacy](PRIVACY.md).

## Refresh intervals
Announcements: approximately 5 minutes while logged in. Calendar and visibility: approximately 15 minutes while the sidebar is showing. Statistics: approximately 30 minutes while viewing Home or Rank. Countdown updates are local. Cached feeds are reused across world hops and failures use retry backoff. Gains are approximate historical windows and unavailable data is not treated as zero.

## Development
Use JDK 17 and Gradle 8.x: `gradle test` and `gradle run`. The production endpoint must be deployed before live functionality is available. This repository does not contain the website backend or development authentication. Plugin Hub approval is pending.

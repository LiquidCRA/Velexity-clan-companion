package com.velexity;

import com.google.gson.Gson;
import com.google.inject.Provides;
import java.time.Instant;
import java.awt.image.BufferedImage;
import javax.swing.SwingUtilities;
import net.runelite.client.ui.ClientToolbar;
import net.runelite.client.ui.NavigationButton;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.ScheduledFuture;
import java.util.concurrent.TimeUnit;
import javax.inject.Inject;
import net.runelite.api.Client;
import net.runelite.api.GameState;
import net.runelite.api.ChatMessageType;
import net.runelite.api.events.GameStateChanged;
import net.runelite.api.events.GameTick;
import net.runelite.client.Notifier;
import net.runelite.client.callback.ClientThread;
import net.runelite.client.config.ConfigManager;
import net.runelite.client.config.Notification;
import net.runelite.client.eventbus.Subscribe;
import net.runelite.client.plugins.Plugin;
import net.runelite.client.plugins.PluginDescriptor;
import net.runelite.client.ui.overlay.OverlayManager;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;

@PluginDescriptor(name="Velexity", description="Public Velexity clan announcements", tags={"clan","events","announcements"}, enabledByDefault=false)
public class VelexityPlugin extends Plugin {
    private static final String URL="https://velexityosrs.com/api/runelite/announcements";
    @Inject private Client client;
    @Inject private ClientThread clientThread;
    @Inject private VelexityConfig config;
    @Inject private ConfigManager configManager;
    @Inject private OkHttpClient http;
    @Inject private Gson gson;
    @Inject private ScheduledExecutorService executor;
    @Inject private Notifier notifier;
    @Inject private OverlayManager overlayManager;
    @Inject private ClientToolbar clientToolbar;
    private volatile VelexityPanel panel;
    private NavigationButton navigationButton;
    @Inject private AnnouncementBannerOverlay bannerOverlay;
    private Announcement[] activeAnnouncements = new Announcement[0];
    private final Set<String> seen = new LinkedHashSet<>();
    private ScheduledFuture<?> polling;
    private long pollGeneration=-1;
    private volatile long lifecycle;
    private long pollLifecycle=-1;
    private final PollState announcementsPoll=new PollState("announcements",300);
    private final PollState sidebarPoll=new PollState("sidebar",900);
    private final PollState statsPoll=new PollState("statistics",1800);
    private boolean statsEnabled=true;
    private static final class PollState {
        final String endpoint; final int seconds; long due; int failures; String etag; Feed cached;
        PollState(String endpoint,int seconds){this.endpoint=endpoint;this.seconds=seconds;}
        void reset(){due=0;failures=0;etag=null;cached=null;}
        void schedule(boolean success){
            failures=success?0:Math.min(6,failures+1);
            long delay=success?seconds:Math.min(1800,seconds*(1L<<failures));
            long jitter=java.util.concurrent.ThreadLocalRandom.current().nextLong(Math.max(2,delay/10));
            due=System.nanoTime()+TimeUnit.SECONDS.toNanos(delay+jitter);
        }
        boolean ready(){return due==0||System.nanoTime()-due>=0;}
    }
    private volatile boolean active;
    private volatile boolean loggedIn;
    private volatile long generation;
    private boolean welcomed;
    private String lastCharacter;
    static final class CalendarEvent { String title,startDate,endDate,startTime; }
    static final class Gain { Double xp,kc,points; }
    static final class RankEntry { String name,rank,nextRank; double points,remaining; Gain[] gains; }
    private static final class Feed { int version; Announcement[] announcements; String[] sections; CalendarEvent[] events; boolean calendarAvailable; RankEntry[] ranks; boolean rankingAvailable; }

    @Provides VelexityConfig provideConfig(ConfigManager manager) {
        return manager.getConfig(VelexityConfig.class);
    }
    @Override protected void startUp() throws Exception {
        BufferedImage logo = VelexityPanel.loadLogo();
        if (SwingUtilities.isEventDispatchThread()) panel = new VelexityPanel(logo);
        else SwingUtilities.invokeAndWait(() -> panel = new VelexityPanel(logo));
        navigationButton = NavigationButton.builder().tooltip("Velexity").icon(VelexityPanel.scale(logo, 24)).priority(8).panel(panel).build();
        clientToolbar.addNavigation(navigationButton);
        lifecycle++;
        active=true;
        activeAnnouncements=new Announcement[0];
        bannerOverlay.setAnnouncement(null);
        overlayManager.add(bannerOverlay);
        generation++;
        welcomed=false;
        lastCharacter=null;
        seen.clear();
        String saved=configManager.getConfiguration("velexity","seenAnnouncements");
        if(saved!=null) for(String id:saved.split(",")) if(id.matches("[a-f0-9-]{36}")) seen.add(id);
        long startupGeneration=generation;
        clientThread.invokeLater(() -> {
            if(!active || generation!=startupGeneration) return;
            loggedIn=client.getGameState()==GameState.LOGGED_IN;
            if(loggedIn) welcome();
            if(panel != null) panel.connection(loggedIn ? "Waiting for sync" : "Waiting for login");
        });
        polling=executor.scheduleWithFixedDelay(this::poll, 2, 5, TimeUnit.SECONDS);
    }
    @Override protected void shutDown() {
        active=false;
        if (navigationButton != null) clientToolbar.removeNavigation(navigationButton);
        navigationButton = null;
        VelexityPanel oldPanel=panel;
        panel = null;
        if(oldPanel!=null)oldPanel.dispose();
        overlayManager.remove(bannerOverlay);
        bannerOverlay.setAnnouncement(null);
        generation++;
        loggedIn=false;
        if(polling!=null) polling.cancel(true);
    }
    @Subscribe public void onGameStateChanged(GameStateChanged event) {
        if(!active) return;
        boolean wasLoggedIn=loggedIn;
        loggedIn=event.getGameState()==GameState.LOGGED_IN;
        if(wasLoggedIn && !loggedIn) { generation++; activeAnnouncements=new Announcement[0]; bannerOverlay.setAnnouncement(null); lastCharacter=null; }
        if(event.getGameState()==GameState.LOGIN_SCREEN || event.getGameState()==GameState.LOGIN_SCREEN_AUTHENTICATOR) welcomed=false;
        if(loggedIn) { welcome(); if(!wasLoggedIn && panel!=null) panel.connection("Waiting for sync"); }
        else if(panel!=null) { panel.character(null); panel.connection("Waiting for login"); }
    }
    @Subscribe public void onGameTick(GameTick event) {
        if(active && loggedIn) {
            refreshBanner();
            String character=client.getLocalPlayer()==null?null:client.getLocalPlayer().getName();
            if(!java.util.Objects.equals(lastCharacter,character)) {
                lastCharacter=character;
                VelexityPanel currentPanel=panel;
                if(currentPanel!=null) currentPanel.character(character);
            }
        }
    }
    private void refreshBanner() {
        bannerOverlay.setAnnouncement(AnnouncementBanner.select(activeAnnouncements,this::allowed,Instant.now()));
    }
    private void welcome() {
        if(welcomed) return;
        welcomed=true;
        if(config.welcome()) displayMessage("<col=b52222>[Velexity]</col> Welcome back!");
    }
    private void poll() {
        if(!active || !loggedIn) return;
        long current=generation;
        long session=lifecycle;
        if(pollLifecycle!=session){
            pollLifecycle=session;
            pollGeneration=-1;
            announcementsPoll.reset(); sidebarPoll.reset(); statsPoll.reset(); statsEnabled=true;
        }
        // Public feeds are independent of the character and world. Preserve their
        // deadlines and ETags across login transitions, but guard UI delivery.
        if(pollGeneration!=current){
            pollGeneration=current;
            for(PollState state:new PollState[]{announcementsPoll,sidebarPoll,statsPoll}){
                if(state.cached!=null&&!state.ready())applyFeed(state,state.cached,current);
            }
        }
        pollEndpoint(announcementsPoll,current);
        VelexityPanel currentPanel=panel;
        if(currentPanel==null)return;
        // Calendar and visibility are intentionally one shared small feed.
        if(currentPanel.wantsSidebar())pollEndpoint(sidebarPoll,current);
        if(statsEnabled&&currentPanel.wantsStats())pollEndpoint(statsPoll,current);
    }
    private void pollEndpoint(PollState state,long current) {
        if(!active||!loggedIn||generation!=current||!state.ready())return;
        String base=URL;
        String endpoint=base.substring(0,base.lastIndexOf('/')+1)+state.endpoint;
        Request.Builder request=new Request.Builder().url(endpoint).header("Accept","application/json");
        if(state.etag!=null)request.header("If-None-Match",state.etag);
        try(Response response=http.newBuilder().followRedirects(false).followSslRedirects(false).callTimeout(10,TimeUnit.SECONDS).build().newCall(request.build()).execute()){
            Feed feed;
            if(response.code()==304&&state.cached!=null)feed=state.cached;
            else{
                if(!response.isSuccessful()||response.body()==null)throw new java.io.IOException("Feed unavailable");
                feed=gson.fromJson(response.peekBody(512*1024).string(),Feed.class);
                if(feed==null||feed.version!=1)throw new java.io.IOException("Invalid feed");
                if(state==announcementsPoll&&(feed.announcements==null||feed.announcements.length>200))throw new java.io.IOException("Invalid announcements");
                if(state==sidebarPoll&&(feed.sections==null||feed.events==null||feed.events.length>5))throw new java.io.IOException("Invalid sidebar");
                if(state==statsPoll&&(feed.ranks==null||feed.ranks.length>2000))throw new java.io.IOException("Invalid ranking");
                state.cached=feed;state.etag=response.header("ETag");
            }
            state.schedule(true);
            if(!active||!loggedIn||generation!=current)return;
            applyFeed(state,feed,current);
        } catch(Exception ignored){
            state.schedule(false);
            if(state==announcementsPoll)reportFailure(current);
        }
    }
    private void applyFeed(PollState state,Feed feed,long current){
        if(state==announcementsPoll)clientThread.invokeLater(()->deliver(feed,current));
        else if(state==sidebarPoll){
            boolean enabled=java.util.Arrays.asList(feed.sections).contains("Rank")||java.util.Arrays.asList(feed.sections).contains("Home");
            if(enabled&&!statsEnabled)statsPoll.reset();
            statsEnabled=enabled;
            clientThread.invokeLater(()->{
                if(!active||generation!=current||!loggedIn||panel==null)return;
                panel.sidebar(feed.sections,feed.events,feed.calendarAvailable);
                if(!enabled)panel.ranking(null,false);
            });
        } else clientThread.invokeLater(()->{
            if(active&&generation==current&&loggedIn&&panel!=null)panel.ranking(feed.ranks,feed.rankingAvailable);
        });
    }
    private void reportFailure(long current) {
        clientThread.invokeLater(() -> { if(active && generation==current && loggedIn && panel!=null) panel.connection("Sync unavailable - retrying"); });
    }
    private void deliver(Feed feed,long current) {
        if(!active || generation!=current || client.getGameState()!=GameState.LOGGED_IN) return;
        activeAnnouncements=feed.announcements;
        refreshBanner();
        VelexityPanel currentPanel = panel;
        if (currentPanel != null) { currentPanel.update(feed.announcements,this::allowed,Instant.now()); }
        for(Announcement a:AnnouncementDelivery.select(feed.announcements,seen,this::allowed,Instant.now())) {
            if ("rank".equals(a.category)) {
                client.addChatMessage(ChatMessageType.CLAN_MESSAGE, "", a.formatted(), "");
            } else {
                displayMessage(a.formatted());
            }
            seen.add(a.id);
            while(seen.size()>1000) seen.remove(seen.iterator().next());
            configManager.setConfiguration("velexity","seenAnnouncements",String.join(",",seen));
            if(!"rank".equals(a.category) && a.sound && config.notifications()) notifier.notify(Notification.ON.withGameMessage(false), "Velexity: "+a.message);
        }
    }
    private void displayMessage(String message) {
        client.addChatMessage(config.clanTab() ? ChatMessageType.CLAN_MESSAGE : ChatMessageType.GAMEMESSAGE, "", message, "");
    }
    private boolean allowed(String category) {
        switch(category) {
            case "announcement": return config.announcement();
            case "event": return config.event();
            case "rank": return config.rank();
            case "result": return config.result();
            case "website": return config.website();
            case "seasonal": return config.seasonal();
            case "community": return config.community();
            default: return false;
        }
    }
}

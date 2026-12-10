package com.velexity;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.awt.image.BufferedImage;
import java.io.IOException;
import java.io.InputStream;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.Comparator;
import java.util.function.Predicate;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import net.runelite.client.ui.PluginPanel;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.GridLayout;
import java.awt.GridBagLayout;
import java.awt.GridBagConstraints;
import java.awt.Cursor;
import net.runelite.client.util.LinkBrowser;

final class VelexityPanel extends PluginPanel {
    private static final Color BG=new Color(22,22,25), CARD=new Color(36,36,40), EDGE=new Color(57,49,53), RED=new Color(209,62,69), TEXT=new Color(239,239,242), MUTED=new Color(166,165,173), GREEN=new Color(123,208,148), GOLD=new Color(232,188,104);
    private static final Font UI_FONT=new Font(Font.SANS_SERIF,Font.PLAIN,12);
    private static final String[] SECTIONS={"Home","Events","Rank","News"};
    private final JPanel messages = stack();
    private final JPanel newsPanel=stack();
    private volatile boolean sidebarShowing;
    private volatile boolean statsShowing;
    private volatile boolean calendarShowing;
    private final JLabel status = new SmoothLabel("Log in to receive announcements.");
    private final BufferedImage logo;
    private final Map<String, Announcement> history = new LinkedHashMap<>();
    private final Set<String> read = new LinkedHashSet<>();
    private final Set<String> dismissed = new LinkedHashSet<>();
    private final JLabel connection = new SmoothLabel("Waiting for login");
    private final JLabel lastSync = new SmoothLabel("Not synced yet");
    private final JCheckBox showHistory = new SmoothCheckBox("Show history");
    private String selectedSection="Home";
    private final JPanel tabs=new JPanel(new GridLayout(2,2,4,4));
    private final Map<String,JButton> tabButtons=new LinkedHashMap<>();
    private Set<String> enabledSections=new LinkedHashSet<>(java.util.Arrays.asList(SECTIONS));
    private final JCheckBox showRead = new SmoothCheckBox("Show read", true);
    private final JButton website = new SmoothButton("Visit clan website");
    private final JButton discord = new SmoothButton("Discord");
    private final JPanel calendar = stack();
    private final Map<JTextArea,VelexityPlugin.CalendarEvent> countdownEntries=new LinkedHashMap<>();
    private final Timer countdownTimer=new Timer(1000,e->updateCountdowns());
    private final JPanel rankCard = stack();
    private String character;
    private VelexityPlugin.RankEntry[] ranks = new VelexityPlugin.RankEntry[0];
    private boolean rankingAvailable;
    private boolean rankEnabled = true;
    private boolean calendarEnabled = true;
    private int gainPeriod=0;
    private final JPanel periods=new JPanel(new GridLayout(1,3,4,0));
    private final JButton[] periodButtons=new JButton[3];
    private final JButton markAll = new SmoothButton("Mark all read");
    private final Set<String> activeIds = new LinkedHashSet<>();

    VelexityPanel(BufferedImage logo) {
        this.logo=logo;
        setLayout(new BorderLayout());
        setBackground(BG);
        setBorder(new EmptyBorder(8,8,8,8));
        JPanel body=stack();
        JPanel brand=stack();
        JLabel mark=new JLabel(new ImageIcon(scale(logo,48)));
        mark.setHorizontalAlignment(SwingConstants.CENTER);
        brand.add(mark);
        JLabel title=label("VELEXITY",RED,16,true);
        title.setHorizontalAlignment(SwingConstants.CENTER);
        brand.add(title);
        JLabel subtitle=label("CLAN COMPANION",MUTED,10,true);
        subtitle.setHorizontalAlignment(SwingConstants.CENTER);
        brand.add(subtitle);
        body.add(brand);
        space(body,7);
        JPanel sync=new JPanel(new BorderLayout(3,0));
        sync.setOpaque(false);
        styleLabel(connection,MUTED,10,false);
        styleLabel(lastSync,MUTED,10,false);
        sync.add(connection,BorderLayout.WEST);
        sync.add(lastSync,BorderLayout.EAST);
        body.add(sync);
        space(body,8);
        tabs.setOpaque(false);
        for(String name:SECTIONS){
            JButton tab=new SmoothButton(name);
            button(tab,false);
            tab.addActionListener(e->{selectedSection=name;render();});
            tabButtons.put(name,tab);
        }
        body.add(tabs);
        refreshTabs();
        space(body,10);
        body.add(rankCard);
        body.add(calendar);
        JPanel links=new JPanel(new GridLayout(1,2,5,0));
        links.setOpaque(false);
        website.setText("Website");
        button(website,true);
        button(discord,false);
        website.addActionListener(e->LinkBrowser.browse("https://velexityosrs.com"));
        discord.addActionListener(e->LinkBrowser.browse("https://discord.gg/velexity"));
        links.add(website);links.add(discord);
        space(body,6);body.add(links);space(body,8);
        newsPanel.add(label("ANNOUNCEMENTS",TEXT,12,true));
        styleLabel(status,MUTED,11,false);
        newsPanel.add(status);space(newsPanel,5);
        JPanel filters=new JPanel(new GridLayout(1,2,3,0));
        filters.setOpaque(false);
        for(JCheckBox check:new JCheckBox[]{showHistory,showRead}){
            check.setOpaque(false);check.setForeground(MUTED);
            check.setFont(UI_FONT.deriveFont(11f));
            check.setBorder(new EmptyBorder(0,0,0,0));
            check.addActionListener(e->render());
            filters.add(check);
        }
        showHistory.setText("History");showRead.setText("Read");
        newsPanel.add(filters);
        button(markAll,false);markAll.addActionListener(e->{read.addAll(history.keySet());render();});
        newsPanel.add(markAll);space(newsPanel,7);
        newsPanel.add(messages);body.add(newsPanel);
        periods.setOpaque(false);
        for(int i=0;i<3;i++){
            final int index=i;
            JButton b=new SmoothButton(new String[]{"1D","7D","30D"}[i]);
            button(b,false);b.addActionListener(e->{gainPeriod=index;renderRank();});
            periodButtons[i]=b;periods.add(b);
        }
        // RuneLite's PluginPanel already provides a scroll wrapper.
        add(body,BorderLayout.NORTH);
        addHierarchyListener(e->{if((e.getChangeFlags() & java.awt.event.HierarchyEvent.SHOWING_CHANGED)!=0)updateInterest();});
        render();
    }

    // Swing repaints individual controls on rollover, bypassing the parent paint method.
    // Apply identical text hints at each component's own paint entry point.
    private static Graphics2D smoothText(Graphics g){
        Graphics2D copy=(Graphics2D)g.create();
        copy.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING,RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        copy.setRenderingHint(RenderingHints.KEY_FRACTIONALMETRICS,RenderingHints.VALUE_FRACTIONALMETRICS_OFF);
        return copy;
    }
    private static final class SmoothLabel extends JLabel {
        SmoothLabel(String text){super(text);setUI(new javax.swing.plaf.basic.BasicLabelUI());}
        @Override protected void paintComponent(Graphics g){
            Graphics2D copy=smoothText(g);try{super.paintComponent(copy);}finally{copy.dispose();}
        }
    }
    private static final class SmoothButton extends JButton {
        SmoothButton(String text){super(text);setUI(new javax.swing.plaf.basic.BasicButtonUI());setRolloverEnabled(false);}
        @Override protected void paintComponent(Graphics g){
            Graphics2D copy=smoothText(g);try{super.paintComponent(copy);}finally{copy.dispose();}
        }
    }
    private static final class SmoothCheckBox extends JCheckBox {
        SmoothCheckBox(String text){this(text,false);}
        SmoothCheckBox(String text,boolean checked){super(text,checked);setUI(new javax.swing.plaf.basic.BasicCheckBoxUI());setRolloverEnabled(false);}
        @Override protected void paintComponent(Graphics g){
            Graphics2D copy=smoothText(g);try{super.paintComponent(copy);}finally{copy.dispose();}
        }
    }

    // Each row occupies the entire available width, independent of Swing alignment hints.
    private static final class FillStack extends GridBagLayout {
        @Override public void addLayoutComponent(java.awt.Component component,Object constraints){
            GridBagConstraints c=new GridBagConstraints();
            c.gridx=0;c.gridy=GridBagConstraints.RELATIVE;c.weightx=1;
            c.fill=GridBagConstraints.HORIZONTAL;c.anchor=GridBagConstraints.NORTHWEST;
            super.addLayoutComponent(component,c);
        }
    }
    private static JPanel stack(){
        JPanel p=new JPanel();
        p.setOpaque(false);p.setLayout(new FillStack());
        p.setAlignmentX(LEFT_ALIGNMENT);return p;
    }
    private static JPanel card(){
        JPanel p=new JPanel(){
            @Override protected void paintComponent(Graphics g){
                Graphics2D gg=(Graphics2D)g.create();
                gg.setRenderingHint(RenderingHints.KEY_ANTIALIASING,RenderingHints.VALUE_ANTIALIAS_ON);
                gg.setColor(CARD);gg.fillRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);
                gg.setColor(EDGE);gg.drawRoundRect(0,0,getWidth()-1,getHeight()-1,12,12);gg.dispose();
                super.paintComponent(g);
            }
            @Override public Dimension getMaximumSize(){return new Dimension(Integer.MAX_VALUE,getPreferredSize().height);}
        };
        p.setOpaque(false);p.setLayout(new FillStack());
        p.setBorder(new EmptyBorder(7,8,7,8));p.setAlignmentX(LEFT_ALIGNMENT);return p;
    }
    private static void space(JPanel p,int size){p.add(Box.createVerticalStrut(size));}
    private static void styleLabel(JLabel l,Color c,int size,boolean bold){
        l.setForeground(c);l.setFont(UI_FONT.deriveFont(bold?Font.BOLD:Font.PLAIN,(float)size));l.setAlignmentX(LEFT_ALIGNMENT);
    }
    private static JLabel label(String s,Color c,int size,boolean bold){
        JLabel l=new SmoothLabel(s);styleLabel(l,c,size,bold);return l;
    }
    private static void button(JButton b,boolean selected){
        b.setBackground(selected?RED:CARD);b.setForeground(TEXT);
        b.setFont(UI_FONT.deriveFont(Font.BOLD,11f));b.setFocusPainted(false);
        b.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(selected?RED:EDGE),new EmptyBorder(4,5,4,5)));
        b.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));b.setOpaque(true);
        b.setAlignmentX(LEFT_ALIGNMENT);b.setMaximumSize(new Dimension(Integer.MAX_VALUE,29));
    }
    private void refreshTabs(){
        tabs.removeAll();
        for(String name:SECTIONS)if(enabledSections.contains(name)){
            JButton b=tabButtons.get(name);button(b,name.equals(selectedSection));tabs.add(b);
        }
        tabs.setVisible(tabs.getComponentCount()>0);
        tabs.revalidate();tabs.repaint();
    }
    private static JTextArea area(String value,Color color,int size){
        JTextArea a=new JTextArea(value){
            @Override protected void paintComponent(Graphics g){Graphics2D copy=smoothText(g);try{super.paintComponent(copy);}finally{copy.dispose();}}
            @Override public Dimension getMinimumSize(){return new Dimension(0,super.getMinimumSize().height);}
        };a.setUI(new javax.swing.plaf.basic.BasicTextAreaUI());a.setEditable(false);a.setLineWrap(true);a.setWrapStyleWord(true);
        a.setOpaque(false);a.setForeground(color);a.setFont(UI_FONT.deriveFont((float)size));a.setColumns(12);
        a.setBorder(null);a.setAlignmentX(LEFT_ALIGNMENT);return a;
    }
    private static void metric(JPanel p,String name,Double value){
        p.add(label(name.toUpperCase(java.util.Locale.ROOT),MUTED,10,true));
        String number=value==null||!Double.isFinite(value)?"Unavailable":String.format(java.util.Locale.UK,"%+,.0f",value);
        p.add(label(number,value==null||!Double.isFinite(value)?MUTED:value<0?RED:GREEN,16,true));
        space(p,3);
    }

    static BufferedImage loadLogo() throws IOException {
        try (InputStream input = VelexityPanel.class.getResourceAsStream("velexity-logo.png")) {
            if (input == null) throw new IOException("Missing Velexity logo");
            BufferedImage image = ImageIO.read(input);
            if (image == null) throw new IOException("Invalid Velexity logo");
            return image;
        }
    }

    static BufferedImage scale(BufferedImage source, int size) {
        BufferedImage target = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = target.createGraphics();
        try {
            g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
            double ratio = Math.min((double)size/source.getWidth(), (double)size/source.getHeight());
            int w = Math.max(1,(int)Math.round(source.getWidth()*ratio));
            int h = Math.max(1,(int)Math.round(source.getHeight()*ratio));
            g.drawImage(source,(size-w)/2,(size-h)/2,w,h,null);
        } finally { g.dispose(); }
        return target;
    }

    void sidebar(String[] sections, VelexityPlugin.CalendarEvent[] events, boolean available) {
        SwingUtilities.invokeLater(() -> {
            if (sections != null) {
                Set<String> enabled = new LinkedHashSet<>(java.util.Arrays.asList(sections));
                enabledSections=enabled;
                if(!enabled.contains(selectedSection))selectedSection=java.util.Arrays.stream(SECTIONS).filter(enabled::contains).findFirst().orElse(null);
                refreshTabs();
                website.setVisible(enabled.contains("Website"));
                discord.setVisible(enabled.contains("Discord"));
                calendarEnabled=enabled.contains("Events");
                rankEnabled=enabled.contains("Rank") || enabled.contains("Home");
            }
            calendar.removeAll();
            countdownEntries.clear();
            JPanel eventCard=card();
            eventCard.add(label("UPCOMING EVENTS",RED,11,true));space(eventCard,5);
            if (!available) eventCard.add(label("Calendar unavailable",MUTED,11,false));
            else if (events == null || events.length == 0) eventCard.add(label("No upcoming events",MUTED,11,false));
            else {
                for (VelexityPlugin.CalendarEvent event : events) {
                    if (event == null || event.title == null || event.title.length() > 100) continue;
                    try {
                        JTextArea entry=area(event.title+"\n"+eventTiming(event,Instant.now()),TEXT,12);
                        eventCard.add(entry);space(eventCard,6);
                        countdownEntries.put(entry,event);
                    } catch (RuntimeException ignored) { }
                }
            }
            calendar.add(eventCard);space(calendar,6);
            render();
            if(!countdownEntries.isEmpty()&&!countdownTimer.isRunning())countdownTimer.start();
            else if(countdownEntries.isEmpty())countdownTimer.stop();
        });
    }

    static String eventTiming(VelexityPlugin.CalendarEvent event,Instant now){
        java.time.LocalDate date=java.time.LocalDate.parse(event.startDate);
        java.time.ZoneId zone=java.time.ZoneId.of("Europe/Amsterdam");
        Instant start=date.atTime(event.startTime==null||event.startTime.isEmpty()?java.time.LocalTime.MIDNIGHT:java.time.LocalTime.parse(event.startTime)).atZone(zone).toInstant();
        if(event.endDate!=null && java.time.LocalDate.parse(event.endDate).isBefore(now.atZone(zone).toLocalDate()))return "Ended / "+date;
        if(!start.isAfter(now))return "Started / "+date;
        long seconds=Math.max(0,java.time.Duration.between(now,start).getSeconds());
        return "In "+seconds/86400+"d "+(seconds%86400)/3600+"h "+(seconds%3600)/60+"m "+seconds%60+"s";
    }
    private void updateCountdowns(){
        if(!calendar.isShowing())return;
        Instant now=Instant.now();
        countdownEntries.forEach((entry,event)->{
            try{String next=event.title+"\n"+eventTiming(event,now);if(!next.equals(entry.getText()))entry.setText(next);}catch(RuntimeException ignored){}
        });
    }
    void dispose(){SwingUtilities.invokeLater(()->{countdownTimer.stop();countdownEntries.clear();});}

    void character(String name) {
        SwingUtilities.invokeLater(() -> {
            if (!java.util.Objects.equals(character,name)) { character=name; renderRank(); }
        });
    }

    void ranking(VelexityPlugin.RankEntry[] entries, boolean available) {
        SwingUtilities.invokeLater(() -> {
            ranks=entries!=null && entries.length<=2000?entries:new VelexityPlugin.RankEntry[0];
            rankingAvailable=available;
            renderRank();
        });
    }

    static String normalizeName(String name) {
        return name==null?"":name.replaceAll("[_\\-]+"," ").trim().replaceAll("\\s+"," ").toLowerCase(java.util.Locale.ROOT);
    }

    private void renderRank(){
        rankCard.removeAll();
        boolean visible=rankEnabled&&("Home".equals(selectedSection)||"Rank".equals(selectedSection));
        rankCard.setVisible(visible);
        if(!visible){rankCard.revalidate();return;}
        JPanel rank=card();
        rank.add(label("CLAN RANK",RED,11,true));space(rank,4);
        VelexityPlugin.RankEntry match=null;
        if(character==null)rank.add(label("Log in for your rank",MUTED,12,false));
        else if(!rankingAvailable)rank.add(label("Ranking unavailable",MUTED,12,false));
        else{
            for(VelexityPlugin.RankEntry entry:ranks)if(entry!=null&&normalizeName(character).equals(normalizeName(entry.name))){match=entry;break;}
            if(match==null)rank.add(label("No clan profile found",MUTED,12,false));
            else{
                rank.add(label(character,MUTED,11,false));
                if(match.rank!=null&&match.rank.matches("[A-Za-z ]{1,24}")&&Double.isFinite(match.points)&&Double.isFinite(match.remaining)&&match.points>=0&&match.remaining>=0){
                    rank.add(label(match.rank,GOLD,21,true));
                    rank.add(label(String.format(java.util.Locale.UK,"%,.0f ranking points",match.points),TEXT,12,true));
                    space(rank,5);
                    if(match.nextRank!=null&&match.nextRank.matches("[A-Za-z ]{1,24}")){
                        int percent=(int)Math.round(100*match.points/Math.max(1,match.points+match.remaining));
                        JProgressBar progress=new JProgressBar(0,100);
                        progress.setValue(Math.max(0,Math.min(100,percent)));
                        progress.setForeground(RED);progress.setBackground(BG);
                        progress.setBorderPainted(false);progress.setStringPainted(false);
                        progress.setPreferredSize(new Dimension(120,7));progress.setMaximumSize(new Dimension(Integer.MAX_VALUE,7));progress.setAlignmentX(LEFT_ALIGNMENT);
                        rank.add(progress);space(rank,5);
                        rank.add(label(String.format(java.util.Locale.UK,"%,.0f to %s",match.remaining,match.nextRank),MUTED,11,false));
                    }else rank.add(label("Highest rank reached",MUTED,11,false));
                }else rank.add(label("Clan rank unavailable",MUTED,12,false));
            }
        }
        rankCard.add(rank);space(rankCard,6);
        if(match!=null){
            JPanel gains=card();
            gains.add(label("PERSONAL GAINS",RED,11,true));space(gains,5);
            for(int i=0;i<periodButtons.length;i++)button(periodButtons[i],i==gainPeriod);
            periods.setMaximumSize(new Dimension(Integer.MAX_VALUE,29));periods.setAlignmentX(LEFT_ALIGNMENT);
            gains.add(periods);space(gains,6);
            VelexityPlugin.Gain gain=match.gains!=null&&gainPeriod<match.gains.length?match.gains[gainPeriod]:null;
            metric(gains,"XP gained",gain==null?null:gain.xp);
            metric(gains,"Boss KC gained",gain==null?null:gain.kc);
            metric(gains,"Ranking points",gain==null?null:gain.points);
            gains.add(label("Cached gains (approx.)",MUTED,10,false));
            rankCard.add(gains);space(rankCard,8);
        }
        rankCard.revalidate();rankCard.repaint();
    }

    static String formatGain(String label, Double value) {
        if(value==null || !Double.isFinite(value)) return label + ": unavailable";
        return label + ": " + String.format(java.util.Locale.UK,"%+,.0f",value);
    }

    void connection(String message) {
        SwingUtilities.invokeLater(() -> {connection.setText(message);connection.setForeground(MUTED);});
    }

    void update(Announcement[] feed, Predicate<String> allowed, Instant now) {
        List<Announcement> visible = new ArrayList<>();
        for (Announcement a : feed) {
            if (a != null && a.validAt(now) && allowed.test(a.category)) visible.add(a);
        }
        SwingUtilities.invokeLater(() -> {
            activeIds.clear();
            for (Announcement a : visible) {
                history.put(a.id, a);
                activeIds.add(a.id);
            }
            while (history.size() > 200) {
                String oldest = history.keySet().iterator().next();
                history.remove(oldest);
                read.remove(oldest);
                dismissed.remove(oldest);
            }
            connection.setText("Connected");connection.setForeground(GREEN);
            lastSync.setText("Synced " + java.time.format.DateTimeFormatter.ofPattern("HH:mm:ss")
                .withZone(java.time.ZoneId.systemDefault()).format(now));
            render();
        });
    }

    private static Color announcementColor(String name){
        if("gold".equals(name))return GOLD;if("green".equals(name))return GREEN;
        if("blue".equals(name))return new Color(120,180,240);
        if("purple".equals(name))return new Color(190,145,235);
        if("orange".equals(name))return new Color(237,155,90);return RED;
    }
    private void updateInterest(){
        sidebarShowing=isShowing();
        statsShowing=sidebarShowing&&rankEnabled&&("Home".equals(selectedSection)||"Rank".equals(selectedSection));
        calendarShowing=sidebarShowing&&calendarEnabled&&("Home".equals(selectedSection)||"Events".equals(selectedSection));
    }
    boolean wantsSidebar(){return sidebarShowing;}
    boolean wantsStats(){return statsShowing;}
    boolean wantsCalendar(){return calendarShowing;}
    private void render() {
        refreshTabs();
        updateInterest();
        newsPanel.setVisible("News".equals(selectedSection));
        calendar.setVisible(calendarEnabled && ("Home".equals(selectedSection) || "Events".equals(selectedSection)));
        renderRank();
        messages.removeAll();
        String selected = selectedSection;
        int unread = 0;
        if (!"News".equals(selected)) { revalidate(); repaint(); return; }
        List<Announcement> visible = new ArrayList<>();
        for (Announcement a : history.values()) {
            if (dismissed.contains(a.id)) continue;
            if (!read.contains(a.id) && activeIds.contains(a.id)) unread++;
            if (!showHistory.isSelected() && (!activeIds.contains(a.id) || !a.validAt(Instant.now()))) continue;
            if (!showRead.isSelected() && read.contains(a.id)) continue;
            visible.add(a);
        }
        visible.sort(Comparator.comparing((Announcement a) -> a.expires_at != null)
            .thenComparing(a -> Instant.parse(a.starts_at), Comparator.reverseOrder()));
        status.setText(visible.size() + " shown / " + unread + " unread");
        if(visible.isEmpty()){JPanel empty=card();empty.add(label("No announcements",MUTED,11,false));messages.add(empty);}
        for (Announcement a : visible) {
            JPanel card = card();
            JLabel label = new SmoothLabel((a.expires_at == null ? "Pinned / " : "") + a.category + (read.contains(a.id) ? "" : " / New"));
            styleLabel(label,announcementColor(a.colour),11,true);
            card.add(label);space(card,5);
            JTextArea text=area(a.message,TEXT,12);
            card.add(text);space(card,7);
            JPanel buttons = new JPanel(new java.awt.GridLayout(1,2,4,0));
            buttons.setOpaque(false);
            JButton readButton = new SmoothButton(read.contains(a.id) ? "Unread" : "Read");
            readButton.addActionListener(e -> { if (!read.add(a.id)) read.remove(a.id); render(); });
            JButton dismiss = new SmoothButton("Dismiss");
            dismiss.addActionListener(e -> { dismissed.add(a.id); render(); });
            button(readButton,false);button(dismiss,false);
            buttons.add(readButton);
            buttons.add(dismiss);
            buttons.setAlignmentX(LEFT_ALIGNMENT);buttons.setMaximumSize(new Dimension(Integer.MAX_VALUE,29));card.add(buttons);
            card.setAlignmentX(LEFT_ALIGNMENT);
            messages.add(card);
            messages.add(Box.createVerticalStrut(5));
        }
        revalidate();
        repaint();
    }
}

import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;
import javax.imageio.ImageIO;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/** The program for the computer: finds the TVs, changes the style of the menu, switches it off, and removes ads. */
public final class ConsoleLarp {

    /**
     * A menu that the TV can show. The two numbers are those of HomeActivity, and its picture is pictures/style-colour.jpg.
     * Several with the same title and note are one menu in different colours, then dot is the colour of the button.
     */
    record Version(String title, String note, int style, int colour, String colourName, int dot) {
        /** What the TV writes down when it shows this one. */
        String key() {
            return style + " " + colour;
        }
    }

    record Category(String name, List<Version> versions) {
    }

    // Looks: change these freely. The categories on the left, and what is in them
    static final List<Category> CATEGORIES = List.of(
            new Category("PlayStation", List.of(menu("PS5 interface", "", 8, 0), menu("PS4 interface", "", 7, 0),
                    ps3(0, "Blue", 0x3E86BE), ps3(1, "Silver", 0xB9BBBD), ps3(2, "Gold", 0xD8A51F), ps3(3, "Lime", 0x9DBF2E),
                    ps3(4, "Pink", 0xEC8FC0), ps3(5, "Green", 0x2F8E2B), ps3(6, "Lavender", 0x9C7FD0), ps3(7, "Turquoise", 0x1FB596),
                    ps3(8, "Deep blue", 0x2F5FD0), ps3(9, "Violet", 0xA94FB8), ps3(10, "Orange", 0xE87A33), ps3(11, "Brown", 0x86603F),
                    ps3(12, "Red", 0xD9463F), menu("PS2 interface", "", 6, 0), menu("PS1 interface", "", 5, 0))),
            new Category("Xbox", List.of(menu("Xbox Series X interface", "", 11, 0), menu("Xbox Series S interface", "", 11, 1),
                    new Version("Xbox One interface", "2013", 14, 0, "Blue", 0x1970FE), new Version("Xbox One interface", "2013", 14, 1, "Green", 0x16A016),
                    menu("Xbox 360 interface", "2011", 2, 0), menu("Xbox 360 interface", "2008", 3, 0),
                    menu("Xbox 360 interface", "2005", 4, 0), menu("Xbox interface", "2001", 9, 0))),
            new Category("Nintendo", List.of(menu("Switch interface", "black", 1, 1), menu("Switch interface", "white", 1, 0),
                    menu("Wii interface", "", 10, 0), menu("GameCube interface", "", 13, 0))),
            new Category("Sega", List.of(menu("Dreamcast interface", "", 15, 0))),
            new Category("Steam Deck", List.of(menu("Steam Deck interface", "", 12, 0))));
    private static final Color BACK = new Color(0x17181A), BOX = new Color(0x26282B), LIGHT_BOX = new Color(0x3A3D41);
    private static final Color TEXT = new Color(0xE8EAE8), GREY = new Color(0x9A9DA0), FRAME = new Color(0xF0F2F0);
    private static final Color GREEN = new Color(0x62B81F), YELLOW = new Color(0xE8B01E);

    private static final String APP = "io.github.fish0969.consolelarp";

    /** The home screens of Google. They do not let another one take over, so they are switched off meanwhile. */
    private static final List<String> LAUNCHERS = List.of("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher");

    /**
     * What only brings ads to the home screen. Apps, analytics and everything we are not sure about stay out of this.
     * On Google TV the ads are a part of the home screen itself, there AdBlocker in our app keeps it from loading them.
     */
    private static final List<String> ADS = List.of(
            "com.google.android.tvrecommendations", // Google: the row with sponsored films
            "com.mitv.tvhome.michannel",            // Xiaomi: a row with its own offers
            "com.mitv.tvhome.oemtab");              // Xiaomi: a page with its own offers

    private static Version menu(String title, String note, int style, int colour) {
        return new Version(title, note, style, colour, "", 0);
    }

    private static Version ps3(int colour, String name, int dot) {
        return new Version("PS3 interface", "", 0, colour, name, dot);
    }

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        SwingUtilities.invokeLater(() -> {
            ConsoleLarp program = new ConsoleLarp();
            JFrame window = new JFrame("Console Larp");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setIconImage(picture("../app/src/main/res/drawable-nodpi/line_remote.png"));
            window.setContentPane(program.pages);
            window.pack();
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setMinimumSize(new Dimension(Math.min(1120, screen.width), Math.min(660, screen.height)));
            window.setSize(Math.min(window.getWidth(), screen.width), Math.min(window.getHeight(), screen.height));
            window.setLocationRelativeTo(null);
            window.setVisible(true);
            program.start();
        });
    }

    // ---- What ADB and the TV tell us ----

    /** @param state what ADB says ("device" when it is ready), or "found" when we are not connected to it */
    record Tv(String address, String name, String state) {
        boolean ready() {
            return state.equals("device");
        }
    }

    /**
     * Makes one list of the connected TVs, the ones that ADB sees on the network, and the one that was used last.
     *
     * @param devices  the answer to "adb devices -l"
     * @param services the answer to "adb mdns services"
     */
    static List<Tv> parse(String devices, String services, String last, String lastName) {
        List<Tv> tvs = new ArrayList<>();
        for (String line : devices.split("\\R")) {
            String[] words = line.strip().split("\\s+");
            if (words.length < 2 || line.startsWith("*") || line.startsWith("List of")) continue;
            String name = words[0].equals(last) && !lastName.isEmpty() ? lastName : words[0];
            for (String word : words) {
                if (word.startsWith("model:")) name = word.substring(6).replace('_', ' ');
            }
            tvs.add(new Tv(words[0], words[0].startsWith("emulator-") ? "Virtual TV" : name, words[1]));
        }
        for (String line : services.split("\\R")) {
            String[] words = line.strip().split("\\s+");
            // A virtual TV also calls out the address that it has inside, which nobody can reach
            if (words.length == 3 && words[1].startsWith("_adb") && !words[1].contains("pairing") && !words[2].startsWith("10.0.2.")) {
                addFound(tvs, words[2], words[2].equals(last) && !lastName.isEmpty() ? lastName : "TV " + words[2].replaceAll(":.*", ""));
            }
        }
        if (last.contains(":")) addFound(tvs, last, lastName);
        return tvs;
    }

    private static void addFound(List<Tv> tvs, String address, String name) {
        for (Tv tv : tvs) {
            if (tv.address.equals(address)) return;
        }
        tvs.add(new Tv(address, name, "found"));
    }

    private static final String STYLE_FILE = "/sdcard/Android/data/" + APP + "/files/style";
    /** The home screen that was there before ours. It is written down on the TV, so every computer can bring it back. */
    private static final String BEFORE_FILE = "/data/local/tmp/console-larp-before";
    /** The ads that we switched off, so nothing else is switched on again. */
    private static final String ADS_FILE = "/data/local/tmp/console-larp-ads";
    /** Android keeps the app that is written here running, also after the TV was off. See AdBlocker in the app. */
    private static final String BLOCKER = "always_on_vpn_app";
    private static final String HOME = "-a android.intent.action.MAIN -c android.intent.category.HOME";
    /** Everything we want to know about a TV in one go, one line for each. */
    private static final String QUESTIONS = "echo boot=$(getprop sys.boot_completed)"
            + "; echo style=$(cat " + STYLE_FILE + " 2>/dev/null)"
            + "; echo before=$(cat " + BEFORE_FILE + " 2>/dev/null)"
            + "; echo ads=$(cat " + ADS_FILE + " 2>/dev/null)"
            + "; echo blocker=$(settings get secure " + BLOCKER + ")"
            + "; echo home=$(cmd package resolve-activity --brief " + HOME + " | tail -n 1)"
            + "; echo homes=$(cmd package query-activities --brief " + HOME + " | grep /)"
            + "; echo screen=$(dumpsys activity activities 2>/dev/null | grep ResumedActivity)"
            + "; echo power=$(dumpsys power 2>/dev/null | grep mWakefulness=)"
            + "; echo all=$(pm list packages)"
            + "; echo added=$(pm list packages -3)"
            + "; echo off=$(pm list packages -d)";

    /** What is on a TV: the answers to the questions above. */
    static final class Look {
        private final Map<String, String> answers = new HashMap<>();

        Look(String text) {
            for (String line : text.split("\\R")) {
                int equals = line.indexOf('=');
                if (equals > 0) answers.put(line.substring(0, equals), line.substring(equals + 1).strip());
            }
        }

        private String get(String question) {
            return answers.getOrDefault(question, "");
        }

        private boolean has(String question, String app) {
            return (" " + get(question) + " ").contains(" package:" + app + " ");
        }

        boolean started() {
            return get("boot").equals("1");
        }

        boolean installed() {
            return has("all", APP);
        }

        /** The key of the version it shows. */
        String style() {
            return get("style");
        }

        /** An app from before there were versions writes only one number. */
        boolean isOld() {
            return style().length() == 1;
        }

        /** @param wish the key of a version, or an empty text when any of them is fine */
        boolean shows(String wish) {
            return onScreen() && style().length() > 1 && (wish.isEmpty() || wish.equals(style()));
        }

        boolean onScreen() {
            return get("screen").contains(APP + "/");
        }

        /** Switched off with the remote control, or its screen saver is running. */
        boolean asleep() {
            return get("power").matches(".*mWakefulness=(Asleep|Dozing|Dreaming).*");
        }

        /** The Home button opens our menu. */
        boolean isHome() {
            return get("home").startsWith(APP + "/");
        }

        /** Nothing is left that could be a home screen, then Android shows a black page. */
        boolean homeless() {
            return get("home").contains("FallbackHome");
        }

        /** The user installed another home screen on this TV. That one is theirs, so we leave it alone. */
        boolean hasOwnHome() {
            for (String home : get("homes").split("\\s+")) {
                String app = home.replaceAll("/.*", "");
                if (!app.equals(APP) && has("added", app)) return true;
            }
            return false;
        }

        boolean isOn() {
            return isHome() || homeless() || hasOwnHome() && onScreen();
        }

        /** The ads that we switched off here. */
        List<String> removedAds() {
            List<String> ours = List.of(get("ads").split("\\s+"));
            return only(ADS, true).stream().filter(ours::contains).toList();
        }

        /** The home screen of Google gets no internet, so it cannot load ads. */
        boolean blocksAds() {
            return get("blocker").equals(APP);
        }

        boolean adsAreOff() {
            return blocksAds() || !removedAds().isEmpty();
        }

        boolean hasGoogleHome() {
            return LAUNCHERS.stream().anyMatch(app -> has("all", app));
        }

        /** Those of the apps that are on this TV and switched off, or not. */
        List<String> only(List<String> apps, boolean off) {
            return apps.stream().filter(app -> has("all", app) && has("off", app) == off).toList();
        }
    }

    // ---- The window ----

    /** Shows either the content or the help. */
    final JPanel pages = new JPanel(new CardLayout());
    final JPanel content = new JPanel(new BorderLayout(28, 0));
    private final Font normal = font("selawik.ttf"), thin = font("selawik-light.ttf");
    private final JPanel tvRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    private final JTextField address = new AddressField();
    /** One page for each category, only the chosen one is seen. */
    private final JPanel shelf = clear(new JPanel(new CardLayout()));
    private final List<Tab> tabs = new ArrayList<>();
    /** The key of the version that the TV showed the last time. */
    private String shownBefore = "";
    private final Switch power = new Switch("Console Larp"), noAds = new Switch("Remove ads");
    /** The line at the bottom, in a small window it takes two rows. */
    private final JLabel message = new JLabel(" ") {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            canvas.setFont(getFont());
            canvas.setColor(getForeground());
            List<String> lines = split(getText(), canvas.getFontMetrics(), getWidth());
            for (int i = 0; i < lines.size(); i++) canvas.drawString(lines.get(i), 0, getHeight() / 2 + 5 + 21 * i - 21 * (lines.size() - 1) / 2);
            canvas.dispose();
        }
    };
    private final Flat install = new Flat("Install Console Larp");

    ConsoleLarp() {
        Flat help = new Flat("Help"), connect = new Flat("Connect");
        help.setToolTipText("How to connect a TV");
        help.addActionListener(e -> turnTo("help"));
        connect.addActionListener(e -> connect(address.getText()));
        address.addActionListener(e -> connect(address.getText()));
        JPanel other = clear(new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)));
        other.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -10));
        other.add(address);
        other.add(connect);

        clear(tvRow).setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
        JPanel tvs = clear(new JPanel(new BorderLayout()));
        tvs.setBorder(BorderFactory.createEmptyBorder(0, Tile.EDGE, 0, Tile.EDGE));
        tvs.add(tvRow, BorderLayout.CENTER);
        tvs.add(other, BorderLayout.EAST);

        JPanel categories = clear(new JPanel(new GridLayout(0, 1, 0, 2)));
        for (Category category : CATEGORIES) {
            Page page = new Page(category.versions);
            Tab tab = new Tab(category.name, page);
            tab.addActionListener(e -> open(tab));
            tabs.add(tab);
            categories.add(tab);
            shelf.add(page, category.name);
        }
        open(tabs.get(0));

        power.addActionListener(e -> {
            power.on = !power.on;
            click(power.on ? this::turnOn : this::turnOff);
        });
        noAds.addActionListener(e -> {
            noAds.on = !noAds.on;
            boolean remove = noAds.on;
            click(() -> switchAds(remove));
        });
        JPanel switches = clear(new JPanel(new GridLayout(0, 1, 0, 10)));
        switches.add(power);
        switches.add(noAds);

        JPanel top = clear(new JPanel(new BorderLayout(0, 20)));
        top.add(label("Console Larp", thin.deriveFont(36f), TEXT), BorderLayout.NORTH);
        top.add(categories, BorderLayout.CENTER);
        JPanel side = clear(new JPanel(new BorderLayout()));
        side.add(top, BorderLayout.NORTH);
        side.add(switches, BorderLayout.SOUTH);

        message.setFont(normal.deriveFont(16f));
        message.setForeground(GREY);
        install.addActionListener(e -> click(this::install));
        JPanel buttons = clear(new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -10));
        buttons.add(install);
        buttons.add(help);
        JPanel line = clear(new JPanel(new BorderLayout(16, 0)));
        line.setBorder(BorderFactory.createEmptyBorder(0, Tile.EDGE, 0, Tile.EDGE));
        line.add(message, BorderLayout.CENTER);
        line.add(buttons, BorderLayout.EAST);

        JPanel main = clear(new JPanel(new BorderLayout(0, 18)));
        main.add(tvs, BorderLayout.NORTH);
        main.add(shelf, BorderLayout.CENTER);
        main.add(line, BorderLayout.SOUTH);

        content.setBackground(BACK);
        content.setBorder(BorderFactory.createEmptyBorder(24, 28, 24, 28));
        content.add(side, BorderLayout.WEST);
        content.add(main, BorderLayout.CENTER);
        pages.add(content, "main");
        pages.add(help(), "help");
        show(List.of(), null, null, false, "Looking for TVs...");
    }

    private void turnTo(String page) {
        ((CardLayout) pages.getLayout()).show(pages, page);
    }

    /** Shows the menus of a category. */
    private void open(Tab chosen) {
        for (Tab tab : tabs) tab.chosen = tab == chosen;
        ((CardLayout) shelf.getLayout()).show(shelf, chosen.getText());
        content.repaint();
    }

    /** @param onTv the key of the version that the TV shows, or an empty text */
    private void mark(boolean usable, String onTv) {
        for (Tab tab : tabs) {
            tab.show(usable, onTv);
            // Only when it is a new one, or else nobody could look at the other categories
            if (tab.onTv && !onTv.equals(shownBefore)) open(tab);
        }
        shownBefore = onTv;
    }

    /** What has to be done on a TV before this program can reach it. The addresses in the pictures are covered. */
    private JPanel help() {
        String[][] steps = {
                {"1. Developer mode", "Settings > System > About. Go down to \"Android TV OS build\" and press OK on it 7 times."},
                {"2. USB debugging", "Settings > System > Developer options. Switch on \"USB debugging\". Some TVs call it \"Network debugging\"."},
                {"3. The address", "Settings > Network & Internet, then your network. It is the number with three dots, like 192.168.1.20."}};
        JPanel row = clear(new JPanel(new GridLayout(1, steps.length, 22, 0)));
        for (int i = 0; i < steps.length; i++) {
            JPanel step = clear(new JPanel(new BorderLayout(0, 12)));
            step.add(label(steps[i][0], normal.deriveFont(20f), TEXT), BorderLayout.NORTH);
            step.add(new Photo(picture("pictures/help" + (i + 1) + ".png")), BorderLayout.CENTER);
            JLabel text = label("<html>" + steps[i][1].replace("&", "&amp;").replace(">", "&gt;"), normal.deriveFont(15f), GREY);
            text.setVerticalAlignment(SwingConstants.TOP);
            text.setPreferredSize(new Dimension(0, 62));
            step.add(text, BorderLayout.SOUTH);
            row.add(step);
        }

        Flat back = new Flat("Back");
        back.addActionListener(e -> turnTo("main"));
        JPanel bottom = clear(new JPanel(new BorderLayout(16, 0)));
        bottom.add(label("4. Write the address at the top right of the first page, click Connect, and choose \"Allow\" on the TV.",
                normal.deriveFont(16f), TEXT), BorderLayout.CENTER);
        bottom.add(back, BorderLayout.EAST);

        JPanel help = new JPanel(new BorderLayout(0, 18));
        help.setBackground(BACK);
        help.setBorder(BorderFactory.createEmptyBorder(24, 32, 20, 32));
        help.add(label("How to connect your TV", thin.deriveFont(34f), TEXT), BorderLayout.NORTH);
        help.add(row, BorderLayout.CENTER);
        help.add(bottom, BorderLayout.SOUTH);
        return help;
    }

    private static JLabel label(String text, Font font, Color colour) {
        JLabel label = new JLabel(text);
        label.setFont(font);
        label.setForeground(colour);
        return label;
    }

    /**
     * @param chosen the address of the TV that is used, or null
     * @param look   what is on it, or null when it is not ready
     * @param tooOld whether the app there does not listen to us
     */
    void show(List<Tv> tvs, String chosen, Look look, boolean tooOld, String text) {
        // New buttons only when something changed, otherwise a click could get lost
        List<Object> shown = new ArrayList<>(tvs);
        shown.add(chosen);
        if (!shown.equals(tvRow.getClientProperty("shown"))) {
            tvRow.putClientProperty("shown", shown);
            tvRow.removeAll();
            for (Tv tv : tvs) {
                TvButton button = new TvButton(tv, tv.address.equals(chosen));
                button.addActionListener(e -> use(tv));
                tvRow.add(button);
            }
            tvRow.revalidate();
            tvRow.repaint();
        }
        boolean ready = look != null, usable = ready && look.installed() && !tooOld, on = ready && look.isOn();
        mark(usable, usable && on ? look.style() : "");
        boolean ownHome = ready && look.hasOwnHome();
        power.set(usable || on, on, on ? "Off: the normal Android TV comes back."
                : ownHome ? "On: Console Larp opens, your home screen stays." : "On: Console Larp becomes the home screen.");
        if (ready && look.adsAreOff()) {
            noAds.set(true, true, "Off: everything comes back as it was.");
        } else if (!ready || look.hasGoogleHome() || !look.only(ADS, false).isEmpty()) {
            noAds.set(ready, false, "No ads on the home screen, even with the menu off.");
        } else {
            noAds.set(false, false, "This TV has nothing that we know to bring ads.");
        }
        install.setVisible(ready && !usable);
        message.setText(text);
        content.repaint();
    }

    /** A text in as many lines as it needs. */
    private static List<String> split(String text, FontMetrics letters, int wide) {
        List<String> lines = new ArrayList<>();
        String line = "";
        for (String word : text.split(" ")) {
            if (!line.isEmpty() && letters.stringWidth(line + word) > wide) {
                lines.add(line);
                line = "";
            }
            line += word + " ";
        }
        lines.add(line);
        return lines;
    }

    private static JPanel clear(JPanel panel) {
        panel.setOpaque(false);
        return panel;
    }

    private static Font font(String name) {
        try {
            Font font = Font.createFont(Font.TRUETYPE_FONT, new File("../app/src/main/assets/" + name));
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font); // Texts with more than one line look it up by its name
            return font;
        } catch (IOException | FontFormatException e) {
            return new Font(Font.SANS_SERIF, Font.PLAIN, 1);
        }
    }

    private static BufferedImage picture(String file) {
        try {
            return ImageIO.read(new File(file));
        } catch (IOException e) {
            throw new IllegalStateException("The picture " + file + " is missing", e);
        }
    }

    private static Graphics2D smooth(Graphics g) {
        Graphics2D canvas = (Graphics2D) g.create();
        canvas.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        canvas.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        canvas.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BICUBIC);
        canvas.setRenderingHint(RenderingHints.KEY_STROKE_CONTROL, RenderingHints.VALUE_STROKE_PURE);
        return canvas;
    }

    private static RoundRectangle2D round(double left, double top, double wide, double high, double corner) {
        return new RoundRectangle2D.Double(left, top, wide, high, corner, corner);
    }

    /** A button with only a round box, and with a frame when it is the chosen one. */
    private class Flat extends JButton {
        boolean chosen;

        Flat(String text) {
            super(text);
            setFont(normal.deriveFont(16f));
            setForeground(TEXT);
            setContentAreaFilled(false);
            setBorder(BorderFactory.createEmptyBorder(11, 18, 11, 18));
            setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        }

        boolean isLit() {
            return isEnabled() && (getModel().isRollover() || isFocusOwner());
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            canvas.setColor(isLit() ? LIGHT_BOX : BOX);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            if (chosen) {
                canvas.setColor(FRAME);
                canvas.setStroke(new BasicStroke(1.6f));
                canvas.draw(round(1, 1, getWidth() - 2, getHeight() - 2, 13));
            }
            canvas.dispose();
            super.paintComponent(g);
        }
    }

    /** A TV: green when it is ready, yellow when something is to do there, an empty circle when we are not connected. */
    private final class TvButton extends Flat {
        private final Tv tv;

        TvButton(Tv tv, boolean chosen) {
            super(tv.name);
            this.tv = tv;
            this.chosen = chosen;
            setBorder(BorderFactory.createEmptyBorder(11, 36, 11, 18));
            setToolTipText(tv.address);
            getAccessibleContext().setAccessibleDescription(tv.address + ", " + tv.state);
        }

        @Override
        protected void paintComponent(Graphics g) {
            super.paintComponent(g);
            Graphics2D canvas = smooth(g);
            canvas.setColor(tv.ready() ? GREEN : tv.state.equals("found") ? GREY : YELLOW);
            canvas.setStroke(new BasicStroke(1.6f));
            RoundRectangle2D dot = round(17, getHeight() / 2.0 - 4.5, 9, 9, 9);
            if (tv.state.equals("found")) canvas.draw(dot);
            else canvas.fill(dot);
            canvas.dispose();
        }
    }

    /** The name of a category on the left, with how many menus are in it, and a green dot when the TV shows one of them. */
    private final class Tab extends Flat {
        private final Page page;
        private boolean onTv;

        Tab(String name, Page page) {
            super(name);
            this.page = page;
            setHorizontalAlignment(SwingConstants.LEFT);
            setFont(normal.deriveFont(18f));
            // Five of these have to fit above the switches in the smallest window
            setBorder(BorderFactory.createEmptyBorder(7, 16, 7, 60));
        }

        void show(boolean usable, String key) {
            onTv = page.show(usable, key);
            getAccessibleContext().setAccessibleDescription(page.tiles.size() + " menus" + (onTv ? ", on the TV" : ""));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            canvas.setColor(chosen ? LIGHT_BOX : isLit() ? BOX : BACK);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            canvas.setFont(normal.deriveFont(15f));
            canvas.setColor(GREY);
            String count = String.valueOf(page.tiles.size());
            int left = getWidth() - 16 - canvas.getFontMetrics().stringWidth(count);
            canvas.drawString(count, left, getBaseline(getWidth(), getHeight()));
            if (onTv) {
                canvas.setColor(GREEN);
                canvas.fill(round(left - 21, getHeight() / 2.0 - 4.5, 9, 9, 9));
            }
            canvas.dispose();
            getUI().paint(g, this);
        }
    }

    /** All menus of a category side by side. */
    private final class Page extends JPanel {
        private static final int GAP = 14, MOST_WIDE = 640;
        private final List<Tile> tiles = new ArrayList<>();
        private final int below;

        Page(List<Version> versions) {
            super(null);
            clear(this);
            Map<String, List<Version>> menus = new LinkedHashMap<>();
            for (Version version : versions) menus.computeIfAbsent(version.title + version.note, name -> new ArrayList<>()).add(version);
            for (List<Version> colours : menus.values()) {
                tiles.add(new Tile(colours));
                add(tiles.get(tiles.size() - 1));
            }
            below = Tile.NAME_HIGH + (versions.size() > tiles.size() ? Tile.DOTS_HIGH : 0);
            setPreferredSize(new Dimension(3 * 330 + 2 * GAP, 2 * (330 * 9 / 16 + below) + GAP));
        }

        boolean show(boolean usable, String onTv) {
            boolean here = false;
            for (Tile tile : tiles) here |= tile.show(usable, onTv);
            return here;
        }

        /** As many side by side as it takes to make the pictures as big as possible. */
        @Override
        public void doLayout() {
            int count = tiles.size(), best = 1, wide = 0;
            for (int across = 1; across <= count; across++) {
                int down = (count + across - 1) / across;
                int fits = Math.min((getWidth() + GAP) / across - GAP, ((getHeight() + GAP) / down - GAP - below) * 16 / 9);
                if (fits <= wide) continue;
                wide = fits;
                best = across;
            }
            wide = Math.min(wide, MOST_WIDE);
            int high = wide * 9 / 16 + below;
            for (int i = 0; i < count; i++) tiles.get(i).setBounds(i % best * (wide + GAP), i / best * (high + GAP), wide, high);
        }
    }

    /** One menu: its picture, its name, and a row of dots when it has more colours. */
    private final class Tile extends JPanel {
        /** Room for the name, for the dots, and for the frame around the picture. */
        private static final int NAME_HIGH = 36, DOTS_HIGH = 24, EDGE = 4;
        private final List<Version> versions;
        private final Face face = new Face();
        private final JPanel dots = clear(new JPanel(new GridLayout(1, 0)));

        Tile(List<Version> versions) {
            super(null);
            clear(this);
            this.versions = versions;
            if (versions.size() > 1) for (Version version : versions) dots.add(new Dot(version));
            face.addActionListener(e -> choose(face.version));
            add(face);
            add(dots);
            turnTo(versions.get(0));
        }

        /** @param onTv the key of the version that the TV shows, it may be one of another menu */
        boolean show(boolean usable, String onTv) {
            face.chosen = false;
            for (Version version : versions) {
                if (!version.key().equals(onTv)) continue;
                turnTo(version);
                face.chosen = true;
            }
            face.setEnabled(usable);
            for (Component button : dots.getComponents()) button.setEnabled(usable);
            return face.chosen;
        }

        private void turnTo(Version version) {
            if (version.equals(face.version)) return;
            face.version = version;
            face.setText(version.title);
            face.getAccessibleContext().setAccessibleName((version.title + " " + version.note).strip());
            face.picture = new Fitted(picture("pictures/" + version.style + "-" + version.colour + ".jpg"));
            for (Component button : dots.getComponents()) ((Dot) button).chosen = ((Dot) button).version.equals(version);
            repaint();
        }

        @Override
        public void doLayout() {
            int high = getWidth() * 9 / 16 + NAME_HIGH;
            face.setBounds(0, 0, getWidth(), high);
            dots.setBounds(0, high, Math.min(getWidth(), 26 * dots.getComponentCount()), DOTS_HIGH);
        }
    }

    /** The picture and the name of a menu. */
    private final class Face extends Flat {
        private Version version;
        private Fitted picture;

        Face() {
            super("");
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            if (!isEnabled()) canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            float edge = Tile.EDGE, wide = getWidth() - 2 * edge, high = wide * 9 / 16;
            canvas.setPaint(new TexturePaint(picture.at((int) Math.ceil(wide * canvas.getTransform().getScaleX())),
                    new Rectangle2D.Float(edge, edge, wide, high)));
            canvas.fill(round(edge, edge, wide, high, 12));
            if (chosen || isLit()) {
                canvas.setColor(chosen ? FRAME : GREY);
                canvas.setStroke(new BasicStroke(chosen ? 3.5f : 2));
                canvas.draw(round(edge - 1.5, edge - 1.5, wide + 3, high + 3, 14));
            }
            float line = edge + high + 24, end = edge + 2;
            canvas.setFont(normal.deriveFont(Math.max(14, Math.min(18, wide / 18))));
            // Smaller letters rather than a name without its end
            float needed = canvas.getFontMetrics().stringWidth(getText() + " " + version.note) + 4;
            if (needed > wide) canvas.setFont(canvas.getFont().deriveFont(canvas.getFont().getSize2D() * wide / needed));
            for (String words : new String[]{getText(), version.note}) {
                canvas.setColor(words.equals(version.note) ? GREY : TEXT);
                canvas.drawString(words, end, line);
                end += canvas.getFontMetrics().stringWidth(words + " ");
            }
            if (chosen) {
                String on = "On the TV";
                canvas.setColor(GREEN);
                float place = edge + wide - 2 - canvas.getFontMetrics().stringWidth(on);
                // Not on top of the name when the window is small, the frame says the same
                if (place > end + 6) canvas.drawString(on, place, line);
            }
            canvas.dispose();
        }
    }

    /** A round button in one of the colours of a menu. */
    private final class Dot extends Flat {
        private final Version version;

        Dot(Version version) {
            super("");
            this.version = version;
            setToolTipText(version.colourName);
            getAccessibleContext().setAccessibleName(version.title + " " + version.colourName);
            addActionListener(e -> choose(version));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            if (!isEnabled()) canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            double size = Math.min(18, getWidth() - 6), left = (getWidth() - size) / 2, top = (getHeight() - size) / 2;
            canvas.setColor(new Color(version.dot));
            canvas.fill(round(left, top, size, size, size));
            if (chosen || isLit()) {
                canvas.setColor(chosen ? FRAME : GREY);
                canvas.setStroke(new BasicStroke(2));
                canvas.draw(round(left - 2.5, top - 2.5, size + 5, size + 5, size + 5));
            }
            canvas.dispose();
        }
    }

    /** A picture in exactly as many dots as it gets on the screen, so its small letters stay readable. */
    private static final class Fitted {
        final BufferedImage picture;
        private BufferedImage small;

        Fitted(BufferedImage picture) {
            this.picture = picture;
        }

        BufferedImage at(int wide) {
            if (small == null || small.getWidth() != wide) {
                small = new BufferedImage(wide, Math.max(1, wide * picture.getHeight() / picture.getWidth()), BufferedImage.TYPE_INT_RGB);
                small.createGraphics().drawImage(
                        picture.getScaledInstance(small.getWidth(), small.getHeight(), Image.SCALE_SMOOTH), 0, 0, null);
            }
            return small;
        }
    }

    /** A picture of the help, as big as its place allows. */
    private static final class Photo extends JPanel {
        private final Fitted photo;

        Photo(BufferedImage picture) {
            photo = new Fitted(picture);
            clear(this);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            float shape = (float) photo.picture.getWidth() / photo.picture.getHeight();
            float wide = Math.min(getWidth(), getHeight() * shape), high = wide / shape;
            canvas.setPaint(new TexturePaint(photo.at((int) Math.ceil(wide * canvas.getTransform().getScaleX())), new Rectangle2D.Float(0, 0, wide, high)));
            canvas.fill(round(0, 0, wide, high, 12));
            canvas.dispose();
        }
    }

    /** Something that is on or off, with a text that says what a click does. */
    private final class Switch extends Flat {
        private boolean on;
        private String about = "";

        Switch(String name) {
            super(name);
            setPreferredSize(new Dimension(264, 92));
        }

        void set(boolean enabled, boolean on, String about) {
            setEnabled(enabled);
            this.on = on;
            this.about = about;
            getAccessibleContext().setAccessibleDescription((on ? "On. " : "Off. ") + about);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            if (!isEnabled()) canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
            canvas.setColor(isLit() ? LIGHT_BOX : BOX);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            canvas.setColor(TEXT);
            canvas.setFont(normal.deriveFont(18f));
            canvas.drawString(getText(), 16, 31);
            canvas.setColor(GREY);
            canvas.setFont(normal.deriveFont(14.5f));
            int y = 56;
            for (String line : split(about, canvas.getFontMetrics(), getWidth() - 32)) {
                canvas.drawString(line, 16, y);
                y += 20;
            }
            double left = getWidth() - 16 - 48, top = 12;
            canvas.setColor(on ? GREEN : GREY.darker());
            canvas.fill(round(left, top, 48, 26, 26));
            canvas.setColor(FRAME);
            canvas.fill(round(left + (on ? 25 : 3), top + 3, 20, 20, 20));
            canvas.dispose();
        }
    }

    private final class AddressField extends JTextField {
        AddressField() {
            super(11);
            setFont(normal.deriveFont(16f));
            setOpaque(false);
            setForeground(TEXT);
            setCaretColor(TEXT);
            setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
            getAccessibleContext().setAccessibleName("Address of the TV");
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            canvas.setColor(BOX);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            if (getText().isEmpty()) {
                canvas.setFont(getFont());
                canvas.setColor(GREY);
                canvas.drawString("Address of a TV", 14, getBaseline(getWidth(), getHeight()));
            }
            canvas.dispose();
            super.paintComponent(g);
        }
    }

    // ---- What a click does ----

    private void choose(Version version) {
        mark(true, version.key());
        wanted = version;
        click(() -> {
            // Otherwise another one was clicked since
            if (wanted == version) openMenu("--ei style " + version.style + " --ei colour " + version.colour, version.key());
        });
    }

    private void turnOn() {
        openMenu("", "");
    }

    /**
     * Opens our menu, and makes it the home screen when that is possible.
     *
     * @param wish the key of the version that extra asks for, or an empty text for the last one
     */
    private void openMenu(String extra, String wish) {
        shell("am start -n " + APP + "/.HomeActivity " + extra);
        // The app writes down what it shows. A slow TV may need some seconds for that
        Look tv = ask();
        if (tv.asleep()) shell("input keyevent KEYCODE_WAKEUP");
        for (int i = 0; i < 30 && !tv.shows(wish) && !tv.isOld(); i++) {
            pause(200);
            tv = ask();
        }
        // Without a menu that works, the home screen of the TV has to stay
        if (!tv.onScreen()) {
            notice("The TV did not open Console Larp. Look at it, maybe it asks something.");
            return;
        }
        old = tv.shows(wish) ? null : used;
        if (old != null || tv.isHome() || tv.hasOwnHome()) return;

        String before = tv.get("home");
        if (before.matches("[\\w.]+/[\\w.$]+") && !tv.homeless()) shell("echo '" + before + "' > " + BEFORE_FILE);
        shell("cmd package set-home-activity " + APP + "/.HomeActivity");
        if (ask().isHome()) return;
        for (String launcher : tv.only(LAUNCHERS, false)) {
            if (before.startsWith(launcher + "/")) shell("pm disable-user --user 0 " + launcher);
        }
    }

    /** Brings back the home screen that was there before ours. */
    private void turnOff() {
        Look tv = ask();
        if (tv.isHome() || tv.homeless()) {
            String before = tv.get("before");
            // We did not switch it off ourselves, so take the one of Google that is off
            if (before.isEmpty()) before = tv.only(LAUNCHERS, true).stream().findFirst().orElse("");
            String app = before.replaceAll("/.*", "");
            if (!tv.only(List.of(app), true).isEmpty()) shell("pm enable " + app);
            String back = "";
            for (String home : ask().get("homes").split("\\s+")) {
                if (home.startsWith(APP + "/") || home.contains("FallbackHome")) continue;
                if (back.isEmpty() || home.startsWith(app + "/")) back = home;
            }
            if (!back.isEmpty()) shell("cmd package set-home-activity '" + back + "'");
        }
        shell("am start " + HOME);
        for (int i = 0; i < 20 && ask().onScreen(); i++) pause(200);
    }

    /** Works also when our menu is not used, but the app has to be on the TV for it. */
    private void switchAds(boolean remove) {
        Look tv = ask();
        List<String> apps = remove ? tv.only(ADS, false) : tv.removedAds();
        // Written down first: if the connection breaks now, it can still be undone
        if (remove) shell("echo '" + String.join(" ", apps) + " " + String.join(" ", tv.removedAds()) + "' > " + ADS_FILE);
        for (String app : apps) shell(remove ? "pm disable-user --user 0 " + app : "pm enable " + app);
        if (!remove) {
            if (tv.blocksAds()) block(false);
        } else if (tv.hasGoogleHome()) {
            String other = tv.get("blocker");
            if (other.contains(".") && !other.equals(APP)) {
                notice("The TV always uses a VPN, " + other + ". Only one of the two can run.");
                return;
            }
            // An app from before this was possible does not know what to do, so then it is installed again
            if (!(tv.installed() && block(true)) && !(put() && block(true))) {
                block(false);
                notice("The TV does not allow this.");
                return;
            }
            // Its ads are loaded already, so it has to start again
            for (String home : tv.only(LAUNCHERS, false)) shell("am force-stop " + home);
        }
        tv = ask();
        if (!(remove ? tv.only(ADS, false) : tv.removedAds()).isEmpty()) notice("The TV does not allow all of this.");
    }

    /** Tells AdBlocker in the app to start or stop. Says whether it really did. */
    private boolean block(boolean on) {
        String tell = "am broadcast --include-stopped-packages -n '" + APP + "/" + APP + ".AdBlocker$Switch' --ez on " + on;
        String allow = "appops set " + APP + " ACTIVATE_VPN ", always = " secure " + BLOCKER;
        // The app needs the permission as long as it runs
        shell(on ? allow + "allow; settings put" + always + " " + APP + "; " + tell
                : "settings delete" + always + "; " + tell + "; " + allow + "default");
        for (int i = 0; i < 15; i++) {
            if (shell("dumpsys activity services " + APP + "/.AdBlocker").contains("ServiceRecord{") == on) return true;
            pause(300);
        }
        return false;
    }

    private void install() {
        if (!put()) return;
        old = null;
        if (ask().blocksAds()) block(true); // A new app does not start this itself
        shell("am start -n " + APP + "/.HomeActivity");
    }

    /** Puts our app on the TV, without opening it. */
    private boolean put() {
        // shortcut: takes the app that was built here, a release needs it next to this program
        String answer = adb(180, "-s", used, "install", "-r", "../app/build/outputs/apk/debug/app-debug.apk");
        if (answer.contains("Success")) return true;
        String[] lines = answer.split("\\R");
        notice("It could not be installed. " + lines[lines.length - 1]);
        return false;
    }

    private void use(Tv tv) {
        if (tv.ready()) click(() -> remember(tv.address, tv.name));
        else connect(tv.address);
    }

    private void connect(String typed) {
        String wish = typed.strip();
        // Only what an address can have, because it goes to another program
        if (!wish.matches("[A-Za-z0-9][A-Za-z0-9._:-]*")) {
            notice("Write the address of the TV, for example 192.168.1.20. It is in its network settings.");
            message.setText(notice);
            return;
        }
        String full = wish.contains(":") ? wish : wish + ":5555";
        click(() -> {
            adb(5, "disconnect", full); // Or else ADB keeps a connection that broke when the TV slept
            String answer = adb(15, "connect", full);
            if (answer.startsWith("connected") || answer.contains("authenticate")) remember(full, "TV " + full.replaceAll(":.*", ""));
            else notice("No answer from " + full + ". Is the TV on, and is \"USB debugging\" on in its developer options?");
        });
    }

    private void remember(String address, String name) {
        used = address;
        settings.put("address", address);
        settings.put("name", name);
    }

    // ---- The worker: everything that talks to a TV runs here, one after the other ----

    private final ScheduledExecutorService worker = Executors.newSingleThreadScheduledExecutor(task -> {
        Thread thread = new Thread(task, "TVs");
        thread.setDaemon(true);
        return thread;
    });
    private final Preferences settings = Preferences.userRoot().node("console-larp");
    private final String adb = findAdb();
    private String used = settings.get("address", "");
    /** The TV on which the app did not do what we asked, so it is an old one. */
    private String old;
    /** The version that was clicked last. */
    private volatile Version wanted;
    /** The last answers, from which TV they are, and until when they are good enough. */
    private Look last;
    private String lastTv;
    private long askAgain;
    /** Clicks that are not done yet. */
    private final AtomicInteger clicks = new AtomicInteger();
    /** Something that went wrong, shown for some seconds. */
    private volatile String notice = "";
    private volatile long noticeEnd;

    void start() {
        worker.execute(() -> {
            if (adb == null) return;
            startAdb();
            look(); // First what is there already, because a TV that is off takes some seconds
            String last = settings.get("address", "");
            if (last.contains(":")) adb(5, "connect", last);
        });
        worker.scheduleWithFixedDelay(this::look, 0, 2, TimeUnit.SECONDS);
    }

    /** Until the click is done, the window keeps showing what was clicked. */
    private void click(Runnable work) {
        clicks.incrementAndGet();
        message.setText("One moment...");
        content.repaint();
        worker.execute(() -> {
            try {
                work.run();
            } finally {
                askAgain = 0;
                clicks.decrementAndGet();
                look();
            }
        });
    }

    private void notice(String text) {
        notice = text;
        noticeEnd = System.currentTimeMillis() + 8000;
    }

    /** Looks which TVs are there and what is on the chosen one, and shows it. */
    private void look() {
        if (adb == null) {
            tell(List.of(), null, null, "ADB is missing. Install the \"SDK Platform-Tools\" of Android, then start this again.");
            return;
        }
        List<Tv> tvs = parse(adb(15, "devices", "-l"), adb(5, "mdns", "services"), settings.get("address", ""), settings.get("name", ""));
        Tv tv = null;
        for (Tv each : tvs) {
            if (each.state.equals("found")) continue;
            // The one that was used last, or else the first one that is ready
            if (each.address.equals(used)) {
                tv = each;
                break;
            }
            if (tv == null || !tv.ready() && each.ready()) tv = each;
        }
        if (tv == null) {
            tell(tvs, null, null, tvs.isEmpty() ? "No TV yet. Write the address of your TV at the top right. Help shows where to find it."
                    : "Click a TV to connect to it.");
        } else if (tv.state.equals("unauthorized")) {
            tell(tvs, tv.address, null, "Look at the TV and allow this computer there.");
        } else if (!tv.ready()) {
            tell(tvs, tv.address, null, "The TV does not answer. Is it switched on? Click it to try again.");
        } else {
            used = tv.address;
            // Its real name, for when it is off the next time
            if (used.equals(settings.get("address", ""))) settings.put("name", tv.name);
            Look look = askSometimes();
            if (look.started()) tell(tvs, used, look, textFor(look));
            else tell(tvs, used, null, look.answers.isEmpty() ? "The TV does not answer. Is it switched on?" : "The TV is starting...");
        }
    }

    private String textFor(Look look) {
        if (!look.installed()) return "Console Larp is not on this TV yet.";
        if (used.equals(old) || look.isOld()) return "This TV has an older Console Larp. Click Install to get the new one.";
        if (look.asleep()) return "The TV is asleep. A click on a style wakes it.";
        if (look.isHome()) return "Click a style, and the TV changes at once.";
        if (look.hasOwnHome()) return "The Home button opens your own home screen on this TV. That stays as it is.";
        if (look.onScreen()) return "The Home button still opens the old home screen here. Click a style to change that.";
        return "The normal Android TV is on" + (look.adsAreOff() ? ", without ads" : "") + ". Click a style to bring Console Larp back.";
    }

    private void tell(List<Tv> tvs, String chosen, Look look, String text) {
        if (clicks.get() > 0) return;
        boolean tooOld = chosen != null && chosen.equals(old) || look != null && look.isOld();
        String line = System.currentTimeMillis() < noticeEnd ? notice : text;
        SwingUtilities.invokeLater(() -> {
            if (clicks.get() == 0) show(tvs, chosen, look, tooOld, line);
        });
    }

    /** All questions are a lot of work for a weak TV, so most of the time only the style is asked. */
    private Look askSometimes() {
        boolean same = used.equals(lastTv) && System.currentTimeMillis() < askAgain
                && shell("cat " + STYLE_FILE + " 2>/dev/null").equals(last.style());
        if (same) return last;
        last = ask();
        lastTv = used;
        askAgain = last.started() && last.installed() ? System.currentTimeMillis() + 8000 : 0;
        return last;
    }

    private Look ask() {
        return new Look(shell(QUESTIONS));
    }

    private String shell(String command) {
        return adb(10, "-s", used, "shell", command);
    }

    private static void pause(int milliseconds) {
        try {
            Thread.sleep(milliseconds);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    // ---- ADB, the program of Google that talks to Android devices ----

    /** The part of ADB that stays in the background would keep our pipe open, so its text goes nowhere. */
    private void startAdb() {
        try {
            new ProcessBuilder(adb, "start-server").redirectOutput(ProcessBuilder.Redirect.DISCARD)
                    .redirectError(ProcessBuilder.Redirect.DISCARD).start().waitFor(20, TimeUnit.SECONDS);
        } catch (IOException e) {
            notice("ADB does not start: " + e.getMessage());
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    /** Runs ADB and gives back what it wrote, or an empty text when it took too long. */
    private String adb(int seconds, String... words) {
        List<String> command = new ArrayList<>(List.of(adb));
        command.addAll(List.of(words));
        try {
            Process process = new ProcessBuilder(command).redirectErrorStream(true).start();
            process.getOutputStream().close();
            CompletableFuture<String> answer = CompletableFuture.supplyAsync(() -> {
                try {
                    return new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
                } catch (IOException e) {
                    return "";
                }
            });
            try {
                return answer.get(seconds, TimeUnit.SECONDS).strip();
            } finally {
                process.destroy();
            }
        } catch (IOException | ExecutionException | TimeoutException e) {
            return "";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            return "";
        }
    }

    private static String findAdb() {
        String home = System.getProperty("user.home"), file = File.separatorChar == '\\' ? "adb.exe" : "adb";
        List<String> folders = new ArrayList<>();
        // shortcut: needs an ADB that is already on the computer, a release has to bring it in this folder
        folders.add("platform-tools");
        for (String name : new String[]{"ANDROID_HOME", "ANDROID_SDK_ROOT"}) {
            if (System.getenv(name) != null) folders.add(System.getenv(name) + "/platform-tools");
        }
        folders.add(home + "/AppData/Local/Android/Sdk/platform-tools");
        folders.add(home + "/Library/Android/sdk/platform-tools");
        folders.add(home + "/Android/Sdk/platform-tools");
        folders.addAll(List.of(System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)));
        for (String folder : folders) {
            File adb = new File(folder, file);
            if (adb.isFile()) return adb.getAbsolutePath();
        }
        return null;
    }
}

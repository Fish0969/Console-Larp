import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontFormatException;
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
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;

/** The program for the computer: finds the TVs, changes the style of the menu, switches it off, and removes ads. */
public final class ConsoleLarp {

    // Looks: change these freely. The styles are in the same order as in HomeActivity, with pictures/0.jpg and so on
    private static final String[] STYLES = {"PS3 interface", "Switch interface", "Xbox 360 interface"};
    private static final Color BACK = new Color(0x17181A), BOX = new Color(0x26282B), LIGHT_BOX = new Color(0x3A3D41);
    private static final Color TEXT = new Color(0xE8EAE8), GREY = new Color(0x9A9DA0), FRAME = new Color(0xF0F2F0);
    private static final Color GREEN = new Color(0x62B81F), YELLOW = new Color(0xE8B01E);

    private static final String APP = "io.github.fish0969.consolelarp";

    /** The home screens of Google. They do not let another one take over, so they are switched off meanwhile. */
    private static final List<String> LAUNCHERS = List.of("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher");

    /**
     * What only brings ads to the home screen. Apps, analytics and everything we are not sure about stay out of this.
     * On Google TV the ads are a part of the home screen itself, so there our menu is what removes them.
     */
    private static final List<String> ADS = List.of(
            "com.google.android.tvrecommendations", // Google: the row with sponsored films
            "com.mitv.tvhome.michannel",            // Xiaomi: a row with its own offers
            "com.mitv.tvhome.oemtab");              // Xiaomi: a page with its own offers

    public static void main(String[] args) {
        System.setProperty("awt.useSystemAAFontSettings", "on");
        SwingUtilities.invokeLater(() -> {
            ConsoleLarp program = new ConsoleLarp();
            JFrame window = new JFrame("Console Larp");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setIconImage(picture("../app/src/main/res/drawable-nodpi/line_controller.png"));
            window.setContentPane(program.pages);
            window.pack();
            window.setMinimumSize(new Dimension(1000, 560));
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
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
    private static final String HOME = "-a android.intent.action.MAIN -c android.intent.category.HOME";
    /** Everything we want to know about a TV in one go, one line for each. */
    private static final String QUESTIONS = "echo boot=$(getprop sys.boot_completed)"
            + "; echo style=$(cat " + STYLE_FILE + " 2>/dev/null)"
            + "; echo before=$(cat " + BEFORE_FILE + " 2>/dev/null)"
            + "; echo ads=$(cat " + ADS_FILE + " 2>/dev/null)"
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

        int style() {
            return numberOf(get("style"));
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

        /** Those of the apps that are on this TV and switched off, or not. */
        List<String> only(List<String> apps, boolean off) {
            return apps.stream().filter(app -> has("all", app) && has("off", app) == off).toList();
        }
    }

    private static int numberOf(String text) {
        return text.matches("\\d") ? Integer.parseInt(text) : -1;
    }

    // ---- The window ----

    /** Shows either the content or the help. */
    final JPanel pages = new JPanel(new CardLayout());
    final JPanel content = new JPanel(new BorderLayout(0, 24));
    private final Font normal = font("selawik.ttf"), thin = font("selawik-light.ttf");
    private final JPanel tvRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    private final JTextField address = new AddressField();
    private final Card[] cards = new Card[STYLES.length];
    private final Switch power = new Switch("Console Larp"), noAds = new Switch("Remove ads");
    private final JLabel message = new JLabel(" ");
    private final Flat install = new Flat("Install Console Larp");

    ConsoleLarp() {
        JLabel title = label("Console Larp", thin.deriveFont(38f), TEXT);
        title.setAlignmentX(0);

        Flat help = new Flat("Help"), connect = new Flat("Connect");
        help.setToolTipText("How to connect a TV");
        help.addActionListener(e -> turnTo("help"));
        connect.addActionListener(e -> connect(address.getText()));
        address.addActionListener(e -> connect(address.getText()));
        JPanel other = clear(new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)));
        other.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -10));
        other.add(help);
        other.add(address);
        other.add(connect);

        clear(tvRow).setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
        JPanel tvs = clear(new JPanel(new BorderLayout()));
        tvs.setAlignmentX(0);
        tvs.add(tvRow, BorderLayout.CENTER);
        tvs.add(other, BorderLayout.EAST);

        JPanel top = clear(new JPanel());
        top.setBorder(BorderFactory.createEmptyBorder(0, Card.EDGE, 0, Card.EDGE));
        top.setLayout(new BoxLayout(top, BoxLayout.Y_AXIS));
        top.add(title);
        top.add(Box.createVerticalStrut(18));
        top.add(tvs);

        JPanel styles = clear(new JPanel(new GridLayout(1, STYLES.length, 22 - 2 * Card.EDGE, 0)));
        for (int i = 0; i < STYLES.length; i++) {
            int number = i;
            cards[i] = new Card(STYLES[i], picture("pictures/" + i + ".jpg"));
            cards[i].addActionListener(e -> choose(number));
            styles.add(cards[i]);
        }

        power.addActionListener(e -> {
            power.on = !power.on;
            click(power.on ? this::turnOn : this::turnOff);
        });
        noAds.addActionListener(e -> {
            noAds.on = !noAds.on;
            boolean remove = noAds.on;
            click(() -> switchAds(remove));
        });
        JPanel switches = clear(new JPanel(new GridLayout(1, 2, 22, 0)));
        switches.add(power);
        switches.add(noAds);

        message.setFont(normal.deriveFont(16f));
        message.setForeground(GREY);
        install.addActionListener(e -> click(this::install));
        JPanel line = clear(new JPanel(new BorderLayout(16, 0)));
        line.setPreferredSize(new Dimension(0, 44));
        line.add(message, BorderLayout.CENTER);
        line.add(install, BorderLayout.EAST);
        JPanel bottom = clear(new JPanel(new BorderLayout(0, 12)));
        bottom.setBorder(BorderFactory.createEmptyBorder(0, Card.EDGE, 0, Card.EDGE));
        bottom.add(switches, BorderLayout.CENTER);
        bottom.add(line, BorderLayout.SOUTH);

        content.setBackground(BACK);
        content.setBorder(BorderFactory.createEmptyBorder(24, 32, 16, 32));
        content.add(top, BorderLayout.NORTH);
        content.add(styles, BorderLayout.CENTER);
        content.add(bottom, BorderLayout.SOUTH);
        pages.add(content, "main");
        pages.add(help(), "help");
        show(List.of(), null, null, false, "Looking for TVs...");
    }

    private void turnTo(String page) {
        ((CardLayout) pages.getLayout()).show(pages, page);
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
        for (int i = 0; i < cards.length; i++) {
            cards[i].setEnabled(usable);
            cards[i].chosen = usable && on && i == look.style();
        }
        boolean ownHome = ready && look.hasOwnHome();
        power.set(usable || on, on, on ? "Off: the normal Android TV comes back."
                : ownHome ? "On: Console Larp opens, your home screen stays." : "On: Console Larp becomes the home screen.");
        if (!ready || !look.only(ADS, false).isEmpty()) {
            noAds.set(ready, false, "Switches off what brings ads to the home screen.");
        } else if (!look.removedAds().isEmpty()) {
            noAds.set(true, true, "Off: everything comes back as it was.");
        } else if (ownHome) {
            noAds.set(false, false, "The ads are in Google's home screen, not in yours.");
        } else if (look.has("all", LAUNCHERS.get(0))) {
            noAds.set(false, on, on ? "Google's home screen is off, and its ads with it." : "Switch Console Larp on, that removes them here.");
        } else {
            noAds.set(false, false, "This TV has nothing that we know to bring ads.");
        }
        install.setVisible(ready && !usable);
        message.setText(text);
        content.repaint();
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

    /** A button with only a round box. */
    private class Flat extends JButton {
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
            canvas.dispose();
            super.paintComponent(g);
        }
    }

    /** A TV: green when it is ready, yellow when something is to do there, an empty circle when we are not connected. */
    private final class TvButton extends Flat {
        private final Tv tv;
        private final boolean chosen;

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
            if (chosen) {
                canvas.setColor(FRAME);
                canvas.draw(round(1, 1, getWidth() - 2, getHeight() - 2, 13));
            }
            canvas.dispose();
        }
    }

    /** A style: its picture, and its name below. */
    private final class Card extends Flat {
        /** Room for the name, and for the frame around the picture. */
        private static final int NAME_HIGH = 44, EDGE = 4;
        private final Fitted picture;
        private boolean chosen;

        Card(String name, BufferedImage picture) {
            super(name);
            this.picture = new Fitted(picture);
            setPreferredSize(new Dimension(420, 420 * 9 / 16 + NAME_HIGH));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            if (!isEnabled()) canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            float wide = Math.min(getWidth(), (getHeight() - NAME_HIGH) * 16 / 9f) - 2 * EDGE, high = wide * 9 / 16;
            float left = (getWidth() - wide) / 2, top = (getHeight() - NAME_HIGH - high) / 2;
            canvas.setPaint(new TexturePaint(picture.at((int) Math.ceil(wide * canvas.getTransform().getScaleX())),
                    new Rectangle2D.Float(left, top, wide, high)));
            canvas.fill(round(left, top, wide, high, 12));
            if (chosen || isLit()) {
                canvas.setColor(chosen ? FRAME : GREY);
                canvas.setStroke(new BasicStroke(chosen ? 3.5f : 2));
                canvas.draw(round(left - 1.5, top - 1.5, wide + 3, high + 3, 14));
            }
            float line = top + high + 32;
            canvas.setFont(normal.deriveFont(20f));
            canvas.setColor(TEXT);
            canvas.drawString(getText(), left + 2, line);
            if (chosen) {
                String on = "On the TV";
                canvas.setFont(normal.deriveFont(16f));
                canvas.setColor(GREEN);
                canvas.drawString(on, left + wide - 2 - canvas.getFontMetrics().stringWidth(on), line);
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

    /** Something that is on or off, with a line that says what a click does. */
    private final class Switch extends Flat {
        private boolean on;
        private String about = "";

        Switch(String name) {
            super(name);
            setPreferredSize(new Dimension(300, 74));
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
            canvas.drawString(getText(), 20, 32);
            canvas.setColor(GREY);
            canvas.setFont(normal.deriveFont(14.5f));
            canvas.drawString(about, 20, 54);
            double left = getWidth() - 20 - 48, top = getHeight() / 2.0 - 13;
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

    private void choose(int style) {
        for (int i = 0; i < cards.length; i++) cards[i].chosen = i == style;
        wanted = style;
        click(() -> {
            if (wanted == style) openMenu("--ei style " + style, style); // Otherwise another one was clicked since
        });
    }

    private void turnOn() {
        openMenu("", -1);
    }

    /** Opens our menu, and makes it the home screen when that is possible. */
    private void openMenu(String extra, int style) {
        shell("am start -n " + APP + "/.HomeActivity " + extra);
        // The app writes down which style it shows. A slow TV may need some seconds for that
        Look tv = ask();
        if (tv.asleep()) shell("input keyevent KEYCODE_WAKEUP");
        for (int i = 0; i < 30 && !(tv.onScreen() && tv.style() >= 0 && (style < 0 || tv.style() == style)); i++) {
            pause(200);
            tv = ask();
        }
        // Without a menu that works, the home screen of the TV has to stay
        if (!tv.onScreen()) {
            notice("The TV did not open Console Larp. Look at it, maybe it asks something.");
            return;
        }
        old = tv.style() < 0 || style >= 0 && tv.style() != style ? used : null;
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

    private void switchAds(boolean remove) {
        Look tv = ask();
        List<String> apps = remove ? tv.only(ADS, false) : tv.removedAds();
        // Written down first: if the connection breaks now, it can still be undone
        if (remove) shell("echo '" + String.join(" ", apps) + " " + String.join(" ", tv.removedAds()) + "' > " + ADS_FILE);
        for (String app : apps) shell(remove ? "pm disable-user --user 0 " + app : "pm enable " + app);
        tv = ask();
        if (!(remove ? tv.only(ADS, false) : tv.removedAds()).isEmpty()) notice("The TV does not allow all of this.");
    }

    private void install() {
        // shortcut: takes the app that was built here, a release needs it next to this program
        String answer = adb(180, "-s", used, "install", "-r", "../app/build/outputs/apk/debug/app-debug.apk");
        if (answer.contains("Success")) {
            old = null;
            shell("am start -n " + APP + "/.HomeActivity");
            return;
        }
        String[] lines = answer.split("\\R");
        notice("It could not be installed. " + lines[lines.length - 1]);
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
    /** The style that was clicked last. */
    private volatile int wanted = -1;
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
        if (used.equals(old)) return "This TV has an older Console Larp, which cannot be changed from here.";
        if (look.asleep()) return "The TV is asleep. A click on a style wakes it.";
        if (look.isHome()) return "Click a style, and the TV changes at once.";
        if (look.hasOwnHome()) return "The Home button opens your own home screen on this TV. That stays as it is.";
        if (look.onScreen()) return "The Home button still opens the old home screen here. Click a style to change that.";
        // Its banner is a part of the home screen itself, so nothing can be switched off for it
        if (look.get("home").startsWith(LAUNCHERS.get(0)) && !look.removedAds().isEmpty())
            return "Google's home screen keeps its big banner. Only Console Larp is without it.";
        return "The normal Android TV is on. Click a style to bring Console Larp back.";
    }

    private void tell(List<Tv> tvs, String chosen, Look look, String text) {
        if (clicks.get() > 0) return;
        boolean tooOld = chosen != null && chosen.equals(old);
        String line = System.currentTimeMillis() < noticeEnd ? notice : text;
        SwingUtilities.invokeLater(() -> {
            if (clicks.get() == 0) show(tvs, chosen, look, tooOld, line);
        });
    }

    /** All questions are a lot of work for a weak TV, so most of the time only the style is asked. */
    private Look askSometimes() {
        boolean same = used.equals(lastTv) && System.currentTimeMillis() < askAgain
                && numberOf(shell("cat " + STYLE_FILE)) == last.style();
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

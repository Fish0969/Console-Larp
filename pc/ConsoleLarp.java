import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Container;
import java.awt.Cursor;
import java.awt.Desktop;
import java.awt.Dimension;
import java.awt.FileDialog;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.FontFormatException;
import java.awt.FontMetrics;
import java.awt.Frame;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.GridLayout;
import java.awt.Image;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.TexturePaint;
import java.awt.Toolkit;
import java.awt.datatransfer.StringSelection;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.BufferedReader;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileDescriptor;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.OutputStream;
import java.io.PrintStream;
import java.io.StringReader;
import java.io.StringWriter;
import java.io.UncheckedIOException;
import java.math.BigDecimal;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.net.http.HttpTimeoutException;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileSystemException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.Normalizer;
import java.time.Duration;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Base64;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipException;
import java.util.zip.ZipFile;
import javax.imageio.IIOException;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;
import javax.lang.model.SourceVersion;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.Icon;
import javax.swing.JButton;
import javax.swing.JComponent;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.filechooser.FileSystemView;
import javax.swing.plaf.basic.BasicScrollBarUI;
import javax.swing.plaf.basic.BasicSliderUI;
import javax.tools.ToolProvider;
import javax.xml.parsers.DocumentBuilder;
import javax.xml.parsers.DocumentBuilderFactory;
import javax.xml.parsers.ParserConfigurationException;
import javax.xml.transform.TransformerException;
import javax.xml.transform.TransformerFactory;
import javax.xml.transform.dom.DOMSource;
import javax.xml.transform.stream.StreamResult;
import org.w3c.dom.Element;
import org.w3c.dom.Node;
import org.w3c.dom.NodeList;
import org.xml.sax.InputSource;
import org.xml.sax.SAXException;

/** The program for the computer: finds the TVs, changes the style of the menu, switches it off, and debloats the TV. */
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
                    new Version("Xbox One interface", "2020", 16, 0, "Green", 0x107C10), new Version("Xbox One interface", "2020", 16, 1, "Blue", 0x0F71D8),
                    new Version("Xbox One interface", "2020", 16, 2, "Red", 0xE32233), new Version("Xbox One interface", "2020", 16, 3, "Purple", 0x744DA9),
                    new Version("Xbox One interface", "2013", 14, 0, "Green", 0x16A016), new Version("Xbox One interface", "2013", 14, 1, "Blue", 0x1970FE),
                    menu("Xbox 360 interface", "2011", 2, 0), menu("Xbox 360 interface", "2008", 3, 0),
                    menu("Xbox 360 interface", "2005", 4, 0), menu("Xbox interface", "2001", 9, 0))),
            new Category("Nintendo", List.of(menu("Switch interface", "black", 1, 1), menu("Switch interface", "white", 1, 0),
                    menu("Wii interface", "", 10, 0), menu("GameCube interface", "", 13, 0))),
            new Category("Sega", List.of(menu("Dreamcast interface", "", 15, 0))),
            new Category("Steam Deck", List.of(menu("Steam Deck interface", "", 12, 0))));
    private static final Color BACK = new Color(0x17181A), BOX = new Color(0x26282B), LIGHT_BOX = new Color(0x3A3D41);
    private static final Color TEXT = new Color(0xE8EAE8), GREY = new Color(0x9A9DA0), FRAME = new Color(0xF0F2F0);
    private static final Color GREEN = new Color(0x62B81F), YELLOW = new Color(0xE8B01E), RED = new Color(0xB3261E);

    private static final String APP = "io.github.fish0969.consolelarp";
    private static final boolean WINDOWS = File.separatorChar == '\\';
    /** The folder of this file. Claude and ChatGPT start the program from somewhere else, so they have to say where it is. */
    private static final File HERE = new File(System.getProperty("console-larp.folder", "."));

    static {
        // Java cannot download anything on Windows when the folder of the user has an accent in its name, so it gets another one
        String folder = System.getenv("PUBLIC");
        if (WINDOWS && folder != null) System.setProperty("jdk.net.unixdomain.tmpdir", folder);
        // On a Mac it would take the buttons of the Mac, which cut off our texts
        System.setProperty("swing.defaultlaf", "javax.swing.plaf.metal.MetalLookAndFeel");
    }

    /** The home screens of Google. They do not let another one take over, so they are switched off meanwhile. */
    private static final List<String> LAUNCHERS = List.of("com.google.android.apps.tv.launcherx", "com.google.android.tvlauncher");
    /** The setup of a Google TV. It is the home screen when the launcher is off, before all others, but it shows nothing. */
    private static final String SETUP = "com.google.android.tungsten.setupwraith";

    /**
     * Something on a TV that can be switched off on the Debloat page.
     *
     * @param id      its package. Our own one stands for the ads of Google's home screen, see AdBlocker in the app
     * @param advised nobody misses it, so it is ticked from the beginning. Apps that somebody may use never are
     */
    record Extra(String id, String name, String about, boolean advised) {
    }

    /** What we know. The rest of the apps that came with a TV is found by Look.extras(), and only offered. */
    private static final List<Extra> EXTRAS = List.of(
            new Extra("com.google.android.tvrecommendations", "Sponsored row", "The row with sponsored films", true),
            new Extra("com.mitv.tvhome.michannel", "Mi Channel", "A row with offers of Xiaomi", true),
            new Extra("com.mitv.tvhome.oemtab", "Xiaomi page", "A page with offers of Xiaomi", true),
            new Extra("com.miui.tv.analytics", "Xiaomi Analytics", "Tells Xiaomi how the TV is used", true),
            new Extra("com.miui.analytics", "MIUI Analytics", "Tells Xiaomi how the TV is used", true),
            new Extra("com.sony.dtv.sonyselect", "Sony Select", "Suggests apps and subscriptions", true),
            new Extra("com.sony.dtv.promos", "Sony offers", "Advertises offers of Sony", true),
            new Extra("com.sony.dtv.notificationcenter", "Sony notifications", "Reminds you of other apps of Sony", true),
            new Extra("tv.alphonso.alphonso_eula", "Alphonso", "Recommendations from what you watch", true),
            new Extra("com.google.android.feedback", "Google Feedback", "Sends crash reports to Google", true),
            new Extra("com.google.android.tv.bugreportsender", "Bug reports", "Sends reports of mistakes to Google", true),
            new Extra("com.mitv.tvhome.atv", "PatchWall", "Films and offers, chosen by Xiaomi", false),
            new Extra("com.mitv.tvhome.mitvplus", "Mi TV+", "TV channels over the internet", false),
            new Extra("com.xiaomi.mimusic2", "Mi Music", "Plays music", false),
            new Extra("com.mitv.gallery", "Xiaomi Gallery", "Shows pictures", false),
            new Extra("com.mitv.videoplayer", "Xiaomi video player", "Plays your own films", false),
            new Extra("com.sony.dtv.smarthelp", "Sony Help", "The manual of the TV", false),
            new Extra("com.google.android.play.games", "Google Play Games", "Games and their achievements", false),
            new Extra("com.google.android.videos", "Google TV", "Films to buy and to rent", false),
            new Extra("com.google.android.youtube.tvmusic", "YouTube Music", "Plays music", false),
            new Extra("com.google.android.youtube.tvunplugged", "YouTube TV", "TV channels, only in the USA", false),
            new Extra("com.netflix.ninja", "Netflix", "Films and series", false),
            new Extra("com.amazon.amazonvideo.livingroom", "Prime Video", "Films and series", false),
            new Extra("com.disney.disneyplus", "Disney+", "Films and series", false),
            new Extra("com.apple.atve.androidtv.appletv", "Apple TV", "Films and series", false),
            new Extra("com.spotify.tv.android", "Spotify", "Plays music", false));
    /** Never offered, even when it has an icon: the TV, its inputs, settings, updates, voice search and the remote control may need it. */
    private static final Pattern NEEDED = Pattern.compile("(?i)^com\\.android\\.|\\.tv$|\\.gms$|settings|setup|provision|input|source|hdmi|dtv|remote"
            + "|update|upgrade|\\bota\\b|service|launcher|suspension|webview|katniss|mediashell|mediatek|droidlogic|console-?larp");

    private static Version menu(String title, String note, int style, int colour) {
        return new Version(title, note, style, colour, "", 0);
    }

    /** The menus that are open enough for a wallpaper, HomeActivity knows them too. One colour is enough for those with many. */
    private static boolean takesWallpaper(Version version) {
        return version.style == 7 || version.style == 11 || (version.style == 0 || version.style == 16) && version.colour == 0;
    }

    private static Version ps3(int colour, String name, int dot) {
        return new Version("PS3 interface", "", 0, colour, name, dot);
    }

    public static void main(String[] args) throws IOException {
        if (args.length > 0 && args[0].equals("mcp")) {
            PrintStream answers = new PrintStream(new FileOutputStream(FileDescriptor.out), true, StandardCharsets.UTF_8);
            System.setOut(System.err); // Only answers may go there
            serve(System.in, answers);
            System.exit(0);
        }
        if (args.length > 0 && args[0].equals("check")) {
            ConsoleLarp program = new ConsoleLarp();
            if (args.length > 2) program.paint(args[1], new File(args[2]));
            System.out.println(STARTS);
            System.exit(0);
        }
        // The same as the button, for the tests: "update 1.0.6"
        if (args.length > 1 && args[0].equals("update")) {
            ConsoleLarp program = new ConsoleLarp();
            program.newProgram = args[1];
            program.getNewest(true, null);
            System.out.println(program.notice);
            System.exit(1); // It only comes here when the program was not replaced
        }
        System.setProperty("awt.useSystemAAFontSettings", "on");
        SwingUtilities.invokeLater(() -> {
            ConsoleLarp program = new ConsoleLarp();
            JFrame window = new JFrame("Console Larp");
            window.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.setIconImage(tile("line_remote", GREEN.getRGB()));
            window.setContentPane(program.pages);
            window.pack();
            Rectangle screen = GraphicsEnvironment.getLocalGraphicsEnvironment().getMaximumWindowBounds();
            window.setMinimumSize(new Dimension(Math.min(1120, screen.width), Math.min(660, screen.height)));
            window.setSize(Math.min(window.getWidth(), screen.width), Math.min(window.getHeight(), screen.height));
            window.setLocationRelativeTo(null);
            window.setVisible(true);
            if (args.length > 0 && args[0].equals("updated")) program.notice("Console Larp is version " + VERSION + " now.");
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

    /** The folder of our app on the TV that a computer can use too. */
    private static final String FILES = "/sdcard/Android/data/" + APP + "/files/", STYLE_FILE = FILES + "style";
    /** Our wish: which picture, how dark, and how high. The app answers in the other file, see Backdrop. */
    private static final String WALLPAPER_FILE = FILES + "wallpaper", SEEN_FILE = FILES + "wallpaper-seen";
    /** The home screen that was there before ours. It is written down on the TV, so every computer can bring it back. */
    private static final String BEFORE_FILE = "/data/local/tmp/console-larp-before";
    /** What we switched off on the Debloat page, so nothing else is switched on again. In the beginning it was only for ads. */
    private static final String OFF_FILE = "/data/local/tmp/console-larp-ads";
    /** The home screens that were chosen on the Custom page. Our menu may take the place of these again. */
    private static final String CUSTOM_FILE = "/data/local/tmp/console-larp-custom";
    /** Android keeps the app that is written here running, also after the TV was off. See AdBlocker in the app. */
    private static final String BLOCKER = "always_on_vpn_app";
    /** The services that may see the buttons of the remote control. That is how other home screens give them a new job. */
    private static final String SERVICES = "enabled_accessibility_services";
    private static final String HOME = "-a android.intent.action.MAIN -c android.intent.category.HOME";
    /** Everything we want to know about a TV in one go, one line for each. */
    private static final String QUESTIONS = "echo boot=$(getprop sys.boot_completed)"
            + "; echo style=$(cat " + STYLE_FILE + " 2>/dev/null)"
            + "; echo wallpaper=$(cat " + WALLPAPER_FILE + " 2>/dev/null)"
            + "; echo player=$(ls " + FILES + "player 2>/dev/null)"
            + "; echo before=$(cat " + BEFORE_FILE + " 2>/dev/null)"
            + "; echo ours=$(cat " + OFF_FILE + " 2>/dev/null)"
            + "; echo custom=$(cat " + CUSTOM_FILE + " 2>/dev/null)"
            + "; echo blocker=$(settings get secure " + BLOCKER + ")"
            + "; echo services=$(settings get secure " + SERVICES + ")"
            + "; echo home=$(cmd package resolve-activity --brief " + HOME + " | tail -n 1)"
            + "; echo homes=$(cmd package query-activities --brief " + HOME + " | grep /)"
            + "; echo screen=$(dumpsys activity activities 2>/dev/null | grep ResumedActivity)"
            + "; echo power=$(dumpsys power 2>/dev/null | grep mWakefulness=)"
            + "; echo version=$(pm list packages --show-versioncode " + APP + " 2>/dev/null)"
            + "; echo all=$(pm list packages)"
            + "; echo added=$(pm list packages -3)"
            + "; echo off=$(pm list packages -d)";
    /** Only for the Debloat page, a weak TV needs a while for this. The app writes the line with the names itself. */
    private static final String MORE_QUESTIONS = QUESTIONS
            + "; echo factory=$(pm list packages -s -U)"
            + "; echo inputs=$(cmd package query-services --brief -a android.media.tv.TvInputService | grep /)"
            + "; echo provider=$(pm list features | grep operator_tier)"
            + "; cat " + FILES + "apps 2>/dev/null";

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

        boolean hasWallpaper() {
            return !get("wallpaper").isEmpty();
        }

        /** An app from before there were versions writes only one number. */
        boolean isOld() {
            return style().length() == 1;
        }

        /** Whether this program has a newer app. Android 7 does not tell the version, then the answer is no. */
        boolean isBehind(int newest) {
            Matcher version = Pattern.compile("package:" + Pattern.quote(APP) + " versionCode:(\\d+)").matcher(get("version"));
            return version.find() && Integer.parseInt(version.group(1)) < newest;
        }

        /** @param wish the key of a version, or an empty text when any of them is fine */
        boolean shows(String wish) {
            return onScreen() && style().length() > 1 && (wish.isEmpty() || wish.equals(style()));
        }

        boolean onScreen() {
            return onScreen(APP);
        }

        boolean onScreen(String app) {
            return (" " + get("screen")).contains(" " + app + "/");
        }

        /** Switched off with the remote control, or its screen saver is running. */
        boolean asleep() {
            return get("power").matches(".*mWakefulness=(Asleep|Dozing|Dreaming).*");
        }

        /** The Home button opens our menu. */
        boolean isHome() {
            return get("home").startsWith(APP + "/");
        }

        /** Nothing is left that could be a home screen, then Android shows a black page, or what was open before. */
        boolean homeless() {
            return isHelper(get("home")) && addedHomes().isEmpty();
        }

        /** The app that the Home button opens. */
        String homeApp() {
            return appOf(get("home"));
        }

        /** The home screens that somebody put on this TV: not ours, and not the ones it came with. */
        List<String> addedHomes() {
            return Stream.of(get("homes").split("\\s+")).map(ConsoleLarp::appOf).distinct()
                    .filter(app -> !app.equals(APP) && has("added", app)).toList();
        }

        /** The home screens that the TV came with, also when they are switched off because of ours. */
        List<String> builtInHomes() {
            Stream<String> there = Stream.of(get("homes").split("\\s+")).filter(home -> home.contains("/") && !isHelper(home)).map(ConsoleLarp::appOf);
            return Stream.concat(there, only(LAUNCHERS, true).stream()).distinct()
                    .filter(app -> !app.equals(APP) && !has("added", app)).toList();
        }

        /** The page of an app that is a home screen, or an empty text. */
        String homeOf(String app) {
            return Stream.of(get("homes").split("\\s+")).filter(home -> appOf(home).equals(app)).findFirst().orElse("");
        }

        /** The home screen that is on the screen now, or an empty text when it is another app. */
        String openHome() {
            return Stream.of(get("homes").split("\\s+")).filter(home -> !isHelper(home)).map(ConsoleLarp::appOf).filter(this::onScreen).findFirst().orElse("");
        }

        /** The services of an app that may see the buttons. These names go into a command later, so nothing else gets through. */
        List<String> servicesOf(String app) {
            return Stream.of(get("services").split(":")).filter(name -> name.matches("[\\w.]+/[\\w.$]+") && appOf(name).equals(app)).toList();
        }

        /** It is a home screen because of a click on the Custom page. */
        boolean isCustom(String app) {
            return !app.isEmpty() && List.of(get("custom").split("\\s+")).contains(app);
        }

        /** The user installed another home screen on this TV. That one is theirs, so we leave it alone. */
        boolean hasOwnHome() {
            return !isCustom(homeApp()) && addedHomes().stream().anyMatch(app -> !isCustom(app));
        }

        boolean isOn() {
            return isHome() || homeless() || hasOwnHome() && onScreen();
        }

        /** The home screen of Google gets no internet, so it cannot load ads. */
        boolean blocksAds() {
            return get("blocker").equals(APP);
        }

        /** What is switched off on this TV because of us. */
        List<String> removed() {
            List<String> removed = new ArrayList<>(only(List.of(get("ours").split("\\s+")), true));
            if (blocksAds()) removed.add(APP);
            return removed;
        }

        /** The box belongs to a company that sells TV channels, and is often only rented. */
        boolean isRented() {
            return !get("provider").isEmpty();
        }

        /** What can be switched off here, or is already because of us. Needs the answers to MORE_QUESTIONS. */
        List<Extra> extras() {
            if (isRented()) return List.of();
            List<String> removed = removed();
            List<Extra> extras = new ArrayList<>();
            if (hasGoogleHome() || blocksAds()) extras.add(new Extra(APP, "Ads of Google", "The home screen loads no ads any more", true));
            for (Extra known : EXTRAS) {
                // What the user installed is theirs, and what is off without us stays off
                if (has("all", known.id) && !has("added", known.id) && homeOf(known.id).isEmpty()
                        && (!has("off", known.id) || removed.contains(known.id))) extras.add(known);
            }
            List<String> names = List.of(get("names").split("\\|"));
            List<Extra> others = new ArrayList<>();
            for (int i = 0; i + 1 < names.size(); i += 2) {
                String app = names.get(i);
                // From 10000 on it is a usual app, below that a part of Android
                boolean usual = Pattern.compile(" package:" + Pattern.quote(app) + " uid:\\d{5}").matcher(" " + get("factory")).find();
                if (usual && app.matches("[\\w.]+") && !has("off", app) && homeOf(app).isEmpty() && !get("inputs").contains(app + "/") && !NEEDED.matcher(app).find()
                        || removed.contains(app)) others.add(new Extra(app, names.get(i + 1).strip(), app, false));
            }
            // Without our app on the TV nobody tells the name, but it has to be possible to bring it back
            for (String app : removed) others.add(new Extra(app, app, "", false));
            others.sort(Comparator.comparing(extra -> extra.name.toLowerCase(Locale.ROOT)));
            for (Extra other : others) {
                if (extras.stream().noneMatch(extra -> extra.id.equals(other.id))) extras.add(other);
            }
            return extras;
        }

        boolean hasGoogleHome() {
            return LAUNCHERS.stream().anyMatch(app -> has("all", app));
        }

        /** Those of the apps that are on this TV and switched off, or not. */
        List<String> only(List<String> apps, boolean off) {
            return apps.stream().filter(app -> has("all", app) && has("off", app) == off).toList();
        }
    }

    /** "some.app/.Page" is a page of some.app. */
    private static String appOf(String page) {
        return page.replaceAll("/.*", "");
    }

    /** Android calls it a home screen, but there is nothing to see on it. */
    private static boolean isHelper(String page) {
        return page.contains("FallbackHome") || appOf(page).matches(".*(setup|provision).*");
    }

    // ---- Home screens of others. What goes wrong here is told to the user, so the texts of the exceptions are for them ----

    /** Those that were added or taken from a TV. Each has a folder with the app, its name and its picture. */
    private static final File APPS = new File(System.getProperty("user.home"), ".console-larp/apps");

    /**
     * A home screen on the Custom page.
     *
     * @param saved whether it is on this computer, so it can be put on a TV
     * @param onTv  whether the chosen TV has it
     * @param builtIn whether that TV came with it, then it cannot be deleted there
     * @param photo when its photo was taken, or 0 when there is none yet
     */
    record Own(String id, String name, boolean saved, boolean onTv, boolean builtIn, long photo) {
        static Own of(String id, boolean onTv, boolean builtIn) {
            File folder = new File(APPS, id);
            try {
                return new Own(id, Files.readString(new File(folder, "name").toPath()), true, onTv, builtIn, new File(folder, "photo.png").lastModified());
            } catch (IOException e) {
                // A TV does not tell the names of its apps, only the app itself knows it
                String name = id.equals(LAUNCHERS.get(0)) ? "Google TV Home" : id.equals(LAUNCHERS.get(1)) ? "Android TV Home" : id;
                return new Own(id, name, false, onTv, builtIn, 0);
            }
        }

        boolean canBeDeleted() {
            return onTv && !builtIn;
        }

        File file(String name) {
            return new File(new File(APPS, id), name);
        }

        /** Big apps come in several parts, all of them are needed. */
        File[] parts() {
            File[] parts = new File(APPS, id).listFiles((folder, name) -> name.endsWith(".apk"));
            return parts == null ? new File[0] : parts;
        }
    }

    /** The ones on this computer and the ones on the TV. */
    static List<Own> ownApps(Look look) {
        List<String> added = look == null ? List.of() : look.addedHomes(), builtIn = look == null ? List.of() : look.builtInHomes();
        TreeSet<String> ids = new TreeSet<>(added);
        ids.addAll(builtIn);
        String[] folders = APPS.list((all, name) -> new File(APPS, name + "/name").isFile());
        if (folders != null) ids.addAll(List.of(folders));
        return ids.stream().map(id -> Own.of(id, added.contains(id) || builtIn.contains(id), builtIn.contains(id))).toList();
    }

    /** An empty folder for an app that is not complete yet. */
    private static File newFolder() throws IOException {
        File folder = new File(APPS, "new");
        empty(folder);
        return Files.createDirectories(folder.toPath()).toFile();
    }

    /** Deletes the folder of an app. There are only files in it. */
    private static void empty(File folder) throws IOException {
        File[] files = folder.listFiles();
        if (files == null) return;
        for (File file : files) Files.delete(file.toPath());
        Files.delete(folder.toPath());
    }

    /** The name is written last, so a folder with a name is complete. */
    private static void keep(File folder, Apk apk, BufferedImage picture) throws IOException {
        ImageIO.write(picture, "png", new File(folder, "drawn.png"));
        File place = new File(APPS, apk.id), services = new File(place, "services"), copy = new File(folder, "services");
        // A newer APK from the plus knows nothing about the buttons, so it keeps what the older one had
        if (services.isFile() && !copy.isFile()) Files.copy(services.toPath(), copy.toPath());
        empty(place);
        Files.move(folder.toPath(), place.toPath());
        Files.writeString(new File(place, "name").toPath(), apk.name);
    }

    /**
     * What an APK tells about itself. Android packs that into a form of its own, and this reads just enough of it.
     *
     * @param icon the best picture that stands for it, or an empty text
     */
    record Apk(String id, String name, int version, boolean isHome, String icon) {
        private static final int LABEL = 0x01010001, ICON = 0x01010002, NAME = 0x01010003, VERSION = 0x0101021b, BANNER = 0x010103f2;
        private static final int TEXTS = 0x1, ELEMENT = 0x102, NUMBERS = 0x180, PACKAGE = 0x200, ENTRIES = 0x201;

        static Apk read(File file) throws IOException {
            try (ZipFile zip = new ZipFile(file)) {
                ByteBuffer data = unpack(zip, "AndroidManifest.xml"), table = unpack(zip, "resources.arsc");
                String[] texts = {}, names = table.capacity() == 0 ? texts : texts(table, 12);
                String id = "", name = "", banner = "", icon = "";
                int version = 0, numbers = 0, known = 0;
                boolean home = false, asks = false;
                for (int at = 8; at < data.capacity(); at = next(data, at)) {
                    int kind = data.getShort(at);
                    if (kind == TEXTS) texts = texts(data, at);
                    if (kind == NUMBERS) {
                        numbers = at + 8;
                        known = data.getInt(at + 4) / 4 - 2;
                    }
                    if (kind != ELEMENT) continue;
                    String tag = texts[data.getInt(at + 20)];
                    // Some apps only ask which home screens there are, they do that in an "intent"
                    if (tag.startsWith("intent")) asks = tag.equals("intent");
                    int first = at + 16 + data.getShort(at + 24), size = data.getShort(at + 26);
                    for (int i = 0; i < data.getShort(at + 28); i++) {
                        int word = data.getInt(first + i * size + 4), type = data.get(first + i * size + 15), value = data.getInt(first + i * size + 16);
                        int number = word < known ? data.getInt(numbers + 4 * word) : 0;
                        String text = type == 3 ? texts[value] : "";
                        if (tag.equals("manifest") && texts[word].equals("package")) id = text;
                        if (tag.equals("manifest") && number == VERSION) version = value;
                        if (tag.equals("category") && number == NAME && text.equals("android.intent.category.HOME")) home |= !asks;
                        if (!tag.equals("application")) continue;
                        if (number == LABEL) name = type == 1 ? find(table, names, value, false, 0) : text;
                        if (number == ICON && type == 1) icon = find(table, names, value, true, 0);
                        if (number == BANNER && type == 1) banner = find(table, names, value, true, 0);
                    }
                }
                // It becomes the name of a folder and a part of commands for the TV
                if (!id.matches("[A-Za-z]\\w*(\\.[A-Za-z]\\w*)+")) throw new IllegalArgumentException();
                return new Apk(id, name.isBlank() ? id : name.strip().replaceAll("\\s+", " "), version, home, banner.isEmpty() ? icon : banner);
            } catch (RuntimeException | ZipException e) {
                throw new IOException("This file is not an app for Android.");
            }
        }

        private static ByteBuffer unpack(ZipFile zip, String name) throws IOException {
            ZipEntry entry = zip.getEntry(name);
            byte[] bytes = entry == null ? new byte[0] : zip.getInputStream(entry).readAllBytes();
            return ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN);
        }

        /** Both files are a row of parts, and each part begins with its kind and its size. */
        private static int next(ByteBuffer data, int at) {
            int size = data.getInt(at + 4);
            if (size < 8) throw new IllegalArgumentException();
            return at + size;
        }

        /** The texts of a file are all in one place, everything else only has their numbers. */
        private static String[] texts(ByteBuffer data, int start) {
            int count = data.getInt(start + 8), begin = start + data.getInt(start + 20);
            if (count > data.capacity() / 4) throw new IllegalArgumentException();
            boolean narrow = (data.getInt(start + 16) & 0x100) != 0;
            String[] texts = new String[count];
            for (int i = 0; i < count; i++) {
                int at = begin + data.getInt(start + 28 + 4 * i), letters = narrow ? data.get(at) : data.getShort(at);
                if (narrow) {
                    at += letters < 0 ? 2 : 1; // How many letters, and after that how many bytes
                    int bytes = data.get(at++);
                    if (bytes < 0) bytes = (bytes & 0x7F) << 8 | data.get(at++) & 0xFF;
                    texts[i] = new String(data.array(), at, bytes, StandardCharsets.UTF_8);
                } else {
                    if (letters < 0) letters = (letters & 0x7FFF) << 16 | data.getShort(at += 2) & 0xFFFF;
                    texts[i] = new String(data.array(), at + 2, 2 * letters, StandardCharsets.UTF_16LE);
                }
            }
            return texts;
        }

        /** What stands behind a number: the text without a language, or the sharpest picture that Java can open. */
        private static String find(ByteBuffer data, String[] texts, int wanted, boolean picture, int deep) {
            String best = "";
            int most = -1;
            for (int pack = next(data, 12); deep < 9 && pack < data.capacity(); pack = next(data, pack)) {
                if (data.getShort(pack) != PACKAGE || data.getInt(pack + 8) != wanted >>> 24) continue;
                for (int at = pack + data.getShort(pack + 2); at < next(data, pack); at = next(data, at)) {
                    if (data.getShort(at) != ENTRIES || data.get(at + 8) != (byte) (wanted >> 16)) continue;
                    int entry = entry(data, at, wanted & 0xFFFF);
                    if (entry < 0 || (data.getShort(entry + 2) & 1) != 0) continue; // Not in this one, or a whole list
                    boolean small = (data.getShort(entry + 2) & 8) != 0;
                    int value = small ? entry : entry + data.getShort(entry);
                    int type = small ? data.get(entry + 3) : data.get(value + 3), number = data.getInt(value + 4);
                    String found = type == 3 ? texts[number] : type == 1 ? find(data, texts, number, picture, deep + 1) : "";
                    if (found.isEmpty() || picture && ending(found).isEmpty()) continue;
                    int dense = data.getShort(at + 34) & 0xFFFF, language = data.getShort(at + 28);
                    int good = picture ? dense > 1000 ? 1 : dense : language == 0 ? 1 : 0;
                    if (good <= most) continue;
                    most = good;
                    best = found;
                }
            }
            return best;
        }

        /** Where an entry begins, there are three ways to write that down. */
        private static int entry(ByteBuffer data, int at, int wanted) {
            int count = data.getInt(at + 12), list = at + data.getShort(at + 2), offset = -1;
            switch (data.get(at + 9) & 3) {
                case 0 -> offset = wanted < count ? data.getInt(list + 4 * wanted) : -1;
                case 2 -> offset = wanted < count && data.getShort(list + 2 * wanted) != -1 ? 4 * (data.getShort(list + 2 * wanted) & 0xFFFF) : -1;
                default -> {
                    for (int i = 0; i < count; i++) {
                        if ((data.getShort(list + 4 * i) & 0xFFFF) == wanted) offset = 4 * (data.getShort(list + 4 * i + 2) & 0xFFFF);
                    }
                }
            }
            return offset < 0 ? -1 : at + data.getInt(at + 16) + offset;
        }

        /**
         * The biggest wide picture in it. In a home screen that mostly is its wallpaper.
         * shortcut: Java cannot open webp, so an app with only those gets a plain colour until there is a photo
         */
        static BufferedImage wallpaper(File file) throws IOException {
            try (ZipFile zip = new ZipFile(file)) {
                List<? extends ZipEntry> pictures = zip.stream()
                        .filter(entry -> entry.getName().matches("(?i).*(?<!\\.9)\\.(png|jpe?g)") && entry.getSize() > 30_000 && entry.getSize() < 30_000_000)
                        .sorted(Comparator.comparingLong(ZipEntry::getSize).reversed()).limit(12).toList();
                for (ZipEntry entry : pictures) {
                    BufferedImage picture = open(zip, entry);
                    if (picture == null || picture.getWidth() < 640) continue;
                    double shape = (double) picture.getWidth() / picture.getHeight();
                    if (shape > 1.3 && shape < 2.4) return picture;
                }
                return null;
            }
        }

        static BufferedImage open(ZipFile zip, ZipEntry entry) {
            try (InputStream from = zip.getInputStream(entry)) {
                return ImageIO.read(from);
            } catch (IOException | RuntimeException e) {
                return null;
            }
        }

        BufferedImage icon(File file) throws IOException {
            try (ZipFile zip = new ZipFile(file)) {
                ZipEntry entry = zip.getEntry(icon);
                return entry == null ? null : open(zip, entry);
            }
        }
    }

    // ---- Finding a wallpaper, the texts of the exceptions are for the user here too ----

    /** What a TV can show, and what a website calls it. */
    private static final Map<String, String> KINDS = Map.of("image/jpeg", "jpg", "image/png", "png", "image/gif", "gif");
    private static final long MOST_BYTES = 100L << 20;
    private static final String NOT_OPENED = "This picture cannot be opened, it is broken or too big.";
    /** The processor of a TV has to unpack every picture of a GIF. With these a weak one still has enough time for the menu. */
    private static final int GIF_DOTS = 960 * 540, GIF_DELAY = 7;
    private static final String GIF = "javax_imageio_gif_image_1.0", GIF_FILE = "javax_imageio_gif_stream_1.0";

    /** @return the ending of a picture that a TV can show, or an empty text */
    static String ending(String name) {
        String ending = name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT).replace("jpeg", "jpg");
        return KINDS.containsValue(ending) ? ending : "";
    }

    /** @param wish a link to the Steam Workshop, the address of a picture, or a file on this computer */
    private static File find(String wish) throws IOException {
        Matcher workshop = Pattern.compile("steamcommunity\\.com/.*[?&]id=(\\d+)").matcher(wish);
        if (workshop.find()) return pictureOf(fromSteam(steamFolders(), workshop.group(1)));
        File file = wish.matches("(?i)https?://.*") ? download(wish) : new File(wish.replace("\"", "")); // Windows copies a path with these around it
        if (!file.isFile()) throw new IOException("This is not a link, and there is no such file.");
        if (ending(file.getName()).isEmpty()) throw new IOException("Only pictures (jpg, png) and GIFs work. A film is too much for many TVs.");
        return ending(file.getName()).equals("gif") ? small(file) : file;
    }

    /** @return the same GIF when it is easy enough for a TV, or else a smaller and calmer one */
    static File small(File gif) throws IOException {
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        // The one from before may still be in use, so it stays until the new one is whole
        File file = new File(System.getProperty("java.io.tmpdir"), "console-larp-small.gif"), unfinished = new File(file + ".part");
        try (ImageInputStream from = ImageIO.createImageInputStream(gif)) {
            reader.setInput(from);
            IIOMetadataNode screen = (IIOMetadataNode) reader.getStreamMetadata().getAsTree(GIF_FILE);
            int wide = number(screen, "LogicalScreenDescriptor", "logicalScreenWidth"), high = number(screen, "LogicalScreenDescriptor", "logicalScreenHeight");
            int count = reader.getNumImages(true), time = 0;
            if (gif.equals(file)) return gif; // We made it the last time
            for (int i = 0; i < count; i++) time += delay((IIOMetadataNode) reader.getImageMetadata(i).getAsTree(GIF));
            double dots = (double) wide * high;
            if (dots <= GIF_DOTS && dots * count / time <= (double) GIF_DOTS / GIF_DELAY) return gif;

            double size = Math.min(1, Math.sqrt(GIF_DOTS / dots));
            BufferedImage all = new BufferedImage(wide, high, BufferedImage.TYPE_INT_ARGB);
            Graphics2D canvas = all.createGraphics();
            canvas.setBackground(new Color(0, true));
            Files.deleteIfExists(unfinished.toPath());
            try (ImageOutputStream to = ImageIO.createImageOutputStream(unfinished)) {
                writer.setOutput(to);
                writer.prepareWriteSequence(null);
                for (int i = 0, waited = 0; i < count; i++) {
                    // Every picture is only what changed, and says what happens to that part afterwards
                    IIOMetadataNode about = (IIOMetadataNode) reader.getImageMetadata(i).getAsTree(GIF);
                    int x = number(about, "ImageDescriptor", "imageLeftPosition"), y = number(about, "ImageDescriptor", "imageTopPosition");
                    String then = word(about, "GraphicControlExtension", "disposalMethod");
                    BufferedImage part = reader.read(i), before = null;
                    if (then.equals("restoreToPrevious")) {
                        before = new BufferedImage(part.getWidth(), part.getHeight(), BufferedImage.TYPE_INT_ARGB);
                        before.createGraphics().drawImage(all, -x, -y, null);
                    }
                    canvas.drawImage(part, x, y, null);
                    waited += delay(about);
                    if (waited >= GIF_DELAY || i == count - 1) {
                        write(writer, all, (int) Math.max(1, wide * size), (int) Math.max(1, high * size), waited);
                        waited = 0;
                    }
                    if (before != null || then.equals("restoreToBackgroundColor")) canvas.clearRect(x, y, part.getWidth(), part.getHeight());
                    if (before != null) canvas.drawImage(before, x, y, null);
                }
                writer.endWriteSequence();
            }
            Files.move(unfinished.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
            return file;
        } catch (RuntimeException | IIOException | OutOfMemoryError e) { // The reader of Java is not careful with these
            throw new IOException("This GIF is broken or too big, it cannot be opened.");
        } finally {
            reader.dispose();
            writer.dispose();
        }
    }

    private static void write(ImageWriter writer, BufferedImage picture, int wide, int high, int delay) throws IOException {
        BufferedImage small = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = smooth(small.createGraphics());
        canvas.drawImage(picture, 0, 0, wide, high, null);
        canvas.dispose();
        IIOMetadata about = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(small), null);
        IIOMetadataNode tree = (IIOMetadataNode) about.getAsTree(GIF);
        ((IIOMetadataNode) tree.getElementsByTagName("GraphicControlExtension").item(0)).setAttribute("delayTime", String.valueOf(delay));
        about.setFromTree(GIF, tree);
        writer.writeToSequence(new IIOImage(small, null, about), null);
    }

    /** How long a picture of a GIF is seen, in hundredths of a second. Everybody takes 10 when it says 0 or 1. */
    private static int delay(IIOMetadataNode about) {
        int delay = number(about, "GraphicControlExtension", "delayTime");
        return delay < 2 ? 10 : delay;
    }

    private static int number(IIOMetadataNode about, String part, String name) {
        String word = word(about, part, name);
        return word.isEmpty() ? 0 : Integer.parseInt(word);
    }

    private static String word(IIOMetadataNode about, String part, String name) {
        IIOMetadataNode found = (IIOMetadataNode) about.getElementsByTagName(part).item(0);
        return found == null ? "" : found.getAttribute(name);
    }

    /** The film of a wallpaper that Steam already downloaded, a picture is made of it. Nobody has to log in here for that. */
    static File fromSteam(List<File> steams, String id) throws IOException {
        for (File steam : steams) {
            File folder = new File(steam, "steamapps/workshop/content/431960/" + id), about = new File(folder, "project.json");
            if (!about.isFile()) continue;
            Matcher kind = Pattern.compile("\"type\"\\s*:\\s*\"(scene|web|application)\"", Pattern.CASE_INSENSITIVE)
                    .matcher(new String(Files.readAllBytes(about.toPath()), StandardCharsets.UTF_8));
            if (kind.find()) {
                throw new IOException("This one is of the type \"" + kind.group(1).toLowerCase(Locale.ROOT)
                        + "\", only Wallpaper Engine itself can show it. Choose one of the type \"Video\".");
            }
            File[] films = folder.listFiles(file -> file.getName().matches("(?i).*\\.(mp4|m4v|webm|mkv)"));
            if (films == null || films.length == 0) throw new IOException("There is no film in this wallpaper.");
            return Collections.max(List.of(films), Comparator.comparingLong(File::length));
        }
        throw new IOException("This wallpaper is not on this computer. Subscribe to it in Steam, wait for the download, and try again.");
    }

    /** All folders in which Steam keeps games and wallpapers. */
    private static List<File> steamFolders() {
        String home = System.getProperty("user.home");
        List<String> places = new ArrayList<>(List.of("C:/Program Files (x86)/Steam", home + "/.local/share/Steam"));
        if (WINDOWS) {
            Matcher place = Pattern.compile("REG_SZ\\s+(.+)").matcher(run(5, "reg", "query", "HKCU\\Software\\Valve\\Steam", "/v", "SteamPath"));
            if (place.find()) places.add(place.group(1).strip());
        }
        List<File> folders = new ArrayList<>();
        for (String place : places) {
            folders.add(new File(place));
            try {
                Matcher path = Pattern.compile("\"path\"\\s+\"([^\"]+)\"").matcher(Files.readString(Path.of(place, "steamapps", "libraryfolders.vdf")));
                while (path.find()) folders.add(new File(path.group(1).replace("\\\\", "\\")));
            } catch (IOException e) {
                // Steam is not there
            }
        }
        return folders;
    }

    static File download(String link) throws IOException {
        try {
            HttpClient client = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build();
            HttpResponse<InputStream> answer = client.send(HttpRequest.newBuilder(URI.create(link)).timeout(Duration.ofSeconds(30)).build(),
                    HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream from = answer.body()) {
                if (answer.statusCode() != 200) throw new IOException("This link does not work, the website answers " + answer.statusCode() + ".");
                String kind = answer.headers().firstValue("content-type").orElse("").replaceAll(";.*", "").strip().toLowerCase(Locale.ROOT);
                String ending = kind.startsWith("text/") ? "" : KINDS.getOrDefault(kind, ending(answer.uri().getPath()));
                if (ending.isEmpty()) {
                    throw new IOException("This link is not a picture. It has to be the address of the picture itself, often it ends with .jpg, .png or .gif.");
                }
                // The 30 seconds are only for the beginning of the answer. A website that stops later would keep us here for ever
                CompletableFuture.delayedExecutor(5, TimeUnit.MINUTES).execute(() -> {
                    try {
                        from.close();
                    } catch (IOException e) {
                        // It was closed long ago
                    }
                });
                // The one from before may still be in use, so it stays until the new one is whole
                File file = new File(System.getProperty("java.io.tmpdir"), "console-larp-wallpaper." + ending), part = new File(file + ".part");
                long all = 0;
                try (OutputStream to = new FileOutputStream(part)) {
                    byte[] some = new byte[1 << 16];
                    for (int count; all <= MOST_BYTES && (count = from.read(some)) > 0; all += count) to.write(some, 0, count);
                } catch (IOException e) {
                    throw new IOException("The download broke off. Try it again.");
                }
                if (all > MOST_BYTES) throw new IOException("This picture is too big, 100 MB is the most.");
                Files.move(part.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
                return file;
            }
        } catch (IllegalArgumentException e) {
            throw new IOException("This link is not written correctly.");
        } catch (ConnectException | HttpTimeoutException e) {
            throw new IOException("The website does not answer. Is the link right, and is this computer online?");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("The download was stopped.");
        }
    }

    /** One picture out of a film, made with what the system already has. The film itself was too much for a TV. */
    private static File pictureOf(File film) throws IOException {
        Path folder = Files.createTempDirectory("console-larp");
        String system = System.getProperty("os.name"), from = film.getAbsolutePath(), to = folder.resolve("frame.png").toString();
        if (WINDOWS) run(20, "powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", new File(HERE, "frame.ps1").getPath(), from, to);
        else if (system.startsWith("Mac")) run(20, "qlmanage", "-t", "-s", "1920", "-o", folder.toString(), from);
        else run(20, "ffmpeg", "-nostdin", "-i", from, "-frames:v", "1", "-vf", "scale=1920:-2", to);
        File picture = new File(System.getProperty("java.io.tmpdir"), "console-larp-wallpaper.png");
        boolean found = false;
        for (File each : folder.toFile().listFiles()) {
            Files.move(each.toPath(), picture.toPath(), StandardCopyOption.REPLACE_EXISTING);
            found = true;
        }
        folder.toFile().delete();
        if (!found) throw new IOException("This computer cannot take a picture out of this film.");
        return picture;
    }

    /** Where a wallpaper lies: left, top, width and height. The same as in Motion of the app, there is more about it. */
    static float[] cover(float pictureWide, float pictureHigh, float wide, float high, int height) {
        float move = height / 100f;
        float size = Math.max(wide / pictureWide, high / pictureHigh) * (1 + 0.4f * Math.abs(move));
        float w = pictureWide * size, h = pictureHigh * size;
        return new float[]{(wide - w) / 2, (high - h) * (1 - move) / 2, w, h};
    }

    // ---- The window ----

    /** Shows the content, the wallpaper or the help. */
    final JPanel pages = new JPanel(new CardLayout());
    final JPanel content = new JPanel(new BorderLayout(28, 0));
    private final Font normal = font("selawik.ttf"), thin = font("selawik-light.ttf");
    /** The TVs. When there is not enough room their names get shorter, or else the last one would be gone. */
    private final JPanel tvRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)) {
        @Override
        public void doLayout() {
            super.doLayout();
            int gaps = 10 * (getComponentCount() + 1), wanted = getPreferredSize().width - getInsets().left - gaps, room = getWidth() - getInsets().left - gaps;
            if (wanted <= room) return;
            int x = getInsets().left + 10;
            for (Component tv : getComponents()) {
                tv.setBounds(x, 0, tv.getPreferredSize().width * room / wanted, tv.getPreferredSize().height);
                x += tv.getWidth() + 10;
            }
        }
    };
    private final JTextField address = new Field("Address of a TV", 11);
    /** One page for each category, only the chosen one is seen. */
    private final JPanel shelf = clear(new JPanel(new CardLayout()));
    private final List<Tab> tabs = new ArrayList<>();
    private OwnPage own;
    /** Whether the TV has our app and is ready. */
    private boolean usable;
    /** The key of the version that the TV showed the last time, or its home screen from the Custom page. */
    private String shownBefore = "";
    private final Switch power = new Switch("Console Larp"), clean = new Switch("Debloat");
    /** The line at the bottom, in a small window it takes two rows. */
    private final JLabel message = new JLabel(" ") {
        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            canvas.setFont(getFont());
            canvas.setColor(getForeground());
            List<String> lines = split(getText(), canvas.getFontMetrics(), getWidth());
            // There is only room for two
            for (float size = 15; lines.size() > 2 && size > 11; size--) {
                canvas.setFont(getFont().deriveFont(size));
                lines = split(getText(), canvas.getFontMetrics(), getWidth());
            }
            for (int i = 0; i < lines.size(); i++) canvas.drawString(lines.get(i), 0, getHeight() / 2 + 5 + 21 * i - 21 * (lines.size() - 1) / 2);
            canvas.dispose();
        }
    };
    /** Beside the address. Green when there is something to do, otherwise grey. */
    private final Flat install = new Flat("Update"), uninstall = new Flat("Uninstall");
    /** Whether the TV that is used has no app that listens to us, or only an older one. */
    private boolean missing, behind;
    /** The version that is newer than this program, or an empty text. */
    private volatile String newProgram = "";
    /** The number of the app in that version. */
    private volatile int newestApp;
    /** The TV that is used, as the window shows it. */
    private Tv shownTv;
    private final Wallpaper wallpaper;
    private final ProfilePage profile;
    private final DebloatPage debloat;

    ConsoleLarp() {
        Flat help = new Flat("Help"), connect = new Flat("Connect"), behind = new Flat("Wallpaper"), ai = new Flat("AI");
        // With the picture of the user on it, so that everybody sees what it is
        Flat who = new Flat("Profile") {
            @Override
            protected void paintComponent(Graphics g) {
                super.paintComponent(g);
                Graphics2D canvas = smooth(g);
                profile.drawFace(canvas, profile.face, 12, (getHeight() - 26) / 2, 26);
                canvas.dispose();
            }
        };
        who.setBorder(BorderFactory.createEmptyBorder(11, 46, 11, 18));
        AiPage aiPage = new AiPage();
        ai.setToolTipText("Let Claude or ChatGPT draw wallpapers and change the app");
        ai.addActionListener(e -> aiPage.open());
        wallpaper = new Wallpaper();
        profile = new ProfilePage();
        debloat = new DebloatPage();
        behind.setToolTipText("Your own picture or GIF behind the menu");
        behind.addActionListener(e -> wallpaper.open());
        who.setToolTipText("The name and the picture that the menus on the TV show for you");
        who.addActionListener(e -> profile.open());
        help.setToolTipText("How to connect a TV");
        help.addActionListener(e -> turnTo("help"));
        connect.addActionListener(e -> connect(address.getText()));
        address.addActionListener(e -> connect(address.getText()));
        JPanel other = clear(new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)));
        other.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -10));
        other.add(address);
        other.add(connect);
        install.green = true;
        install.setForeground(BACK);
        UpdatePage update = new UpdatePage();
        install.addActionListener(e -> {
            if (missing) click(() -> install(BUILT));
            else update.open();
        });
        other.add(install);
        UninstallPage goodbye = new UninstallPage();
        uninstall.addActionListener(e -> goodbye.open(shownTv));
        other.add(uninstall);

        clear(tvRow).setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
        JPanel tvs = clear(new JPanel(new BorderLayout()));
        tvs.setBorder(BorderFactory.createEmptyBorder(0, Tile.EDGE, 0, Tile.EDGE));
        tvs.add(tvRow, BorderLayout.CENTER);
        tvs.add(other, BorderLayout.EAST);

        JPanel categories = clear(new JPanel(new GridLayout(0, 1, 0, 2)));
        for (Category category : CATEGORIES) tabs.add(new Tab(category.name, new Page(category.versions)));
        own = new OwnPage();
        tabs.add(new Tab("Custom", own));
        for (Tab tab : tabs) {
            tab.addActionListener(e -> open(tab));
            categories.add(tab);
            shelf.add(tab.page, tab.getText());
        }
        open(tabs.get(0));

        power.addActionListener(e -> {
            power.on = !power.on;
            click(power.on ? this::turnOn : () -> turnOff(""));
        });
        clean.opens = true;
        clean.addActionListener(e -> debloat.open());
        JPanel switches = clear(new JPanel(new GridLayout(0, 1, 0, 10)));
        switches.add(power);
        switches.add(clean);

        JPanel top = clear(new JPanel(new BorderLayout(0, 20)));
        top.add(label("Console Larp", thin.deriveFont(36f), TEXT), BorderLayout.NORTH);
        top.add(categories, BorderLayout.CENTER);
        JPanel side = clear(new JPanel(new BorderLayout()));
        side.add(top, BorderLayout.NORTH);
        side.add(switches, BorderLayout.SOUTH);

        message.setFont(normal.deriveFont(16f));
        message.setForeground(GREY);
        JPanel buttons = clear(new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)));
        buttons.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -10));
        buttons.add(behind);
        buttons.add(who);
        buttons.add(ai);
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
        pages.add(wallpaper, "wallpaper");
        pages.add(profile, "profile");
        pages.add(debloat, "debloat");
        pages.add(goodbye, "uninstall");
        pages.add(update, "update");
        pages.add(aiPage, "ai");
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

    /** @param onTv the key of the version that the TV shows, the id of a home screen from the Custom page, or an empty text */
    private void mark(String onTv) {
        for (Tab tab : tabs) {
            tab.show(usable, onTv);
            // Only when it is a new one, or else nobody could look at the other categories. The normal Android TV is nothing new
            if (tab.onTv && !onTv.equals(shownBefore) && !own.isBuiltIn(onTv)) open(tab);
        }
        if (!onTv.equals(shownBefore)) pages.repaint(); // The AI page has a picture of the TV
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
        boolean ready = look != null, on = ready && look.isOn();
        usable = ready && look.installed() && !tooOld;
        String home = ready ? look.homeApp() : "";
        own.fill(ownApps(look), ready);
        mark(on ? usable ? look.style() : "" : home);
        boolean ownHome = ready && look.hasOwnHome();
        on |= ready && look.isCustom(home);
        power.set(usable || on, on, on ? "Off: the normal Android TV comes back."
                : ownHome ? "On: Console Larp opens, your home screen stays." : "On: Console Larp becomes the home screen.");
        int off = ready ? look.removed().size() : 0;
        clean.set(ready, off > 0, off == 0 ? "Switch off ads and apps that nobody needs." : off == 1 ? "1 thing is off. Click to change it." : off + " things are off. Click to change it.");
        missing = ready && !usable;
        behind = usable && look.isBehind(Math.max(newest, newestApp));
        install.setText(missing ? "Install" : "Update");
        install.setEnabled(missing || behind || !newProgram.isEmpty());
        install.setToolTipText(missing ? "Puts Console Larp on this TV" : install.isEnabled() ? "There is a newer Console Larp, first it asks what to update" : "Nothing newer is known");
        uninstall.setEnabled(ready && look.installed());
        uninstall.setToolTipText(uninstall.isEnabled() ? "Deletes Console Larp from this TV, first it asks" : null);
        shownTv = tvs.stream().filter(tv -> tv.address.equals(chosen)).findFirst().orElse(null);
        message.setText(text);
        wallpaper.show(usable, ready && look.hasWallpaper(), text, text.equals(notice));
        profile.show(usable, text, text.equals(notice));
        debloat.show(ready, text, text.equals(notice));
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
        // Not the file itself, because Java would keep it open, and then Windows lets no update replace it
        try (InputStream file = Files.newInputStream(HERE.toPath().resolve("../app/src/main/assets/" + name))) {
            Font font = Font.createFont(Font.TRUETYPE_FONT, file);
            GraphicsEnvironment.getLocalGraphicsEnvironment().registerFont(font); // Texts with more than one line look it up by its name
            return font;
        } catch (IOException | FontFormatException e) {
            return new Font(Font.SANS_SERIF, Font.PLAIN, 1);
        }
    }

    private static BufferedImage picture(String file) {
        try {
            return ImageIO.read(new File(HERE, file));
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
        /** Something new waits here. Without that it is disabled, and grey like the others. */
        boolean green;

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
            canvas.setColor(green && isEnabled() ? isLit() ? GREEN.brighter() : GREEN : isLit() ? LIGHT_BOX : BOX);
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
            // Six of these have to fit above the switches in the smallest window
            setBorder(BorderFactory.createEmptyBorder(5, 16, 5, 60));
        }

        void show(boolean usable, String key) {
            onTv = page.show(usable, key);
            getAccessibleContext().setAccessibleDescription(page.count() + " menus" + (onTv ? ", on the TV" : ""));
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            canvas.setColor(chosen ? LIGHT_BOX : isLit() ? BOX : BACK);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            canvas.setFont(normal.deriveFont(15f));
            canvas.setColor(GREY);
            String count = String.valueOf(page.count());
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
    private class Page extends JPanel {
        private static final int GAP = 14;
        private final List<Tile> tiles = new ArrayList<>();
        /** Room under the pictures, and how wide one may get when there are only a few. */
        int below, mostWide = 640;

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

        int count() {
            return tiles.size();
        }

        boolean show(boolean usable, String onTv) {
            boolean here = false;
            for (Tile tile : tiles) here |= tile.show(usable, onTv);
            return here;
        }

        /** As many side by side as it takes to make the pictures as big as possible. */
        @Override
        public void doLayout() {
            int count = getComponentCount(), best = 1, wide = 0;
            for (int across = 1; across <= count; across++) {
                int down = (count + across - 1) / across;
                int fits = Math.min((getWidth() + GAP) / across - GAP, ((getHeight() + GAP) / down - GAP - below) * 16 / 9);
                fits = Math.min(fits, mostWide);
                if (fits < wide) continue;
                wide = fits;
                best = across;
            }
            int high = wide * 9 / 16 + below;
            for (int i = 0; i < count; i++) getComponent(i).setBounds(i % best * (wide + GAP), i / best * (high + GAP), wide, high);
        }
    }

    /** The home screens of others, and a plus to add one. */
    private final class OwnPage extends Page {
        private final OwnTile plus = new OwnTile(null);
        private List<Own> apps;
        private boolean ready;

        OwnPage() {
            super(List.of());
            below = OwnTile.WORDS_HIGH;
            mostWide = 320;
        }

        boolean isBuiltIn(String id) {
            return apps != null && apps.stream().anyMatch(app -> app.builtIn && app.id.equals(id));
        }

        /** New buttons only when something changed, otherwise a click could get lost. */
        void fill(List<Own> apps, boolean ready) {
            this.ready = ready;
            if (apps.equals(this.apps)) return;
            this.apps = apps;
            removeAll();
            for (Own app : apps) add(new OwnTile(app));
            add(plus);
            revalidate();
        }

        @Override
        int count() {
            return getComponentCount() - 1;
        }

        /** These need only a TV, not our app on it. */
        @Override
        boolean show(boolean usable, String onTv) {
            boolean here = false;
            for (Component tile : getComponents()) here |= ((OwnTile) tile).show(ready, onTv);
            return here;
        }
    }

    /** A home screen of somebody else with what can be done with it, or the plus. */
    private final class OwnTile extends JPanel {
        /** Room under the picture for the name and the buttons. */
        private static final int WORDS_HIGH = 50, GAP = 8;
        /** Null for the plus. */
        private final Own app;
        private final Face face = new Face();
        /** The bin only opens the question, and is the way back while it is open. */
        private final Pill get = new Pill(ARROW), bin = new Pill(BIN);
        /** The question, on top of the picture: one button for each place where the app is. */
        private final Place fromTv, fromPc;
        private long asked;

        OwnTile(Own app) {
            super(null);
            clear(this);
            this.app = app;
            fromTv = new Place(SCREEN, "Delete from the TV", app != null && app.saved ? "The copy on this PC stays" : "There is no other copy");
            fromPc = new Place(LAPTOP, "Delete from this PC", app != null && app.onTv ? "It stays on the TV" : "There is no other copy");
            // The first ones are on top, and the picture reaches below the buttons
            for (Flat button : new Flat[]{fromTv, fromPc, get, bin, face}) add(button);
            ask(false);
            if (app == null) {
                face.setText("Add an APK");
                face.note = "A home screen app";
                face.picture = new Fitted(sign(PLUS));
                face.addActionListener(e -> addOwn());
                return;
            }
            face.setText(app.name);
            face.note = app.builtIn ? "Came with the TV" : !app.saved ? "Only on the TV" : app.onTv ? "On the TV and PC" : "Only on this PC";
            if (app.saved && app.photo == 0) face.setToolTipText("Only a preview. A photo of the TV replaces it after a click.");
            BufferedImage picture = app.saved ? open(app.file(app.photo > 0 ? "photo.png" : "drawn.png")) : null;
            face.picture = new Fitted(picture == null ? sign(HOUSE) : picture);
            face.addActionListener(e -> {
                if (face.dark) ask(false);
                else choose(app);
            });
            get.means("Get app", "Get app: copies it to this computer, so it can always come back");
            get.addActionListener(e -> click(() -> get(app)));
            bin.addActionListener(e -> {
                if (face.dark && System.currentTimeMillis() - asked < 700) return; // A double click opens it too
                boolean open = !face.dark;
                // Only one question at a time
                for (Component other : getParent().getComponents()) if (other instanceof OwnTile tile) tile.ask(false);
                ask(open);
            });
            fromTv.addActionListener(e -> delete(() -> deleteFromTv(app)));
            fromPc.addActionListener(e -> delete(() -> forget(app)));
        }

        /** Opens or closes the question where the app has to be deleted. */
        private void ask(boolean open) {
            face.dark = open;
            asked = System.currentTimeMillis();
            fromTv.setVisible(open && app.canBeDeleted());
            fromPc.setVisible(open && app.saved);
            get.setVisible(app != null && !app.saved && !open);
            bin.setVisible(app != null && (app.saved || app.canBeDeleted()));
            bin.icon = open ? null : BIN;
            bin.write(open ? "Cancel" : "");
            bin.means(open ? "Cancel" : "Delete", open ? null : "Delete it, first it asks from where");
            revalidate();
            repaint();
        }

        private void delete(Runnable job) {
            ask(false);
            click(job);
        }

        boolean show(boolean ready, String onTv) {
            if (app == null) return false;
            face.chosen = app.id.equals(onTv);
            face.setEnabled(ready);
            get.setEnabled(ready);
            fromTv.setEnabled(ready);
            return face.chosen;
        }

        @Override
        public void doLayout() {
            int right = getWidth() - Tile.EDGE;
            // The name needs room too, so a small one has only the arrow
            get.write(getWidth() > 290 ? "Get app" : "");
            for (Pill button : new Pill[]{bin, get}) {
                if (!button.isVisible()) continue;
                int wide = button.getPreferredSize().width;
                button.setBounds(right - wide, getWidth() * 9 / 16 + 9, wide, Pill.HIGH);
                right -= wide + GAP;
            }
            face.end = right;
            face.setBounds(0, 0, getWidth(), getWidth() * 9 / 16 + WORDS_HIGH);
            // The question is in the middle of the picture
            int count = (fromTv.isVisible() ? 1 : 0) + (fromPc.isVisible() ? 1 : 0), high = (getWidth() - 2 * Tile.EDGE) * 9 / 16;
            int one = Math.min(54, (high - 3 * GAP) / 2), wide = Math.min(250, getWidth() - 2 * Tile.EDGE - 2 * GAP);
            int top = Tile.EDGE + (high - count * one - (count - 1) * GAP) / 2;
            for (Place button : new Place[]{fromTv, fromPc}) {
                if (!button.isVisible()) continue;
                button.setBounds((getWidth() - wide) / 2, top, wide, one);
                top += one + GAP;
            }
        }
    }

    /** One answer to the question where an app has to be deleted or updated, and what happens then. */
    private final class Place extends Flat {
        private final double[][] icon;
        private String more;
        Color colour = RED;

        Place(double[][] icon, String text, String more) {
            super(text);
            this.icon = icon;
            say(more);
        }

        void say(String more) {
            this.more = more;
            getAccessibleContext().setAccessibleDescription(more);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            if (!isEnabled()) canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            // All of it gets the colour under the mouse, before that only the icon
            canvas.setColor(isLit() ? colour : LIGHT_BOX);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            canvas.setColor(colour);
            canvas.fill(round(8, getHeight() / 2.0 - 16, 32, 32, 10));
            canvas.setColor(TEXT);
            canvas.setFont(normal.deriveFont(15f));
            canvas.drawString(getText(), 50, getHeight() / 2f - 2);
            canvas.setFont(normal.deriveFont(12.5f));
            canvas.drawString(more, 50, getHeight() / 2f + 15);
            canvas.translate(16, getHeight() / 2.0 - 8);
            drawIcon(canvas, icon);
            canvas.dispose();
        }
    }

    /** A small round button with an icon, or with words, or with both when there is room. */
    private final class Pill extends Flat {
        private static final int HIGH = 34, ICON = 16;
        /** Null for only words. */
        private double[][] icon;

        Pill(double[][] icon) {
            super("");
            this.icon = icon;
            setFont(normal.deriveFont(15f));
            write("");
        }

        void write(String words) {
            setText(words);
            setBorder(words.isEmpty() ? BorderFactory.createEmptyBorder(0, HIGH / 2, 0, HIGH / 2) : BorderFactory.createEmptyBorder(0, icon == null ? 15 : 37, 3, 15));
            repaint();
        }

        /** For the ones who cannot see the icon, and for a mouse that waits on it. */
        void means(String name, String more) {
            getAccessibleContext().setAccessibleName(name);
            setToolTipText(more);
        }

        @Override
        public Dimension getPreferredSize() {
            return new Dimension(super.getPreferredSize().width, HIGH);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            if (!isEnabled()) canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            canvas.setColor(isLit() ? LIGHT_BOX : BOX);
            canvas.fill(round(0, 0, getWidth(), HIGH, HIGH));
            canvas.setColor(TEXT);
            canvas.translate(getText().isEmpty() ? (getWidth() - ICON) / 2.0 : 14, (HIGH - ICON) / 2.0);
            if (icon != null) drawIcon(canvas, icon);
            canvas.dispose();
            getUI().paint(g, this);
        }
    }

    static BufferedImage open(File picture) {
        try {
            return ImageIO.read(picture);
        } catch (IOException | OutOfMemoryError e) {
            return null; // Deleted by hand, half written, or a photo with 200 megapixels
        }
    }

    /** The icons of the Custom page, 16 x 16. Every row is one line from point to point. */
    private static final double[][] PLUS = {{8, 0, 8, 16}, {0, 8, 16, 8}},
            HOUSE = {{0, 8, 8, 0.8, 16, 8}, {2.5, 6, 2.5, 15.2, 13.5, 15.2, 13.5, 6}, {6.2, 15.2, 6.2, 10, 9.8, 10, 9.8, 15.2}},
            SCREEN = {{0.8, 2.2, 15.2, 2.2, 15.2, 11.2, 0.8, 11.2, 0.8, 2.2}, {5, 14, 11, 14}},
            LAPTOP = {{2.6, 10.4, 2.6, 2.8, 13.4, 2.8, 13.4, 10.4, 2.6, 10.4}, {0.6, 13.4, 15.4, 13.4}},
            ARROW = {{8, 1.5, 8, 10}, {4.5, 6.7, 8, 10.2, 11.5, 6.7}, {2, 10.5, 2, 14.5, 14, 14.5, 14, 10.5}},
            BIN = {{1.5, 4, 14.5, 4}, {5.5, 4, 5.5, 1.5, 10.5, 1.5, 10.5, 4}, {3, 4, 3.7, 14.5, 12.3, 14.5, 13, 4}, {6.5, 7.2, 6.5, 11.3}, {9.5, 7.2, 9.5, 11.3}};

    private static void drawIcon(Graphics2D canvas, double[][] icon) {
        canvas.setStroke(new BasicStroke(icon == PLUS || icon == HOUSE ? 1.2f : 1.6f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
        for (double[] line : icon) {
            Path2D path = new Path2D.Double();
            path.moveTo(line[0], line[1]);
            for (int i = 2; i < line.length; i += 2) path.lineTo(line[i], line[i + 1]);
            canvas.draw(path);
        }
    }

    /** What stands in the place of a photo: an icon in the middle. */
    private static BufferedImage sign(double[][] icon) {
        BufferedImage picture = new BufferedImage(960, 540, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = smooth(picture.createGraphics());
        canvas.setColor(BOX);
        canvas.fillRect(0, 0, 960, 540);
        canvas.setColor(GREY);
        canvas.translate(400, 190);
        canvas.scale(10, 10);
        drawIcon(canvas, icon);
        canvas.dispose();
        return picture;
    }

    /** How an app will look, about: its wallpaper with its icon. Without these only its name, until there is a photo. */
    private BufferedImage drawn(BufferedImage wallpaper, BufferedImage icon, String name) {
        BufferedImage picture = new BufferedImage(960, 540, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = smooth(picture.createGraphics());
        canvas.setColor(LIGHT_BOX);
        canvas.fillRect(0, 0, 960, 540);
        if (wallpaper != null) {
            float[] place = cover(wallpaper.getWidth(), wallpaper.getHeight(), 960, 540, 0);
            canvas.drawImage(wallpaper, (int) place[0], (int) place[1], (int) Math.ceil(place[2]), (int) Math.ceil(place[3]), null);
        }
        if (icon != null) {
            double size = Math.min(320.0 / icon.getWidth(), 180.0 / icon.getHeight());
            int wide = (int) (icon.getWidth() * size), high = (int) (icon.getHeight() * size);
            canvas.drawImage(icon, (960 - wide) / 2, (540 - high) / 2, wide, high, null);
        } else if (wallpaper == null) {
            canvas.setColor(TEXT);
            canvas.setFont(thin.deriveFont(72f));
            float wide = canvas.getFontMetrics().stringWidth(name);
            if (wide > 860) canvas.setFont(thin.deriveFont(72 * 860 / wide));
            canvas.drawString(name, (960 - canvas.getFontMetrics().stringWidth(name)) / 2f, 292);
        }
        canvas.dispose();
        return picture;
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
            face.note = version.note;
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
        /** Null on the Custom page. */
        private Version version;
        /** Where the buttons of the Custom page begin. */
        private int end;
        /** While a question lies over the picture. */
        private boolean dark;
        private String note = "";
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
            if (dark) {
                canvas.setColor(new Color(0, 0, 0, 215));
                canvas.fill(round(edge, edge, wide, high, 12));
            }
            if (chosen || isLit()) {
                canvas.setColor(chosen ? FRAME : GREY);
                canvas.setStroke(new BasicStroke(chosen ? 3.5f : 2));
                canvas.draw(round(edge - 1.5, edge - 1.5, wide + 3, high + 3, 14));
            }
            if (version == null) {
                drawTwoLines(canvas, edge + 2, edge + high);
                canvas.dispose();
                return;
            }
            float line = edge + high + 24, end = edge + 2;
            canvas.setFont(normal.deriveFont(Math.max(14, Math.min(18, wide / 18))));
            // Smaller letters rather than a name without its end
            float needed = canvas.getFontMetrics().stringWidth(getText() + " " + note) + 4;
            if (needed > wide) canvas.setFont(canvas.getFont().deriveFont(canvas.getFont().getSize2D() * wide / needed));
            for (String words : new String[]{getText(), note}) {
                canvas.setColor(words.equals(note) ? GREY : TEXT);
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

        /** The Custom page has buttons on the right, so what the TV does with the app is below its name. */
        private void drawTwoLines(Graphics2D canvas, float left, float top) {
            canvas.setFont(normal.deriveFont(17f));
            canvas.setColor(TEXT);
            canvas.drawString(fitting(getText(), canvas, end - left), left, top + 23);
            canvas.setFont(normal.deriveFont(14f));
            canvas.setColor(chosen ? GREEN : GREY);
            canvas.drawString(fitting(chosen ? "In use" : note, canvas, end - left), left, top + 42);
        }

        /** Smaller letters when there is not enough room, and when that is not enough either only the beginning. */
        private String fitting(String words, Graphics2D canvas, float room) {
            float needed = canvas.getFontMetrics().stringWidth(words) + 2;
            if (needed <= room) return words;
            canvas.setFont(canvas.getFont().deriveFont(Math.max(13, canvas.getFont().getSize2D() * room / needed)));
            String part = words;
            while (!part.isEmpty() && canvas.getFontMetrics().stringWidth(part + "...") > room) part = part.substring(0, part.length() - 1);
            return canvas.getFontMetrics().stringWidth(words) <= room ? words : part + "...";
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
        /** A click opens a page, so there is an arrow instead of the switch. It is green when something is on. */
        private boolean opens;
        private boolean on;
        private String about = "";
        /** On the left, may be null. */
        private BufferedImage icon;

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
            int start = icon == null ? 16 : 90;
            if (icon != null) canvas.drawImage(icon, 18, (getHeight() - 56) / 2, 56, 56, null);
            canvas.setColor(TEXT);
            canvas.setFont(normal.deriveFont(18f));
            canvas.drawString(getText(), start, 31);
            canvas.setColor(GREY);
            canvas.setFont(normal.deriveFont(14.5f));
            int y = 56;
            for (String line : split(about, canvas.getFontMetrics(), getWidth() - start - 16)) {
                canvas.drawString(line, start, y);
                y += 20;
            }
            double left = getWidth() - 16 - 48, top = 12;
            canvas.setColor(on ? GREEN : GREY.darker());
            if (opens) {
                canvas.setColor(on ? GREEN : TEXT);
                canvas.setStroke(new BasicStroke(2.4f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                canvas.draw(new Line2D.Double(left + 36, top + 6, left + 43, top + 13));
                canvas.draw(new Line2D.Double(left + 43, top + 13, left + 36, top + 20));
                canvas.dispose();
                return;
            }
            canvas.fill(round(left, top, 48, 26, 26));
            canvas.setColor(FRAME);
            canvas.fill(round(left + (on ? 25 : 3), top + 3, 20, 20, 20));
            canvas.dispose();
        }
    }

    /** A menu with nothing behind it. */
    private static BufferedImage front(Version version) {
        return picture("pictures/front-" + version.style + "-" + version.colour + ".png");
    }

    /** The white menu has dark words, so a wallpaper gets brighter behind it. */
    private static boolean isWhite(Version version) {
        return version.style == 11 && version.colour == 1;
    }

    /** A menu in front of a wallpaper, drawn the same way as on the TV. The wallpaper may still be null. */
    private static BufferedImage preview(BufferedImage frame, BufferedImage menu, boolean white, int dark, int height, int wide, int high) {
        BufferedImage all = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = smooth(all.createGraphics());
        canvas.setColor(white ? new Color(0xC9CDD1) : LIGHT_BOX);
        canvas.fillRect(0, 0, wide, high);
        if (frame != null) {
            float[] place = cover(frame.getWidth(), frame.getHeight(), wide, high, height);
            canvas.drawImage(frame, Math.round(place[0]), Math.round(place[1]), (int) Math.ceil(place[2]), (int) Math.ceil(place[3]), null);
            int light = white ? 255 : 0;
            canvas.setColor(new Color(light, light, light, dark * 255 / 100));
            canvas.fillRect(0, 0, wide, high);
        }
        canvas.drawImage(menu, 0, 0, wide, high, null);
        canvas.dispose();
        return all;
    }

    /** The page for an own wallpaper: finds it, shows how it will look, and puts it on the TV. */
    private final class Wallpaper extends JPanel {
        private final Field link = new Field("Link of a picture or a GIF", 24);
        private final Stage stage = new Stage();
        private final Slide dark = new Slide("How dark the wallpaper gets", 0, 90, settings.getInt("dark", 40));
        private final Slide height = new Slide("Which part of the wallpaper is seen", -100, 100, settings.getInt("height", 0));
        private final Flat send = new Flat("Show on the TV"), remove = new Flat("Remove");
        private final JLabel line = label(" ", normal.deriveFont(16f), GREY), darkName = label("", normal.deriveFont(16f), TEXT);
        private final List<Flat> menus = new ArrayList<>();
        /** What is chosen here, and the menu that is shown in front of it. */
        private File file;
        private Version menu;
        private boolean busy;
        /** What went wrong with the last link. */
        private String note = "";

        Wallpaper() {
            super(new BorderLayout(0, 18));
            setBackground(BACK);
            setBorder(BorderFactory.createEmptyBorder(24, 32, 20, 32));

            Flat use = new Flat("Use"), choose = new Flat("Choose a file"), back = new Flat("Back");
            link.addActionListener(e -> load(link.getText()));
            use.addActionListener(e -> load(link.getText()));
            choose.addActionListener(e -> choose());
            back.addActionListener(e -> turnTo("main"));
            JPanel buttons = clear(new JPanel(new GridLayout(1, 0, 10, 0)));
            buttons.add(use);
            buttons.add(choose);
            JPanel from = clear(new JPanel(new BorderLayout(10, 0)));
            from.add(link, BorderLayout.CENTER);
            from.add(buttons, BorderLayout.EAST);
            JPanel top = clear(new JPanel(new BorderLayout(0, 14)));
            top.add(label("Your own wallpaper", thin.deriveFont(34f), TEXT), BorderLayout.NORTH);
            top.add(from, BorderLayout.CENTER);

            JPanel choices = clear(new JPanel(new GridLayout(0, 2, 8, 8)));
            for (Category category : CATEGORIES) {
                for (Version version : category.versions) {
                    if (!takesWallpaper(version)) continue;
                    Flat choice = new Flat(version.title.replace(" interface", "").replace("Xbox Series", "Series"));
                    choice.setBorder(BorderFactory.createEmptyBorder(9, 4, 9, 4));
                    choice.addActionListener(e -> open(version));
                    choice.putClientProperty("version", version);
                    menus.add(choice);
                    choices.add(choice);
                }
            }
            JPanel sliders = clear(new JPanel(new GridLayout(0, 1, 0, 2)));
            sliders.add(darkName);
            sliders.add(dark);
            sliders.add(label("Up and down", normal.deriveFont(16f), TEXT));
            sliders.add(height);
            for (Slide slide : new Slide[]{dark, height}) slide.addChangeListener(e -> turn(slide));
            send.addActionListener(e -> {
                File chosen = file;
                Version behind = menu;
                click(() -> showWallpaper(chosen, behind, dark.getValue(), height.getValue()));
            });
            remove.addActionListener(e -> click(ConsoleLarp.this::removeWallpaper));
            JPanel last = clear(new JPanel(new GridLayout(0, 1, 0, 8)));
            last.add(send);
            last.add(remove);
            JPanel right = clear(new JPanel(new BorderLayout(0, 12)));
            right.setPreferredSize(new Dimension(236, 0));
            right.add(choices, BorderLayout.NORTH);
            JPanel middle = clear(new JPanel(new BorderLayout()));
            middle.add(sliders, BorderLayout.NORTH);
            right.add(middle, BorderLayout.CENTER);
            right.add(last, BorderLayout.SOUTH);

            JPanel center = clear(new JPanel(new BorderLayout(24, 0)));
            center.add(stage, BorderLayout.CENTER);
            center.add(right, BorderLayout.EAST);
            JPanel bottom = clear(new JPanel(new BorderLayout(16, 0)));
            bottom.add(line, BorderLayout.CENTER);
            bottom.add(back, BorderLayout.EAST);
            add(top, BorderLayout.NORTH);
            add(center, BorderLayout.CENTER);
            add(bottom, BorderLayout.SOUTH);
            open((Version) menus.get(0).getClientProperty("version"));
        }

        /** The one from the last time is there again, or the one that an AI made since. */
        void open() {
            turnTo("wallpaper");
            String last = settings.get("wallpaper", "");
            if (file != null && last.equals(file.getPath())) return;
            dark.setValue(settings.getInt("dark", 40));
            height.setValue(settings.getInt("height", 0));
            if (!ending(last).isEmpty() && new File(last).isFile()) load(last);
        }

        private void open(Version version) {
            menu = version;
            stage.menu = front(version);
            for (Flat choice : menus) choice.chosen = choice.getClientProperty("version") == version;
            darkName.setText(isWhite(version) ? "Brighter" : "Darker");
            repaint();
        }

        private void choose() {
            work("Choose it in the other window...", () -> {
                String path = askForFile("Choose a picture or a GIF", "Pictures and GIFs", "jpg", "jpeg", "png", "gif");
                SwingUtilities.invokeLater(() -> {
                    stop("");
                    load(path);
                });
            });
        }

        void load(String wish) {
            if (wish.isBlank()) return;
            work("Getting it. A big GIF can take a minute...", () -> {
                try {
                    File found = find(wish.strip());
                    BufferedImage frame = ConsoleLarp.open(found);
                    if (frame == null) throw new IOException(NOT_OPENED);
                    SwingUtilities.invokeLater(() -> use(found, frame));
                } catch (IOException e) {
                    SwingUtilities.invokeLater(() -> stop(e.getMessage()));
                }
            });
        }

        /** Not on the thread of the window, because a download takes its time. It has to call stop() at the end. */
        private void work(String text, Runnable what) {
            if (busy) return;
            busy = true;
            line.setText(text);
            Thread thread = new Thread(what, "Wallpaper");
            thread.setDaemon(true);
            thread.start();
        }

        private void use(File found, BufferedImage frame) {
            file = found;
            stage.frame = frame;
            settings.put("wallpaper", found.getPath());
            stop(ending(found.getName()).equals("gif") ? "It stands still here, on the TV it moves." : "");
            stage.repaint();
        }

        private void stop(String text) {
            busy = false;
            note = text;
            line.setText(text.isEmpty() ? " " : text);
            send.setEnabled(power.isEnabled() && file != null);
        }

        /** While a slider moves only the preview changes, the TV when it is let go. */
        private void turn(Slide slide) {
            stage.repaint();
            if (slide.getValueIsAdjusting()) return;
            settings.putInt("dark", dark.getValue());
            settings.putInt("height", height.getValue());
            if (send.isEnabled()) tuneLater(file, dark.getValue(), height.getValue());
        }

        /**
         * @param usable whether the TV has our app and is ready
         * @param onTv   whether it has a wallpaper
         * @param text   what the first page says, and @param urgent whether something just went wrong
         */
        void show(boolean usable, boolean onTv, String text, boolean urgent) {
            send.setEnabled(usable && file != null);
            remove.setEnabled(usable && onTv);
            if (busy) return;
            if (urgent) line.setText(text);
            else if (!note.isEmpty()) line.setText(note);
            else if (file == null) line.setText("Paste the link of a picture or a GIF, or choose a file.");
            else line.setText(usable ? " " : "On the first page: " + text);
        }

        /** The menu in front of the wallpaper, drawn the same way as on the TV. */
        private final class Stage extends JPanel {
            private BufferedImage frame, menu;

            Stage() {
                clear(this);
            }

            @Override
            protected void paintComponent(Graphics g) {
                int wide = Math.min(getWidth(), getHeight() * 16 / 9), high = wide * 9 / 16;
                if (high < 1) return;
                double scale = ((Graphics2D) g).getTransform().getScaleX();
                BufferedImage all = preview(frame, menu, isWhite(Wallpaper.this.menu), dark.getValue(), height.getValue(),
                        (int) Math.ceil(wide * scale), (int) Math.ceil(high * scale));
                Graphics2D canvas = smooth(g);
                canvas.setPaint(new TexturePaint(all, new Rectangle2D.Float(0, 0, wide, high)));
                canvas.fill(round(0, 0, wide, high, 12));
                canvas.dispose();
            }
        }
    }

    /** What the user chose on the page below is kept here, and the TV gets these two files. */
    private static final File PLAYER = new File(APPS.getParentFile(), "player"), FACE = new File(PLAYER, "player.png"), NAME = new File(PLAYER, "player");
    /**
     * Where Chrome keeps its files. It has the picture of every Google account that is used in it. These are private files, so they
     * are only read when the user clicks for it on the page below, never by themselves. The tests have their own folder.
     */
    private static final File CHROME = new File(System.getProperty("chrome", WINDOWS ? System.getenv("LOCALAPPDATA") + "/Google/Chrome/User Data"
            : System.getProperty("user.home") + (System.getProperty("os.name").startsWith("Mac") ? "/Library/Application Support/Google/Chrome" : "/.config/google-chrome")));

    /** The pictures of the Google accounts on this computer. An app can only ask Google itself after a login that Google has to allow. */
    static List<BufferedImage> googleFaces(File chrome) {
        File[] profiles = chrome.listFiles(File::isDirectory);
        if (profiles == null) return List.of();
        return Stream.of(profiles).flatMap(profile -> {
            File[] all = new File(profile, AVATARS).listFiles(File::isFile);
            return all == null || all.length == 0 ? Stream.of(new File(profile, MAIN_AVATAR)) : Stream.of(all);
        }).filter(File::isFile).map(ConsoleLarp::open).filter(picture -> picture != null).limit(6).toList();
    }

    /** In the folder of a profile of Chrome: the picture of its first account, and those of all its accounts, named by their numbers. */
    private static final String MAIN_AVATAR = "Google Profile Picture.png", AVATARS = "Accounts/Avatar Images";

    /** The picture of this account in Chrome, also when it is only the second one there. Null when it is not used in Chrome. */
    private static BufferedImage googleFace(File chrome, String address) {
        BufferedImage picture = null;
        if (inFile(new File(chrome, "Local State"), "profile", "info_cache") instanceof Map<?, ?> map) for (Map.Entry<?, ?> each : map.entrySet()) {
            if (picture == null && each.getValue() instanceof Map<?, ?> facts && address.equalsIgnoreCase(String.valueOf(facts.get("user_name"))))
                picture = open(new File(new File(chrome, each.getKey().toString()), MAIN_AVATAR));
        }
        File[] profiles = chrome.listFiles(File::isDirectory);
        if (profiles != null) for (File profile : profiles) {
            if (picture != null) break;
            if (inFile(new File(profile, "Preferences"), "account_info") instanceof List<?> accounts) for (Object each : accounts) {
                if (picture == null && each instanceof Map<?, ?> facts && address.equalsIgnoreCase(String.valueOf(facts.get("email")))
                        && String.valueOf(facts.get("account_id")).matches("\\w+")) picture = open(new File(new File(profile, AVATARS), facts.get("account_id").toString()));
            }
        }
        return picture;
    }

    /** What stands in a JSON file under these names, or null. */
    private static Object inFile(File file, String... names) {
        try {
            Object value = file.isFile() ? Json.read(Files.readString(file.toPath())) : null;
            for (String name : names) value = value instanceof Map<?, ?> map ? map.get(name) : null;
            return value;
        } catch (IOException e) {
            return null; // Half written, or from a version of Chrome that does it in another way
        }
    }

    /** What the menus show instead of "Player 1". @param picture null for the blank user */
    record Player(String name, BufferedImage picture) {
    }

    private static final Pattern ACCOUNT = Pattern.compile("\\{name=(([^@,}]+)[^,}]*), type=com\\.google}");

    /**
     * The first Google account of the TV: its name is what stands before the @. The TV has no picture of it, but Chrome on this
     * computer has one when the same account is used there. Null when nobody is logged in on the TV.
     *
     * @param chrome   null when the user did not ask for the picture
     * @param accounts what "dumpsys account" of the TV says
     */
    static Player googlePlayer(File chrome, String accounts) {
        Matcher account = ACCOUNT.matcher(accounts);
        if (!account.find()) return null;
        BufferedImage picture = chrome == null ? null : googleFace(chrome, account.group(1));
        return new Player(playerName(account.group(2)), picture == null ? null : face(picture));
    }

    /** One line, and not longer than the narrowest menu has room for. */
    static String playerName(String wish) {
        String name = wish.replaceAll("[\\p{Cntrl}\\s]+", " ").strip();
        return name.length() > 20 ? name.substring(0, 20).strip() : name;
    }

    /** The middle of a picture, as small as the TV needs it. */
    static BufferedImage face(BufferedImage picture) {
        int side = Math.min(picture.getWidth(), picture.getHeight()), left = (picture.getWidth() - side) / 2, top = (picture.getHeight() - side) / 2;
        BufferedImage face = new BufferedImage(256, 256, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = face.createGraphics();
        canvas.setColor(BOX);
        canvas.fillRect(0, 0, 256, 256);
        canvas.drawImage(picture.getSubimage(left, top, side, side).getScaledInstance(256, 256, Image.SCALE_SMOOTH), 0, 0, null);
        canvas.dispose();
        return face;
    }

    /**
     * Where the menus show the user on their pictures (800 x 450): style, left, top, width, height. A style that is not here shows
     * no picture of the user.
     */
    private static final int[][] PLACES = {{1, 34, 20, 46, 44}, {2, 720, 20, 40, 38}, {3, 694, 34, 52, 54}, {4, 90, 45, 254, 98}, {7, 340, 26, 88, 32},
            {8, 643, 13, 32, 30}, {11, 38, 26, 108, 38}, {12, 764, 1, 32, 23}, {14, 15, 124, 96, 114}, {16, 56, 22, 82, 42}};

    /** A menu with a ring around the place of the user, and who that is. */
    private final class Where extends JPanel {
        private Fitted photo;
        private Version shown;

        Where() {
            clear(this);
        }

        private static int[] placeOf(Version version) {
            return Stream.of(PLACES).filter(place -> place[0] == version.style).findFirst().orElse(null);
        }

        @Override
        protected void paintComponent(Graphics g) {
            // The menu that is on the TV now, or the first Xbox one when it has no place for a user
            Version onTv = versions().filter(version -> version.key().equals(shownBefore)).findFirst().orElse(null);
            Version version = onTv != null && placeOf(onTv) != null ? onTv : versions().filter(other -> other.style == 11).findFirst().orElseThrow();
            if (version != shown) photo = new Fitted(picture("pictures/" + version.style + "-" + version.colour + ".jpg"));
            shown = version;

            Graphics2D canvas = smooth(g);
            int wide = Math.min(getWidth(), (getHeight() - 48) * 16 / 9), high = wide * 9 / 16;
            canvas.setPaint(new TexturePaint(photo.at((int) Math.ceil(wide * canvas.getTransform().getScaleX())), new Rectangle2D.Float(0, 0, wide, high)));
            canvas.fill(round(0, 0, wide, high, 12));
            int[] place = placeOf(version);
            double scale = wide / 800.0;
            RoundRectangle2D ring = round(place[1] * scale, place[2] * scale, place[3] * scale, place[4] * scale, 10);
            Path2D rest = new Path2D.Double(Path2D.WIND_EVEN_ODD);
            rest.append(round(0, 0, wide, high, 12), false);
            rest.append(ring, false);
            canvas.setColor(new Color(0, 0, 0, 140));
            canvas.fill(rest);

            String name = playerName(profile.name.getText());
            if (name.isEmpty()) name = "Player 1";
            canvas.setFont(normal.deriveFont(22f));
            FontMetrics letters = canvas.getFontMetrics();
            int boxWide = 98 + letters.stringWidth(name), boxHigh = 84;
            double left = Math.max(14, Math.min(wide - 14 - boxWide, ring.getCenterX() - boxWide / 2.0)), top = Math.min(high - 14 - boxHigh, ring.getMaxY() + 34);
            canvas.setColor(GREEN);
            canvas.setStroke(new BasicStroke(2.5f));
            canvas.draw(ring);
            canvas.draw(new Line2D.Double(ring.getCenterX(), ring.getMaxY(), ring.getCenterX(), top));
            canvas.setColor(BACK);
            canvas.fill(round(left, top, boxWide, boxHigh, 18));
            canvas.setColor(GREEN);
            canvas.draw(round(left, top, boxWide, boxHigh, 18));
            profile.drawFace(canvas, profile.face, (int) left + 12, (int) top + 12, 60);
            canvas.setColor(TEXT);
            canvas.drawString(name, (int) left + 84, (int) top + (boxHigh - letters.getHeight()) / 2 + letters.getAscent());

            canvas.setFont(normal.deriveFont(15f));
            canvas.drawString("Here it is in the " + titleOf(version) + (version == onTv ? ", which is on the TV now." : "."), 0, high + 22);
            canvas.setColor(GREY);
            if (onTv != null && version != onTv) canvas.drawString("The " + titleOf(onTv) + ", which is on the TV now, shows no picture of you.", 0, high + 42);
            canvas.dispose();
        }

        private static String titleOf(Version version) {
            return version.title + (version.note.isEmpty() ? "" : " (" + version.note + ")");
        }
    }

    /** The page for the name and the picture that the menus show, instead of "Player 1". */
    private final class ProfilePage extends JPanel {
        private final Field name = new Field("Your name", 18);
        private final JPanel found = clear(new JPanel(new FlowLayout(FlowLayout.LEFT, 12, 0)));
        private final JLabel from = label("<html>The Google picture comes from Chrome on this computer. It is only read when you click.", normal.deriveFont(15f), GREY);
        private final JLabel line = label(" ", normal.deriveFont(16f), GREY);
        private final Flat send = new Flat("Show on the TV"), remove = new Flat("Remove");
        private BufferedImage face = ConsoleLarp.open(FACE);

        ProfilePage() {
            super(new BorderLayout(0, 18));
            setBackground(BACK);
            setBorder(BorderFactory.createEmptyBorder(24, 32, 20, 32));
            Flat choose = new Flat("Choose a picture"), find = new Flat("Use my Google picture"), back = new Flat("Back");
            choose.addActionListener(e -> CompletableFuture.supplyAsync(() -> askForFile("Choose a picture", "Pictures", "jpg", "jpeg", "png")).thenAccept(path -> {
                BufferedImage picture = ConsoleLarp.open(new File(path));
                SwingUtilities.invokeLater(() -> {
                    choose(picture);
                    if (picture != null || path.isEmpty()) return;
                    notice(NOT_OPENED);
                    line.setText(NOT_OPENED); // The notice is only seen after the next look at the TV
                });
            }));
            find.addActionListener(e -> click(() -> {
                Player player = googlePlayer(CHROME, shell("dumpsys account"));
                List<BufferedImage> all = googleFaces(CHROME);
                SwingUtilities.invokeLater(() -> offer(player == null ? null : player.picture(), all));
            }));
            back.addActionListener(e -> turnTo("main"));
            send.addActionListener(e -> {
                String wish = playerName(name.getText());
                BufferedImage picture = face;
                name.setText(wish);
                click(() -> sendPlayer(PLAYER, wish, picture));
            });
            remove.addActionListener(e -> {
                name.setText("");
                choose(null);
                face = null;
                click(() -> sendPlayer(PLAYER, "", null));
            });
            try {
                if (NAME.isFile()) name.setText(Files.readString(NAME.toPath()).strip());
            } catch (IOException e) {
                line.setText("Your last name cannot be read.");
            }

            name.addCaretListener(e -> repaint()); // The name is on the picture of the menu too
            JPanel wishes = clear(new JPanel());
            wishes.setLayout(new BoxLayout(wishes, BoxLayout.Y_AXIS));
            wishes.setPreferredSize(new Dimension(372, 0));
            JPanel pictures = clear(new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)));
            pictures.add(choose);
            pictures.add(Box.createHorizontalStrut(10));
            pictures.add(find);
            JPanel buttons = clear(new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)));
            buttons.add(send);
            buttons.add(Box.createHorizontalStrut(10));
            buttons.add(remove);
            found.setBorder(BorderFactory.createEmptyBorder(0, -12, 0, 0));
            from.setVerticalAlignment(SwingConstants.TOP);
            Object[][] parts = {{label("Your name", normal.deriveFont(15f), TEXT), 20, 6}, {name, 44, 14}, {label("Your picture", normal.deriveFont(15f), TEXT), 20, 6},
                    {pictures, 44, 8}, {from, 40, 6}, {found, 72, 10}, {buttons, 44, 0}};
            for (Object[] each : parts) {
                JComponent part = (JComponent) each[0];
                part.setAlignmentX(LEFT_ALIGNMENT);
                part.setPreferredSize(new Dimension(372, (int) each[1]));
                part.setMaximumSize(part.getPreferredSize());
                wishes.add(part);
                wishes.add(Box.createVerticalStrut((int) each[2]));
            }
            JPanel center = clear(new JPanel(new BorderLayout(32, 0)));
            center.add(new Where(), BorderLayout.CENTER);
            center.add(wishes, BorderLayout.EAST);
            JPanel bottom = clear(new JPanel(new BorderLayout(16, 0)));
            bottom.add(line, BorderLayout.CENTER);
            bottom.add(back, BorderLayout.EAST);
            JPanel top = clear(new JPanel(new BorderLayout(0, 4)));
            top.add(label("Your profile", thin.deriveFont(34f), TEXT), BorderLayout.NORTH);
            top.add(label("A console shows who is playing. This is your name and picture in the menus on the TV.", normal.deriveFont(16f), GREY), BorderLayout.CENTER);
            add(top, BorderLayout.NORTH);
            add(center, BorderLayout.CENTER);
            add(bottom, BorderLayout.SOUTH);
        }

        void open() {
            if (google != null && !NAME.isFile() && name.getText().isBlank()) name.setText(google);
            turnTo("profile");
        }

        /** The pictures that were found in Chrome. @param own the one of the account of the TV, or null when it is not there */
        private void offer(BufferedImage own, List<BufferedImage> all) {
            choose(own);
            from.setText("<html>" + (all.isEmpty() ? "There is no Google picture in Chrome on this computer." : own != null ? "This is the picture of the account on the TV."
                    : "The account of the TV is not in Chrome. Click the picture that you want."));
            found.removeAll();
            for (BufferedImage picture : all) {
                Flat button = new Flat("") {
                    @Override
                    protected void paintComponent(Graphics g) {
                        Graphics2D canvas = smooth(g);
                        drawFace(canvas, picture, 4, 4, 64);
                        canvas.setColor(isLit() ? TEXT : LIGHT_BOX);
                        canvas.setStroke(new BasicStroke(3));
                        canvas.draw(new Ellipse2D.Double(3, 3, 66, 66));
                        canvas.dispose();
                    }
                };
                button.setPreferredSize(new Dimension(72, 72));
                button.getAccessibleContext().setAccessibleName("Picture of a Google account");
                button.addActionListener(e -> choose(picture));
                found.add(button);
            }
            revalidate();
            repaint();
        }

        private void choose(BufferedImage picture) {
            if (picture != null) face = face(picture);
            repaint();
        }

        private void show(boolean usable, String text, boolean urgent) {
            send.setEnabled(usable);
            remove.setEnabled(usable);
            line.setText(urgent || !usable ? text : "The menus show this instead of \"Player 1\".");
        }

        /** @param picture null for nobody in particular */
        private void drawFace(Graphics2D canvas, BufferedImage picture, int left, int top, int size) {
            canvas.setColor(LIGHT_BOX);
            canvas.fill(new Ellipse2D.Double(left, top, size, size));
            if (picture == null) {
                canvas.drawImage(blank, left + size / 6, top + size / 6, size * 2 / 3, size * 2 / 3, null);
                return;
            }
            canvas.setPaint(new TexturePaint(picture, new Rectangle2D.Double(left, top, size, size)));
            canvas.fill(new Ellipse2D.Double(left, top, size, size));
        }

        private final BufferedImage blank = picture("../app/src/main/res/drawable-nodpi/line_user.png");
    }

    /** Asks before our app is deleted from a TV, and says what happens then. */
    private final class UninstallPage extends JPanel {
        private final JLabel from = label(" ", normal.deriveFont(16f), GREY);
        private Tv tv;

        UninstallPage() {
            super(new BorderLayout());
            setBackground(BACK);
            setBorder(BorderFactory.createEmptyBorder(24, 32, 20, 32));
            JPanel top = clear(new JPanel(new BorderLayout(0, 4)));
            top.add(label("Uninstall", thin.deriveFont(34f), TEXT), BorderLayout.NORTH);
            top.add(from, BorderLayout.CENTER);

            JPanel facts = clear(new JPanel(new GridLayout(0, 1, 0, 14)));
            for (String fact : new String[]{"The TV gets the home screen back that it had before.",
                    "Everything that Debloat switched off is switched on again, so the ads come back too.",
                    "The trophies, the order of the apps and the wallpaper on the TV are gone for good.",
                    "This program stays on your computer. Install puts Console Larp on the TV again."}) {
                facts.add(label(fact, normal.deriveFont(18f), TEXT));
            }

            Place delete = new Place(BIN, "Uninstall", "Deletes it from the TV");
            delete.setPreferredSize(new Dimension(230, 54));
            delete.addActionListener(e -> {
                String address = tv.address; // The page may be open for another TV when it is its turn
                turnTo("main");
                click(() -> uninstall(address));
            });
            Flat cancel = new Flat("Cancel");
            cancel.addActionListener(e -> turnTo("main"));
            JPanel buttons = clear(new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0)));
            buttons.setBorder(BorderFactory.createEmptyBorder(0, -10, 0, 0));
            buttons.add(delete);
            buttons.add(cancel);
            JPanel all = clear(new JPanel(new BorderLayout(0, 30)));
            all.add(top, BorderLayout.NORTH);
            all.add(facts, BorderLayout.CENTER);
            all.add(buttons, BorderLayout.SOUTH);
            add(all, BorderLayout.NORTH); // Not higher than it has to be
        }

        void open(Tv tv) {
            this.tv = tv;
            from.setText("This deletes Console Larp from the TV \"" + tv.name + "\".");
            turnTo("uninstall");
        }
    }

    /** Asks what gets the newest version: this program, the app on the TV, or both. */
    private final class UpdatePage extends JPanel {
        private final Place both = new Place(ARROW, "Update both", " "), program = new Place(LAPTOP, "Only this program", " "), app = new Place(SCREEN, "Only the TV", " ");
        private Tv tv;

        UpdatePage() {
            super(new BorderLayout());
            setBackground(BACK);
            setBorder(BorderFactory.createEmptyBorder(24, 32, 20, 32));
            JPanel top = clear(new JPanel(new BorderLayout(0, 4)));
            top.add(label("Update", thin.deriveFont(34f), TEXT), BorderLayout.NORTH);
            top.add(label("What should get the newest version?", normal.deriveFont(16f), GREY), BorderLayout.CENTER);

            JPanel places = clear(new JPanel(new GridLayout(0, 1, 0, 12)));
            for (Place place : List.of(both, program, app)) {
                place.colour = new Color(0x3C7A10); // Darker than GREEN, so that white words can be read on it
                place.setPreferredSize(new Dimension(460, 62));
                place.addActionListener(e -> {
                    String address = place == program ? null : tv.address; // The page may be open for another TV when it is its turn
                    turnTo("main");
                    click(() -> getNewest(place != app, address));
                });
                places.add(place);
            }
            Flat cancel = new Flat("Cancel");
            cancel.addActionListener(e -> turnTo("main"));
            JPanel all = clear(new JPanel(new BorderLayout(0, 30)));
            all.add(top, BorderLayout.NORTH);
            all.add(places, BorderLayout.CENTER);
            JPanel bottom = clear(new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0)));
            bottom.add(cancel);
            all.add(bottom, BorderLayout.SOUTH);
            JPanel left = clear(new JPanel(new BorderLayout())); // Not wider and not higher than it has to be
            left.add(all, BorderLayout.WEST);
            add(left, BorderLayout.NORTH);
        }

        void open() {
            tv = shownTv;
            boolean newer = !newProgram.isEmpty();
            both.setEnabled(newer && behind);
            program.setEnabled(newer);
            app.setEnabled(behind);
            both.say(both.isEnabled() ? "First the TV, then this program" : "Only one of them has something new");
            program.say(!newer ? "Version " + VERSION + " is the newest" : Files.isWritable(HERE.toPath()) ? "Version " + newProgram + ", it closes and opens again by itself"
                    : "Your browser downloads version " + newProgram);
            app.say(behind ? "A newer app for \"" + tv.name + "\"" : usable ? "\"" + tv.name + "\" has the newest app" : "No TV is ready");
            turnTo("update");
        }
    }

    /** The page with everything that can be switched off on this TV. A tick means off. */
    private final class DebloatPage extends JPanel {
        private final JPanel list = clear(new JPanel());
        private final JLabel line = label(" ", normal.deriveFont(16f), GREY);
        private final Flat apply = new Flat("Switch off"), undo = new Flat("Bring everything back");
        private final Set<String> ticked = new TreeSet<>();
        /** What is off now. */
        private List<String> off = List.of();
        /** The TV that this list is about. */
        private volatile String tv;
        private boolean ready;

        DebloatPage() {
            super(new BorderLayout(0, 18));
            setBackground(BACK);
            setBorder(BorderFactory.createEmptyBorder(24, 32, 20, 32));
            Flat back = new Flat("Back");
            back.addActionListener(e -> turnTo("main"));
            apply.addActionListener(e -> {
                Set<String> wish = Set.copyOf(ticked);
                click(() -> debloat(wish));
            });
            undo.addActionListener(e -> click(() -> debloat(Set.of())));

            list.setLayout(new BoxLayout(list, BoxLayout.Y_AXIS));
            JPanel top = clear(new JPanel(new BorderLayout(0, 4)));
            top.add(label("Debloat", thin.deriveFont(34f), TEXT), BorderLayout.NORTH);
            top.add(label("Everything with a tick gets switched off on the TV. Nothing is deleted, so it can all come back.", normal.deriveFont(16f), GREY), BorderLayout.CENTER);
            JPanel rows = clear(new JPanel(new BorderLayout()));
            rows.add(list, BorderLayout.NORTH); // Not higher than it has to be
            JScrollPane scroll = new JScrollPane(rows, JScrollPane.VERTICAL_SCROLLBAR_AS_NEEDED, JScrollPane.HORIZONTAL_SCROLLBAR_NEVER);
            scroll.setBorder(null);
            scroll.setOpaque(false);
            scroll.getViewport().setOpaque(false);
            scroll.getVerticalScrollBar().setUnitIncrement(24);
            scroll.getVerticalScrollBar().setPreferredSize(new Dimension(10, 0));
            scroll.getVerticalScrollBar().setUI(new BasicScrollBarUI() {
                @Override
                protected JButton createDecreaseButton(int side) {
                    return createIncreaseButton(side);
                }

                @Override
                protected JButton createIncreaseButton(int side) {
                    JButton none = new JButton();
                    none.setPreferredSize(new Dimension());
                    return none;
                }

                @Override
                protected void paintTrack(Graphics g, JComponent bar, Rectangle place) {
                    g.setColor(BACK);
                    g.fillRect(place.x, place.y, place.width, place.height);
                }

                @Override
                protected void paintThumb(Graphics g, JComponent bar, Rectangle place) {
                    Graphics2D canvas = smooth(g);
                    canvas.setColor(LIGHT_BOX);
                    canvas.fill(round(place.x + 2, place.y, place.width - 2, place.height, 8));
                    canvas.dispose();
                }
            });
            JPanel buttons = clear(new JPanel(new FlowLayout(FlowLayout.RIGHT, 10, 0)));
            buttons.setBorder(BorderFactory.createEmptyBorder(0, 0, 0, -10));
            buttons.add(undo);
            buttons.add(apply);
            buttons.add(back);
            JPanel bottom = clear(new JPanel(new BorderLayout(16, 0)));
            bottom.add(line, BorderLayout.CENTER);
            bottom.add(buttons, BorderLayout.EAST);
            add(top, BorderLayout.NORTH);
            add(scroll, BorderLayout.CENTER);
            add(bottom, BorderLayout.SOUTH);
        }

        void open() {
            list.removeAll();
            off = List.of();
            ticked.clear();
            count();
            turnTo("debloat");
            click(() -> {
                Look look = askMore();
                tv = used;
                SwingUtilities.invokeLater(() -> fill(look));
            });
        }

        /** @param look the answers to MORE_QUESTIONS */
        void fill(Look look) {
            List<Extra> extras = look.extras();
            off = look.removed();
            ticked.clear();
            ticked.addAll(off);
            // Only the first time: later a missing tick is the wish of the user
            if (off.isEmpty()) extras.stream().filter(Extra::advised).map(Extra::id).forEach(ticked::add);
            list.removeAll();
            section("Ads and tracking. Nobody misses these", extras.stream().filter(Extra::advised).toList());
            section("Apps that came with the TV. Tick what you never use", extras.stream().filter(extra -> !extra.advised).toList());
            String more = look.isRented() ? "This box belongs to a TV provider and is often only rented, so its apps are left alone."
                    : !look.started() ? "" : extras.isEmpty() ? "There is nothing on this TV that we would switch off."
                    : look.get("names").isEmpty() ? "With the newest Console Larp on this TV, more of its apps can be listed here." : "";
            if (!more.isEmpty()) list.add(line(label(more, normal.deriveFont(15f), GREY)));
            count();
            line.setText(state());
            list.revalidate();
            repaint();
        }

        private void section(String title, List<Extra> extras) {
            if (extras.isEmpty()) return;
            list.add(line(label(title, normal.deriveFont(17f), TEXT)));
            JPanel ticks = clear(new JPanel(new GridLayout(0, 2, 10, 8)));
            ticks.setAlignmentX(LEFT_ALIGNMENT);
            for (Extra extra : extras) ticks.add(new Tick(extra));
            if (extras.size() == 1) ticks.add(clear(new JPanel())); // Or else it gets the whole width
            list.add(ticks);
            list.add(Box.createVerticalStrut(14));
        }

        private JLabel line(JLabel label) {
            label.setBorder(BorderFactory.createEmptyBorder(4, 0, 10, 0));
            label.setAlignmentX(LEFT_ALIGNMENT);
            return label;
        }

        /** Says on the button what a click would do. */
        private void count() {
            long more = ticked.stream().filter(id -> !off.contains(id)).count(), less = off.stream().filter(id -> !ticked.contains(id)).count();
            apply.setText(more > 0 && less > 0 ? "Save changes" : less > 0 ? "Bring back " + less : more > 0 ? "Switch off " + more : "Switch off");
            apply.setEnabled(ready && more + less > 0);
            undo.setEnabled(ready && !off.isEmpty());
        }

        private void show(boolean ready, String text, boolean urgent) {
            this.ready = ready;
            count();
            line.setText(urgent || !ready || list.getComponentCount() == 0 ? text : state());
        }

        private String state() {
            return off.isEmpty() ? "" : off.size() == 1 ? "1 thing is off." : off.size() + " things are off.";
        }

        /** One thing with its tick. */
        private final class Tick extends Flat {
            private final Extra extra;

            Tick(Extra extra) {
                super(extra.name);
                this.extra = extra;
                setPreferredSize(new Dimension(300, 60));
                setToolTipText(extra.id.equals(APP) ? null : extra.id);
                tell();
                addActionListener(e -> {
                    if (!ticked.remove(extra.id)) ticked.add(extra.id);
                    tell();
                    count();
                });
            }

            private void tell() {
                getAccessibleContext().setAccessibleDescription((ticked.contains(extra.id) ? "Ticked. " : "Not ticked. ") + extra.about);
            }

            @Override
            protected void paintComponent(Graphics g) {
                Graphics2D canvas = smooth(g);
                boolean tick = ticked.contains(extra.id);
                canvas.setColor(isLit() ? LIGHT_BOX : BOX);
                canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
                canvas.setStroke(new BasicStroke(2.2f, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND));
                canvas.setColor(tick ? GREEN : GREY);
                if (tick) canvas.fill(round(16, 19, 22, 22, 8));
                else canvas.draw(round(17, 20, 20, 20, 8));
                if (tick) {
                    canvas.setColor(FRAME);
                    canvas.draw(new Line2D.Double(21.5, 30.5, 25.5, 34.5));
                    canvas.draw(new Line2D.Double(25.5, 34.5, 33, 26));
                }
                canvas.setFont(normal.deriveFont(16f));
                canvas.setColor(TEXT);
                canvas.drawString(getText(), 54, 26);
                boolean isOff = off.contains(extra.id);
                canvas.setFont(normal.deriveFont(13.5f));
                if (isOff) {
                    canvas.setColor(GREEN);
                    canvas.drawString("Off", getWidth() - 16 - canvas.getFontMetrics().stringWidth("Off"), 26);
                }
                canvas.setColor(GREY);
                canvas.clipRect(0, 0, getWidth() - 12, getHeight());
                canvas.drawString(extra.about, 54, 47);
                canvas.dispose();
            }
        }
    }

    /** The name of the user who is logged in on the TV, for the page above. */
    private volatile String google;
    /** The TVs that already got their name since this program was started. */
    private final Set<String> greeted = new TreeSet<>();

    /** A TV that shows "Player 1" gets by itself what was chosen on the page above, or else the name of its own Google account. */
    private void greet(Look tv) {
        // Before version 3 the app did not know what a name is
        if (tv.isBehind(3) || !tv.onScreen() || !greeted.add(used)) return;
        boolean hasOne = !tv.get("player").isEmpty();
        try {
            if (NAME.isFile()) {
                String name = Files.readString(NAME.toPath()).strip();
                if (!hasOne && (!name.isEmpty() || FACE.isFile())) sendPlayer(PLAYER, name, open(FACE));
                return;
            }
        } catch (IOException e) {
            return; // The page above tells that
        }
        String accounts = shell("dumpsys account");
        if (accounts.isEmpty()) greeted.remove(used); // No answer, so ask again later
        Player player = googlePlayer(null, accounts);
        if (player == null) return;
        google = player.name();
        if (!hasOne) sendPlayer(new File(APPS.getParentFile(), "google"), google, null);
    }

    /**
     * Puts the name and the picture of the user on the TV, or takes them away when there are none.
     *
     * @param folder where they are kept on this computer
     */
    private void sendPlayer(File folder, String name, BufferedImage picture) {
        File first = new File(folder, NAME.getName()), second = new File(folder, FACE.getName());
        try {
            folder.mkdirs();
            Files.writeString(first.toPath(), name + "\n");
            Files.deleteIfExists(second.toPath());
            if (picture != null) ImageIO.write(picture, "png", second);
        } catch (IOException e) {
            notice("Your profile could not be saved. " + e.getMessage());
            return;
        }
        shell("rm -f " + FILES + "player " + FILES + "player.png");
        boolean there = true;
        for (File file : new File[]{first, second}) {
            if (!file.isFile()) continue;
            adb(60, "-s", used, "push", file.getPath(), FILES + file.getName());
            there &= shell("stat -c %s " + FILES + file.getName()).equals(String.valueOf(file.length()));
        }
        if (!there) notice("Your profile could not be copied to the TV. Maybe there is no room left on it.");
        else if (ask().onScreen()) shell("am start -n " + APP + "/.HomeActivity --ez player true");
    }

    /** The page that connects the AI of the user with this program. */
    private final class AiPage extends JPanel {
        private final Switch claude = new Switch("Claude"), chatGpt = new Switch("ChatGPT"), code = new Switch(MAY_CHANGE);
        private final JLabel line = label(" ", normal.deriveFont(16f), GREY);
        private final BufferedImage remote = picture("../app/src/main/res/drawable-nodpi/line_remote.png");
        private boolean hasIcons;
        private Fitted photo;
        /** What is on the photo, as in shownBefore. */
        private String photoOf;
        /** The way of a wish: from the AI over this computer to the TV. What is connected has a green line. */
        private final JPanel road = clear(new JPanel() {
            @Override
            protected void paintComponent(Graphics g) {
                int high = Math.min(170, getHeight());
                if (high < 120) return; // Only where the window has room for it
                Graphics2D canvas = smooth(g);
                canvas.translate(0, (getHeight() - high) / 2);
                canvas.setFont(normal.deriveFont(15f));
                double side = high - 62, y = 14 + side / 2, left = getWidth() / 6.0, middle = getWidth() / 2.0, right = getWidth() * 5 / 6.0;
                boolean ai = claude.on || chatGpt.on, tv = !shownBefore.isEmpty();
                line(canvas, left + side + 24, middle - side * 0.8 - 18, y, ai);
                line(canvas, middle + side * 0.8 + 18, right - side * 0.9 - 24, y, tv);

                List<Switch> friends = Stream.of(claude, chatGpt).filter(each -> each.on || !ai).toList();
                double size = side * 0.66, x = left - (friends.size() * (size + 14) - 14) / 2;
                for (Switch each : friends) {
                    canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, each.on ? 1 : 0.4f));
                    canvas.drawImage(each.icon, (int) x, (int) (y - size / 2), (int) size, (int) size, null);
                    x += size + 14;
                }
                canvas.setComposite(AlphaComposite.SrcOver);
                name(canvas, friends.stream().map(Switch::getText).collect(Collectors.joining(ai ? " and " : " or ")), left, high);

                // The computer with this program on it
                double wide = side * 1.3;
                canvas.setColor(LIGHT_BOX);
                canvas.fill(round(middle - wide / 2, y - side / 2, wide, side * 0.84, 12));
                canvas.fill(round(middle - wide * 0.62, y + side * 0.38, wide * 1.24, side * 0.1, 8));
                canvas.setColor(BACK);
                canvas.fill(round(middle - wide / 2 + 5, y - side / 2 + 5, wide - 10, side * 0.84 - 10, 8));
                int small = (int) (side * 0.46);
                canvas.drawImage(remote, (int) middle - small / 2, (int) (y - side * 0.08) - small / 2, small, small, null);
                name(canvas, "Console Larp", middle, high);

                // The TV with what it shows
                wide = side * 1.6;
                double tall = wide * 9 / 16;
                canvas.setColor(LIGHT_BOX);
                canvas.fill(round(right - wide / 2 - 4, y - side / 2 - 4, wide + 8, tall + 8, 10));
                canvas.fill(round(right - wide / 5, y - side / 2 + tall + 9, wide / 2.5, 4, 4));
                if (!shownBefore.equals(photoOf)) {
                    BufferedImage picture = menuOnTv();
                    photo = new Fitted(picture == null ? sign(SCREEN) : picture);
                    photoOf = shownBefore;
                }
                BufferedImage sharp = photo.at((int) Math.ceil(wide * canvas.getTransform().getScaleX()));
                canvas.drawImage(sharp, (int) (right - wide / 2), (int) (y - side / 2), (int) wide, (int) tall, null);
                name(canvas, tv ? settings.get("name", "Your TV") : "No TV yet", right, high);
                canvas.dispose();
            }

            private void line(Graphics2D canvas, double from, double to, double y, boolean connected) {
                canvas.setColor(connected ? GREEN : GREY.darker());
                canvas.setStroke(new BasicStroke(3, BasicStroke.CAP_ROUND, BasicStroke.JOIN_ROUND, 1, connected ? null : new float[]{1, 9}, 0));
                canvas.draw(new Line2D.Double(from, y, to, y));
            }

            private void name(Graphics2D canvas, String name, double middle, int high) {
                canvas.setColor(GREY);
                canvas.drawString(name, (float) (middle - canvas.getFontMetrics().stringWidth(name) / 2.0), high - 6);
            }
        });

        AiPage() {
            super(new BorderLayout(0, 22));
            setBackground(BACK);
            setBorder(BorderFactory.createEmptyBorder(24, 32, 20, 32));
            claude.addActionListener(e -> connect(claude, !claude.on));
            chatGpt.addActionListener(e -> connect(chatGpt, !chatGpt.on));
            code.addActionListener(e -> {
                settings.putBoolean("code", !code.on);
                look();
            });

            JPanel top = clear(new JPanel(new BorderLayout(0, 8)));
            top.add(label("Your own AI", thin.deriveFont(34f), TEXT), BorderLayout.NORTH);
            top.add(label("Connect the AI that you already use, and tell it in your own words what you want.", normal.deriveFont(16f), GREY), BorderLayout.SOUTH);

            claude.icon = chatGpt.icon = tile("line_about", 0x5B6068);
            code.icon = tile("icon_settings", 0x4C7A2B);
            JPanel switches = clear(new JPanel(new GridLayout(0, 1, 0, 12)));
            for (Switch each : new Switch[]{claude, chatGpt, code}) switches.add(each);
            JPanel examples = clear(new JPanel(new GridLayout(0, 1, 0, 8)));
            Object[][] all = {{"line_dream", 0x4A56B8, "Draw a night sky as the wallpaper of my TV."}, {"line_crown", 0xA8701F, "Make my own home screen that looks like a castle."},
                    {"line_news", 0x26789E, "Add a page with the weather to the PS5 menu."}, {"icon_photos", 0x8E3B62, "Show me what my TV looks like now."}};
            for (Object[] each : all) {
                String text = (String) each[2];
                Flat example = new Flat(text);
                example.setIcon(new Small(tile((String) each[0], (Integer) each[1]), 36));
                example.setIconTextGap(14);
                example.setBorder(BorderFactory.createEmptyBorder(4, 12, 4, 8));
                example.setHorizontalAlignment(SwingConstants.LEFT);
                example.setToolTipText("Click to copy it");
                example.addActionListener(e -> copy(text, "Copied. Paste it into the chat with your AI."));
                examples.add(example);
            }
            JPanel heading = clear(new JPanel(new BorderLayout()));
            heading.add(label("Then say, for example", normal.deriveFont(20f), TEXT), BorderLayout.WEST);
            heading.add(label("Click one to copy it", normal.deriveFont(14.5f), GREY), BorderLayout.EAST);
            JPanel ideas = clear(new JPanel(new BorderLayout(0, 12)));
            ideas.add(heading, BorderLayout.NORTH);
            ideas.add(examples, BorderLayout.CENTER);
            JPanel halves = clear(new JPanel(new GridLayout(1, 2, 32, 0)));
            halves.add(switches);
            halves.add(ideas);
            JPanel center = clear(new JPanel(new BorderLayout(0, 18)));
            center.add(halves, BorderLayout.NORTH);
            center.add(road, BorderLayout.CENTER);

            Flat other = new Flat("Another AI"), back = new Flat("Back");
            other.setToolTipText("Copies what other programs with MCP need");
            other.addActionListener(e -> {
                try {
                    List<String> start = starter();
                    copy(Json.write(Json.of("mcpServers", Json.of(AI, Json.of("command", start.get(0), "args", start.subList(1, start.size())))), true),
                            "Copied. Paste it into the MCP settings of your AI.");
                } catch (IOException problem) {
                    line.setText(problem.getMessage());
                }
            });
            back.addActionListener(e -> turnTo("main"));
            JPanel buttons = clear(new JPanel(new GridLayout(1, 0, 10, 0)));
            buttons.add(other);
            buttons.add(back);
            JPanel bottom = clear(new JPanel(new BorderLayout(16, 0)));
            bottom.add(line, BorderLayout.CENTER);
            bottom.add(buttons, BorderLayout.EAST);
            add(top, BorderLayout.NORTH);
            add(center, BorderLayout.CENTER);
            add(bottom, BorderLayout.SOUTH);
            look();
        }

        void open() {
            line.setText(" ");
            look();
            turnTo("ai");
            if (hasIcons) return;
            hasIcons = true;
            // Asking Windows takes a second
            new Thread(() -> {
                BufferedImage first = iconOf("Claude"), second = iconOf("ChatGPT");
                SwingUtilities.invokeLater(() -> {
                    if (first != null) claude.icon = first;
                    if (second != null) chatGpt.icon = second;
                    repaint();
                });
            }).start();
        }

        /** Looks what is connected, it may have changed outside of this program. */
        private void look() {
            try {
                List<String> start = starter();
                List<File> files = claudeFiles();
                show(claude, "claude.ai/download", !files.isEmpty(), files.stream().anyMatch(file -> knowsClaude(file, start)));
                show(chatGpt, "chatgpt.com/download", chatGptFile().getParentFile().isDirectory(), knowsChatGpt(chatGptFile(), start));
            } catch (IOException e) {
                line.setText(e.getMessage());
            }
            boolean may = settings.getBoolean("code", false);
            code.set(true, may, may ? "It can make new home screens and change all of this app. The files from before are kept." : "It can only draw wallpapers and change what the TV shows.");
            repaint();
        }

        private void show(Switch which, String link, boolean there, boolean on) {
            which.set(there, on, !there ? "Not on this computer. The app is at " + link + "."
                    : on ? "Connected, with your own account." : "Click to connect it, with your own account.");
        }

        private void connect(Switch which, boolean on) {
            try {
                List<String> start = on ? starter() : null;
                if (which == chatGpt) connectChatGpt(chatGptFile(), start);
                else for (File file : claudeFiles()) connectClaude(file, start);
                line.setText(on ? "Now close " + which.getText() + " completely, also next to the clock, and open it again." : which.getText() + " is not connected any more.");
            } catch (IOException e) {
                line.setText("It did not work. " + e.getMessage());
            }
            look();
        }

        private void copy(String text, String done) {
            Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(text), null);
            line.setText(done);
        }
    }

    /** What the TV showed the last time, or null when it is nothing that we have a picture of. */
    private BufferedImage menuOnTv() {
        if (shownBefore.isEmpty()) return null;
        return versions().filter(version -> version.key().equals(shownBefore)).findFirst()
                .map(version -> picture("pictures/" + version.style + "-" + version.colour + ".jpg")).orElseGet(() -> open(new File(APPS, shownBefore + "/photo.png")));
    }

    /** One of our own icons on a coloured tile. */
    private static BufferedImage tile(String icon, int colour) {
        BufferedImage all = new BufferedImage(128, 128, BufferedImage.TYPE_INT_ARGB);
        Graphics2D canvas = smooth(all.createGraphics());
        canvas.setColor(new Color(colour));
        canvas.fill(round(0, 0, 128, 128, 56));
        canvas.drawImage(picture("../app/src/main/res/drawable-nodpi/" + icon + ".png"), 26, 26, 76, 76, null);
        canvas.dispose();
        return all;
    }

    /**
     * The icon of an app on this computer, as the system itself shows it. It belongs to its maker, so it is only read there and never copied into this program.
     *
     * @return null when there is none
     */
    private static BufferedImage iconOf(String app) {
        List<String> places = new ArrayList<>(List.of("/Applications/" + app + ".app"));
        if (WINDOWS) {
            String store = run(20, "powershell", "-NoProfile", "-Command", (app.equals("Claude") ? "'Claude'" : "'OpenAI.ChatGPT*', 'OpenAI.Codex'") + " | ForEach-Object { (Get-AppxPackage $_).InstallLocation }");
            for (String folder : store.split("\\R")) {
                BufferedImage icon = folder.isBlank() ? null : open(new File(folder.strip(), "assets/Square44x44Logo.targetsize-256_altform-unplated.png"));
                if (icon != null) return icon;
            }
            places = List.of(System.getenv("LOCALAPPDATA") + "/AnthropicClaude/claude.exe").subList(0, app.equals("Claude") ? 1 : 0);
        }
        for (String place : places) {
            if (!new File(place).exists()) continue;
            Icon icon = FileSystemView.getFileSystemView().getSystemIcon(new File(place), 128, 128);
            if (icon == null) continue;
            BufferedImage picture = new BufferedImage(icon.getIconWidth(), icon.getIconHeight(), BufferedImage.TYPE_INT_ARGB);
            icon.paintIcon(null, picture.createGraphics(), 0, 0);
            return picture;
        }
        return null;
    }

    /** A picture as the icon of a button, sharp on every screen. */
    private record Small(BufferedImage picture, int size) implements Icon {
        @Override
        public void paintIcon(Component on, Graphics g, int x, int y) {
            Graphics2D canvas = smooth(g);
            canvas.drawImage(picture, x, y, size, size, null);
            canvas.dispose();
        }

        @Override
        public int getIconWidth() {
            return size;
        }

        @Override
        public int getIconHeight() {
            return size;
        }
    }

    /** A slider in the looks of this window. */
    private static final class Slide extends JSlider {
        Slide(String name, int least, int most, int value) {
            super(least, most, Math.max(least, Math.min(most, value)));
            getAccessibleContext().setAccessibleName(name);
            setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setUI(new BasicSliderUI(this) {
                @Override
                public void paintTrack(Graphics g) {
                    Graphics2D canvas = smooth(g);
                    double y = trackRect.getCenterY() - 2.5, middle = thumbRect.getCenterX(), start = xPositionForValue(Math.max(0, getMinimum()));
                    canvas.setColor(LIGHT_BOX);
                    canvas.fill(round(trackRect.x, y, trackRect.width, 5, 5));
                    canvas.setColor(GREEN);
                    canvas.fill(round(Math.min(start, middle), y, Math.abs(middle - start), 5, 5));
                    canvas.dispose();
                }

                @Override
                public void paintThumb(Graphics g) {
                    Graphics2D canvas = smooth(g);
                    canvas.setColor(isFocusOwner() ? Color.WHITE : TEXT);
                    canvas.fill(round(thumbRect.x, thumbRect.getCenterY() - 9, 18, 18, 18));
                    canvas.dispose();
                }

                @Override
                public void paintFocus(Graphics g) {
                }

                @Override
                protected Dimension getThumbSize() {
                    return new Dimension(18, 22);
                }
            });
        }
    }

    /** A line to write into, with a grey hint while it is empty. */
    private final class Field extends JTextField {
        private final String hint;

        Field(String hint, int letters) {
            super(letters);
            this.hint = hint;
            setFont(normal.deriveFont(16f));
            setOpaque(false);
            setForeground(TEXT);
            setCaretColor(TEXT);
            setBorder(BorderFactory.createEmptyBorder(11, 14, 11, 14));
            getAccessibleContext().setAccessibleName(hint);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            canvas.setColor(BOX);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            if (getText().isEmpty()) {
                canvas.setFont(getFont());
                canvas.setColor(GREY);
                canvas.drawString(hint, 14, getBaseline(getWidth(), getHeight()));
            }
            canvas.dispose();
            super.paintComponent(g);
        }
    }

    /**
     * Opens a window to choose a file and waits for it, so this may not run on the thread of our window.
     *
     * @return the path, or an empty text when nobody chose one
     */
    private String askForFile(String title, String kind, String... endings) {
        if (WINDOWS) {
            String path = run(3600, "powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", new File(HERE, "choose.ps1").getPath(),
                    title, kind + "|*." + String.join(";*.", endings));
            if (path.equals("-")) return "";
            if (new File(path).isFile()) return path;
        }
        // The window of Java. It looks good on a Mac and on Linux, and on Windows it is there when the other one did not open
        FileDialog dialog = new FileDialog((Frame) SwingUtilities.getWindowAncestor(pages), title);
        dialog.setFilenameFilter((folder, name) -> List.of(endings).contains(name.substring(name.lastIndexOf('.') + 1).toLowerCase(Locale.ROOT)));
        dialog.setVisible(true);
        return dialog.getFile() == null ? "" : new File(dialog.getDirectory(), dialog.getFile()).getPath();
    }

    // ---- What a click does ----

    /** The plus on the Custom page. */
    private void addOwn() {
        own.plus.face.setEnabled(false); // One window is enough
        CompletableFuture.supplyAsync(() -> askForFile("Choose a home screen app", "Apps for Android (APK)", "apk")).whenComplete((path, problem) ->
                SwingUtilities.invokeLater(() -> {
                    own.plus.face.setEnabled(true);
                    if (path != null && !path.isEmpty()) click(() -> add(new File(path)));
                }));
    }

    private void add(File file) {
        try {
            Apk apk = Apk.read(file);
            if (apk.id.equals(APP)) throw new IOException("This is Console Larp itself. Its menus are in the other categories.");
            if (!apk.isHome) throw new IOException(apk.name + " is not a home screen, so it cannot change how the TV looks.");
            File folder = newFolder();
            Files.copy(file.toPath(), new File(folder, "base.apk").toPath());
            keep(folder, apk, drawn(Apk.wallpaper(file), apk.icon(file), apk.name));
            notice(apk.name + " is here now. Click its picture to put it on the TV.");
        } catch (IOException e) {
            notice(e instanceof FileSystemException ? "It could not be saved on this computer. " + e.getMessage() : e.getMessage());
        }
    }

    private void choose(Own app) {
        mark(app.id);
        wanted = app;
        click(() -> {
            if (wanted == app) showOwn(app, ask());
        });
    }

    /**
     * Puts a home screen on the TV when it is not there yet or an older one is, and makes it the one that Home opens.
     *
     * @param tv how it was before anything was changed for this
     */
    private void showOwn(Own app, Look tv) {
        boolean there = tv.has("all", app.id);
        try {
            // The one that the TV came with stays as it is, also when the copy is from a newer TV
            if (app.saved && (!there || !app.builtIn && Apk.read(app.file("base.apk")).version > versionOnTv(app.id))) {
                SwingUtilities.invokeLater(() -> say("Copying " + app.name + " to the TV..."));
                if (!put(app.parts())) {
                    // What "Delete from TV" left there only fits the same app, and not an older one
                    if (!there && notice.matches("(?s).*INSTALL_FAILED_(VERSION_DOWNGRADE|UPDATE_INCOMPATIBLE).*")) {
                        notice("The TV has the settings of another " + app.name + ". Delete it from the PC, that removes them, and add it again.");
                    }
                    return;
                }
                if (!there) allowButtons(app);
            }
        } catch (IOException e) {
            notice(e.getMessage());
            return;
        }
        // Our menu switches the one of Google off, see makeHome
        if (tv.has("off", app.id)) shell("pm enable " + app.id);
        if (!openOwn(app)) {
            notice("The TV did not open " + app.name + ". Look at it, maybe it asks something.");
            return;
        }
        // One that was the home screen already belongs to the user, see hasOwnHome
        if (!there || !tv.homeApp().equals(app.id)) {
            if (!app.builtIn && !tv.isCustom(app.id)) shell("echo '" + tv.get("custom") + " " + app.id + "' > " + CUSTOM_FILE);
            // With what was there before it was installed, because after that Android wants to ask which one to use
            makeHome(tv, ask().homeOf(app.id));
        }
        // It needs some seconds until everything is there, and nobody has to wait for that
        worker.schedule(() -> {
            if (clicks.get() == 0 && ask().onScreen(app.id)) photograph(app);
        }, 5, TimeUnit.SECONDS);
    }

    /** Writes down which services of an app may see the buttons, because Android forgets that when the app is deleted. */
    private static void keepButtons(File folder, Look tv, String app) throws IOException {
        // Without an answer the old list is better than an empty one
        if (tv.started()) Files.write(new File(folder, "services").toPath(), tv.servicesOf(app));
    }

    /** An app that could see the buttons before may do it again. The services of other apps stay as they are. */
    private void allowButtons(Own app) throws IOException {
        File file = app.file("services");
        if (!file.isFile()) return;
        List<String> names = new Look("services=" + String.join(":", Files.readAllLines(file.toPath()))).servicesOf(app.id);
        if (names.isEmpty()) return;
        String wish = "'" + String.join(":", names) + "'";
        shell("s=$(settings get secure " + SERVICES + "); case $s in null|'') s=" + wish + ";; *) s=$s:" + wish + ";; esac"
                + "; settings put secure " + SERVICES + " $s; settings put secure accessibility_enabled 1");
        if (!ask().servicesOf(app.id).containsAll(names)) {
            notice("The TV did not allow the buttons of " + app.name + ". Switch it on there in Settings, Accessibility.");
        }
    }

    private int versionOnTv(String app) {
        Matcher version = Pattern.compile("versionCode=(\\d+)").matcher(shell("dumpsys package " + app + " | grep -m 1 versionCode="));
        return version.find() ? Integer.parseInt(version.group(1)) : 0;
    }

    /** Says whether it is really on the screen. */
    private boolean openOwn(Own app) {
        Look tv = ask();
        if (tv.asleep()) shell("input keyevent KEYCODE_WAKEUP");
        if (tv.homeOf(app.id).isEmpty()) return false; // It is switched off, or Android does not take it as a home screen
        shell("am start " + HOME + " -n '" + tv.homeOf(app.id) + "'");
        for (int i = 0; i < 40 && !tv.onScreen(app.id); i++) {
            pause(200);
            tv = ask();
        }
        return tv.onScreen(app.id);
    }

    /** What the TV shows now becomes the picture of an app. It only stays on this computer. */
    private void photograph(Own app) {
        if (!app.file("name").isFile()) return; // Only the ones that are saved here have a place for it
        try {
            BufferedImage photo = photo(app.file("new.png"));
            if (photo != null) ImageIO.write(drawn(photo, null, ""), "png", app.file("photo.png"));
        } catch (IOException e) {
            notice("The picture of " + app.name + " could not be saved. " + e.getMessage());
        }
    }

    /** What the TV shows now, or null when it does not let us look. The file is only needed on the way. */
    private BufferedImage photo(File file) throws IOException {
        String onTv = "/data/local/tmp/console-larp.png";
        shell("screencap -p " + onTv);
        adb(30, "-s", used, "pull", onTv, file.getPath());
        shell("rm -f " + onTv);
        BufferedImage photo = open(file);
        Files.deleteIfExists(file.toPath());
        return photo;
    }

    /** Copies an app from the TV to this computer, and takes a photo of it there. */
    private void get(Own app) {
        SwingUtilities.invokeLater(() -> say("Copying " + app.name + " from the TV, and then a photo of it..."));
        try {
            File folder = newFolder();
            for (String line : shell("pm path " + app.id).split("\\R")) {
                String path = line.replaceFirst("^package:", ""), name = path.substring(path.lastIndexOf('/') + 1);
                if (!name.matches("[\\w.-]+\\.apk")) throw new IOException("The TV does not say where " + app.name + " is.");
                if (folder.list().length == 0) name = "base.apk"; // The first one, it has another name when the TV came with it
                String answer = adb(900, "-s", used, "pull", path, new File(folder, name).getPath());
                if (!shell("stat -c %s '" + path + "'").equals(String.valueOf(new File(folder, name).length()))) {
                    throw new IOException("It could not be copied from the TV. " + lastLine(answer));
                }
            }
            File file = new File(folder, "base.apk");
            Apk apk = Apk.read(file);
            keepButtons(folder, ask(), app.id);
            keep(folder, apk, drawn(Apk.wallpaper(file), apk.icon(file), apk.name));
        } catch (IOException e) {
            notice(e instanceof FileSystemException ? "It could not be saved on this computer. " + e.getMessage() : e.getMessage());
            return;
        }
        boolean there = ask().onScreen(app.id), open = there || openOwn(app);
        if (open && !there) pause(5000);
        // Only the copy knows the real name
        notice(Own.of(app.id, true, app.builtIn).name + " is saved on this PC now.");
        if (open) photograph(app);
        if (!there) shell("am start " + HOME);
    }

    private void deleteFromTv(Own app) {
        try {
            if (app.saved) keepButtons(new File(APPS, app.id), ask(), app.id);
        } catch (IOException e) {
            notice(app.name + " is still on the TV, because the job of its buttons could not be saved here. " + e.getMessage());
            return;
        }
        // The TV needs another home screen before this one goes
        if (ask().homeApp().equals(app.id)) turnOff(app.id);
        if (ask().homeApp().equals(app.id)) {
            notice("The TV has no other home screen, so " + app.name + " has to stay.");
            return;
        }
        // -k leaves its settings and permissions there. They fit again when the same app comes back, "forget" removes them
        String answer = adb(60, "-s", used, "shell", "pm uninstall " + (app.saved ? "-k " : "") + app.id);
        Look tv = ask();
        if (!tv.started()) return; // It does not answer any more, and that is what the user gets to read
        if (tv.has("all", app.id)) {
            notice("The TV does not allow this. " + lastLine(answer));
            return;
        }
        List<String> left = Stream.of(tv.get("custom").split("\\s+")).filter(other -> !other.equals(app.id)).toList();
        shell("echo '" + String.join(" ", left) + "' > " + CUSTOM_FILE);
        if (tv.homeless()) turnOff("");
        notice(app.name + " is deleted from the TV." + (app.saved ? " A click on its picture brings it back as it was." : ""));
    }

    /** Deletes the copy on this computer. An app on the TV stays, only the settings of one that is gone there are cleaned up. */
    private void forget(Own app) {
        Look tv = ask();
        boolean onTv = tv.has("all", app.id);
        if (tv.started() && !onTv) shell("pm uninstall " + app.id);
        try {
            empty(new File(APPS, app.id));
            boolean canComeBack = new File(HOMES, app.id.replaceFirst("^own\\.", "")).isDirectory();
            notice(app.name + " is deleted from this PC." + (onTv ? " It is still on the TV." : "") + (canComeBack ? " Your AI can build it again." : ""));
        } catch (IOException e) {
            notice("It could not be deleted from this PC. " + e.getMessage());
        }
    }

    private static String lastLine(String answer) {
        return answer.substring(answer.lastIndexOf('\n') + 1);
    }

    private void choose(Version version) {
        mark(version.key());
        wanted = version;
        click(() -> {
            if (wanted != version) return; // Another one was clicked since
            update();
            openMenu("--ei style " + version.style + " --ei colour " + version.colour, version.key());
        });
    }

    /** The TVs on which a newer app was tried since this program was started. */
    private final Set<String> updated = new TreeSet<>();

    /** A newer app goes to the TV together with a style, or else nobody sees what was repaired. Only once, because a TV may refuse it. */
    private void update() {
        if (last == null || !used.equals(lastTv) || !last.installed() || !last.isBehind(newest) || !updated.add(used)) return;
        SwingUtilities.invokeLater(() -> say("Copying the newest Console Larp to the TV..."));
        if (put(BUILT)) installed(false);
    }

    private void turnOn() {
        openMenu("", "");
    }

    /**
     * Opens our menu, and makes it the home screen when that is possible.
     *
     * @param wish the key of the version that extra asks for, or an empty text for the last one
     */
    private boolean openMenu(String extra, String wish) {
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
            return false;
        }
        old = tv.shows(wish) ? null : used;
        if (old != null || tv.isHome() || tv.hasOwnHome()) return old == null;

        makeHome(tv, APP + "/.HomeActivity");
        return true;
    }

    /**
     * @param tv   how it was before
     * @param page what the Home button has to open, it has to be a page that was seen on the screen already
     */
    private void makeHome(Look tv, String page) {
        String before = tv.get("home");
        // Off has to bring back the one of the TV. Not one that this program put there, and not the question which one to use
        boolean worthy = !tv.isHome() && !isHelper(before) && !tv.isCustom(tv.homeApp()) && !tv.homeOf(tv.homeApp()).isEmpty();
        if (before.matches("[\\w.]+/[\\w.$]+") && worthy) shell("echo '" + before + "' > " + BEFORE_FILE);
        shell("cmd package set-home-activity '" + page + "'");
        if (ask().homeApp().equals(appOf(page))) return;
        List<String> inTheWay = tv.only(LAUNCHERS, false).stream().filter(launcher -> before.startsWith(launcher + "/")).toList();
        // The setup would come after the launcher and switch it on again, so it goes first
        if (!tv.homeOf(SETUP).isEmpty() && (before.startsWith(SETUP + "/") || !inTheWay.isEmpty())) shell("pm disable-user --user 0 " + SETUP);
        for (String launcher : inTheWay) shell("pm disable-user --user 0 " + launcher);
    }

    /** Copies a picture to the TV, only when it is not there yet, and shows it behind a menu. */
    private void showWallpaper(File file, Version menu, int dark, int height) {
        if (!isOnTv(file)) {
            SwingUtilities.invokeLater(() -> say("Copying " + Math.max(1, file.length() >> 20) + " MB to the TV. This can take a minute..."));
            // Under another name first, so a broken copy never replaces the old one
            String copy = FILES + "new-wallpaper", answer = adb(900, "-s", used, "push", file.getPath(), copy);
            if (!shell("stat -c %s " + copy).equals(String.valueOf(file.length()))) {
                shell("rm -f " + copy);
                notice("It could not be copied to the TV. " + (answer.contains("No space") ? "There is no room left on it." : lastLine(answer)));
                return;
            }
            shell("rm -f " + WALLPAPER_FILE + ".*; mv " + copy + " " + nameOnTv(file));
        }
        String wish = write(file, dark, height), seen = "";
        // Every version of the PS3 and the last Xbox One menu takes it, so these keep the colour they had
        boolean anyColour = menu.style == 0 || menu.style == 16;
        if (!openMenu("--ei style " + menu.style + (anyColour ? "" : " --ei colour " + menu.colour), anyColour ? "" : menu.key())) return;
        for (int i = 0; i < 60 && !seen.matches("ok|failed"); i++) {
            pause(250);
            String answer = shell("cat " + SEEN_FILE + " 2>/dev/null");
            seen = answer.startsWith(wish + " ") ? answer.substring(wish.length() + 1) : "";
            if (seen.isEmpty() && i > 20) break;
        }
        if (seen.equals("ok")) return;
        if (seen.isEmpty()) {
            old = used; // It opened the menu, but does not know what a wallpaper is
            return;
        }
        removeWallpaper();
        notice("The TV cannot show this one, try another picture.");
    }

    private static String nameOnTv(File file) {
        return WALLPAPER_FILE + "." + ending(file.getName());
    }

    private boolean isOnTv(File file) {
        return shell("stat -c %s " + nameOnTv(file)).equals(String.valueOf(file.length()));
    }

    /** Tells the app what to show. It looks at this when it is started again. */
    private String write(File file, int dark, int height) {
        String wish = "wallpaper." + ending(file.getName()) + " " + dark + " " + height;
        shell("rm -f " + SEEN_FILE + "; echo '" + wish + "' > " + WALLPAPER_FILE);
        return wish;
    }

    /** Only the last place of the sliders counts when they are moved quickly. */
    private void tuneLater(File file, int dark, int height) {
        int mine = tunes.incrementAndGet();
        worker.execute(() -> {
            if (mine != tunes.get() || !isOnTv(file)) return;
            write(file, dark, height);
            if (ask().onScreen()) shell("am start -n " + APP + "/.HomeActivity");
        });
    }

    private void removeWallpaper() {
        shell("rm -f " + WALLPAPER_FILE + " " + WALLPAPER_FILE + ".* " + SEEN_FILE);
        if (ask().onScreen()) shell("am start -n " + APP + "/.HomeActivity");
    }

    /**
     * Brings back the home screen that was there before ours, or before one of the Custom page.
     *
     * @param gone an app that is about to be deleted, so it cannot be that one, or an empty text
     */
    private void turnOff(String gone) {
        Look tv = ask();
        if (tv.isHome() || tv.homeless() || tv.isCustom(tv.homeApp()) || tv.homeApp().equals(gone)) {
            String before = tv.get("before");
            // We did not switch it off ourselves, so take the one of Google that is off
            if (before.isEmpty() || isHelper(before) || appOf(before).equals(gone)) before = tv.only(LAUNCHERS, true).stream().findFirst().orElse("");
            String app = appOf(before);
            if (!tv.only(List.of(app), true).isEmpty()) shell("pm enable " + app);
            String back = "";
            for (String home : ask().get("homes").split("\\s+")) {
                if (home.startsWith(APP + "/") || isHelper(home) || home.startsWith(gone + "/") || tv.isCustom(appOf(home))) continue;
                if (back.isEmpty() || home.startsWith(app + "/")) back = home;
            }
            // Only behind the launcher, it would be in the way of every other one
            if (LAUNCHERS.contains(appOf(back)) && !tv.only(List.of(SETUP), true).isEmpty()) shell("pm enable " + SETUP);
            // Better ours than none
            if (back.isEmpty() && !gone.isEmpty() && tv.installed()) back = APP + "/.HomeActivity";
            if (!back.isEmpty()) shell("cmd package set-home-activity '" + back + "'");
        }
        shell("am start " + HOME);
        for (int i = 0; i < 20 && ask().onScreen(); i++) pause(200);
    }

    /**
     * Switches off what is ticked on the Debloat page, and brings back what we switched off and is not ticked any more.
     * Works also when our menu is not used, but the app has to be on the TV against the ads of Google.
     */
    private void debloat(Set<String> wish) {
        Look tv = askMore();
        if (!tv.started()) return; // Without an answer the list on the TV would be lost
        if (!used.equals(debloat.tv)) {
            // The one from before is gone, and nobody ticked anything for this one
            debloat.tv = used;
            notice("This is another TV now. Look at its list first.");
            SwingUtilities.invokeLater(() -> debloat.fill(tv));
            return;
        }
        List<String> before = tv.removed();
        List<Extra> stop = tv.extras().stream().filter(extra -> wish.contains(extra.id) && !before.contains(extra.id)).toList();
        // Written down first: if the connection breaks now, it can still be undone
        List<String> ours = Stream.concat(before.stream(), stop.stream().map(Extra::id)).filter(app -> !app.equals(APP)).toList();
        shell("echo '" + String.join(" ", ours) + "' > " + OFF_FILE);
        for (Extra extra : stop) if (!extra.id.equals(APP)) shell("pm disable-user --user 0 " + extra.id);
        for (String app : before) if (!app.equals(APP) && !wish.contains(app)) shell("pm enable " + app);
        if (before.contains(APP) && !wish.contains(APP)) block(false);
        if (!before.contains(APP) && wish.contains(APP) && tv.hasGoogleHome()) blockAds(tv);

        Look after = askMore();
        List<String> off = after.removed();
        // What is on again does not belong to us any more, the user may switch it off on the TV one day
        if (after.started()) shell("echo '" + off.stream().filter(app -> !app.equals(APP)).collect(Collectors.joining(" ")) + "' > " + OFF_FILE);
        String failed = stop.stream().filter(extra -> !extra.id.equals(APP) && !off.contains(extra.id)).map(Extra::name).collect(Collectors.joining(", "));
        if (!failed.isEmpty()) notice("The TV does not allow this for: " + failed + ".");
        else if (off.stream().anyMatch(app -> !wish.contains(app))) notice("The TV did not bring everything back. Try it once more.");
        SwingUtilities.invokeLater(() -> debloat.fill(after));
    }

    /** Google's home screen gets no internet any more, see AdBlocker in the app. */
    private void blockAds(Look tv) {
        String other = tv.get("blocker");
        if (other.contains(".")) {
            notice("The TV always uses a VPN, " + other + ". Only one of the two can run.");
            return;
        }
        // An app from before this was possible does not know what to do, so then it is installed again
        if (!(tv.installed() && block(true)) && !(put(BUILT) && block(true))) {
            block(false);
            notice("The TV does not allow this against the ads of Google.");
            return;
        }
        // Its ads are loaded already, so it has to start again
        for (String home : tv.only(LAUNCHERS, false)) shell("am force-stop " + home);
    }

    /** Tells AdBlocker in the app to start or stop. Says whether it really did. */
    private boolean block(boolean on) {
        String tell = "am broadcast --include-stopped-packages -n '" + APP + "/" + APP + ".AdBlocker$Switch' --ez on " + on;
        String allow = "appops set " + APP + " ACTIVATE_VPN ", always = " secure " + BLOCKER;
        // The app needs the permission as long as it runs
        shell(on ? allow + "allow; settings put" + always + " " + APP + "; " + tell
                : "settings delete" + always + "; " + tell + "; " + allow + "default");
        for (int i = 0; i < 15; i++) {
            if (runs(shell("dumpsys activity services " + APP + "/.AdBlocker")) == on) return true;
            pause(300);
        }
        return false;
    }

    /** Android sometimes also writes down a service of another app that is just closing. */
    static boolean runs(String services) {
        return Pattern.compile("ServiceRecord\\{[^}]* " + Pattern.quote(APP) + "/\\.AdBlocker\\b").matcher(services).find();
    }

    /**
     * Deletes our app, and leaves the TV as it was before us.
     *
     * @param tv the address of the TV that the question was about
     */
    private void uninstall(String tv) {
        Look before = ask();
        if (!before.started()) return;
        if (!used.equals(tv)) {
            notice("This is another TV now, so nothing was deleted.");
            return;
        }
        SwingUtilities.invokeLater(() -> say("Deleting Console Larp from the TV..."));
        if (before.blocksAds()) block(false);
        deleteFromTv(new Own(APP, "Console Larp", false, true, false, 0));
        Look after = ask();
        if (!after.started()) return;
        if (after.installed()) {
            if (before.blocksAds()) block(true);
            return;
        }
        // Without this program nobody could bring these back. The list goes last: if the connection breaks now, it can still be undone
        for (String app : before.removed()) if (!app.equals(APP)) shell("pm enable " + app);
        if (ask().removed().isEmpty()) shell("rm -f " + OFF_FILE);
    }

    private boolean install(File app) {
        Look before = ask();
        if (!put(app)) return false;
        // A newer one does not come in front of another home screen or a film
        installed(!before.installed() || before.isOld() || before.onScreen());
        return true;
    }

    /** What our app needs after a new one was put on the TV. */
    private void installed(boolean open) {
        old = null;
        shell("pm grant " + APP + " android.permission.BLUETOOTH_CONNECT"); // Only for the battery of the remote control. Before Android 12 there is no such thing
        if (ask().blocksAds()) block(true); // A new app does not start this itself
        if (open) shell("am start -n " + APP + "/.HomeActivity");
    }

    /** Our app, where Gradle puts it. The packed program has it in the same place, see pack.sh. */
    private static final File BUILT = new File(HERE, "../app/build/outputs/apk/debug/app-debug.apk");
    /** The version of that app when this program was started. */
    private final int newest = newest();

    private static int newest() {
        try {
            return Apk.read(BUILT).version;
        } catch (IOException | RuntimeException e) {
            return 0; // Not built yet
        }
    }

    /** Puts an app on the TV, without opening it. */
    private boolean put(File... parts) {
        List<String> words = new ArrayList<>(List.of("-s", used, parts.length > 1 ? "install-multiple" : "install", "-r"));
        for (File part : parts) words.add(part.getPath());
        CompletableFuture<String> copy = CompletableFuture.supplyAsync(() -> adb(300, words.toArray(new String[0])));
        long end = System.currentTimeMillis() + patience * 1000L;
        String answer = "";
        while (true) {
            try {
                answer = copy.get(3, TimeUnit.SECONDS);
                break;
            } catch (TimeoutException e) {
                // Android waits here until somebody answers on the TV, so nobody may wait for it without knowing that
                boolean asks = asks(shell("dumpsys activity activities | grep ResumedActivity"));
                SwingUtilities.invokeLater(() -> say(asks ? "Look at the TV: it asks if it may install this app. Allow it there with the remote control."
                        : "Copying the app to the TV..."));
                String next = nextTv;
                if (asks && (System.currentTimeMillis() > end || next != null && !next.equals(used))) {
                    notice("The TV still asks if it may install this app. Allow it there with the remote control, then try again.");
                    return false;
                }
            } catch (ExecutionException | InterruptedException e) {
                break;
            }
        }
        if (answer.contains("Success")) return true;
        notice(whyNot(answer));
        return false;
    }

    /** What to do when Android did not take an app. */
    static String whyNot(String answer) {
        if (answer.contains("VERIFICATION_FAILURE")) return "The TV did not allow this app. Try again, and allow it there with the remote control.";
        // Android only takes a newer one that is signed with the same key, and every computer that builds the app has its own
        if (answer.contains("UPDATE_INCOMPATIBLE") && answer.contains(APP)) {
            return "This TV has a Console Larp from another computer. Switch it off, delete it on the TV, then click Install.";
        }
        return "It could not be installed. " + lastLine(answer);
    }

    /** Whether Play Protect, the installer of Android or the one of a maker is on the screen. */
    static boolean asks(String screen) {
        return Pattern.compile("(?i)/\\S*(protect|verif|install)").matcher(screen).find();
    }

    private void use(Tv tv) {
        if (!tv.ready()) {
            connect(tv.address);
            return;
        }
        nextTv = tv.address;
        click(() -> {
            nextTv = null;
            remember(tv.address, tv.name);
        });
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
        nextTv = full;
        click(() -> {
            nextTv = null;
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
    /** The TV that was clicked but is not used yet, because something else is still running. */
    private volatile String nextTv;
    /** How many seconds a TV may ask whether it may install an app. */
    private int patience = 290;
    /** The TV on which the app did not do what we asked, so it is an old one. */
    private String old;
    /** The Version or the Own that was clicked last. */
    private volatile Object wanted;
    /** The last answers, from which TV they are, and until when they are good enough. */
    private Look last;
    private String lastTv;
    private long askAgain;
    /** Clicks that are not done yet. */
    private final AtomicInteger clicks = new AtomicInteger();
    /** Counts how often the sliders were moved. */
    private final AtomicInteger tunes = new AtomicInteger();
    /** Something that went wrong, shown for some seconds. */
    private volatile String notice = "";
    private volatile long noticeEnd;

    void start() {
        CompletableFuture.runAsync(this::lookForNewer);
        worker.execute(() -> {
            if (adb == null) return;
            startAdb();
            look(); // First what is there already, because a TV that is off takes some seconds
            String last = settings.get("address", "");
            if (last.contains(":")) adb(5, "connect", last);
        });
        worker.scheduleWithFixedDelay(() -> {
            // While it is minimized nobody sees the answers, and every question is work for the TV
            if (SwingUtilities.getWindowAncestor(pages) instanceof JFrame window && (window.getExtendedState() & JFrame.ICONIFIED) != 0) return;
            try {
                look();
            } catch (RuntimeException e) {
                // One strange answer of a TV, and Java would never look again
                e.printStackTrace();
            }
        }, 0, 2, TimeUnit.SECONDS);
    }

    /** The same number as versionName in app/build.gradle. */
    static final String VERSION = "1.0.5";
    /** The tests have a small website of their own. */
    private static final String PROJECT = System.getProperty("console-larp.project", "https://github.com/Fish0969/Console-Larp"), RELEASES = PROJECT + "/releases/latest";
    /** What starts the packed program, or an empty text. Without a package somebody works on the code, and an update would destroy that work. */
    private static final String LAUNCHER = System.getProperty("jpackage.app-path", "");
    /** What an update replaces, the same as in pack.sh. */
    private static final List<String> PARTS = List.of("app/src", "app/build.gradle", "app/build/outputs/apk/debug/app-debug.apk", "pc", "tests",
            "gradle", "gradlew", "gradlew.bat", "gradle.properties", "settings.gradle", "classes");

    /** Asks the page of this project. Nothing is told about this computer or the TV. */
    private static <T> HttpResponse<T> gitHub(String method, String place, HttpResponse.BodyHandler<T> kind) throws IOException {
        HttpRequest question = HttpRequest.newBuilder(URI.create(PROJECT + place)).method(method, HttpRequest.BodyPublishers.noBody()).build();
        try {
            HttpResponse<T> answer = HttpClient.newBuilder().followRedirects(HttpClient.Redirect.NORMAL).connectTimeout(Duration.ofSeconds(15)).build()
                    .sendAsync(question, kind).get(5, TimeUnit.MINUTES);
            if (answer.statusCode() == 200) return answer;
            throw new IOException("GitHub answers " + answer.statusCode() + ".");
        } catch (ExecutionException | TimeoutException e) {
            throw new IOException("GitHub does not answer. Is this computer online?");
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IOException("It was stopped.");
        }
    }

    /** Looks once whether there is a newer version, and which app for the TV it has. */
    private void lookForNewer() {
        if (LAUNCHER.isEmpty()) return;
        try {
            String version = newer(gitHub("HEAD", "/releases/latest", HttpResponse.BodyHandlers.discarding()).uri().toString(), VERSION);
            if (version.isEmpty()) return;
            Matcher app = Pattern.compile("versionCode (\\d{1,6})").matcher(gitHub("GET", "/raw/v" + version + "/app/build.gradle", HttpResponse.BodyHandlers.ofString()).body());
            if (app.find()) newestApp = Integer.parseInt(app.group(1));
            newProgram = version;
        } catch (IOException e) {
            // Without internet the program works too
        }
    }

    /** The version that a page of a release is about, or an empty text when it is not newer than this one. */
    static String newer(String page, String mine) {
        Matcher tag = Pattern.compile("/releases/tag/v(\\d{1,4}(\\.\\d{1,4}){1,3})$").matcher(page);
        return tag.find() && Arrays.compare(numbers(tag.group(1)), numbers(mine)) > 0 ? tag.group(1) : "";
    }

    private static int[] numbers(String version) {
        return Stream.of(version.split("\\.")).mapToInt(Integer::parseInt).toArray();
    }

    /**
     * Gets the newest version and puts it on the TV, or in the place of this program, or both. Then this program opens again.
     *
     * @param tv the address of the TV that gets it, or null
     */
    private void getNewest(boolean program, String tv) {
        String version = newProgram;
        Path folder = null;
        try {
            folder = Files.createTempDirectory("console-larp");
            File app = BUILT;
            boolean here = program && Files.isWritable(HERE.toPath());
            if (here || tv != null && newestApp > newest) {
                SwingUtilities.invokeLater(() -> say("Downloading version " + version + "..."));
                app = gitHub("GET", "/releases/download/v" + version + "/console-larp-tv.apk", HttpResponse.BodyHandlers.ofFile(folder.resolve("tv.apk"))).body().toFile();
            }
            if (here) {
                Path zip = gitHub("GET", "/archive/refs/tags/v" + version + ".zip", HttpResponse.BodyHandlers.ofFile(folder.resolve("code.zip"))).body();
                here = prepare(zip, app, folder.resolve("new"));
            }
            // The TV comes first, because this program is gone after its own turn
            if (tv != null && !used.equals(tv)) {
                notice("This is another TV now, so nothing was updated.");
                return;
            }
            if (tv != null && !install(app)) return;
            if (here) {
                replace(folder.resolve("new"));
                // The launcher marks what it started, and would think that this one is only its own second half
                ProcessBuilder next = new ProcessBuilder(LAUNCHER, "updated").redirectErrorStream(true).redirectOutput(ProcessBuilder.Redirect.DISCARD);
                next.environment().remove("_JPACKAGE_LAUNCHER");
                next.start();
                clean(folder);
                System.exit(0);
            }
            if (program) download();
            else notice("The TV has the newest Console Larp now.");
        } catch (IOException | UncheckedIOException e) {
            notice("The update did not work. " + e.getMessage());
        } finally {
            if (folder != null) clean(folder);
        }
    }

    /** Unpacks the code of a version and makes a program of it. @return whether that starts here, a later one may need a newer Java than the one in this package */
    private static boolean prepare(Path zip, File app, Path to) throws IOException {
        unpack(zip, to);
        to.resolve("gradlew").toFile().setExecutable(true); // A zip forgets that
        Path built = to.resolve(PARTS.get(2)), code = to.resolve("pc/ConsoleLarp.java");
        Files.createDirectories(built.getParent());
        Files.copy(app.toPath(), built);
        OutputStream nowhere = OutputStream.nullOutputStream();
        if (ToolProvider.getSystemJavaCompiler().run(null, nowhere, nowhere, "-encoding", "UTF-8", "-d", to.resolve("classes").toString(), code.toString()) != 0) return false;
        try {
            tryOut(to.resolve("pc").toFile(), code.toString());
            return true;
        } catch (IOException e) {
            return false;
        }
    }

    static void unpack(Path zip, Path to) throws IOException {
        try (ZipFile all = new ZipFile(zip.toFile())) {
            for (ZipEntry entry : Collections.list(all.entries())) {
                Path file = to.resolve(entry.getName().replaceFirst("^[^/]*/", "")).normalize(); // GitHub puts everything into one folder
                if (entry.isDirectory() || !file.startsWith(to)) continue;
                Files.createDirectories(file.getParent());
                try (InputStream from = all.getInputStream(entry)) {
                    Files.copy(from, file);
                }
            }
        }
    }

    /** Puts a new version in the place of this one. What was here before is kept, like everything that an AI changes. */
    private static void replace(Path with) throws IOException {
        Path here = new File(HERE, "..").getCanonicalFile().toPath(), before = nextCopy();
        mirror(here, before);
        try {
            mirror(with, here);
        } catch (IOException | UncheckedIOException e) {
            mirror(before, here);
            throw new IOException("This program stays as it was, because a file could not be changed: " + e.getMessage());
        }
    }

    /** Makes the program in one folder the same as the one in another folder. */
    static void mirror(Path from, Path to) throws IOException {
        for (String part : PARTS) {
            for (Path file : filesIn(from.resolve(part))) {
                Path place = to.resolve(from.relativize(file));
                if (Files.exists(place) && Files.mismatch(file, place) < 0) continue;
                Files.createDirectories(place.getParent());
                Files.copy(file, place, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            }
            // An old file between new ones could stop the app from being built
            for (Path file : filesIn(to.resolve(part))) if (!Files.exists(from.resolve(to.relativize(file)))) Files.delete(file);
        }
    }

    /** Without what the running program keeps open: ADB, and the only jar here, because a package starts with every jar that it has. */
    private static List<Path> filesIn(Path place) throws IOException {
        if (!Files.exists(place)) return List.of();
        try (Stream<Path> all = Files.walk(place)) {
            return all.filter(file -> Files.isRegularFile(file) && !file.toString().endsWith(".jar") && !place.relativize(file).startsWith("platform-tools")).toList();
        }
    }

    /**
     * Opens the package for this computer in the browser, for a program that cannot change itself: it is in a folder of the system, or the new one
     * needs more than its files. Linux has two kinds, so there it is the page with all of them.
     */
    private void download() {
        boolean mac = System.getProperty("os.name").startsWith("Mac"), arm = System.getProperty("os.arch").equals("aarch64");
        String file = WINDOWS ? "/download/console-larp-windows.zip" : mac ? "/download/console-larp-mac-" + (arm ? "apple-chip" : "intel") + ".dmg" : "";
        try {
            if (WINDOWS || mac) Desktop.getDesktop().browse(URI.create(RELEASES + file));
            else new ProcessBuilder("xdg-open", RELEASES).start();
            notice("Your browser opens the new version. When it is downloaded, close this one and open the new one instead.");
        } catch (IOException | UnsupportedOperationException e) {
            notice("No browser opened. The new version is on " + RELEASES.substring(8));
        }
    }

    /** Until the click is done, the window keeps showing what was clicked. */
    private void click(Runnable work) {
        clicks.incrementAndGet();
        say("One moment...");
        content.repaint();
        worker.execute(() -> {
            noticeEnd = 0; // It was about the click before this one
            try {
                work.run();
            } finally {
                askAgain = 0;
                clicks.decrementAndGet();
                look();
            }
        });
    }

    /** Until the next look at the TV. */
    private void say(String text) {
        message.setText(text);
        wallpaper.line.setText(text);
        profile.line.setText(text);
        debloat.line.setText(text);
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
            if (look.started()) greet(look);
        }
    }

    private String textFor(Look look) {
        if (!look.installed()) return "Console Larp is not on this TV yet. Click Install.";
        if (used.equals(old) || look.isOld()) return "This TV has an older Console Larp. Click Install to get the new one.";
        if (look.isBehind(Math.max(newest, newestApp))) return "There is a newer Console Larp for this TV. Click Update.";
        if (look.asleep()) return "The TV is asleep. A click on a style wakes it.";
        if (look.isHome()) return "Click a style, and the TV changes at once.";
        if (look.isCustom(look.homeApp())) return "Your own home screen is on. Click a style to bring Console Larp back.";
        if (look.hasOwnHome()) return "The Home button opens your own home screen on this TV. That stays as it is.";
        if (look.onScreen()) return "The Home button still opens the old home screen here. Click a style to change that.";
        return "The normal Android TV is on" + (look.removed().isEmpty() ? "" : ", debloated") + ". Click a style to bring Console Larp back.";
    }

    /** What was told the last time, for an AI that has no window: what is on the TV, or null and why it is not ready. */
    private Look told;
    private String toldText = "";

    private void tell(List<Tv> tvs, String chosen, Look look, String text) {
        told = look;
        toldText = text;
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

    /** Also with what the Debloat page wants to know. */
    private Look askMore() {
        return new Look(adb(30, "-s", used, "shell", MORE_QUESTIONS));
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

    // ---- For an AI (MCP): Claude or ChatGPT starts this program without a window, and asks it to do things ----

    private static final String AI = "console-larp", PROTOCOL = "2026-07-28", ABOUT_IT = "io.modelcontextprotocol/";
    /** Before the one above both sides said hello first. Many still do. */
    private static final List<String> OLD_PROTOCOLS = List.of("2025-11-25", "2025-06-18", "2025-03-26", "2024-11-05");

    /** What the AI gets to know before anything else. */
    private static final String INTRODUCTION = """
            Console Larp changes the home screen of the Android TV of the user. With these tools it can look like anything:
            1. A home screen made only for the user, with any look and any function: new_home, then change_code, add_file and build_app.
            2. New parts and menus in Console Larp itself: find_code, change_code, build_app.
            3. Only a new background: draw_wallpaper, show_wallpaper.
            Work until it is really good: build_app, look with photo_of_tv, try every button with press_keys, and make it better.
            For 1 and 2 the user has to allow changes in the program first. Ask the user when a wish is not clear, and never say that \
            something works before you saw it. Do not use logos, characters, pictures or sounds of others, unless the user gives you their own file for their own TV.""";

    /** The list of what an AI can ask for, in the words of MCP. MENUS and BEHIND become the names of the menus. */
    private static final String TOOLS = """
            [{"name": "tv_status", "title": "Look at the TV",
              "description": "Says whether a TV is connected, which menu it shows, and what the user has to do when something is missing.",
              "inputSchema": {"type": "object", "properties": {}},
              "annotations": {"readOnlyHint": true, "openWorldHint": false}},
             {"name": "show_menu", "title": "Change the menu on the TV",
              "description": "Shows another menu or home screen on the TV, and the Home button opens it from then on. Like a click on a picture in the program.",
              "inputSchema": {"type": "object", "required": ["menu"], "properties": {
                "menu": {"type": "string", "description": "One of these names: MENUS. Or the name of another home screen, tv_status has a list. A new menu that is only in the code: its two numbers, style and colour, like 17 0."}}},
              "annotations": {"readOnlyHint": false, "destructiveHint": false, "idempotentHint": true, "openWorldHint": false}},
             {"name": "draw_wallpaper", "title": "Draw a wallpaper",
              "description": "Turns an SVG into a wallpaper, saves it on this computer, and gives back how it looks behind a menu. The TV stays as it is. Use the viewBox 0 0 1920 1080 and fill all of it. Names and icons lie in front of it, so keep it calm and without text. Gradients, blur and many soft layers look best. Scripts, links and pictures inside of it are not allowed.",
              "inputSchema": {"type": "object", "required": ["name", "svg"], "properties": {
                "name": {"type": "string", "description": "A short name for the file, for example Night sky"},
                "svg": {"type": "string", "description": "The whole SVG"}, BEHIND}},
              "annotations": {"readOnlyHint": false, "destructiveHint": false, "openWorldHint": false}},
             {"name": "show_wallpaper", "title": "Show a wallpaper on the TV",
              "description": "Puts a picture or a GIF behind a menu on the TV, and shows that menu. Gives back how it looks.",
              "inputSchema": {"type": "object", "required": ["picture"], "properties": {
                "picture": {"type": "string", "description": "The path that draw_wallpaper gave, or the path or link of a jpg, png or gif"},
                "only_preview": {"type": "boolean", "description": "true: only show how it would look, the TV stays as it is"}, BEHIND}},
              "annotations": {"readOnlyHint": false, "destructiveHint": false, "idempotentHint": true, "openWorldHint": true}},
             {"name": "remove_wallpaper", "title": "Remove the wallpaper",
              "description": "Takes the wallpaper off the TV, the menu gets its own background back. The picture on the computer stays.",
              "inputSchema": {"type": "object", "properties": {}},
              "annotations": {"readOnlyHint": false, "destructiveHint": true, "idempotentHint": true, "openWorldHint": false}},
             {"name": "photo_of_tv", "title": "Take a photo of the TV",
              "description": "Gives back what the TV shows now. Only works while a home screen is open, not in other apps.",
              "inputSchema": {"type": "object", "properties": {
                "save_for": {"type": "string", "description": "Only for a new menu of Console Larp: its two numbers with a line between them, like 17-0. The photo becomes its picture in the program."}}},
              "annotations": {"readOnlyHint": false, "destructiveHint": false, "openWorldHint": false}},
             {"name": "press_keys", "title": "Press buttons of the remote control",
              "description": "Presses the buttons one after the other while a home screen is open, and gives back how the TV looks after them. Stops when another app opens, and says when the home screen fell over.",
              "inputSchema": {"type": "object", "required": ["keys"], "properties": {
                "keys": {"type": "array", "minItems": 1, "maxItems": 30, "items": {"type": "string", "enum": ["up", "down", "left", "right", "ok", "hold_ok", "back", "home", "menu", "play"]}}}},
              "annotations": {"readOnlyHint": false, "destructiveHint": false, "openWorldHint": false}},
             {"name": "new_home", "title": "Start a home screen of its own",
              "description": "Makes a new home screen that has nothing to do with the menus of Console Larp: an app of its own with a small one that already works, a clock and a row of all apps. Then change anything in it: the look, films, animations, widgets, games, what the buttons do. It gives back its code.",
              "inputSchema": {"type": "object", "required": ["name"], "properties": {
                "name": {"type": "string", "description": "What the user will see as its name, for example Castle"}}},
              "annotations": {"readOnlyHint": false, "destructiveHint": false, "openWorldHint": false}},
             {"name": "add_file", "title": "Add a picture, a film, a sound or a font",
              "description": "Puts a file into the code, from an SVG that you write or from a file of the user. In folders of res the names have only small letters, numbers and _.",
              "inputSchema": {"type": "object", "required": ["file"], "properties": {
                "file": {"type": "string", "description": "Where it goes, for example homes/castle/app/src/main/res/drawable-nodpi/background.png or homes/castle/app/src/main/assets/loop.mp4"},
                "svg": {"type": "string", "description": "A whole SVG that becomes a png or a jpg. What it does not fill is transparent in a png."},
                "wide": {"type": "integer", "minimum": 16, "maximum": 3840, "description": "Only with svg, 1920 when it is left out"},
                "high": {"type": "integer", "minimum": 16, "maximum": 2160, "description": "Only with svg, 1080 when it is left out"},
                "from": {"type": "string", "description": "Instead of svg: the path of a file on this computer, or the link of a picture"}}},
              "annotations": {"readOnlyHint": false, "destructiveHint": true, "openWorldHint": true}},
             {"name": "find_code", "title": "Search the code",
              "description": "Without a text: all files, what each is for, and how new things are added. With a text: every line that has it.",
              "inputSchema": {"type": "object", "properties": {
                "text": {"type": "string", "description": "What to look for, capital letters do not matter"},
                "folder": {"type": "string", "description": "Only look in here, for example homes/castle or pc"}}},
              "annotations": {"readOnlyHint": true, "openWorldHint": false}},
             {"name": "read_code", "title": "Read the code",
              "description": "Gives back lines of one file.",
              "inputSchema": {"type": "object", "required": ["file"], "properties": {
                "file": {"type": "string", "description": "A path that find_code gave"},
                "from": {"type": "integer", "description": "The first line, 1 when it is left out"},
                "lines": {"type": "integer", "description": "How many, 300 when it is left out, 600 at most"}}},
              "annotations": {"readOnlyHint": true, "openWorldHint": false}},
             {"name": "change_code", "title": "Change the code",
              "description": "Replaces pieces of text in one file, or makes a new file. All changes of one call are done, or none. The file from before is kept, the answer says where.",
              "inputSchema": {"type": "object", "required": ["file", "changes"], "properties": {
                "file": {"type": "string", "description": "A path that find_code gave, or a new one next to it"},
                "changes": {"type": "array", "minItems": 1, "items": {"type": "object", "required": ["old", "new"], "properties": {
                  "old": {"type": "string", "description": "The text as it is now, long enough to be there only once. Empty for a new file, or to write the whole file anew."},
                  "new": {"type": "string", "description": "What comes in its place"}}}}}},
              "annotations": {"readOnlyHint": false, "destructiveHint": true, "openWorldHint": false}},
             {"name": "build_app", "title": "Build the app and put it on the TV",
              "description": "Makes an app for the TV out of the code, installs it, opens it and watches whether it runs. Gives back the mistakes. An app that falls over is taken off again, and the TV is as before. The first time takes some minutes: when it says that it is not done yet, call it again.",
              "inputSchema": {"type": "object", "properties": {
                "home": {"type": "string", "description": "The folder name of a home screen from new_home, for example castle. When it is left out: Console Larp itself."}}},
              "annotations": {"readOnlyHint": false, "destructiveHint": false, "openWorldHint": true}},
             {"name": "photo_of_program", "title": "Look at the window of the computer program",
              "description": "Draws the window of Console Larp on the computer as it is in the code now, without opening it. For checking changes of pc/ConsoleLarp.java.",
              "inputSchema": {"type": "object", "properties": {
                "page": {"type": "string", "description": "The name of a page (main, wallpaper, ai, help or a new one) or of a category on the main page, for example Custom"}}},
              "annotations": {"readOnlyHint": true, "openWorldHint": false}}]""";

    /** What everything with a wallpaper can be asked. */
    private static final String BEHIND = """
            "menu": {"type": "string", "enum": [NAMES], "description": "The menu in front of it. When it is left out: the one on the TV, or the first one"},
                "dark": {"type": "integer", "minimum": 0, "maximum": 90, "description": "How much darker it gets, in percent, so that the menu can be read. 40 when it is left out. Behind the white menu it gets brighter instead."},
                "height": {"type": "integer", "minimum": -100, "maximum": 100, "description": "Which part of it is seen: 100 the upper one, -100 the lower one, 0 the middle"}""";

    private static final String NEW_MENU = """
            Everything can be changed, and new files and folders are fine. A new part of the app on the TV: a class next to the others, opened from HomeActivity. \
            A new part of the program for the computer: a page or a category in pc/ConsoleLarp.java, it has to stay one file, photo_of_program shows it. \
            A look that has nothing to do with these menus is easier with new_home.
            A new menu is a class that extends Menu and puts its apps into "lines". It also needs: its number in HomeActivity (COLOURS and showStyle), \
            its three sounds in Sounds (those of another menu are fine), the number of all menus in the trophy (RULES in Facts, trophy_styles_about in strings.xml), \
            and a line in CATEGORIES of pc/ConsoleLarp.java with a picture. First build_app, show_menu with its two numbers and photo_of_tv with save_for, \
            and then the line in CATEGORIES, because the program does not start without the picture.
            It is all plain Java for Android 7 and newer without libraries, and it has to work with the arrows, OK and Back of a remote control.""";

    /** @param picture may be null */
    record Answer(String text, BufferedImage picture) {
    }

    /** Answers until the AI closes the connection. One message is one line in both directions. */
    static void serve(InputStream from, PrintStream to) throws IOException {
        // What takes long is done beside it, one after the other. The program itself is only made when somebody needs it
        ExecutorService hands = Executors.newSingleThreadExecutor();
        ConsoleLarp[] program = new ConsoleLarp[1];
        BufferedReader lines = new BufferedReader(new InputStreamReader(from, StandardCharsets.UTF_8));
        for (String line; (line = lines.readLine()) != null; ) {
            if (line.isBlank()) continue;
            Map<String, Object> call, wish, about;
            try {
                call = Json.map(Json.read(line));
                wish = Json.map(call.get("params"));
                about = Json.map(wish.get("_meta"));
            } catch (IOException e) {
                answer(to, null, "error", Json.of("code", -32700, "message", e.getMessage()));
                continue;
            }
            Object id = call.get("id"), protocol = about.get(ABOUT_IT + "protocolVersion");
            if (id == null) continue; // Only news, nobody waits for an answer
            boolean isNew = protocol != null;
            if (isNew && !protocol.equals(PROTOCOL)) {
                answer(to, id, "error", Json.of("code", -32022, "message", "Unsupported protocol version",
                        "data", Json.of("supported", List.of(PROTOCOL), "requested", protocol)));
                continue;
            }
            Map<String, Object> us = Json.of("name", AI, "title", "Console Larp", "version", VERSION), can = Json.of("tools", Json.of());
            switch (String.valueOf(call.get("method"))) {
                case "initialize" -> {
                    Object asked = wish.get("protocolVersion");
                    answer(to, id, "result", Json.of("protocolVersion", OLD_PROTOCOLS.contains(asked) ? asked : OLD_PROTOCOLS.get(0),
                            "capabilities", can, "serverInfo", us, "instructions", INTRODUCTION));
                }
                case "server/discover" -> answer(to, id, "result", complete(true, us, Json.of("supportedVersions", List.of(PROTOCOL),
                        "capabilities", can, "instructions", INTRODUCTION, "ttlMs", 3600000, "cacheScope", "private")));
                case "tools/list" -> {
                    Map<String, Object> list = Json.of("tools", tools());
                    if (isNew) list.putAll(Json.of("ttlMs", 3600000, "cacheScope", "private"));
                    answer(to, id, "result", complete(isNew, us, list));
                }
                case "tools/call" -> hands.execute(() -> {
                    Map<String, Object> result;
                    try {
                        if (program[0] == null) program[0] = new ConsoleLarp();
                        result = result(program[0].act(String.valueOf(wish.get("name")), Json.map(wish.get("arguments"))));
                    } catch (IOException | RuntimeException | Error e) {
                        // The AI reads this and can try something else. Without any answer it would wait for ever, also after an Error
                        result = result(new Answer(e instanceof IOException ? e.getMessage() : "This did not work: " + e, null));
                        result.put("isError", true);
                    }
                    answer(to, id, "result", complete(isNew, us, result));
                });
                case "ping" -> answer(to, id, "result", Json.of());
                default -> answer(to, id, "error", Json.of("code", -32601, "message", "There is no " + call.get("method") + " here."));
            }
        }
        hands.shutdown();
        try {
            hands.awaitTermination(10, TimeUnit.SECONDS);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private static void answer(PrintStream to, Object id, String kind, Object what) {
        String line = Json.write(Json.of("jsonrpc", "2.0", "id", id, kind, what), false);
        synchronized (to) {
            to.print(line + "\n");
            to.flush();
        }
    }

    /** What newer programs want to see in every answer. */
    private static Map<String, Object> complete(boolean isNew, Map<String, Object> us, Map<String, Object> result) {
        if (isNew) result.putAll(Json.of("resultType", "complete", "_meta", Json.of(ABOUT_IT + "serverInfo", us)));
        return result;
    }

    private static Map<String, Object> result(Answer answer) {
        List<Object> parts = new ArrayList<>(List.of(Json.of("type", "text", "text", answer.text)));
        if (answer.picture != null) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try {
                ImageIO.write(answer.picture, "jpg", bytes);
            } catch (IOException e) {
                throw new UncheckedIOException(e); // There is no file that could be missing
            }
            parts.add(Json.of("type", "image", "data", Base64.getEncoder().encodeToString(bytes.toByteArray()), "mimeType", "image/jpeg"));
        }
        return Json.of("content", parts);
    }

    static List<?> tools() throws IOException {
        String behind = String.join(", ", versions().filter(ConsoleLarp::takesWallpaper).map(version -> Json.write(nameOf(version), false)).toList());
        String menus = String.join("; ", versions().map(ConsoleLarp::nameOf).toList());
        return (List<?>) Json.read(TOOLS.replace("MENUS", menus).replace("BEHIND", BEHIND.replace("NAMES", behind)));
    }

    private static Stream<Version> versions() {
        return CATEGORIES.stream().flatMap(category -> category.versions.stream());
    }

    /** Different for every version, for example "Xbox One interface 2020, Blue". */
    private static String nameOf(Version version) {
        return version.title + (version.note.isEmpty() ? "" : " " + version.note) + (version.colourName.isEmpty() ? "" : ", " + version.colourName);
    }

    private Answer act(String tool, Map<String, Object> wish) throws IOException {
        clicks.set(1); // Like a click that never ends: nothing else happens on the TV beside it
        patience = 30; // The programs of an AI often give up after a minute
        noticeEnd = 0;
        Answer answer = switch (tool) {
            case "tv_status" -> {
                Look tv;
                try {
                    tv = tv();
                } catch (IOException e) {
                    yield new Answer(e.getMessage(), null); // Here this is the answer, not a mistake
                }
                List<String> others = ownApps(tv).stream().map(app -> app.name + (app.id.equals(tv.openHome()) ? " (on the screen now)" : "")).toList();
                String shown = versions().filter(version -> version.key().equals(tv.style())).map(ConsoleLarp::nameOf).findFirst().orElse(tv.style());
                yield new Answer(settings.get("name", "The TV") + " is connected. " + textFor(tv) + (tv.installed() && !shown.isEmpty()
                        ? "\nMenu: " + shown + (tv.onScreen() ? ", on the screen now" : ", not on the screen now")
                        + "\nWallpaper: " + (tv.hasWallpaper() ? "yes" : "no") : "")
                        + (others.isEmpty() ? "" : "\nOther home screens: " + String.join("; ", others)), null);
            }
            case "show_menu" -> {
                String menu = word(wish, "menu", null).strip();
                Own app = ownApps(tv()).stream().filter(each -> menu.equalsIgnoreCase(each.name) || menu.equalsIgnoreCase(each.id)).findFirst().orElse(null);
                if (app != null) {
                    showOwn(app, ask());
                    yield new Answer("The TV shows it now, and the Home button opens it.", null);
                }
                String key = versions().filter(version -> nameOf(version).equalsIgnoreCase(menu)).map(Version::key).findFirst().orElse(menu);
                if (!key.matches("\\d{1,3} \\d{1,3}")) throw new IOException("There is no menu with this name. The names are in the description of this tool, those of other home screens in tv_status.");
                ourTv();
                if (!openMenu("--ei style " + key.replace(" ", " --ei colour "), key) && System.currentTimeMillis() > noticeEnd) {
                    boolean isOurs = versions().anyMatch(version -> version.key().equals(key));
                    if (!isOurs) old = null; // The app is not too old, this menu does not exist
                    throw new IOException("The app on the TV does not have this menu. " + (isOurs ? "The user can click Install in the program." : "After a change of the code build_app brings it there."));
                }
                yield new Answer("The TV shows it now.", null);
            }
            case "draw_wallpaper" -> {
                String name = word(wish, "name", null).strip();
                askForName(name);
                BufferedImage picture = draw(word(wish, "svg", null), 1920, 1080);
                Path folder = Files.createDirectories(APPS.toPath().resolveSibling("wallpapers"));
                File file = folder.resolve(name + ".png").toFile();
                for (int i = 2; file.exists(); i++) file = folder.resolve(name + " " + i + ".png").toFile();
                ImageIO.write(picture, "png", file);
                yield behind(file, wish, "It is saved: " + file.getPath() + "\nThis is how it looks behind the menu. show_wallpaper puts it on the TV.");
            }
            case "show_wallpaper" -> {
                File file = find(word(wish, "picture", null));
                if (Boolean.TRUE.equals(wish.get("only_preview"))) yield behind(file, wish, "This is how it would look, the TV did not change.");
                Answer seen = behind(file, wish, "The TV shows it now.");
                Look tv = ourTv();
                int dark = number(wish, "dark", 40, 0, 90), height = number(wish, "height", 0, -100, 100);
                showWallpaper(file, menuFor(wish, tv), dark, height);
                if (old != null) throw new IOException("The Console Larp on the TV is an older one without wallpapers. The user can click Install in the program.");
                // The page in the program goes on with this one
                settings.put("wallpaper", file.getPath());
                settings.putInt("dark", dark);
                settings.putInt("height", height);
                yield seen;
            }
            case "remove_wallpaper" -> {
                ourTv();
                removeWallpaper();
                yield new Answer("The menu has its own background again.", null);
            }
            case "photo_of_tv" -> {
                String picture = word(wish, "save_for", "");
                if (!picture.matches("(\\d{1,3}-\\d{1,3})?")) throw new IOException("save_for has to look like 17-0.");
                if (!picture.isEmpty()) askForCode();
                String app = homeOnScreen();
                pause(2000); // A menu that was opened just now still moves in
                BufferedImage photo = photo(File.createTempFile("console-larp", ".png"));
                if (photo == null) throw new IOException("The TV did not give a photo.");
                if (!picture.isEmpty() && !app.equals(APP)) throw new IOException("save_for is only for the menus of Console Larp.");
                if (!picture.isEmpty()) ImageIO.write(sized(photo, 800, 450), "jpg", new File(HERE, "pictures/" + picture + ".jpg"));
                yield new Answer(picture.isEmpty() ? "The TV now:" : "It is saved as the picture of this menu.", sized(photo, 960, 540));
            }
            case "press_keys" -> press(wish.get("keys"));
            case "new_home" -> {
                askForCode();
                yield new Answer(newHome(word(wish, "name", null).strip()), null);
            }
            case "add_file" -> {
                askForCode();
                yield new Answer(addFile(wish), null);
            }
            case "photo_of_program" -> {
                String page = word(wish, "page", "main");
                File picture = File.createTempFile("console-larp", ".png");
                try {
                    tryOut(HERE, new File(HERE, "ConsoleLarp.java").getPath(), page, picture.getPath());
                    yield new Answer("The window with " + page + ":", ImageIO.read(picture));
                } finally {
                    picture.delete();
                }
            }
            case "find_code" -> new Answer(search(word(wish, "text", ""), word(wish, "folder", "")), null);
            case "read_code" -> {
                List<String> lines = Files.readAllLines(code(word(wish, "file", null), TEXTS).toPath());
                int from = number(wish, "from", 1, 1, Math.max(1, lines.size())), to = Math.min(lines.size(), from - 1 + number(wish, "lines", 300, 1, 600));
                StringBuilder text = new StringBuilder("Lines " + from + " to " + to + " of " + lines.size() + ". The number in front is not a part of the line.\n");
                for (int i = from; i <= to; i++) text.append(i).append('\t').append(lines.get(i - 1)).append('\n');
                yield new Answer(text.toString(), null);
            }
            case "change_code" -> {
                askForCode();
                yield new Answer(change(word(wish, "file", null), wish.get("changes")), null);
            }
            case "build_app" -> {
                askForCode();
                yield new Answer(build(word(wish, "home", "")), null);
            }
            default -> throw new IOException("There is no tool with the name " + tool + ".");
        };
        if (System.currentTimeMillis() < noticeEnd) throw new IOException(notice); // What the window would have said
        return answer;
    }

    /** @param instead what to take when it is left out, or null when it is needed */
    private static String word(Map<String, Object> wish, String name, String instead) throws IOException {
        Object word = wish.getOrDefault(name, instead);
        if (word instanceof String text) return text;
        throw new IOException("\"" + name + "\" is missing, it has to be a text.");
    }

    private static int number(Map<String, Object> wish, String name, int instead, int least, int most) throws IOException {
        Object number = wish.getOrDefault(name, instead);
        if (number instanceof Number value) return Math.max(least, Math.min(most, value.intValue()));
        throw new IOException("\"" + name + "\" has to be a number.");
    }

    /** What is on the TV. Without one that is ready the AI reads what the user has to do. */
    private Look tv() throws IOException {
        used = settings.get("address", ""); // Another one may have been clicked in the window
        askAgain = 0; // An AI asks only now and then, so it always gets everything fresh
        if (adb != null && told == null) {
            startAdb();
            if (used.contains(":")) adb(5, "connect", used);
        }
        look();
        if (told == null) throw new IOException(toldText);
        return told;
    }

    private Look ourTv() throws IOException {
        Look tv = tv();
        if (tv.installed()) return tv;
        throw new IOException("Console Larp is not on this TV yet. The user can click Install in the program.");
    }

    /** The home screen that is open now. What somebody does in other apps is not for an AI. */
    private String homeOnScreen() throws IOException {
        String app = tv().openHome();
        if (app.isEmpty()) throw new IOException("No home screen is open on the TV now, show_menu opens one.");
        return app;
    }

    private static final Map<String, String> KEYS = Map.of("up", "DPAD_UP", "down", "DPAD_DOWN", "left", "DPAD_LEFT", "right", "DPAD_RIGHT",
            "ok", "DPAD_CENTER", "hold_ok", "DPAD_CENTER", "back", "BACK", "home", "HOME", "menu", "MENU", "play", "MEDIA_PLAY_PAUSE");

    private Answer press(Object keys) throws IOException {
        if (!(keys instanceof List<?> list) || list.isEmpty() || list.size() > 30 || !KEYS.keySet().containsAll(list)) {
            throw new IOException("\"keys\" has to be a list of 1 to 30 of these: " + String.join(", ", new TreeSet<>(KEYS.keySet())));
        }
        String app = homeOnScreen(), since = timeOnTv();
        int done = 0;
        for (Object key : list) {
            shell("input keyevent " + (key.equals("hold_ok") ? "--longpress " : "") + "KEYCODE_" + KEYS.get((String) key));
            done++;
            if (done < list.size() && !ask().onScreen(app)) break; // The next ones are not for that app
        }
        pause(1500);
        String crash = crash(app, since);
        if (!crash.isEmpty()) throw new IOException("The home screen fell over:\n" + crash);
        Look tv = ask();
        if (!tv.onScreen(app)) {
            Matcher other = Pattern.compile(" ([\\w.]+)/").matcher(tv.get("screen"));
            return new Answer("Another app is open after " + done + " of the buttons" + (other.find() ? ": " + other.group(1) : "") + ". show_menu brings the home screen back.", null);
        }
        BufferedImage photo = photo(File.createTempFile("console-larp", ".png"));
        return new Answer("After the buttons:", photo == null ? null : sized(photo, 960, 540));
    }

    private String timeOnTv() {
        return shell("date '+%m-%d %H:%M:%S.000'");
    }

    /** Why an app fell over since then, or an empty text when it did not. */
    private String crash(String app, String since) {
        String log = shell("logcat -b crash -d -v raw -T '" + since + "'");
        int at = log.indexOf("Process: " + app + ",");
        return at < 0 ? "" : log.substring(at).lines().limit(30).collect(Collectors.joining("\n"));
    }

    /**
     * Puts an app on the TV and watches how it starts. One that falls over goes off again, or else the TV would have a home screen that never opens.
     *
     * @param tv how it was before
     */
    private void putSafely(File app, String id, Look tv) throws IOException {
        File before = File.createTempFile("console-larp", ".apk");
        try {
            boolean there = tv.has("all", id);
            if (there) adb(300, "-s", used, "pull", shell("pm path " + id).replaceFirst("(?s)^package:(\\S+).*", "$1"), before.getPath());
            if (there && before.length() == 0) throw new IOException("Nothing was changed on the TV, because the app that is there now could not be copied first.");
            String since = timeOnTv();
            if (!put(app)) throw new IOException(notice);
            boolean open = openOwn(Own.of(id, true, false));
            pause(5000);
            String crash = crash(id, since);
            if (open && crash.isEmpty() && ask().onScreen(id)) return;
            if (there) adb(300, "-s", used, "install", "-r", "-d", before.getPath());
            else shell("pm uninstall " + id);
            // Android forgets a home screen that fell over a few times and asks which one to use, so there may be none
            String home = Stream.of(tv.homeApp(), tv.openHome(), id).map(tv::homeOf).filter(page -> !page.isEmpty()).findFirst().orElse("");
            if (!home.isEmpty()) shell("cmd package set-home-activity '" + home + "'");
            shell("am start " + HOME);
            throw new IOException("It could be built, but it does not run. The TV has what it had before.\n" + (crash.isEmpty() ? "It did not stay on the screen." : crash));
        } finally {
            before.delete();
        }
    }

    private Version menuFor(Map<String, Object> wish, Look tv) throws IOException {
        String name = word(wish, "menu", "");
        List<Version> open = versions().filter(ConsoleLarp::takesWallpaper).toList();
        for (Version version : open) {
            if (nameOf(version).equalsIgnoreCase(name) || name.isEmpty() && tv != null && tv.style().equals(version.key())) return version;
        }
        if (name.isEmpty()) return open.get(0);
        throw new IOException("Only these menus take a wallpaper: " + String.join("; ", open.stream().map(ConsoleLarp::nameOf).toList()));
    }

    /** How a wallpaper looks behind a menu. */
    private Answer behind(File file, Map<String, Object> wish, String text) throws IOException {
        BufferedImage frame = open(file);
        if (frame == null) throw new IOException("This picture cannot be opened.");
        Version menu = menuFor(wish, told);
        return new Answer(text + "\nMenu: " + nameOf(menu), preview(frame, front(menu), isWhite(menu),
                number(wish, "dark", 40, 0, 90), number(wish, "height", 0, -100, 100), 960, 540));
    }

    private static BufferedImage sized(BufferedImage picture, int wide, int high) {
        BufferedImage small = new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB);
        Graphics2D canvas = smooth(small.createGraphics());
        canvas.drawImage(picture.getScaledInstance(wide, high, Image.SCALE_AREA_AVERAGING), 0, 0, null);
        canvas.dispose();
        return small;
    }

    /** Everything that a drawing may be made of. What could load or start something is left out on purpose. */
    private static final Set<String> SHAPES = Set.of("svg", "g", "defs", "title", "desc", "symbol", "use", "path", "rect", "circle", "ellipse", "line",
            "polyline", "polygon", "text", "tspan", "linearGradient", "radialGradient", "stop", "pattern", "clipPath", "mask", "marker", "filter", "style");
    private static final Pattern LOADS = Pattern.compile("(?i)url\\(\\s*['\"]?\\s*[^#'\"\\s]|image-set|@import|src\\(|\\\\");

    /** An SVG in the size of a TV, that only draws and loads nothing. */
    static String safe(String svg, int wide, int high) throws IOException {
        // AIs forget these often
        if (!svg.contains("xmlns=")) svg = svg.replaceFirst("<svg", "<svg xmlns=\"http://www.w3.org/2000/svg\"");
        if (svg.contains("xlink:") && !svg.contains("xmlns:xlink")) svg = svg.replaceFirst("<svg", "<svg xmlns:xlink=\"http://www.w3.org/1999/xlink\"");
        try {
            DocumentBuilderFactory factory = DocumentBuilderFactory.newInstance();
            factory.setFeature("http://apache.org/xml/features/disallow-doctype-decl", true);
            factory.setNamespaceAware(true);
            DocumentBuilder reader = factory.newDocumentBuilder();
            reader.setErrorHandler(null);
            Element drawing = reader.parse(new InputSource(new StringReader(svg))).getDocumentElement();
            if (!drawing.getNodeName().equals("svg")) throw new IOException("It has to start with <svg>.");
            check(drawing);
            NodeList parts = drawing.getElementsByTagName("*");
            for (int i = 0; i < parts.getLength(); i++) check((Element) parts.item(i));
            if (drawing.getAttribute("viewBox").isEmpty()) drawing.setAttribute("viewBox", "0 0 " + wide + " " + high);
            drawing.setAttribute("width", String.valueOf(wide));
            drawing.setAttribute("height", String.valueOf(high));
            drawing.setAttribute("preserveAspectRatio", "xMidYMid slice");
            StringWriter text = new StringWriter();
            TransformerFactory.newInstance().newTransformer().transform(new DOMSource(drawing), new StreamResult(text));
            return text.toString();
        } catch (SAXException | ParserConfigurationException | TransformerException e) {
            throw new IOException("The SVG is broken: " + e.getMessage());
        }
    }

    private static void check(Element part) throws IOException {
        String name = part.getNodeName();
        if (!SHAPES.contains(name) && !name.matches("fe[A-Z][A-Za-z]*") || name.equals("feImage")) throw new IOException("<" + name + "> is not allowed in a wallpaper.");
        if (name.equals("style") && LOADS.matcher(part.getTextContent()).find()) throw new IOException("A wallpaper cannot load other files.");
        for (int i = 0; i < part.getAttributes().getLength(); i++) {
            Node about = part.getAttributes().item(i);
            String value = about.getNodeValue();
            if (about.getNodeName().toLowerCase(Locale.ROOT).startsWith("on") || LOADS.matcher(value).find()
                    || about.getNodeName().endsWith("href") && !value.startsWith("#")) {
                throw new IOException(about.getNodeName() + "=\"" + value + "\" is not allowed in a wallpaper.");
            }
        }
    }

    /** Makes a picture out of an SVG, with a browser that is on this computer. It opens no window and stays offline. */
    private static BufferedImage draw(String svg, int wide, int high) throws IOException {
        String drawing = safe(svg, wide, high);
        Path work = Files.createTempDirectory("console-larp");
        File file = work.resolve("drawing.png").toFile();
        try {
            Path from = Files.writeString(work.resolve("drawing.svg"), drawing);
            // A browser has no very small windows, so the rest is cut off
            String size = Math.max(600, wide) + "," + Math.max(600, high);
            for (String browser : browsers()) {
                run(40, browser, "--headless", "--disable-gpu", "--no-first-run", "--hide-scrollbars", "--force-device-scale-factor=1", "--window-size=" + size,
                        "--default-background-color=00000000", "--host-resolver-rules=MAP * ~NOTFOUND", "--user-data-dir=" + work.resolve("browser"),
                        "--screenshot=" + file.getAbsolutePath(), from.toUri().toString());
                if (file.isFile()) return ImageIO.read(file).getSubimage(0, 0, wide, high);
            }
        } finally {
            clean(work);
        }
        throw new IOException("This needs Google Chrome or Microsoft Edge on the computer. A finished picture works without them, give its path to show_wallpaper.");
    }

    private static List<String> browsers() {
        List<String> places = new ArrayList<>();
        if (WINDOWS) {
            for (String browser : new String[]{"Google/Chrome/Application/chrome.exe", "Microsoft/Edge/Application/msedge.exe", "BraveSoftware/Brave-Browser/Application/brave.exe"}) {
                for (String folder : new String[]{"ProgramFiles", "ProgramFiles(x86)", "LOCALAPPDATA"}) places.add(System.getenv(folder) + "/" + browser);
            }
        } else {
            for (String name : new String[]{"Google Chrome", "Microsoft Edge", "Brave Browser", "Chromium"}) places.add("/Applications/" + name + ".app/Contents/MacOS/" + name);
            for (String folder : System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)) {
                for (String name : new String[]{"google-chrome", "chromium", "chromium-browser", "microsoft-edge", "brave-browser"}) places.add(folder + "/" + name);
            }
        }
        return places.stream().filter(place -> new File(place).isFile()).toList();
    }

    /** Deletes a folder of ours in the temporary files. What is still in use stays, the system cleans that up. */
    private static void clean(Path folder) {
        try (Stream<Path> all = Files.walk(folder)) {
            for (Path path : all.sorted(Comparator.reverseOrder()).toList()) path.toFile().delete();
        } catch (IOException | UncheckedIOException e) {
            // It is only rubbish
        }
    }

    /** The user decides in the window whether an AI may change this program. */
    private void askForCode() throws IOException {
        if (!settings.getBoolean("code", false)) {
            throw new IOException("The user has not allowed this yet. In the Console Larp program on this computer: click AI, and switch on \"" + MAY_CHANGE + "\".");
        }
    }

    private static final String MAY_CHANGE = "May change everything";
    /** The home screens that an AI makes here. They are not in the folder of Console Larp, so they never get into it by accident. */
    private static final File HOMES = new File(APPS.getParentFile(), "homes");
    /** What an AI can read and write, and what it can only copy. */
    static final String TEXTS = "java|xml|frag|vert|glsl|json|txt|csv|html|css|js|gradle", MEDIA = "png|jpg|gif|webp|mp4|webm|ogg|mp3|wav|ttf|otf";

    /**
     * A file of the code. Everything else on this computer is out of reach, also with a link or with dots in the path.
     *
     * @param kinds the endings it may have
     */
    static File code(String name, String kinds) throws IOException {
        boolean own = name.startsWith("homes/");
        File home = (own ? HOMES.getParentFile() : new File(HERE, "..")).getCanonicalFile(), file = new File(home, name).getCanonicalFile();
        String inside = file.toPath().startsWith(home.toPath()) ? home.toPath().relativize(file.toPath()).toString().replace('\\', '/') : "";
        if (inside.matches("(" + (own ? "homes/[a-z0-9]+/app/(src/[\\w./-]+|build)" : "(app/src|pc|tests)/[\\w./-]+|app/build") + ")\\.(" + kinds + ")")) return file;
        throw new IOException("Only the code of Console Larp and of the home screens that were made here can be opened, find_code has a list of it. "
                + "The names have no spaces and no accents, and they end with one of these: " + kinds.replace("|", ", "));
    }

    /** The folder of a home screen that was made here. */
    private static File homeFolder(String name) throws IOException {
        File folder = new File(HOMES, name);
        if (name.matches("[a-z0-9]+") && folder.isDirectory()) return folder;
        String[] all = HOMES.list();
        throw new IOException("There is no home screen in the folder homes/" + name + ". " + (all == null || all.length == 0 ? "new_home makes one." : "There are: " + String.join(", ", all)));
    }

    /** Makes a small home screen that already works, out of the folder "home" next to this program. */
    private static String newHome(String name) throws IOException {
        askForName(name);
        // Android wants names of small letters, and not one of the words of Java
        String id = Normalizer.normalize(name, Normalizer.Form.NFD).toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9]", "");
        if (!id.matches("[a-z].*") || SourceVersion.isKeyword(id)) id = "home" + id;
        File folder = new File(HOMES, id), project = new File(HERE, "..");
        if (folder.exists()) throw new IOException("There is already one in homes/" + id + ". Change that one, or take another name.");

        Path code = folder.toPath().resolve("app/src/main");
        Files.createDirectories(folder.toPath().resolve("gradle/wrapper"));
        // Everything that builds Console Larp also builds this one
        for (String file : new String[]{"settings.gradle", "gradle.properties", "gradlew", "gradlew.bat", "gradle/wrapper/gradle-wrapper.jar", "gradle/wrapper/gradle-wrapper.properties"}) {
            Files.copy(new File(project, file).toPath(), folder.toPath().resolve(file), StandardCopyOption.COPY_ATTRIBUTES);
        }
        Map<String, Path> parts = Map.of("build.gradle", folder.toPath().resolve("app/build.gradle"), "AndroidManifest.xml", code.resolve("AndroidManifest.xml"),
                "icon.xml", code.resolve("res/drawable/icon.xml"), "Home.java", code.resolve("java/own/" + id + "/Home.java"));
        for (Map.Entry<String, Path> part : parts.entrySet()) {
            Files.createDirectories(part.getValue().getParent());
            Files.writeString(part.getValue(), Files.readString(new File(HERE, "home/" + part.getKey()).toPath()).replace("own.name", "own." + id).replace("\"NAME\"", "\"" + name + "\""));
        }
        String home = "homes/" + id + "/app/src/main/";
        return name + " is there. build_app with home " + id + " puts it on the TV as it is, and that already works. After that it is on the page Custom of the program too.\n"
                + "Change whatever the wish needs, also all of it: the look, the kinds of lists, films (assets and MediaPlayer), sounds, pages for settings, a job for every button. "
                + "More classes and libraries (app/build.gradle) are fine.\n"
                + "Pictures and films: add_file. " + home + "res/drawable-nodpi/background.png is used as the background when it is there.\n"
                + "It has to work with a remote control only, on Android 7 and newer, and on a weak TV: load pictures beside the main thread, and make nothing new in onDraw that is big.\n\n"
                + home + "AndroidManifest.xml has its name and permissions.\n" + home + "java/own/" + id + "/Home.java is all of its code:\n\n" + Files.readString(parts.get("Home.java"));
    }

    private static void askForName(String name) throws IOException {
        if (!name.matches("[\\p{L}\\p{N}][\\p{L}\\p{N} _-]{0,39}")) throw new IOException("The name can have up to 40 letters, numbers and spaces.");
    }

    private static String addFile(Map<String, Object> wish) throws IOException {
        File file = code(word(wish, "file", null), MEDIA);
        String svg = word(wish, "svg", ""), from = word(wish, "from", "").replace("\"", ""), ending = endingOf(file);
        if (svg.isEmpty() == from.isEmpty()) throw new IOException("It needs either svg or from.");
        File source;
        if (svg.isEmpty()) {
            source = from.matches("(?i)https?://.*") ? download(from) : new File(from);
            if (!source.isFile()) throw new IOException("There is no such file on this computer.");
            if (!endingOf(source).equals(ending)) throw new IOException("This file ends with " + endingOf(source) + ", so \"file\" has to end the same way.");
            if (source.length() > MOST_BYTES) throw new IOException("This file is too big, 100 MB is the most.");
        } else {
            if (!ending.matches("png|jpg")) throw new IOException("An SVG can become a png or a jpg.");
            source = File.createTempFile("console-larp", "." + ending);
            BufferedImage picture = draw(svg, number(wish, "wide", 1920, 16, 3840), number(wish, "high", 1080, 16, 2160));
            ImageIO.write(ending.equals("jpg") ? sized(picture, picture.getWidth(), picture.getHeight()) : picture, ending, source);
        }
        String kept = keepOld(file);
        Files.createDirectories(file.toPath().getParent());
        Files.copy(source.toPath(), file.toPath(), StandardCopyOption.REPLACE_EXISTING);
        if (!svg.isEmpty()) source.delete();
        return "The file is there." + kept;
    }

    private static String endingOf(File file) {
        return file.getName().replaceFirst(".*\\.", "").toLowerCase(Locale.ROOT).replace("jpeg", "jpg");
    }

    /** A new folder for code that gets changed now. */
    private static Path nextCopy() {
        return APPS.toPath().resolveSibling("code").resolve(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd HH-mm-ss-SSS")));
    }

    /** Copies a file away before an AI changes it. */
    private static String keepOld(File file) throws IOException {
        Path here = HERE.getCanonicalFile().toPath();
        if (file.toPath().startsWith(here.getParent()) && !Files.isWritable(here)) {
            throw new IOException("Nothing was changed, because Console Larp is in a folder where nothing may be changed. The user has to move it, for example to Documents.");
        }
        if (!file.exists()) return "";
        Path copy = nextCopy().resolve(file.getName());
        Files.createDirectories(copy.getParent());
        Files.copy(file.toPath(), copy);
        return " The one from before is " + copy + ".";
    }

    private static String search(String text, String folder) throws IOException {
        Path project = new File(HERE, "..").getCanonicalFile().toPath();
        List<Path> places = new ArrayList<>(List.of(project.resolve("app/src"), project.resolve("pc"), project.resolve("tests")));
        String[] homes = HOMES.list();
        if (homes != null) for (String home : homes) places.add(0, HOMES.getCanonicalFile().toPath().resolve(home).resolve("app/src"));
        List<Path> files = new ArrayList<>();
        // The names of pictures and sounds would be a long list, so only when somebody asks for one folder
        String kinds = folder.isEmpty() || !text.isEmpty() ? TEXTS : TEXTS + "|" + MEDIA;
        for (Path place : places) {
            if (!Files.isDirectory(place)) continue;
            try (Stream<Path> all = Files.walk(place)) {
                files.addAll(all.filter(file -> file.toString().matches(".*\\.(" + kinds + ")")).sorted().toList());
            }
        }
        if (files.size() < 5) throw new IOException("The code of the app is not on this computer. It is at https://github.com/Fish0969/Console-Larp, the program in its folder pc can change it.");
        List<String> found = new ArrayList<>();
        for (Path file : files) {
            Path root = file.startsWith(project) ? project : HOMES.getCanonicalFile().getParentFile().toPath();
            String name = root.relativize(file).toString().replace('\\', '/');
            if (!name.startsWith(folder)) continue;
            if (name.matches(".*\\.(" + MEDIA + ")")) {
                found.add(name + " (" + (Files.size(file) + 1023) / 1024 + " KB)");
                continue;
            }
            List<String> lines = Files.readAllLines(file);
            if (text.isEmpty()) found.add(name + " (" + lines.size() + " lines): " + about(String.join("\n", lines)));
            for (int i = 0; i < lines.size() && !text.isEmpty(); i++) {
                if (lines.get(i).toLowerCase(Locale.ROOT).contains(text.toLowerCase(Locale.ROOT))) found.add(name + ":" + (i + 1) + ": " + lines.get(i).strip());
            }
        }
        if (text.isEmpty() && !folder.isEmpty()) return found.isEmpty() ? "There is nothing in this folder." : String.join("\n", found);
        // The code of the app has no names of consoles, only these numbers
        if (text.isEmpty()) return String.join("\n", found) + "\n\nThe two numbers of every menu, style and colour. showStyle in HomeActivity has the class for each style:\n"
                + versions().map(version -> version.key() + " " + nameOf(version)).collect(Collectors.joining("\n")) + "\n\n" + NEW_MENU;
        if (found.isEmpty()) return "It is nowhere in the code.";
        return String.join("\n", found.subList(0, Math.min(100, found.size()))) + (found.size() > 100 ? "\nand " + (found.size() - 100) + " more. Look for something longer." : "");
    }

    /** The first sentence of the comment about a class, or of the first comment in the files for the graphics chip. */
    private static String about(String code) {
        Matcher comment = Pattern.compile("(?s)/\\*\\*(.*?)\\*/\\s*(?:@\\w+\\s*)*(?:public |abstract |final )*class|^(?:#[^\\n]*\\n)*// ([^\\n]*)").matcher(code);
        if (!comment.find()) return "";
        return (comment.group(1) == null ? comment.group(2) : comment.group(1)).replaceAll("\\s*\\n\\s*\\*\\s?", " ").strip().replaceFirst("(?s)\\. .*", ".");
    }

    private static String change(String name, Object changes) throws IOException {
        File file = code(name, TEXTS);
        boolean isNew = !file.exists(), isOurs = file.equals(new File(HERE, "ConsoleLarp.java").getCanonicalFile());
        String text = isNew ? "" : Files.readString(file.toPath()), end = text.contains("\r\n") ? "\r\n" : "\n";
        text = text.replace("\r\n", "\n");
        if (!(changes instanceof List<?> list) || list.isEmpty()) throw new IOException("\"changes\" is missing, it has to be a list.");
        for (Object each : list) {
            Map<String, Object> change = Json.map(each);
            String before = word(change, "old", isNew ? "" : null).replace("\r\n", "\n"), after = word(change, "new", null).replace("\r\n", "\n");
            if (before.isEmpty()) {
                text = after;
                continue;
            }
            int at = text.indexOf(before);
            if (at < 0) throw new IOException("Nothing was changed, because this is not in the file: " + before);
            if (text.indexOf(before, at + 1) >= 0) throw new IOException("Nothing was changed, because this is in the file more than once: " + before);
            text = text.substring(0, at) + after + text.substring(at + before.length());
        }
        text = text.replace("\n", end);
        if (isOurs) {
            // A mistake in this file would mean that the program never starts again, so it has to start once before it is saved
            Path folder = Files.createTempDirectory("console-larp");
            try {
                tryOut(HERE, Files.writeString(folder.resolve("ConsoleLarp.java"), text).toString());
            } catch (IOException e) {
                throw new IOException("Nothing was changed. " + e.getMessage());
            } finally {
                clean(folder);
            }
        }
        String kept = keepOld(file);
        Files.createDirectories(file.toPath().getParent());
        Files.writeString(file.toPath(), text);
        // The packed program starts from these, see pack.sh
        File classes = new File(HERE, "../classes");
        if (isOurs && classes.isDirectory()) {
            OutputStream nowhere = OutputStream.nullOutputStream();
            ToolProvider.getSystemJavaCompiler().run(null, nowhere, nowhere, "-encoding", "UTF-8", "-d", classes.getPath(), file.getPath());
        }
        return (isNew ? "The file is there." : "It is changed.") + kept + (isOurs
                ? " photo_of_program shows how it looks. The user sees it after starting the program again." : name.startsWith("tests/") ? "" : " build_app brings it to the TV.");
    }

    /**
     * @param folder where it finds its pictures
     * @param words  what the program should do after it started, see "check" in main
     */
    private static void tryOut(File folder, String program, String... words) throws IOException {
        List<String> command = new ArrayList<>(starter());
        command.set(command.size() - 3, "-Dconsole-larp.folder=" + folder.getCanonicalPath());
        command.set(command.size() - 2, program);
        command.set(command.size() - 1, "check");
        command.addAll(List.of(words));
        String answer = run(50, command.toArray(new String[0]));
        if (!answer.endsWith(STARTS)) throw new IOException("The program does not start with this:\n" + answer.lines().limit(40).collect(Collectors.joining("\n")));
    }

    /** Draws the window into a picture without opening it. @param page the name of a page, or of a category on the main page */
    private void paint(String page, File file) throws IOException {
        Tab category = tabs.stream().filter(tab -> tab.getText().equalsIgnoreCase(page)).findFirst().orElse(null);
        if (category == null) turnTo(page);
        else open(category);
        BufferedImage picture = new BufferedImage(1200, 700, BufferedImage.TYPE_INT_RGB);
        pages.setSize(picture.getWidth(), picture.getHeight());
        // Twice, because the height of some texts is only known after the first time
        for (int i = 0; i < 2; i++) arrange(pages);
        Graphics2D canvas = picture.createGraphics();
        pages.print(canvas);
        canvas.dispose();
        ImageIO.write(picture, "png", file);
    }

    /** Java does this itself only for a window that is open. */
    private static void arrange(Container box) {
        box.doLayout();
        for (Component part : box.getComponents()) {
            if (part instanceof Container inside) arrange(inside);
        }
    }

    private static final String STARTS = "The program starts.";
    private Process build;
    private File buildLog, building;

    /**
     * Most AIs do not wait longer than a minute, so a build goes on in the background and is asked for again.
     *
     * @param name the folder of a home screen that was made here, or an empty text for Console Larp
     */
    private String build(String name) throws IOException {
        File home = name.isEmpty() ? new File(HERE, "..").getCanonicalFile() : homeFolder(name).getCanonicalFile();
        if (build != null && !home.equals(building)) throw new IOException("The build of " + building.getName() + " is not done yet. Call build_app for that one again first.");
        if (build == null) {
            // Without "platforms" it is only a part of the tools, for example just ADB
            String sdk = firstWith("platforms", sdks());
            ProcessBuilder gradle = new ProcessBuilder(new File(home, WINDOWS ? "gradlew.bat" : "gradlew").getPath(), "assembleDebug", "--no-daemon", "--console=plain", "-q");
            // The small Java of the packed program cannot build apps, but Android Studio brings a whole one
            gradle.environment().put("JAVA_HOME", firstWith(WINDOWS ? "bin/jlink.exe" : "bin/jlink", Arrays.asList(System.getProperty("java.home"),
                    System.getenv("ProgramFiles") + "/Android/Android Studio/jbr", "/Applications/Android Studio.app/Contents/jbr/Contents/Home",
                    System.getProperty("user.home") + "/android-studio/jbr", "/opt/android-studio/jbr", "/usr/local/android-studio/jbr", "/snap/android-studio/current/jbr",
                    System.getenv("JAVA_HOME"))));
            gradle.environment().put("ANDROID_HOME", sdk);
            // The same trouble with an accent in the name of the user as at the top of this file
            if (WINDOWS) gradle.environment().put("JAVA_TOOL_OPTIONS", "-Djdk.net.unixdomain.tmpdir=" + System.getenv("PUBLIC"));
            buildLog = File.createTempFile("console-larp", ".log");
            build = gradle.directory(home).redirectErrorStream(true).redirectOutput(buildLog).start();
            build.getOutputStream().close();
            building = home;
        }
        try {
            // Putting it on a slow TV and watching it may take half a minute too
            if (!build.waitFor(20, TimeUnit.SECONDS)) return "It is not done yet. Call build_app again.";
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
        int problem = build.exitValue();
        build = null;
        String log = new String(Files.readAllBytes(buildLog.toPath()), StandardCharsets.UTF_8);
        buildLog.delete();
        if (problem != 0) throw new IOException("The app could not be built:\n" + log.lines().filter(line -> !line.startsWith("Picked up")).limit(60).collect(Collectors.joining("\n")));
        File app = new File(home, "app/build/outputs/apk/debug/app-debug.apk");
        Look before = null;
        String missing = "";
        try {
            before = tv();
        } catch (IOException e) {
            missing = " It is not on a TV yet. " + e.getMessage();
        }
        if (name.isEmpty()) {
            if (before == null) return "The app is built." + missing;
            putSafely(app, APP, before);
            installed(true);
            return "The app is built, and it runs on the TV now.";
        }
        Apk apk = Apk.read(app);
        if (!apk.isHome) throw new IOException("It is built, but the manifest does not say any more that it is a home screen.");
        if (before != null) putSafely(app, apk.id, before);
        // From here on it is like every other one on the Custom page
        File folder = newFolder();
        Files.copy(app.toPath(), new File(folder, "base.apk").toPath());
        keep(folder, apk, drawn(Apk.wallpaper(app), apk.icon(app), apk.name));
        if (before == null) return apk.name + " is built, and it is on the page Custom of the program." + missing;
        showOwn(Own.of(apk.id, true, false), before);
        photograph(Own.of(apk.id, true, false));
        return apk.name + " is built, it runs on the TV, and the Home button opens it now. show_menu brings back another one.";
    }

    private static String firstWith(String part, List<String> folders) throws IOException {
        return folders.stream().filter(folder -> folder != null && new File(folder, part).exists()).findFirst().orElseThrow(
                () -> new IOException("Building the app needs Android Studio on this computer, from https://developer.android.com/studio."));
    }

    /** How Claude and ChatGPT start this program. */
    static List<String> starter() throws IOException {
        // shortcut: when the folder is moved, the switches on the AI page have to be clicked again
        String here = HERE.getCanonicalPath();
        return List.of(new File(System.getProperty("java.home"), WINDOWS ? "bin/java.exe" : "bin/java").getPath(), "-Djava.awt.headless=true", "-Xmx512m",
                "-XX:+UseSerialGC", "-XX:TieredStopAtLevel=1", "-Dconsole-larp.folder=" + here, here + File.separator + "ConsoleLarp.java", "mcp");
    }

    /** Where the Claude app keeps its list. It moved a few times, so there can be more than one. */
    private static List<File> claudeFiles() {
        List<File> folders = new ArrayList<>();
        String home = System.getProperty("user.home");
        if (WINDOWS) {
            folders.add(new File(System.getenv("APPDATA"), "Claude"));
            File local = new File(System.getenv("LOCALAPPDATA"));
            for (File folder : inside(new File(local, "Claude-Data"))) folders.add(folder);
            for (File folder : inside(new File(local, "Packages"))) folders.add(new File(folder, "LocalCache/Roaming/Claude"));
        } else {
            folders.add(new File(home, "Library/Application Support/Claude"));
            folders.add(new File(home, ".config/Claude"));
        }
        List<File> files = folders.stream().filter(File::isDirectory).map(folder -> new File(folder, "claude_desktop_config.json")).toList();
        List<File> there = files.stream().filter(File::isFile).toList();
        return there.isEmpty() ? files : there;
    }

    private static File[] inside(File folder) {
        File[] found = folder.listFiles(each -> each.getName().toLowerCase(Locale.ROOT).startsWith("claude_"));
        return found == null ? new File[0] : found;
    }

    /** The settings that the ChatGPT app and Codex share. */
    private static File chatGptFile() {
        String folder = System.getenv("CODEX_HOME");
        return new File(folder == null ? System.getProperty("user.home") + "/.codex" : folder, "config.toml");
    }

    /** @param start how to start this program, or null to take it out again. Everything else in the file stays as it is. */
    static void connectClaude(File file, List<String> start) throws IOException {
        String text = file.isFile() ? Files.readString(file.toPath()) : "";
        Map<String, Object> all = text.isBlank() ? Json.of() : Json.map(Json.read(text)), servers = Json.map(all.get("mcpServers"));
        if (start == null) servers.remove(AI);
        else servers.put(AI, Json.of("command", start.get(0), "args", start.subList(1, start.size())));
        all.put("mcpServers", servers);
        Files.writeString(file.toPath(), Json.write(all, true) + "\n");
    }

    static boolean knowsClaude(File file, List<String> start) {
        try {
            Map<String, Object> us = Json.map(Json.map(Json.map(Json.read(Files.readString(file.toPath()))).get("mcpServers")).get(AI));
            return start.get(0).equals(us.get("command")) && start.subList(1, start.size()).equals(us.get("args"));
        } catch (IOException e) {
            return false;
        }
    }

    /** The same for ChatGPT. Our part starts with its name and ends at an empty line or the next name. */
    static void connectChatGpt(File file, List<String> start) throws IOException {
        String text = file.isFile() ? Files.readString(file.toPath()) : "";
        text = text.replaceAll("(?m)^(?:\\r?\\n)?\\[mcp_servers\\." + AI + "(\\.[^\\n]*)?\\][^\\n]*\\n?(?:(?![\\[\\r])[^\\n]+\\n?)*", "").stripTrailing();
        if (start != null) text += (text.isEmpty() ? "" : "\n\n") + forChatGpt(start);
        Files.writeString(file.toPath(), text.isEmpty() ? "" : text + "\n");
    }

    private static String forChatGpt(List<String> start) {
        // A text is written the same way in JSON and in TOML
        return "[mcp_servers." + AI + "]\ncommand = " + Json.write(start.get(0), false) + "\nargs = " + Json.write(start.subList(1, start.size()), false)
                + "\nstartup_timeout_sec = 60\ntool_timeout_sec = 120";
    }

    static boolean knowsChatGpt(File file, List<String> start) {
        try {
            return Files.readString(file.toPath()).replace("\r\n", "\n").contains(forChatGpt(start).replaceAll("\nstartup(?s:.*)", ""));
        } catch (IOException e) {
            return false;
        }
    }

    /** Reads and writes JSON: texts, numbers, true, false, null, lists and maps. Java has nothing for it. */
    static final class Json {
        private final String text;
        private int at;

        private Json(String text) {
            this.text = text;
        }

        static Object read(String text) throws IOException {
            Json json = new Json(text.startsWith("\uFEFF") ? text.substring(1) : text);
            try {
                Object value = json.value(0);
                if (json.next() != 0) throw json.broken();
                return value;
            } catch (StringIndexOutOfBoundsException | NumberFormatException e) {
                throw json.broken();
            }
        }

        private IOException broken() {
            return new IOException("This is not correct JSON, look at letter " + at + ".");
        }

        /** The next letter that is not a space, or 0 at the end. */
        private char next() {
            while (at < text.length() && " \t\r\n".indexOf(text.charAt(at)) >= 0) at++;
            return at < text.length() ? text.charAt(at) : 0;
        }

        private void take(String word) throws IOException {
            next();
            if (!text.startsWith(word, at)) throw broken();
            at += word.length();
        }

        private Object value(int deep) throws IOException {
            if (deep > 200) throw broken();
            switch (next()) {
                case '{' -> {
                    Map<String, Object> map = new LinkedHashMap<>();
                    take("{");
                    while (next() != '}') {
                        if (!map.isEmpty()) take(",");
                        if (next() != '"') throw broken();
                        String name = word();
                        take(":");
                        map.put(name, value(deep + 1));
                    }
                    at++;
                    return map;
                }
                case '[' -> {
                    List<Object> list = new ArrayList<>();
                    take("[");
                    while (next() != ']') {
                        if (!list.isEmpty()) take(",");
                        list.add(value(deep + 1));
                    }
                    at++;
                    return list;
                }
                case '"' -> {
                    return word();
                }
                case 't' -> {
                    take("true");
                    return true;
                }
                case 'f' -> {
                    take("false");
                    return false;
                }
                case 'n' -> {
                    take("null");
                    return null;
                }
                default -> {
                    int start = at;
                    while (at < text.length() && "+-.eE0123456789".indexOf(text.charAt(at)) >= 0) at++;
                    return new BigDecimal(text.substring(start, at));
                }
            }
        }

        private String word() throws IOException {
            StringBuilder word = new StringBuilder();
            for (at++; text.charAt(at) != '"'; at++) {
                char letter = text.charAt(at);
                if (letter == '\\') {
                    letter = text.charAt(++at);
                    int special = "nrtbf".indexOf(letter);
                    if (special >= 0) letter = "\n\r\t\b\f".charAt(special);
                    else if (letter == 'u') {
                        letter = (char) Integer.parseInt(text.substring(at + 1, at + 5), 16);
                        at += 4;
                    } else if ("\"\\/".indexOf(letter) < 0) throw broken();
                }
                word.append(letter);
            }
            at++;
            return word.toString();
        }

        /** @param value null is an empty map, because what is left out is not there */
        @SuppressWarnings("unchecked")
        static Map<String, Object> map(Object value) throws IOException {
            if (value == null) return new LinkedHashMap<>();
            if (value instanceof Map) return (Map<String, Object>) value;
            throw new IOException("There has to be an object with names and values.");
        }

        /** A map out of names and values, one after the other. */
        static Map<String, Object> of(Object... parts) {
            Map<String, Object> map = new LinkedHashMap<>();
            for (int i = 0; i < parts.length; i += 2) map.put((String) parts[i], parts[i + 1]);
            return map;
        }

        /** @param nice for a file that people read too, or else everything is in one line */
        static String write(Object value, boolean nice) {
            StringBuilder to = new StringBuilder();
            write(value, nice ? "\n" : "", to);
            return to.toString();
        }

        private static void write(Object value, String line, StringBuilder to) {
            String deeper = line.isEmpty() ? "" : line + "  ";
            if (value instanceof Map<?, ?> map) {
                to.append('{');
                String before = deeper;
                for (Map.Entry<?, ?> each : map.entrySet()) {
                    to.append(before);
                    write(each.getKey(), "", to);
                    to.append(line.isEmpty() ? ":" : ": ");
                    write(each.getValue(), deeper, to);
                    before = "," + deeper;
                }
                to.append(map.isEmpty() ? "" : line).append('}');
            } else if (value instanceof List<?> list) {
                to.append('[');
                String before = deeper;
                for (Object each : list) {
                    to.append(before);
                    write(each, deeper, to);
                    before = "," + deeper;
                }
                to.append(list.isEmpty() ? "" : line).append(']');
            } else if (value instanceof String text) {
                to.append('"');
                for (char letter : text.toCharArray()) {
                    if (letter == '"' || letter == '\\') to.append('\\').append(letter);
                    else if (letter < ' ') to.append(String.format("\\u%04x", (int) letter));
                    else to.append(letter);
                }
                to.append('"');
            } else {
                to.append(value);
            }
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

    private String adb(int seconds, String... words) {
        List<String> command = new ArrayList<>(List.of(adb));
        command.addAll(List.of(words));
        return run(seconds, command.toArray(new String[0]));
    }

    /** Runs a program and gives back what it wrote, or an empty text when it took too long. */
    private static String run(int seconds, String... command) {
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

    /** Where Android Studio puts its tools. */
    private static List<String> sdks() {
        String home = System.getProperty("user.home");
        return Stream.of(System.getenv("ANDROID_HOME"), System.getenv("ANDROID_SDK_ROOT"), home + "/AppData/Local/Android/Sdk",
                home + "/Library/Android/sdk", home + "/Android/Sdk").filter(Objects::nonNull).toList();
    }

    private static String findAdb() {
        String file = WINDOWS ? "adb.exe" : "adb";
        List<String> folders = new ArrayList<>();
        // The packed program brings its own, see pack.sh
        folders.add(new File(HERE, "platform-tools").getPath());
        for (String sdk : sdks()) folders.add(sdk + "/platform-tools");
        folders.addAll(List.of(System.getenv().getOrDefault("PATH", "").split(File.pathSeparator)));
        for (String folder : folders) {
            File adb = new File(folder, file);
            if (adb.isFile()) return adb.getAbsolutePath();
        }
        return null;
    }
}

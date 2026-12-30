import java.awt.AlphaComposite;
import java.awt.BasicStroke;
import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Color;
import java.awt.Component;
import java.awt.Cursor;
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
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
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
import java.time.Duration;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeSet;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutionException;
import java.util.concurrent.Executors;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.TimeoutException;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.prefs.Preferences;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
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
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JSlider;
import javax.swing.JTextField;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.plaf.basic.BasicSliderUI;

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
                    new Version("Xbox One interface", "2020", 16, 0, "Green", 0x107C10), new Version("Xbox One interface", "2020", 16, 1, "Blue", 0x0F71D8),
                    new Version("Xbox One interface", "2020", 16, 2, "Red", 0xE32233), new Version("Xbox One interface", "2020", 16, 3, "Purple", 0x744DA9),
                    new Version("Xbox One interface", "2013", 14, 0, "Blue", 0x1970FE), new Version("Xbox One interface", "2013", 14, 1, "Green", 0x16A016),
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

    static {
        // Java cannot download anything on Windows when the folder of the user has an accent in its name, so it gets another one
        String folder = System.getenv("PUBLIC");
        if (WINDOWS && folder != null) System.setProperty("jdk.net.unixdomain.tmpdir", folder);
    }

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

    /** The menus that are open enough for a wallpaper, HomeActivity knows them too. One colour is enough for those with many. */
    private static boolean takesWallpaper(Version version) {
        return version.style == 7 || version.style == 11 || (version.style == 0 || version.style == 16) && version.colour == 0;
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

    /** The folder of our app on the TV that a computer can use too. */
    private static final String FILES = "/sdcard/Android/data/" + APP + "/files/", STYLE_FILE = FILES + "style";
    /** Our wish: which picture, how dark, and how high. The app answers in the other file, see Backdrop. */
    private static final String WALLPAPER_FILE = FILES + "wallpaper", SEEN_FILE = FILES + "wallpaper-seen";
    /** The home screen that was there before ours. It is written down on the TV, so every computer can bring it back. */
    private static final String BEFORE_FILE = "/data/local/tmp/console-larp-before";
    /** The ads that we switched off, so nothing else is switched on again. */
    private static final String ADS_FILE = "/data/local/tmp/console-larp-ads";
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
            + "; echo before=$(cat " + BEFORE_FILE + " 2>/dev/null)"
            + "; echo ads=$(cat " + ADS_FILE + " 2>/dev/null)"
            + "; echo custom=$(cat " + CUSTOM_FILE + " 2>/dev/null)"
            + "; echo blocker=$(settings get secure " + BLOCKER + ")"
            + "; echo services=$(settings get secure " + SERVICES + ")"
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

        boolean hasWallpaper() {
            return !get("wallpaper").isEmpty();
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

        /** Nothing is left that could be a home screen, then Android shows a black page. */
        boolean homeless() {
            return get("home").contains("FallbackHome");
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
            Stream<String> there = Stream.of(get("homes").split("\\s+")).filter(home -> home.contains("/") && !home.contains("FallbackHome")).map(ConsoleLarp::appOf);
            return Stream.concat(there, only(LAUNCHERS, true).stream()).distinct()
                    .filter(app -> !app.equals(APP) && !has("added", app) && !app.matches(".*(setup|provision).*")).toList();
        }

        /** The page of an app that is a home screen, or an empty text. */
        String homeOf(String app) {
            return Stream.of(get("homes").split("\\s+")).filter(home -> appOf(home).equals(app)).findFirst().orElse("");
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

    /** "some.app/.Page" is a page of some.app. */
    private static String appOf(String page) {
        return page.replaceAll("/.*", "");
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
        File file = new File(System.getProperty("java.io.tmpdir"), "console-larp-small.gif");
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
            Files.deleteIfExists(file.toPath());
            try (ImageOutputStream to = ImageIO.createImageOutputStream(file)) {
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
            return file;
        } catch (RuntimeException | IIOException e) { // The reader of Java is not careful with these
            throw new IOException("This GIF is broken, it cannot be opened.");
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
            HttpResponse<InputStream> answer = client.send(HttpRequest.newBuilder(URI.create(link)).build(), HttpResponse.BodyHandlers.ofInputStream());
            try (InputStream from = answer.body()) {
                if (answer.statusCode() != 200) throw new IOException("This link does not work, the website answers " + answer.statusCode() + ".");
                String kind = answer.headers().firstValue("content-type").orElse("").replaceAll(";.*", "").strip().toLowerCase(Locale.ROOT);
                String ending = kind.startsWith("text/") ? "" : KINDS.getOrDefault(kind, ending(answer.uri().getPath()));
                if (ending.isEmpty()) {
                    throw new IOException("This link is not a picture. It has to be the address of the picture itself, often it ends with .jpg, .png or .gif.");
                }
                File file = new File(System.getProperty("java.io.tmpdir"), "console-larp-wallpaper." + ending);
                try (OutputStream to = new FileOutputStream(file)) {
                    byte[] part = new byte[1 << 16];
                    long all = 0;
                    for (int count; (count = from.read(part)) > 0; all += count) {
                        if (all > MOST_BYTES) throw new IOException("This picture is too big, 100 MB is the most.");
                        to.write(part, 0, count);
                    }
                }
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
        if (WINDOWS) run(20, "powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", "frame.ps1", from, to);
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
    private final JPanel tvRow = new JPanel(new FlowLayout(FlowLayout.LEFT, 10, 0));
    private final JTextField address = new Field("Address of a TV", 11);
    /** One page for each category, only the chosen one is seen. */
    private final JPanel shelf = clear(new JPanel(new CardLayout()));
    private final List<Tab> tabs = new ArrayList<>();
    private OwnPage own;
    /** Whether the TV has our app and is ready. */
    private boolean usable;
    /** The key of the version that the TV showed the last time, or its home screen from the Custom page. */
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
    private final Wallpaper wallpaper;

    ConsoleLarp() {
        Flat help = new Flat("Help"), connect = new Flat("Connect"), behind = new Flat("Wallpaper");
        wallpaper = new Wallpaper();
        behind.setToolTipText("Your own picture or GIF behind the menu");
        behind.addActionListener(e -> wallpaper.open());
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
        buttons.add(behind);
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
        if (ready && look.adsAreOff()) {
            noAds.set(true, true, "Off: everything comes back as it was.");
        } else if (!ready || look.hasGoogleHome() || !look.only(ADS, false).isEmpty()) {
            noAds.set(ready, false, "No ads on the home screen, even with the menu off.");
        } else {
            noAds.set(false, false, "This TV has nothing that we know to bring ads.");
        }
        install.setVisible(ready && !usable);
        message.setText(text);
        wallpaper.show(usable, ready && look.hasWallpaper(), text, text.equals(notice));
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

    /** One answer to the question where an app has to be deleted, and what stays then. */
    private final class Place extends Flat {
        private final double[][] icon;
        private final String more;

        Place(double[][] icon, String text, String more) {
            super(text);
            this.icon = icon;
            this.more = more;
            getAccessibleContext().setAccessibleDescription(more);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D canvas = smooth(g);
            if (!isEnabled()) canvas.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            // All of it gets red under the mouse, before that only the icon
            canvas.setColor(isLit() ? RED : LIGHT_BOX);
            canvas.fill(round(0, 0, getWidth(), getHeight(), 14));
            canvas.setColor(RED);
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

    private static BufferedImage open(File picture) {
        try {
            return ImageIO.read(picture);
        } catch (IOException e) {
            return null; // Deleted by hand, or half written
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

        /** The one from the last time is there again. */
        void open() {
            turnTo("wallpaper");
            String last = settings.get("wallpaper", "");
            if (file == null && !ending(last).isEmpty() && new File(last).isFile()) load(last);
        }

        private void open(Version version) {
            menu = version;
            stage.menu = picture("pictures/front-" + version.style + "-" + version.colour + ".png");
            for (Flat choice : menus) choice.chosen = choice.getClientProperty("version") == version;
            darkName.setText(isWhite() ? "Brighter" : "Darker");
            repaint();
        }

        /** The white menu has dark words, so a wallpaper gets brighter behind it. */
        private boolean isWhite() {
            return menu.style == 11 && menu.colour == 1;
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
                    BufferedImage frame = ImageIO.read(found);
                    if (frame == null) throw new IOException("This picture cannot be opened.");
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
                BufferedImage all = new BufferedImage((int) Math.ceil(wide * scale), (int) Math.ceil(high * scale), BufferedImage.TYPE_INT_RGB);
                Graphics2D canvas = smooth(all.createGraphics());
                boolean white = isWhite();
                canvas.setColor(white ? new Color(0xC9CDD1) : LIGHT_BOX);
                canvas.fillRect(0, 0, all.getWidth(), all.getHeight());
                if (frame != null) {
                    float[] place = cover(frame.getWidth(), frame.getHeight(), all.getWidth(), all.getHeight(), height.getValue());
                    canvas.drawImage(frame, Math.round(place[0]), Math.round(place[1]), (int) Math.ceil(place[2]), (int) Math.ceil(place[3]), null);
                    int light = white ? 255 : 0;
                    canvas.setColor(new Color(light, light, light, dark.getValue() * 255 / 100));
                    canvas.fillRect(0, 0, all.getWidth(), all.getHeight());
                }
                canvas.drawImage(menu, 0, 0, all.getWidth(), all.getHeight(), null);
                canvas.dispose();
                canvas = smooth(g);
                canvas.setPaint(new TexturePaint(all, new Rectangle2D.Float(0, 0, wide, high)));
                canvas.fill(round(0, 0, wide, high, 12));
                canvas.dispose();
            }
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
            String path = run(3600, "powershell", "-NoProfile", "-ExecutionPolicy", "Bypass", "-File", "choose.ps1",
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
            if (wanted == app) showOwn(app);
        });
    }

    /** Puts a home screen on the TV when it is not there yet or an older one is, and makes it the one that Home opens. */
    private void showOwn(Own app) {
        Look tv = ask();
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
        String onTv = "/data/local/tmp/console-larp.png";
        File file = app.file("new.png");
        if (!app.file("name").isFile()) return; // Only the ones that are saved here have a place for it
        shell("screencap -p " + onTv);
        adb(30, "-s", used, "pull", onTv, file.getPath());
        shell("rm -f " + onTv);
        BufferedImage photo = open(file);
        try {
            if (photo != null) ImageIO.write(drawn(photo, null, ""), "png", app.file("photo.png"));
            Files.deleteIfExists(file.toPath());
        } catch (IOException e) {
            notice("The picture of " + app.name + " could not be saved. " + e.getMessage());
        }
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
            notice(app.name + " is deleted from this PC." + (onTv ? " It is still on the TV." : ""));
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
        boolean worthy = !tv.isHome() && !tv.homeless() && !tv.isCustom(tv.homeApp()) && !tv.homeOf(tv.homeApp()).isEmpty();
        if (before.matches("[\\w.]+/[\\w.$]+") && worthy) shell("echo '" + before + "' > " + BEFORE_FILE);
        shell("cmd package set-home-activity '" + page + "'");
        if (ask().homeApp().equals(appOf(page))) return;
        for (String launcher : tv.only(LAUNCHERS, false)) {
            if (before.startsWith(launcher + "/")) shell("pm disable-user --user 0 " + launcher);
        }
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
            if (before.isEmpty() || appOf(before).equals(gone)) before = tv.only(LAUNCHERS, true).stream().findFirst().orElse("");
            String app = appOf(before);
            if (!tv.only(List.of(app), true).isEmpty()) shell("pm enable " + app);
            String back = "";
            for (String home : ask().get("homes").split("\\s+")) {
                if (home.startsWith(APP + "/") || home.contains("FallbackHome") || home.startsWith(gone + "/") || tv.isCustom(appOf(home))) continue;
                if (back.isEmpty() || home.startsWith(app + "/")) back = home;
            }
            // Better ours than none
            if (back.isEmpty() && !gone.isEmpty() && tv.installed()) back = APP + "/.HomeActivity";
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
            if (!(tv.installed() && block(true)) && !(put(BUILT) && block(true))) {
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
        if (!put(BUILT)) return;
        old = null;
        if (ask().blocksAds()) block(true); // A new app does not start this itself
        shell("am start -n " + APP + "/.HomeActivity");
    }

    /** Our app. shortcut: takes the one that was built here, a release needs it next to this program */
    private static final File BUILT = new File("../app/build/outputs/apk/debug/app-debug.apk");

    /** Puts an app on the TV, without opening it. */
    private boolean put(File... parts) {
        List<String> words = new ArrayList<>(List.of("-s", used, parts.length > 1 ? "install-multiple" : "install", "-r"));
        for (File part : parts) words.add(part.getPath());
        String answer = adb(300, words.toArray(new String[0]));
        if (answer.contains("Success")) return true;
        notice("It could not be installed. " + lastLine(answer));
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
        if (look.isCustom(look.homeApp())) return "Your own home screen is on. Click a style to bring Console Larp back.";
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

    private static String findAdb() {
        String home = System.getProperty("user.home"), file = WINDOWS ? "adb.exe" : "adb";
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

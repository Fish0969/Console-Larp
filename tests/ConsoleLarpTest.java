import com.sun.net.httpserver.HttpServer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.IIOImage;
import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.ImageTypeSpecifier;
import javax.imageio.ImageWriter;
import javax.imageio.metadata.IIOMetadata;
import javax.imageio.metadata.IIOMetadataNode;
import javax.imageio.stream.ImageInputStream;
import javax.imageio.stream.ImageOutputStream;

/** Tests how the program for the computer understands ADB and the TV. Run it with: bash tests/run.sh */
public final class ConsoleLarpTest {
    private static final String OURS = "io.github.fish0969.consolelarp", GOOGLE = "com.google.android.apps.tv.launcherx";

    public static void main(String[] args) throws IOException {
        String devices = """
                * daemon started successfully
                List of devices attached
                emulator-5554          device product:tv model:sdk_google_atv device:tv transport_id:1
                192.168.1.20:5555      offline transport_id:2
                192.168.1.21:5555      device product:x model:Some_TV_4K device:x transport_id:3
                """;
        String services = """
                List of discovered mdns services
                adb-1	_adb._tcp	192.168.1.21:5555
                adb-2	_adb._tcp	192.168.1.22:5555
                adb-4	_adb._tcp	10.0.2.15:5555
                adb-3	_adb-tls-pairing._tcp	192.168.1.23:41000
                """;
        List<ConsoleLarp.Tv> tvs = ConsoleLarp.parse(devices, services, "192.168.1.20:5555", "Living room");
        check(tvs.toString().equals("[" + new ConsoleLarp.Tv("emulator-5554", "Virtual TV", "device")
                + ", " + new ConsoleLarp.Tv("192.168.1.20:5555", "Living room", "offline")
                + ", " + new ConsoleLarp.Tv("192.168.1.21:5555", "Some TV 4K", "device")
                + ", " + new ConsoleLarp.Tv("192.168.1.22:5555", "TV 192.168.1.22", "found") + "]"), "the list: " + tvs);
        tvs = ConsoleLarp.parse("List of devices attached\n", "", "192.168.1.20:5555", "Living room");
        check(tvs.size() == 1 && tvs.get(0).state().equals("found"), "the last TV can be clicked again");
        check(ConsoleLarp.parse("", "", "emulator-5580", "Virtual TV").isEmpty(), "a virtual TV that is off is not a TV");

        ConsoleLarp.Look ours = look(OURS + "/.HomeActivity", "", OURS + "/.HomeActivity", GOOGLE);
        check(ours.started() && ours.installed() && ours.style().equals("2 0") && ours.isHome() && ours.isOn(), "our menu is the home screen");
        check(ours.only(List.of(GOOGLE, "not.here"), true).equals(List.of(GOOGLE)), "the one of Google is off");
        ConsoleLarp.Look google = look(GOOGLE + "/.home.HomeActivity", "", GOOGLE + "/.home.HomeActivity", "");
        check(ConsoleLarp.asks("ActivityRecord{1 u0 com.android.vending/com.google.android.finsky.protectdialogs.activity.PlayProtectDialogsActivity} t1}")
                && ConsoleLarp.asks("ActivityRecord{1 u0 com.android.packageinstaller/.PackageInstallerActivity t1}")
                && !ConsoleLarp.asks("ActivityRecord{1 u0 " + OURS + "/.HomeActivity t1}"), "the TV asks if it may install an app");
        String refused = "Failure [INSTALL_FAILED_UPDATE_INCOMPATIBLE: Existing package %s signatures do not match newer version; ignoring!]";
        check(ConsoleLarp.whyNot(refused.formatted(OURS)).contains("another computer") && ConsoleLarp.whyNot(refused.formatted("my.launcher")).contains("UPDATE_INCOMPATIBLE"), "an app with another key");
        check(!google.isOn() && google.only(List.of(GOOGLE), false).size() == 1, "the normal Android TV");
        check(!look(GOOGLE + "/.home.HomeActivity", "", OURS + "/.HomeActivity", "").isOn(), "only open is not on");

        ConsoleLarp.Look own = look(GOOGLE + "/.home.HomeActivity", "my.launcher", OURS + "/.HomeActivity", "");
        check(own.hasOwnHome() && own.isOn(), "with a home screen of the user, open is enough");
        check(look("com.android.tv.settings/.system.FallbackHome", "", "", GOOGLE).isOn(), "a TV without a home screen can be repaired");
        check(own.addedHomes().equals(List.of("my.launcher")) && own.homeOf("my.launcher").equals("my.launcher/.Home"), "the Custom page finds it");
        check(ConsoleLarp.ownApps(own).stream().anyMatch(app -> app.id().equals("my.launcher") && app.onTv() && !app.saved()), "it can be copied");
        check(own.builtInHomes().equals(List.of(GOOGLE)) && ours.builtInHomes().equals(List.of(GOOGLE)), "the one that the TV came with, on or off");
        check(ConsoleLarp.ownApps(ours).stream().anyMatch(app -> app.id().equals(GOOGLE) && app.builtIn() && !app.canBeDeleted()), "it is there too, but it stays on the TV");
        check(look("com.android.tv.settings/.system.FallbackHome", "", "", "").builtInHomes().stream().noneMatch(app -> app.contains("settings")), "the black page is not a home screen");
        // A real Google TV with its launcher off: its setup is the home screen for Android, but shows nothing
        String setup = "com.google.android.tungsten.setupwraith/.RecoveryActivity";
        check(look(setup, "", OURS + "/.HomeActivity", GOOGLE).homeless() && !look(setup, "my.launcher", "", GOOGLE).homeless(), "the setup is no home screen");
        check(look(setup, "", "", GOOGLE).builtInHomes().equals(List.of(GOOGLE)), "the setup is not on the Custom page");
        ConsoleLarp.Look custom = look("my.launcher/.Home", "my.launcher", "my.launcher/.Home", GOOGLE, "other.one my.launcher");
        check(custom.homeApp().equals("my.launcher") && custom.isCustom("my.launcher") && !custom.isOn(), "one from the Custom page is on");
        check(!custom.hasOwnHome() && custom.onScreen("my.launcher") && !custom.onScreen("launcher"), "ours may take its place again");
        check(!own.isCustom("") && !own.isCustom("my.launcher"), "without a click there it belongs to the user");
        testApk();
        testAi();

        String release = "https://github.com/Fish0969/Console-Larp/releases/tag/v";
        check(ConsoleLarp.newer(release + "1.0.10", "1.0.9").equals("1.0.10"), "a newer version");
        check(ConsoleLarp.newer(release + "1.1", "1.0.9").equals("1.1"), "a shorter number can be newer too");
        for (String page : new String[]{release + "1.0.9", release + "1.0.8", release + "1.0", release + "1.0.10-test", "https://github.com/login", ""}) {
            check(ConsoleLarp.newer(page, "1.0.9").isEmpty(), "not a newer version: " + page);
        }
        check(Files.readString(Path.of("app/build.gradle")).contains("versionName '" + ConsoleLarp.VERSION + "'"), "the app and the program for the PC have the same version");
        testUpdate();

        String ads = "com.google.android.tvrecommendations", offers = "com.mitv.tvhome.oemtab";
        ConsoleLarp.Look removed = new ConsoleLarp.Look("ours=" + ads + " gone.app\nall=package:" + ads + " package:" + offers
                + "\noff=package:" + ads + " package:" + offers);
        check(removed.removed().equals(List.of(ads)), "what the TV switched off itself stays off");
        check(new ConsoleLarp.Look("blocker=io.github.fish0969.consolelarp").removed().size() == 1, "Google's home screen without ads");
        check(new ConsoleLarp.Look("blocker=com.example.vpn\nours=").removed().isEmpty(), "the VPN of somebody else");
        check(ConsoleLarp.runs("  Last ANR service:\nServiceRecord{b88a73d u0 io.github.fish0969.consolelarp/.AdBlocker}\n    intent={cmp=x}"), "the filter runs");
        check(!ConsoleLarp.runs("ServiceRecord{b88a73d u0 org.videolan.vlc/.PlaybackService}\n    destroying=true\n  (nothing)"), "a service of another app that is closing");
        testDebloat();
        check(new ConsoleLarp.Look("power=mWakefulness=Dreaming").asleep()
                && !new ConsoleLarp.Look("power=mWakefulness=Awake").asleep(), "asleep or awake");
        ConsoleLarp.Look buttons = new ConsoleLarp.Look("services=my.launcher/.Keys:my.launcher2/a.B:my.launcher/a.B$C:my.launcher/x';reboot");
        check(buttons.servicesOf("my.launcher").equals(List.of("my.launcher/.Keys", "my.launcher/a.B$C")), "who may see the buttons");
        check(new ConsoleLarp.Look("services=null").servicesOf("null").isEmpty(), "nobody may see the buttons");
        ConsoleLarp.Look nothing = new ConsoleLarp.Look("");
        check(!nothing.started() && !nothing.installed() && nothing.style().isEmpty() && !nothing.isOn() && !nothing.asleep(), "no answer");

        check(ours.shows("") && ours.shows("2 0") && !ours.shows("0 5") && !ours.isOld(), "which version is on the TV");
        check(!google.shows("2 0"), "a menu that is not on the screen");
        check(new ConsoleLarp.Look("style=2").isOld(), "an app without versions");
        ConsoleLarp.Look first = new ConsoleLarp.Look("version=package:" + OURS + ".test versionCode:9 package:" + OURS + " versionCode:1");
        check(first.isBehind(2) && !first.isBehind(1) && !first.isBehind(0) && !new ConsoleLarp.Look("version=").isBehind(2), "a newer app for the TV");
        List<String> keys = ConsoleLarp.CATEGORIES.stream().flatMap(category -> category.versions().stream()).map(ConsoleLarp.Version::key).toList();
        check(keys.stream().distinct().count() == keys.size(), "two buttons for the same version");
        for (String key : keys) check(new File("pc/pictures/" + key.replace(' ', '-') + ".jpg").isFile(), "the picture of " + key);

        testSteam();
        testDownload();
        for (int height = -100; height <= 100; height += 10) {
            float[] place = ConsoleLarp.cover(1000, 800, 1920, 1080, height);
            check(place[0] < 0.01f && place[1] < 0.01f && place[0] + place[2] > 1919.9f && place[1] + place[3] > 1079.9f, "a wallpaper without a gap at " + height);
        }
        check(ConsoleLarp.ending("C:\\a.b\\Moving.GIF").equals("gif") && ConsoleLarp.ending("photo.jpeg").equals("jpg")
                && ConsoleLarp.ending("film.mp4").isEmpty() && ConsoleLarp.ending("gif.exe").isEmpty(), "which files a TV can show");
        testGif();
        testHuge();
        testProfile();
        System.out.println("Computer: OK");
    }

    private static void testProfile() throws IOException {
        check(ConsoleLarp.playerName("  Nagy\tő \n").equals("Nagy ő") && ConsoleLarp.playerName("a".repeat(50)).length() == 20
                && ConsoleLarp.playerName(" ").isEmpty(), "the name of the user");
        java.awt.image.BufferedImage wide = new java.awt.image.BufferedImage(300, 100, java.awt.image.BufferedImage.TYPE_INT_RGB);
        for (int x = 100; x < 200; x++) for (int y = 0; y < 100; y++) wide.setRGB(x, y, 0xFF0000);
        java.awt.image.BufferedImage face = ConsoleLarp.face(wide);
        check(face.getWidth() == 256 && face.getHeight() == 256 && face.getRGB(3, 128) == 0xFFFF0000 && face.getRGB(252, 128) == 0xFFFF0000, "the middle of a picture");
        Path chrome = Files.createTempDirectory("chrome"), profile = Files.createDirectory(chrome.resolve("Profile 1"));
        Files.createDirectory(chrome.resolve("Default"));
        check(ConsoleLarp.googleFaces(chrome.toFile()).isEmpty() && ConsoleLarp.googleFaces(new File("not-here")).isEmpty(), "nobody is logged in");
        File picture = profile.resolve("Google Profile Picture.png").toFile();
        javax.imageio.ImageIO.write(wide, "png", picture);
        check(ConsoleLarp.googleFaces(chrome.toFile()).size() == 1, "the picture of an account");
        testGooglePlayer(chrome);
        Files.delete(picture.toPath());
        for (Path folder : List.of(profile, chrome.resolve("Default"), chrome)) Files.delete(folder);
    }

    /** @param chrome has the picture of "Profile 1", and the made-up accounts are written into it */
    private static void testGooglePlayer(Path chrome) throws IOException {
        Path state = chrome.resolve("Local State");
        String tv = "User UserInfo{0:Owner:c13}:\n  Accounts: 2\n    Account {name=Some app, type=com.example}\n    Account {name=Second.One@example.com, type=com.google}\n";
        ConsoleLarp.Player player = ConsoleLarp.googlePlayer(chrome.toFile(), tv);
        check(player != null && player.name().equals("Second.One") && player.picture() == null, "a computer without Chrome");
        check(ConsoleLarp.googlePlayer(chrome.toFile(), "  Accounts: 1\n    Account {name=Some app, type=com.example}") == null, "a TV without a Google account");
        String first = "\"Default\": {\"user_name\": \"first@example.com\"}", second = "\"Profile 1\": {\"user_name\": \"second.one@example.com\"}",
                nobody = "\"Profile 2\": {\"user_name\": \"\", \"name\": \"Work\"}";
        Files.writeString(state, "{\"profile\": {\"info_cache\": {" + first + ", " + second + ", " + nobody + "}}}");
        player = ConsoleLarp.googlePlayer(chrome.toFile(), tv);
        check(player != null && player.name().equals("Second.One") && player.picture().getWidth() == 256, "Chrome has a picture of the same account");
        player = ConsoleLarp.googlePlayer(chrome.toFile(), tv.replace("Second", "other"));
        check(player != null && player.name().equals("other.One") && player.picture() == null, "never the picture of another account");
        // The second account of a profile is only in its own files
        Path settings = chrome.resolve("Default/Preferences"), avatars = Files.createDirectories(chrome.resolve("Default/Accounts/Avatar Images"));
        Files.writeString(settings, "{\"account_info\": [{\"account_id\": \"11\", \"email\": \"first@example.com\"}, 3, {\"account_id\": \"22\", \"email\": \"Other.one@example.com\"}]}");
        javax.imageio.ImageIO.write(new java.awt.image.BufferedImage(40, 40, java.awt.image.BufferedImage.TYPE_INT_RGB), "png", avatars.resolve("22").toFile());
        player = ConsoleLarp.googlePlayer(chrome.toFile(), tv.replace("Second", "other"));
        check(player != null && player.picture() != null && player.picture().getWidth() == 256, "the picture of the second account of a profile");
        check(ConsoleLarp.googleFaces(chrome.toFile()).size() == 2, "both can be chosen");
        Files.writeString(settings, "{\"account_info\": [{\"account_id\": \"../22\", \"email\": \"other.one@example.com\"}]}");
        player = ConsoleLarp.googlePlayer(chrome.toFile(), tv.replace("Second", "other"));
        check(player != null && player.picture() == null, "only files of that folder");
        for (Path part : List.of(settings, avatars.resolve("22"), avatars, avatars.getParent())) Files.delete(part);
        for (String broken : new String[]{"", "{", "[]", "{\"profile\": 3}", "{\"profile\": {\"info_cache\": {\"Default\": 1}}}"}) {
            Files.writeString(state, broken);
            player = ConsoleLarp.googlePlayer(chrome.toFile(), tv);
            check(player != null && player.picture() == null, "a file that cannot be understood: " + broken);
        }
        Files.delete(state);
    }

    /** Our own app is a home screen too, when it was built it is a good example. */
    /** The Debloat page offers what nobody needs, and never what a TV needs. */
    private static void testDebloat() {
        String[] needed = {"com.android.vending", "com.android.tv.settings", "com.google.android.tv", "com.sony.dtv.tvx", "com.tcl.tv", "com.tcl.suspension",
                "org.droidtv.playtv", "com.google.android.katniss", "com.google.android.apps.mediashell", "com.google.android.tv.remote.service",
                "com.google.android.apps.tv.launcherx", "com.maker.home", "com.maker.tuner", "com.maker.core", "io.github.fish0969.consolelarp", "bad.app;reboot"};
        String factory = "com.netflix.ninja com.maker.browser com.maker.old com.miui.tv.analytics " + String.join(" ", needed);
        StringBuilder all = new StringBuilder(), uids = new StringBuilder(), names = new StringBuilder();
        for (String app : factory.split(" ")) {
            all.append(" package:").append(app);
            uids.append(" package:").append(app).append(app.equals("com.maker.core") ? " uid:1000" : " uid:10044");
            names.append(app).append("|Name of ").append(app).append('|');
        }
        String answers = "boot=1\nall=" + all + " package:com.disney.disneyplus\nadded=package:com.disney.disneyplus\nfactory=" + uids
                + "\nhomes=com.maker.home/.Main\ninputs=com.maker.tuner/.Tuner\nnames=" + names + "com.disney.disneyplus|Disney+|\n";
        List<ConsoleLarp.Extra> extras = new ConsoleLarp.Look(answers + "off=package:com.maker.old\n").extras();
        List<String> ids = extras.stream().map(ConsoleLarp.Extra::id).toList();
        // Our own app stands for the ads of Google's home screen, which is on this TV
        check(ids.equals(List.of("io.github.fish0969.consolelarp", "com.miui.tv.analytics", "com.netflix.ninja", "com.maker.browser")), "only what a TV does not need: " + ids);
        check(extras.stream().filter(ConsoleLarp.Extra::advised).count() == 2, "an app that somebody may use has no tick");
        check(extras.get(3).name().equals("Name of com.maker.browser"), "the name from the TV");

        ConsoleLarp.Look ours = new ConsoleLarp.Look(answers.replaceAll("names=.*", "") + "off=package:com.maker.old\nours=com.maker.old\n");
        check(ours.extras().stream().anyMatch(extra -> extra.id().equals("com.maker.old")), "what we switched off can come back, also without a name");
        check(new ConsoleLarp.Look(answers + "provider=feature:com.google.android.tv.operator_tier").extras().isEmpty(), "a rented box is left alone");
    }

    private static void testApk() throws IOException {
        File built = new File("app/build/outputs/apk/debug/app-debug.apk");
        if (built.isFile()) {
            ConsoleLarp.Apk apk = ConsoleLarp.Apk.read(built);
            check(apk.id().equals(OURS) && apk.name().equals("Console Larp") && apk.isHome() && apk.version() > 0, "what an app tells: " + apk);
            check(ConsoleLarp.Apk.wallpaper(built) == null, "ours has no wallpaper in it");
        }
        Path file = Files.createTempFile("console-larp", ".apk");
        Files.writeString(file, "no app");
        check(problem(() -> ConsoleLarp.Apk.read(file.toFile())).contains("not an app"), "a file with a wrong name");
        try (ZipOutputStream zip = new ZipOutputStream(Files.newOutputStream(file))) {
            zip.putNextEntry(new ZipEntry("AndroidManifest.xml"));
            zip.write(new byte[]{3, 0, 8, 0, 40, 0, 0, 0, 2, 1, 16, 0, 0, 0, 0, 0, 1, 1, 1, 1});
        }
        check(problem(() -> ConsoleLarp.Apk.read(file.toFile())).contains("not an app"), "a broken app");
        Files.delete(file);
    }

    /** A newer version in the place of an older one, in a made-up folder. */
    private static void testUpdate() throws IOException {
        Path folder = Files.createTempDirectory("console-larp-test"), zip = folder.resolve("code.zip"), newer = folder.resolve("new/inside"), here = folder.resolve("here");
        try (ZipOutputStream all = new ZipOutputStream(Files.newOutputStream(zip))) {
            for (String name : new String[]{"Console-Larp-9/", "Console-Larp-9/pc/", "Console-Larp-9/pc/a.txt", "Console-Larp-9/app/src/main/b.txt", "Console-Larp-9/../../evil.txt"}) {
                all.putNextEntry(new ZipEntry(name));
                if (!name.endsWith("/")) all.write("new".getBytes());
            }
        }
        for (String name : new String[]{"pc/a.txt", "pc/gone.txt", "pc/platform-tools/adb", "app/src/main/b.txt", "start.jar"}) {
            Files.createDirectories(here.resolve(name).getParent());
            Files.writeString(here.resolve(name), "old");
        }
        ConsoleLarp.unpack(zip, newer);
        try (Stream<Path> all = Files.walk(folder)) {
            check(all.noneMatch(file -> file.endsWith("evil.txt")), "nothing is unpacked outside of the folder");
        }
        ConsoleLarp.mirror(newer, here);
        check(Files.readString(here.resolve("pc/a.txt")).equals("new") && Files.readString(here.resolve("app/src/main/b.txt")).equals("new"), "the new files");
        check(!Files.exists(here.resolve("pc/gone.txt")), "a file that the new version does not have");
        check(Files.exists(here.resolve("pc/platform-tools/adb")) && Files.exists(here.resolve("start.jar")), "ADB and the launcher stay");
        try (Stream<Path> all = Files.walk(folder)) {
            for (Path file : all.sorted(Comparator.reverseOrder()).toList()) Files.delete(file);
        }
    }

    /** Wallpapers that Steam downloaded, in a made-up folder. */
    private static void testSteam() throws IOException {
        Path steam = Files.createTempDirectory("console-larp-test"), all = steam.resolve("steamapps/workshop/content/431960");
        String[][] wallpapers = {{"1", "video", "small.mp4", "big ő.mp4"}, {"2", "scene", "scene.pkg"}, {"3", "Video", "preview.jpg"}};
        for (String[] each : wallpapers) {
            Files.createDirectories(all.resolve(each[0]));
            Files.writeString(all.resolve(each[0]).resolve("project.json"),
                    "{\"general\":{\"properties\":{\"schemecolor\":{\"type\":\"color\",\"value\":\"0 0 0\"}}},\"type\" : \"" + each[1] + "\"}");
            for (int i = 2; i < each.length; i++) Files.write(all.resolve(each[0]).resolve(each[i]), new byte[i * 10]);
        }
        List<File> steams = List.of(new File("not there"), steam.toFile());
        check(ConsoleLarp.fromSteam(steams, "1").getName().equals("big ő.mp4"), "the film of a wallpaper");
        check(problem(() -> ConsoleLarp.fromSteam(steams, "2")).contains("\"scene\""), "a scene cannot be shown");
        check(problem(() -> ConsoleLarp.fromSteam(steams, "3")).contains("no film"), "a wallpaper without a film");
        check(problem(() -> ConsoleLarp.fromSteam(steams, "4")).contains("Subscribe"), "one that is not downloaded");
        try (Stream<Path> files = Files.walk(steam)) {
            files.sorted(Comparator.reverseOrder()).forEach(file -> file.toFile().delete());
        }
    }

    /** Links, with a small website that is only on this computer. */
    private static void testDownload() throws IOException {
        HttpServer website = HttpServer.create(new InetSocketAddress(InetAddress.getLoopbackAddress(), 0), 0);
        website.createContext("/", call -> {
            String path = call.getRequestURI().getPath();
            call.getResponseHeaders().set("Content-Type", path.equals("/watch") ? "text/html; charset=utf-8" : path.equals("/photo") ? "image/jpeg"
                    : path.equals("/film.mp4") ? "video/mp4" : "application/octet-stream");
            byte[] picture = "a photo".getBytes();
            call.sendResponseHeaders(path.equals("/gone.png") ? 404 : 200, path.equals("/half.jpg") ? 1000 : picture.length);
            call.getResponseBody().write(picture, 0, path.equals("/half.jpg") ? 3 : picture.length);
            call.close();
        });
        website.start();
        String address = "http://127.0.0.1:" + website.getAddress().getPort();
        try {
            testDownload(address);
        } finally {
            website.stop(0); // Or else the test never ends when something is wrong
        }
        check(problem(() -> ConsoleLarp.download(address + "/photo")).contains("does not answer"), "a website that is off");
    }

    private static void testDownload(String address) throws IOException {
        File picture = ConsoleLarp.download(address + "/photo");
        check(picture.getName().endsWith(".jpg") && picture.length() == 7, "a picture without an ending");
        check(ConsoleLarp.download(address + "/one.gif").getName().endsWith(".gif"), "the ending says what it is");
        check(problem(() -> ConsoleLarp.download(address + "/watch")).contains("not a picture"), "a page is not a picture");
        check(problem(() -> ConsoleLarp.download(address + "/film.mp4")).contains("not a picture"), "a film is not a picture");
        check(problem(() -> ConsoleLarp.download(address + "/gone.png")).contains("404"), "a picture that is gone");
        check(problem(() -> ConsoleLarp.download("https://a b")).contains("not written"), "no real link");
        check(problem(() -> ConsoleLarp.download(address + "/half.jpg")).contains("broke off"), "a website that stops in the middle");
        check(picture.length() == 7, "the picture from before is still whole then");
    }

    /** A blue square that jumps over a red wall. Only the square is in the pictures after the first one. */
    private static File gif(int wide, int high, int count, int delay) throws IOException {
        File file = File.createTempFile("console-larp-test", ".gif");
        file.deleteOnExit();
        ImageWriter writer = ImageIO.getImageWritersByFormatName("gif").next();
        try (ImageOutputStream to = ImageIO.createImageOutputStream(file)) {
            writer.setOutput(to);
            writer.prepareWriteSequence(null);
            for (int i = 0; i < count; i++) {
                BufferedImage part = i == 0 ? new BufferedImage(wide, high, BufferedImage.TYPE_INT_RGB) : new BufferedImage(wide / 10, high / 10, BufferedImage.TYPE_INT_RGB);
                Graphics2D canvas = part.createGraphics();
                canvas.setColor(i == 0 ? Color.RED : Color.BLUE);
                canvas.fillRect(0, 0, wide, high);
                IIOMetadata about = writer.getDefaultImageMetadata(ImageTypeSpecifier.createFromRenderedImage(part), null);
                IIOMetadataNode tree = (IIOMetadataNode) about.getAsTree("javax_imageio_gif_image_1.0");
                IIOMetadataNode where = (IIOMetadataNode) tree.getElementsByTagName("ImageDescriptor").item(0);
                IIOMetadataNode then = (IIOMetadataNode) tree.getElementsByTagName("GraphicControlExtension").item(0);
                where.setAttribute("imageLeftPosition", String.valueOf(i == 0 ? 0 : (i - 1) * wide / 10));
                then.setAttribute("disposalMethod", i == 0 ? "doNotDispose" : "restoreToPrevious");
                then.setAttribute("delayTime", String.valueOf(delay));
                about.setFromTree("javax_imageio_gif_image_1.0", tree);
                writer.writeToSequence(new IIOImage(part, null, about), null);
            }
            writer.endWriteSequence();
        }
        writer.dispose();
        return file;
    }

    /** Big GIFs get smaller and calmer, so that a TV has enough time for them. */
    private static void testGif() throws IOException {
        File easy = gif(400, 300, 5, 7), big = gif(1920, 1080, 10, 4);
        check(ConsoleLarp.small(easy).equals(easy), "an easy GIF stays as it is");
        File small = ConsoleLarp.small(big);
        ImageReader reader = ImageIO.getImageReadersByFormatName("gif").next();
        try (ImageInputStream from = ImageIO.createImageInputStream(small)) {
            reader.setInput(from);
            check(reader.getNumImages(true) == 5, "every second picture is left out");
            BufferedImage last = reader.read(4);
            check(last.getWidth() == 960 && last.getHeight() == 540, "it is smaller");
            Color wall = new Color(last.getRGB(48, 27)), square = new Color(last.getRGB(816, 27));
            check(wall.getRed() > 240 && wall.getBlue() < 15 && square.getBlue() > 240 && square.getRed() < 15, "the square is only where it jumped to");
            int time = 0;
            for (int i = 0; i < 5; i++) {
                IIOMetadataNode tree = (IIOMetadataNode) reader.getImageMetadata(i).getAsTree("javax_imageio_gif_image_1.0");
                time += Integer.parseInt(((IIOMetadataNode) tree.getElementsByTagName("GraphicControlExtension").item(0)).getAttribute("delayTime"));
            }
            check(time == 40, "it is as long as before");
        }
        reader.dispose();
        check(ConsoleLarp.small(small).equals(small), "it is made only once");
        Files.write(easy.toPath(), "no picture".getBytes());
        check(problem(() -> ConsoleLarp.small(easy)).contains("broken"), "a GIF that is none");
        Files.write(easy.toPath(), new byte[0]);
        check(problem(() -> ConsoleLarp.small(easy)).contains("broken"), "an empty GIF");
        byte[] bytes = Files.readAllBytes(big.toPath()), before = Files.readAllBytes(small.toPath());
        Files.write(easy.toPath(), Arrays.copyOf(bytes, bytes.length / 2));
        String answer = problem(() -> ConsoleLarp.small(easy));
        check(answer.isEmpty() || answer.contains("broken"), "half of a GIF: " + answer);
        Files.write(small.toPath(), before);
        // Its last picture says that it is 65535 wide and high, and everything before that is already written then
        int last = bytes.length;
        while (!Arrays.equals(Arrays.copyOfRange(bytes, --last, last + 9), new byte[]{0x2C, 0, 6, 0, 0, (byte) 192, 0, 108, 0}));
        Arrays.fill(bytes, last + 5, last + 9, (byte) 0xFF);
        Files.write(easy.toPath(), bytes);
        check(problem(() -> ConsoleLarp.small(easy)).contains("broken"), "a GIF with a broken end");
        check(Arrays.equals(Files.readAllBytes(small.toPath()), before), "the GIF from before is still whole then");
        small.delete();
    }

    /** run.sh gives this as little memory as the packed program has. The files are tiny, they only say that they are huge. */
    private static void testHuge() throws IOException {
        File gif = gif(100, 100, 1, 7), photo = File.createTempFile("console-larp-test", ".jpg");
        photo.deleteOnExit();
        byte[] bytes = Files.readAllBytes(gif.toPath());
        bytes[6] = bytes[8] = (byte) 14000;
        bytes[7] = bytes[9] = (byte) (14000 >> 8);
        Files.write(gif.toPath(), bytes);
        check(problem(() -> ConsoleLarp.small(gif)).contains("too big"), "a GIF that does not fit into the memory");

        ImageIO.write(new BufferedImage(100, 100, BufferedImage.TYPE_INT_RGB), "jpg", photo);
        check(ConsoleLarp.open(photo).getWidth() == 100, "a small photo");
        bytes = Files.readAllBytes(photo.toPath());
        int size = 0;
        while ((bytes[size] & 0xFF) != 0xFF || (bytes[size + 1] & 0xFF) != 0xC0) size++;
        for (int i : new int[]{5, 7}) {
            bytes[size + i] = (byte) (20000 >> 8);
            bytes[size + i + 1] = (byte) 20000;
        }
        Files.write(photo.toPath(), bytes);
        check(ConsoleLarp.open(photo) == null, "a photo that does not fit into the memory");
    }

    /** The part for Claude and ChatGPT. */
    private static void testAi() throws IOException {
        String json = "{\"a\":[1,-2.50,true,null,\"ő \\\"\\\\\\n\\u0041\"],\"b\":{},\"c\":[]}";
        Object read = ConsoleLarp.Json.read(json);
        check(ConsoleLarp.Json.write(read, false).equals("{\"a\":[1,-2.50,true,null,\"ő \\\"\\\\\\u000aA\"],\"b\":{},\"c\":[]}"), "JSON: " + ConsoleLarp.Json.write(read, false));
        check(ConsoleLarp.Json.read(ConsoleLarp.Json.write(read, true)).equals(read), "JSON for people is the same");
        for (String broken : List.of("", "{", "[1,]", "{\"a\" 1}", "{} x", "\"a", "tru", "\"\\x\"", "[".repeat(5000))) {
            check(problem(() -> ConsoleLarp.Json.read(broken)).contains("JSON"), "broken JSON: " + broken);
        }
        check(ConsoleLarp.tools().size() == 14, "the list of tools can be read");

        // Both files belong to other programs, so everything else in them has to stay
        List<String> start = List.of("C:\\Program Files\\java.exe", "-Dx=C:\\Játék\\pc", "mcp"), moved = List.of("java", "mcp");
        Path claude = Files.createTempFile("claude", ".json"), chatGpt = Files.createTempFile("chatgpt", ".toml");
        Files.writeString(claude, "{\"mcpServers\": {\"other\": {\"command\": \"x\"}}, \"preferences\": {\"size\": 1.50}}");
        Object before = ConsoleLarp.Json.read(Files.readString(claude));
        ConsoleLarp.connectClaude(claude.toFile(), start);
        check(ConsoleLarp.knowsClaude(claude.toFile(), start) && !ConsoleLarp.knowsClaude(claude.toFile(), moved), "Claude is connected");
        check(Files.readString(claude).contains("\"other\"") && Files.readString(claude).contains("1.50"), "the rest of Claude stays");
        ConsoleLarp.connectClaude(claude.toFile(), null);
        check(ConsoleLarp.Json.read(Files.readString(claude)).equals(before), "Claude is as it was");
        Files.writeString(claude, "{ broken");
        check(!problem(() -> ConsoleLarp.connectClaude(claude.toFile(), start)).isEmpty() && Files.readString(claude).equals("{ broken"), "a broken file is not touched");

        for (String end : new String[]{"\n", "\r\n"}) {
            String others = "model = \"x\"" + end + end + "[mcp_servers.other]" + end + "command = \"y\"" + end + end + "# mine" + end + "[last]" + end + "a = [1]" + end;
            Files.writeString(chatGpt, others);
            ConsoleLarp.connectChatGpt(chatGpt.toFile(), moved);
            Files.writeString(chatGpt, Files.readString(chatGpt) + "[mcp_servers.console-larp.tools.build_app]\napproval_mode = \"approve\"\n\n# after\n[more]\nb = 1\n");
            ConsoleLarp.connectChatGpt(chatGpt.toFile(), start);
            String text = Files.readString(chatGpt);
            check(ConsoleLarp.knowsChatGpt(chatGpt.toFile(), start) && !ConsoleLarp.knowsChatGpt(chatGpt.toFile(), moved), "ChatGPT is connected");
            check(text.split("\\[mcp_servers\\.console-larp", -1).length == 2 && text.contains("\"-Dx=C:\\\\Játék\\\\pc\""), "only once, with the right path: " + text);
            ConsoleLarp.connectChatGpt(chatGpt.toFile(), null);
            check(Files.readString(chatGpt).replace("\r", "").equals(others.replace("\r", "") + "\n# after\n[more]\nb = 1\n"), "ChatGPT is as it was: " + Files.readString(chatGpt));
        }
        Files.delete(claude);
        Files.delete(chatGpt);

        String good = ConsoleLarp.safe("<svg><defs><linearGradient id='g'/></defs><rect fill='url(#g)' width='9'/><use href='#g'/></svg>", 1920, 1080);
        check(good.contains("http://www.w3.org/2000/svg") && good.contains("0 0 1920 1080") && good.contains("url(#g)"), "a drawing: " + good);
        for (String bad : List.of("<script>x</script>", "<image href='file:///C:/a.png'/>", "<foreignObject/>", "<rect onload='x'/>", "<use href='http://a/b#c'/>",
                "<rect fill='url( \"http://a/b\")'/>", "<style>@import 'a.css';</style>", "<rect style='fill:u\\72l(a)'/>", "<set attributeName='href' to='a'/>", "<feImage href='#a'/>", "<a href='#b'/>")) {
            check(!problem(() -> ConsoleLarp.safe("<svg>" + bad + "</svg>", 100, 100)).isEmpty(), "not allowed in a drawing: " + bad);
        }
        check(problem(() -> ConsoleLarp.safe("<!DOCTYPE svg [<!ENTITY a SYSTEM 'file:///C:/a'>]><svg>&a;</svg>", 100, 100)).contains("broken"), "no other files in a drawing");

        for (String name : List.of("app/src/main/res/values/strings.xml", "app/build.gradle", "pc/ConsoleLarp.java", "tests/New.java",
                "homes/castle/app/src/main/java/own/castle/Home.java", "homes/castle/app/build.gradle", "homes/castle/app/src/main/assets/page.html")) {
            check(problem(() -> ConsoleLarp.code(name, ConsoleLarp.TEXTS)).isEmpty(), "can be changed: " + name);
        }
        check(problem(() -> ConsoleLarp.code("homes/castle/app/src/main/assets/loop.mp4", ConsoleLarp.MEDIA)).isEmpty(), "a film can be added");
        for (String name : List.of("../x/app/src/A.java", "app/src/../../Readme.md", ".env", "pc/start.bat", "settings.gradle", "/etc/a.java", "app/src/a:b.java",
                "homes/../apps/a/app/src/A.java", "homes/castle/gradlew.bat", "homes/castle/app/build/a.java", "homes/../../a.java", "app/src/main/res/raw/a.ogg")) {
            check(!problem(() -> ConsoleLarp.code(name, ConsoleLarp.TEXTS)).isEmpty(), "out of reach: " + name);
        }
    }

    private interface Work {
        void run() throws IOException;
    }

    private static String problem(Work work) {
        try {
            work.run();
        } catch (IOException e) {
            return e.getMessage();
        }
        return "";
    }

    private static ConsoleLarp.Look look(String home, String added, String screen, String off) {
        return look(home, added, screen, off, "");
    }

    private static ConsoleLarp.Look look(String home, String added, String screen, String off, String custom) {
        return new ConsoleLarp.Look("boot=1\nstyle=2 0\nhome=" + home + "\ncustom=" + custom
                + "\nhomes=" + GOOGLE + "/.home.HomeActivity " + OURS + "/.HomeActivity" + (added.isEmpty() ? "" : " " + added + "/.Home")
                + "\nscreen=topResumedActivity=ActivityRecord{1 u0 " + screen + " t12}"
                + "\nall=package:" + GOOGLE + " package:" + OURS + " package:" + OURS + ".test"
                + "\nadded=package:" + OURS + (added.isEmpty() ? "" : " package:" + added)
                + "\noff=" + (off.isEmpty() ? "" : "package:" + off));
    }

    private static void check(boolean ok, String what) {
        if (!ok) throw new AssertionError(what);
    }
}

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
        ConsoleLarp.Look custom = look("my.launcher/.Home", "my.launcher", "my.launcher/.Home", GOOGLE, "other.one my.launcher");
        check(custom.homeApp().equals("my.launcher") && custom.isCustom("my.launcher") && !custom.isOn(), "one from the Custom page is on");
        check(!custom.hasOwnHome() && custom.onScreen("my.launcher") && !custom.onScreen("launcher"), "ours may take its place again");
        check(!own.isCustom("") && !own.isCustom("my.launcher"), "without a click there it belongs to the user");
        testApk();

        String ads = "com.google.android.tvrecommendations", offers = "com.mitv.tvhome.oemtab";
        ConsoleLarp.Look removed = new ConsoleLarp.Look("ads=" + ads + "\nall=package:" + ads + " package:" + offers
                + "\noff=package:" + ads + " package:" + offers);
        check(removed.removedAds().equals(List.of(ads)), "what the TV switched off itself stays off");
        check(removed.adsAreOff() && !removed.blocksAds(), "an ad row that we switched off");
        check(new ConsoleLarp.Look("blocker=io.github.fish0969.consolelarp").adsAreOff(), "Google's home screen without ads");
        check(!new ConsoleLarp.Look("blocker=com.example.vpn\nads=").adsAreOff(), "the VPN of somebody else");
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
        System.out.println("Computer: OK");
    }

    /** Our own app is a home screen too, when it was built it is a good example. */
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
            call.sendResponseHeaders(path.equals("/gone.png") ? 404 : 200, picture.length);
            call.getResponseBody().write(picture);
            call.close();
        });
        website.start();
        String address = "http://127.0.0.1:" + website.getAddress().getPort();
        File picture = ConsoleLarp.download(address + "/photo");
        check(picture.getName().endsWith(".jpg") && picture.length() == 7, "a picture without an ending");
        check(ConsoleLarp.download(address + "/one.gif").getName().endsWith(".gif"), "the ending says what it is");
        check(problem(() -> ConsoleLarp.download(address + "/watch")).contains("not a picture"), "a page is not a picture");
        check(problem(() -> ConsoleLarp.download(address + "/film.mp4")).contains("not a picture"), "a film is not a picture");
        check(problem(() -> ConsoleLarp.download(address + "/gone.png")).contains("404"), "a picture that is gone");
        check(problem(() -> ConsoleLarp.download("https://a b")).contains("not written"), "no real link");
        website.stop(0);
        check(problem(() -> ConsoleLarp.download(address + "/photo")).contains("does not answer"), "a website that is off");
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
        byte[] half = Files.readAllBytes(big.toPath());
        Files.write(easy.toPath(), Arrays.copyOf(half, half.length / 2));
        String answer = problem(() -> ConsoleLarp.small(easy));
        check(answer.isEmpty() || answer.contains("broken"), "half of a GIF: " + answer);
        small.delete();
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

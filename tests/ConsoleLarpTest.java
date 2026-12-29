import com.sun.net.httpserver.HttpServer;

import java.io.File;
import java.io.IOException;
import java.net.InetAddress;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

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
        String ads = "com.google.android.tvrecommendations", offers = "com.mitv.tvhome.oemtab";
        ConsoleLarp.Look removed = new ConsoleLarp.Look("ads=" + ads + "\nall=package:" + ads + " package:" + offers
                + "\noff=package:" + ads + " package:" + offers);
        check(removed.removedAds().equals(List.of(ads)), "what the TV switched off itself stays off");
        check(removed.adsAreOff() && !removed.blocksAds(), "an ad row that we switched off");
        check(new ConsoleLarp.Look("blocker=io.github.fish0969.consolelarp").adsAreOff(), "Google's home screen without ads");
        check(!new ConsoleLarp.Look("blocker=com.example.vpn\nads=").adsAreOff(), "the VPN of somebody else");
        check(new ConsoleLarp.Look("power=mWakefulness=Dreaming").asleep()
                && !new ConsoleLarp.Look("power=mWakefulness=Awake").asleep(), "asleep or awake");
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
        check(ConsoleLarp.ending("C:\\a.b\\Film.MP4").equals("mp4") && ConsoleLarp.ending("photo.jpeg").equals("jpg")
                && ConsoleLarp.ending("scene.pkg").isEmpty() && ConsoleLarp.ending("mp4.exe").isEmpty(), "which files a TV can show");
        System.out.println("Computer: OK");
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
            call.getResponseHeaders().set("Content-Type", path.equals("/watch") ? "text/html; charset=utf-8" : path.equals("/film") ? "video/mp4" : "application/octet-stream");
            byte[] film = "a film".getBytes();
            call.sendResponseHeaders(path.equals("/gone.mp4") ? 404 : 200, film.length);
            call.getResponseBody().write(film);
            call.close();
        });
        website.start();
        String address = "http://127.0.0.1:" + website.getAddress().getPort();
        File film = ConsoleLarp.download(address + "/film");
        check(film.getName().endsWith(".mp4") && film.length() == 6, "a film without an ending");
        check(ConsoleLarp.download(address + "/one.webm").getName().endsWith(".webm"), "the ending says what it is");
        check(problem(() -> ConsoleLarp.download(address + "/watch")).contains("a page"), "a page is not a film");
        check(problem(() -> ConsoleLarp.download(address + "/gone.mp4")).contains("404"), "a film that is gone");
        check(problem(() -> ConsoleLarp.download("https://a b")).contains("not written"), "no real link");
        website.stop(0);
        check(problem(() -> ConsoleLarp.download(address + "/film")).contains("does not answer"), "a website that is off");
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
        return new ConsoleLarp.Look("boot=1\nstyle=2 0\nhome=" + home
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

package trial.pack;

import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.concurrent.TimeUnit;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWVidMode;

/**
 * "kit" mode: the whole renderer benchmark for a machine that is not ours, started by bench.bat / bench.command / bench.sh.
 * Describes the machine (hardware and OS only: no user name, host name or paths), then runs minimum, low, medium and high at
 * 1920x1080 and, if the screen is a different size, again at the screen's own resolution. Each run is a child process
 * of the same launcher, so one crash or hang costs one run. Everything goes into a single text file to send back.
 * Temporary files go into a folder beside the results file, deleted at the end: nothing is left elsewhere on the machine.
 */
final class BenchKit {
    static final String OS = System.getProperty("os.name").toLowerCase(Locale.ROOT);
    static final boolean WIN = OS.contains("win"), MAC = OS.contains("mac");
    static final double ROW_SECONDS = 6;      // cap per bench row, so integrated graphics from 2015 still finishes
    static final int RUN_TIMEOUT_S = 300;
    static final String[] PRESETS = {"minimum", "low", "medium", "high"};   // minimum: the fallbacks for a weak GPU, see GdxMain
    static PrintWriter out;
    static Path tmp;

    static void run(String file) throws Exception {
        Path path = Path.of(file).toAbsolutePath();
        long t0 = System.nanoTime();
        tmp = path.resolveSibling("bench-tmp");
        Runtime.getRuntime().addShutdownHook(new Thread(() -> PackagedMain.delete(tmp)));
        try (PrintWriter w = new PrintWriter(Files.newBufferedWriter(path, StandardCharsets.UTF_8))) {
            out = w;
            say("MOBA engine trial: benchmark results (kit 3, " + LocalDate.now() + ")");
            say("This file is the kit's only output. It holds what you see here: the hardware description and the timings.");
            say("");
            say("## Machine");
            say("");
            for (String line : machine()) say("- " + line);
            List<String> launcher = launcher();
            int[] screen = screen(launcher);
            List<String> sizes = new ArrayList<>(List.of("1920x1080"));
            if (screen != null && !(screen[0] == 1920 && screen[1] == 1080)) sizes.add(screen[0] + "x" + screen[1]);
            String extra = System.getProperty("trial.kitSize");       // --kitSize=WxH adds a resolution by hand
            if (extra != null && !sizes.contains(extra)) sizes.add(extra);
            say("- Launcher: " + (launcher.size() == 1 ? "packaged (" + Path.of(launcher.get(0)).getFileName() + ")" : "built from source (gradlew bench)"));

            List<String[]> summary = new ArrayList<>();
            int n = 0, total = sizes.size() * PRESETS.length;
            for (String size : sizes) for (String preset : PRESETS) {
                System.out.printf("Run %d of %d: %s, %s ...%n", ++n, total, size, preset); System.out.flush();
                say(""); say("## " + size + ", " + preset); say("");
                summary.add(bench(launcher, size, preset));
            }

            say(""); say("## Summary (whole frame ms)"); say("");
            say("| resolution | preset | 5,000 DOTA zoom | 5,000 all in view | 10,000 all in view | worst p99 | result |");
            say("|---|---|---|---|---|---|---|");
            for (String[] s : summary) say("| " + String.join(" | ", s) + " |");
            say(""); say(String.format("Total time %.0f s.", (System.nanoTime() - t0) / 1e9));
        }
        PackagedMain.delete(tmp);
        System.out.println(); System.out.println("Finished. Results are in " + path.getFileName());
    }

    /** One child run. Copies its output into the results file and returns the summary row. */
    static String[] bench(List<String> launcher, String size, String preset) {
        String[] row = {size, preset, "-", "-", "-", "-", "ok"};
        try {
            List<String> cmd = new ArrayList<>(launcher);
            cmd.addAll(List.of("--tmp=" + tmp, "--rowSeconds=" + ROW_SECONDS, "bench", size, preset));
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.getOutputStream().close();
            double worst = 0; int rows = 0, lines = 0;
            Thread killer = new Thread(() -> { try { if (!p.waitFor(RUN_TIMEOUT_S, TimeUnit.SECONDS)) p.destroyForcibly(); } catch (InterruptedException e) { /* run ended */ } });
            killer.setDaemon(true); killer.start();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream(), StandardCharsets.UTF_8))) {
                for (String line; (line = r.readLine()) != null; ) {
                    if (++lines > 400) continue;                       // an error repeated every frame must not fill the disk
                    say(line);
                    String[] c = line.split("\\|");
                    if (c.length < 11 || !c[2].trim().matches("\\d+")) continue;
                    rows++; String view = c[1].trim(), creeps = c[2].trim(), frameMs = c[9].trim();
                    if (creeps.equals("5000") && view.startsWith("DOTA")) row[2] = frameMs;
                    if (creeps.equals("5000") && view.startsWith("all")) row[3] = frameMs;
                    if (creeps.equals("10000") && view.startsWith("all")) row[4] = frameMs;
                    worst = Math.max(worst, Double.parseDouble(c[10].trim().replace(',', '.')));
                    System.out.print("."); System.out.flush();
                }
            }
            boolean ended = p.waitFor(10, TimeUnit.SECONDS); killer.interrupt();
            if (rows > 0) { row[5] = String.format(Locale.ROOT, "%.2f", worst); System.out.println(); }
            if (!ended) { p.destroyForcibly(); row[6] = "did not exit"; }
            else if (p.exitValue() != 0) row[6] = rows == 12 ? "ok (exit " + p.exitValue() + ")" : rows > 0 ? "stopped after " + rows + " rows (exit " + p.exitValue() + ")" : "FAILED (exit " + p.exitValue() + ")";
            else if (rows < 12) row[6] = "only " + rows + " rows";
            if (!row[6].equals("ok")) { say(""); say("Result: " + row[6]); System.out.println("  " + row[6]); }
        } catch (Exception e) {
            row[6] = "FAILED to start: " + e; say("Result: " + row[6]);
        }
        return row;
    }

    /** The command that starts this program again: the packaged launcher, or java -cp when run from a build directory. */
    static List<String> launcher() {
        String self = ProcessHandle.current().info().command().orElse("java");
        String name = Path.of(self).getFileName().toString().toLowerCase(Locale.ROOT);
        if (!name.equals("java") && !name.equals("java.exe") && !name.equals("javaw.exe")) return List.of(self);
        List<String> cmd = new ArrayList<>(List.of(self, "-Xms512m", "-Xmx512m", "-XX:+UseZGC", "--enable-native-access=ALL-UNNAMED"));
        if (MAC) cmd.add("-XstartOnFirstThread");
        cmd.addAll(List.of("-cp", System.getProperty("java.class.path"), "trial.pack.PackagedMain"));
        return cmd;
    }

    /** Primary screen in pixels, or null. Also writes it to the results. Asked of a child, so this process loads no native library. */
    static int[] screen(List<String> launcher) {
        List<String> cmd = new ArrayList<>(launcher); cmd.addAll(List.of("--tmp=" + tmp, "screen"));
        for (String l : exec(cmd.toArray(new String[0]))) {
            if (!l.startsWith("- Screen:")) continue;
            say(l);
            java.util.regex.Matcher m = java.util.regex.Pattern.compile("(\\d+)x(\\d+) pixels").matcher(l);
            return m.find() ? new int[] {Integer.parseInt(m.group(1)), Integer.parseInt(m.group(2))} : null;
        }
        say("- Screen: unknown"); return null;
    }

    /** "screen" mode of the child: one line describing the primary screen. */
    static void printScreen() {
        try {
            if (!GLFW.glfwInit()) throw new IllegalStateException("glfwInit failed");
            try {
                long m = GLFW.glfwGetPrimaryMonitor(); GLFWVidMode v = GLFW.glfwGetVideoMode(m);
                float[] sx = new float[1], sy = new float[1]; GLFW.glfwGetMonitorContentScale(m, sx, sy);
                // macOS reports the mode in points and the scale is pixels per point; elsewhere the mode is already pixels
                int w = MAC ? Math.round(v.width() * sx[0]) : v.width(), h = MAC ? Math.round(v.height() * sy[0]) : v.height();
                System.out.println(String.format(Locale.ROOT, "- Screen: %dx%d pixels at %d Hz (mode %dx%d, scale %.2f)", w, h, v.refreshRate(), v.width(), v.height(), sx[0]));
            } finally { GLFW.glfwTerminate(); }
        } catch (Throwable e) {
            System.out.println("- Screen: unknown (" + e + ")");
        }
    }

    static List<String> machine() {
        List<String> m = new ArrayList<>();
        String model = "", cpu = "", os = "", power = ""; List<String> gpus = new ArrayList<>();
        if (WIN) {
            String ps = "$ErrorActionPreference='SilentlyContinue';"
                + "$c=Get-CimInstance Win32_ComputerSystem; 'model=' + $c.Manufacturer + ' ' + $c.Model;"
                + "'cpu=' + (Get-CimInstance Win32_Processor | Select-Object -First 1).Name;"
                + "$o=Get-CimInstance Win32_OperatingSystem; 'os=' + $o.Caption + ' build ' + $o.BuildNumber;"
                + "Get-CimInstance Win32_VideoController | ForEach-Object { 'gpu=' + $_.Name + ' (driver ' + $_.DriverVersion + ')' };"
                + "$b=Get-CimInstance Win32_Battery | Select-Object -First 1; 'power=' + $(if (-not $b) {'no battery'} elseif ($b.BatteryStatus -eq 2) {'on mains'} else {'ON BATTERY'})";
            for (String l : exec("powershell", "-NoProfile", "-NonInteractive", "-Command", ps)) {
                if (l.startsWith("model=")) model = l.substring(6); if (l.startsWith("cpu=")) cpu = l.substring(4); if (l.startsWith("os=")) os = l.substring(3);
                if (l.startsWith("gpu=")) gpus.add(l.substring(4)); if (l.startsWith("power=")) power = l.substring(6);
            }
        } else if (MAC) {
            model = first(exec("sysctl", "-n", "hw.model")); cpu = first(exec("sysctl", "-n", "machdep.cpu.brand_string"));
            os = "macOS " + first(exec("sw_vers", "-productVersion")) + " (" + first(exec("sw_vers", "-buildVersion")) + ")";
            String batt = String.join(" ", exec("pmset", "-g", "batt"));
            power = batt.contains("AC Power") ? (batt.contains("InternalBattery") ? "on mains" : "no battery") : batt.contains("Battery Power") ? "ON BATTERY" : "";
        } else {
            model = (read("/sys/class/dmi/id/sys_vendor") + " " + read("/sys/class/dmi/id/product_name") + " " + read("/sys/class/dmi/id/product_version")).trim();
            for (String l : lines("/proc/cpuinfo")) if (l.startsWith("model name")) { cpu = l.substring(l.indexOf(':') + 1).trim(); break; }
            for (String l : lines("/etc/os-release")) if (l.startsWith("PRETTY_NAME=")) os = l.substring(12).replace("\"", "");
            os += ", kernel " + System.getProperty("os.version") + ", session " + System.getenv().getOrDefault("XDG_SESSION_TYPE", "?");
            try (var d = Files.list(Path.of("/sys/class/power_supply"))) {
                boolean battery = false, discharging = false;
                for (Path p : d.toList()) if (read(p + "/type").equals("Battery")) { battery = true; discharging |= read(p + "/status").equals("Discharging"); }
                power = !battery ? "no battery" : discharging ? "ON BATTERY" : "on mains";
            } catch (Exception e) { /* unknown */ }
        }
        m.add("Model: " + or(model));
        m.add("CPU: " + or(cpu) + ", " + Runtime.getRuntime().availableProcessors() + " logical cores, " + System.getProperty("os.arch"));
        try {
            var bean = (com.sun.management.OperatingSystemMXBean) java.lang.management.ManagementFactory.getOperatingSystemMXBean();
            m.add(String.format(Locale.ROOT, "RAM: %.1f GB", bean.getTotalMemorySize() / (1024.0 * 1024 * 1024)));
        } catch (Throwable e) { m.add("RAM: unknown"); }
        m.add("OS: " + or(os.isEmpty() ? System.getProperty("os.name") + " " + System.getProperty("os.version") : os));
        if (!gpus.isEmpty()) m.add("Graphics adapters installed: " + String.join("; ", gpus) + ". The one used is on the \"libGDX ... | GL ...\" line of each run.");
        m.add("Power: " + or(power));
        m.add("Java: " + Runtime.version() + " " + System.getProperty("java.vendor", "") + (launcher().size() == 1 ? " (bundled)" : " (the machine's own)"));
        return m;
    }

    static String or(String s) { return s == null || s.isBlank() ? "unknown" : s.trim(); }
    static String first(List<String> l) { return l.isEmpty() ? "" : l.get(0).trim(); }
    static String read(String f) { List<String> l = lines(f); return l.isEmpty() ? "" : l.get(0).trim(); }
    static List<String> lines(String f) { try { return Files.readAllLines(Path.of(f)); } catch (Exception e) { return List.of(); } }

    static List<String> exec(String... cmd) {
        try {
            Process p = new ProcessBuilder(cmd).redirectErrorStream(true).start();
            p.getOutputStream().close();
            List<String> l = new ArrayList<>();
            try (BufferedReader r = new BufferedReader(new InputStreamReader(p.getInputStream()))) { for (String s; (s = r.readLine()) != null; ) l.add(s); }
            if (!p.waitFor(20, TimeUnit.SECONDS)) p.destroyForcibly();
            return l;
        } catch (Exception e) { return List.of(); }
    }

    /** Writes a line to the results file, with anything that names the user or the machine taken out. */
    static void say(String line) {
        for (String secret : new String[] {System.getProperty("user.home"), System.getProperty("user.name"), System.getenv("COMPUTERNAME"), System.getenv("HOSTNAME")})
            if (secret != null && secret.length() >= 3) line = line.replace(secret, "<removed>");
        out.println(line); out.flush();
    }
}

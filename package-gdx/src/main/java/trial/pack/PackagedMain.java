package trial.pack;

import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Comparator;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipInputStream;

/**
 * Entry point of the packaged build: unpacks the baked assets and shaders into a temp dir (deleted on exit), then starts
 * the prototype. Leading --key=value arguments become system properties trial.key (the launcher cannot pass -D).
 * "kit [results file]" runs the whole benchmark for someone else's machine: see BenchKit.
 * --tmp=DIR (the kit passes it) keeps every temporary file, the native libraries libGDX and LWJGL unpack included, inside DIR.
 */
public final class PackagedMain {
    public static void main(String[] args) throws Exception {
        int flags = 0;
        for (; flags < args.length && args[flags].startsWith("--"); flags++) {
            String[] kv = args[flags].substring(2).split("=", 2); System.setProperty("trial." + kv[0], kv.length > 1 ? kv[1] : "1");
        }
        args = Arrays.copyOfRange(args, flags, args.length);
        if (args.length > 0 && args[0].equals("kit")) { BenchKit.run(args.length > 1 ? args[1] : "bench-results.txt"); return; }
        long t0 = System.nanoTime();
        String tmp = System.getProperty("trial.tmp");
        Path root;
        if (tmp != null) {                       // the kit owns DIR and deletes it once this process has ended and let go of the libraries
            Files.createDirectories(Path.of(tmp)); System.setProperty("java.io.tmpdir", tmp);
            root = Files.createTempDirectory(Path.of(tmp), "assets");
        } else {
            root = Files.createTempDirectory("moba-trial");
            Runtime.getRuntime().addShutdownHook(new Thread(() -> delete(root)));
        }
        if (args.length > 0 && args[0].equals("screen")) { BenchKit.printScreen(); return; }
        try (InputStream in = PackagedMain.class.getResourceAsStream("/pack.zip"); ZipInputStream z = new ZipInputStream(in)) {
            for (ZipEntry e; (e = z.getNextEntry()) != null; ) {
                Path p = root.resolve(e.getName()).normalize();
                if (!p.startsWith(root)) throw new IllegalStateException(e.getName());
                if (e.isDirectory()) Files.createDirectories(p); else { Files.createDirectories(p.getParent()); Files.copy(z, p); }
            }
        }
        System.setProperty("trial.root", root.toString());
        if (System.getProperty("trial.shots") == null) System.setProperty("trial.shots", "none");   // the temp dir is deleted on exit; pass --shots=DIR to keep bench screenshots
        else Files.createDirectories(Path.of(System.getProperty("trial.shots")));
        System.out.printf("java %s, unpacked assets in %.0f ms%n", Runtime.version(), (System.nanoTime() - t0) / 1e6);
        trial.gdx.GdxMain.main(args.length == 0 ? new String[] {"run"} : args);
    }

    static void delete(Path dir) {
        try (Stream<Path> w = Files.walk(dir)) { w.sorted(Comparator.reverseOrder()).forEach(p -> p.toFile().delete()); } catch (Exception e) { /* leave it */ }
    }
}

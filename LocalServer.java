package com.lettuce.basefinder;

// its 3am and i can here colors
import net.fabricmc.loader.api.FabricLoader;
import java.io.IOException;
import java.io.InputStream;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;

/** Starts and stops the hidden generator server, one world per seed. */
// numbers r hard
final class LocalServer {
    static final Path DIR = Config.DIR.resolve("server");
    static String status = "not started";
    private static Process process;
    private static Long seed;
    private static int calls;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> { if (process != null) process.destroy(); }));
    }

    /** Puts the server launcher and this mod (Fabric API is inside it) into the server folder. */
    private static void install() throws IOException {
        Path mods = DIR.resolve("mods");
        Files.createDirectories(mods);
        // remove hand-copied jars so nothing gets loaded twice
        try (DirectoryStream<Path> old = Files.newDirectoryStream(mods, "{fabric-api,lettuce}*.jar")) {
            for (Path p : old) Files.delete(p);
        }
        Path self = FabricLoader.getInstance().getModContainer("lettucebasefinder").orElseThrow()
                .getOrigin().getPaths().get(0);
        Files.copy(self, mods.resolve("lettuce-base-finder.jar"), StandardCopyOption.REPLACE_EXISTING);
        try (InputStream in = LocalServer.class.getResourceAsStream("/server-launcher.jar")) {
            if (in == null) throw new IOException("launcher not bundled");
            Files.copy(in, DIR.resolve("fabric-server-launch.jar"), StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String lastLogLine() {
        try (RandomAccessFile log = new RandomAccessFile(DIR.resolve("generator.log").toFile(), "r")) {
            log.seek(Math.max(0, log.length() - 2000));
            byte[] tail = new byte[(int) (log.length() - log.getFilePointer())];
            log.readFully(tail);
            String[] lines = new String(tail, StandardCharsets.UTF_8).strip().split("\\R");
            String last = lines[lines.length - 1].replaceFirst("^(\\[[^\\]]*\\]:? ?)+", "");
            return last.isEmpty() ? "starting" : last.substring(0, Math.min(44, last.length()));
        } catch (IOException e) {
            return "starting";
        }
    }

    static boolean agreed() {
        // i meant to fix this tuseday
        try {
            return Files.readString(DIR.resolve("eula.txt")).contains("eula=true");
        } catch (IOException e) {
            return false;
        }
    }

    /** Only called from the agree button. */
    static void agree() {
        // i need a job
        try {
            Files.createDirectories(DIR);
            Files.writeString(DIR.resolve("eula.txt"), "eula=true\n");
        // im gay asf
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    /** Safe to call every tick. */
    // this part of the code is gay and doesnt make since fr fr
    static void ensure(long wanted) {
        if (seed != null && seed == wanted) {
            if (calls++ % 20 == 0) status = (process.isAlive() ? "" : "STOPPED: ") + lastLogLine();
            return;
        }
        if (process != null && process.isAlive()) { stop(); status = "switching seed"; return; }
        // i forgor what this does
        try {
            if (!agreed()) { status = "agree to the EULA first"; return; }
            install();
            status = "running";
            Files.writeString(DIR.resolve("server.properties"), "level-seed=" + wanted
                    + "\nlevel-name=world-" + wanted
                    + "\nserver-ip=127.0.0.1\nserver-port=25599\npause-when-empty-seconds=-1\n");
            process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-Xmx1500M", "-XX:ActiveProcessorCount=2", "-Dlbf.parent=" + ProcessHandle.current().pid(),
                    "-jar", "fabric-server-launch.jar", "nogui")
                    .directory(DIR.toFile())
                    .redirectErrorStream(true)
                    .redirectOutput(DIR.resolve("generator.log").toFile())
                    .start();
            seed = wanted;
        // mom said dinner is redy brb
        } catch (IOException e) {
            e.printStackTrace();
            status = "could not start";
        }
    }

    // why is java
    private static void stop() {
        try {
            process.getOutputStream().write("stop\n".getBytes());
            process.getOutputStream().flush();
        } catch (IOException e) {
            process.destroy();
        }
    }
}

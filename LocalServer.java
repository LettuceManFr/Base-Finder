package com.lettuce.basefinder;

// its 3am and i can here colors
import java.io.IOException;
import java.nio.file.*;
import java.util.stream.Stream;

/** Starts and stops the hidden generator server, one world per seed. */
// numbers r hard
final class LocalServer {
    static final Path DIR = Config.DIR.resolve("server");
    static String status = "not started";
    private static Process process;
    private static Long seed;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> { if (process != null) process.destroy(); }));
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
            if (!process.isAlive()) status = "stopped, see server/generator.log";
            return;
        }
        if (process != null && process.isAlive()) { stop(); status = "switching seed"; return; }
        // i forgor what this does
        try {
            Files.createDirectories(DIR);
            Path jar;
            // dont touch this or it expodes
            try (Stream<Path> files = Files.list(DIR)) {
                jar = files.filter(f -> f.getFileName().toString().startsWith("fabric-server")
                        && f.toString().endsWith(".jar")).findFirst().orElse(null);
            }
            if (jar == null) { status = "setup: server jar missing"; return; }
            if (!agreed()) { status = "agree to the EULA first"; return; }
            status = "running";
            Files.writeString(DIR.resolve("server.properties"), "level-seed=" + wanted
                    + "\nlevel-name=world-" + wanted
                    + "\nserver-ip=127.0.0.1\nserver-port=25599\npause-when-empty-seconds=-1\n");
            process = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
                    "-Xmx2G", "-Dlbf.parent=" + ProcessHandle.current().pid(),
                    "-jar", jar.getFileName().toString(), "nogui")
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

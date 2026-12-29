package com.lettuce.basefinder;

import java.io.IOException;
import java.nio.file.*;
import java.util.stream.Stream;

/** Starts and stops the hidden generator server, one world per seed. */
final class LocalServer {
    static final Path DIR = Config.DIR.resolve("server");
    static String status = "not started";
    private static Process process;
    private static Long seed;

    static {
        Runtime.getRuntime().addShutdownHook(new Thread(() -> { if (process != null) process.destroy(); }));
    }

    /** Safe to call every tick. */
    static void ensure(long wanted) {
        if (seed != null && seed == wanted) {
            if (!process.isAlive()) status = "stopped, see server/generator.log";
            return;
        }
        if (process != null && process.isAlive()) { stop(); status = "switching seed"; return; }
        try {
            Files.createDirectories(DIR);
            Path jar;
            try (Stream<Path> files = Files.list(DIR)) {
                jar = files.filter(f -> f.getFileName().toString().startsWith("fabric-server")
                        && f.toString().endsWith(".jar")).findFirst().orElse(null);
            }
            if (jar == null) { status = "setup: server jar missing"; return; }
            Path eula = DIR.resolve("eula.txt");
            if (!Files.exists(eula) || !Files.readString(eula).contains("eula=true")) {
                status = "setup: accept eula.txt";
                if (Files.exists(eula)) return;
                // first run writes eula.txt, then exits
            } else {
                status = "running";
            }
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
        } catch (IOException e) {
            e.printStackTrace();
            status = "could not start";
        }
    }

    private static void stop() {
        try {
            process.getOutputStream().write("stop\n".getBytes());
            process.getOutputStream().flush();
        } catch (IOException e) {
            process.destroy();
        }
    }
}

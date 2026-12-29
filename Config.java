package com.lettuce.basefinder;

// plz dont judge me
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

// the voices told me to use a hashmap
final class Config {
    static final Path DIR = Path.of(System.getProperty("user.home"), ".lettucebasefinder");
    static long seed;
    static boolean hasSeed, seedCheck = true;
    static int minY = 8;

    // if ur reading this go outside
    static void load() {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(DIR.resolve("config.properties"))) {
            p.load(r);
            hasSeed = p.containsKey("seed");
            seed = Long.parseLong(p.getProperty("seed", "0"));
            seedCheck = Boolean.parseBoolean(p.getProperty("seedCheck", "true"));
            minY = Integer.parseInt(p.getProperty("minY", "8"));
        } catch (IOException | NumberFormatException ignored) {}
    }

    static void save() {
        Properties p = new Properties();
        if (hasSeed) p.setProperty("seed", Long.toString(seed));
        p.setProperty("seedCheck", Boolean.toString(seedCheck));
        p.setProperty("minY", Integer.toString(minY));
        try {
            Files.createDirectories(DIR);
            try (Writer w = Files.newBufferedWriter(DIR.resolve("config.properties"))) { p.store(w, null); }
        } catch (IOException e) { e.printStackTrace(); }
    }
}

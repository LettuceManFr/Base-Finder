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
    static boolean added = true, missing = true, swapped = true, dirt = true, sand = true, trees = false, caves = false;
    static int maxY = 319, range = 16, minSize = 3, opacity = 25;

    // if ur reading this go outside
    static void load() {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(DIR.resolve("config.properties"))) {
            p.load(r);
            added = flag(p, "added", true);
            missing = flag(p, "missing", true);
            swapped = flag(p, "swapped", true);
            dirt = flag(p, "dirt", true);
            sand = flag(p, "sand", true);
            trees = flag(p, "trees", false);
            caves = flag(p, "caves", false);
            maxY = Integer.parseInt(p.getProperty("maxY", "319"));
            range = Integer.parseInt(p.getProperty("range", "16"));
            minSize = Integer.parseInt(p.getProperty("minSize", "3"));
            opacity = Integer.parseInt(p.getProperty("opacity", "25"));
            hasSeed = p.containsKey("seed");
            seed = Long.parseLong(p.getProperty("seed", "0"));
            seedCheck = Boolean.parseBoolean(p.getProperty("seedCheck", "true"));
            minY = Integer.parseInt(p.getProperty("minY", "8"));
        } catch (IOException | NumberFormatException ignored) {}
    }

    private static boolean flag(Properties p, String key, boolean fallback) {
        return Boolean.parseBoolean(p.getProperty(key, Boolean.toString(fallback)));
    }

    static void save() {
        Properties p = new Properties();
        if (hasSeed) p.setProperty("seed", Long.toString(seed));
        p.setProperty("seedCheck", Boolean.toString(seedCheck));
        p.setProperty("added", Boolean.toString(added));
        p.setProperty("missing", Boolean.toString(missing));
        p.setProperty("swapped", Boolean.toString(swapped));
        p.setProperty("dirt", Boolean.toString(dirt));
        p.setProperty("sand", Boolean.toString(sand));
        p.setProperty("trees", Boolean.toString(trees));
        p.setProperty("caves", Boolean.toString(caves));
        p.setProperty("maxY", Integer.toString(maxY));
        p.setProperty("range", Integer.toString(range));
        p.setProperty("minSize", Integer.toString(minSize));
        p.setProperty("opacity", Integer.toString(opacity));
        p.setProperty("minY", Integer.toString(minY));
        try {
            Files.createDirectories(DIR);
            try (Writer w = Files.newBufferedWriter(DIR.resolve("config.properties"))) { p.store(w, null); }
        } catch (IOException e) { e.printStackTrace(); }
    }
}

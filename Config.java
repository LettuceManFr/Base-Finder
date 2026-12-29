package com.lettuce.basefinder;

// i need a job
import java.io.*;
import java.nio.file.*;
import java.util.Properties;

final class Config {
    static final Path DIR = Path.of(System.getProperty("user.home"), ".lettucebasefinder");
    static long seed;
    static boolean hasSeed, seedCheck = true;
    static boolean added = true, missing = true, swapped = true, dirt = true, sand = true, trees, caves;
    static int minY = 8, maxY = 319, near = 0, far = 8, minSize = 3, opacity = 25, maxShapes = 1500;

    static void load() {
        Properties p = new Properties();
        try (Reader r = Files.newBufferedReader(DIR.resolve("config.properties"))) {
            p.load(r);
            hasSeed = p.containsKey("seed");
            seed = Long.parseLong(p.getProperty("seed", "0"));
            seedCheck = flag(p, "seedCheck", true);
            added = flag(p, "added", true);
            missing = flag(p, "missing", true);
            swapped = flag(p, "swapped", true);
            dirt = flag(p, "dirt", true);
            sand = flag(p, "sand", true);
            trees = flag(p, "trees", false);
            caves = flag(p, "caves", false);
            minY = number(p, "minY", 8);
            maxY = number(p, "maxY", 319);
            near = number(p, "near", 0);
            far = number(p, "far", 8);
            minSize = number(p, "minSize", 3);
            opacity = number(p, "opacity", 25);
            maxShapes = number(p, "maxShapes", 1500);
        } catch (IOException | NumberFormatException ignored) {}
    }

    private static boolean flag(Properties p, String key, boolean fallback) {
        return Boolean.parseBoolean(p.getProperty(key, Boolean.toString(fallback)));
    }

    private static int number(Properties p, String key, int fallback) {
        return Integer.parseInt(p.getProperty(key, Integer.toString(fallback)));
    }

    static void save() {
        Properties p = new Properties();
        if (hasSeed) p.setProperty("seed", Long.toString(seed));
        boolean[] flags = {seedCheck, added, missing, swapped, dirt, sand, trees, caves};
        String[] flagNames = {"seedCheck", "added", "missing", "swapped", "dirt", "sand", "trees", "caves"};
        for (int i = 0; i < flags.length; i++) p.setProperty(flagNames[i], Boolean.toString(flags[i]));
        int[] numbers = {minY, maxY, near, far, minSize, opacity, maxShapes};
        String[] numberNames = {"minY", "maxY", "near", "far", "minSize", "opacity", "maxShapes"};
        for (int i = 0; i < numbers.length; i++) p.setProperty(numberNames[i], Integer.toString(numbers[i]));
        try {
            Files.createDirectories(DIR);
            try (Writer w = Files.newBufferedWriter(DIR.resolve("config.properties"))) { p.store(w, null); }
        } catch (IOException e) { e.printStackTrace(); }
    }
}

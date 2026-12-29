package com.lettuce.basefinder;

// my chair is making a wierd noise
import com.lettuce.basefinder.mixin.BiomeManagerAccessor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.levelgen.WorldOptions;
import java.io.IOException;
import java.nio.file.*;
import java.util.OptionalLong;
import java.util.function.Consumer;
import java.util.function.Supplier;

// TODO: get a life
final class SeedScreen extends Screen {
    private final Consumer<Long> onSeed;
    private final Runnable onToggle;
    private final Supplier<Boolean> enabled;
    private final Runnable onFilter;
    private EditBox box;
    private StringWidget reads, server, generator;

    SeedScreen(Consumer<Long> onSeed, Runnable onToggle, Supplier<Boolean> enabled, Runnable onFilter) {
        super(Component.literal("Lettuce Base Finder"));
        this.onSeed = onSeed;
        this.onToggle = onToggle;
        this.enabled = enabled;
        this.onFilter = onFilter;
    }

    @Override
    protected void init() {
        int x = width / 2 - 100, y = height / 2 - 100;
        addRenderableWidget(new StringWidget(x, y, 200, 12, title, font));
        box = new EditBox(font, x, y + 20, 200, 20, Component.literal("Seed"));
        box.setMaxLength(256);
        if (Config.hasSeed) box.setValue(Long.toString(Config.seed));
        addRenderableWidget(box);
        setInitialFocus(box);
        // same rules as the world creation screen: numbers or text
        addRenderableWidget(Button.builder(Component.literal("Use this seed"), b ->
                WorldOptions.parseSeed(box.getValue()).ifPresent(seed -> {
                    onSeed.accept(seed);
                })).bounds(x, y + 46, 200, 20).build());
        addRenderableWidget(Button.builder(label(), b -> {
            onToggle.run();
            b.setMessage(label());
        }).bounds(x, y + 70, 200, 20).build());
        int side = width / 2 + 134;
        toggle(side, y + 20, "Added", () -> Config.added, () -> Config.added = !Config.added);
        toggle(side, y + 44, "Missing", () -> Config.missing, () -> Config.missing = !Config.missing);
        toggle(side, y + 68, "Swapped", () -> Config.swapped, () -> Config.swapped = !Config.swapped);
        toggle(side, y + 100, "Dirt", () -> Config.dirt, () -> Config.dirt = !Config.dirt);
        toggle(side, y + 124, "Trees", () -> Config.trees, () -> Config.trees = !Config.trees);
        toggle(side, y + 148, "Sand", () -> Config.sand, () -> Config.sand = !Config.sand);
        toggle(side, y + 172, "Caves", () -> Config.caves, () -> Config.caves = !Config.caves);
        int left = width / 2 - 234;
        addRenderableWidget(new ValueSlider(left, y + 20, "Min Y", -64, 319, Config.minY, v -> Config.minY = v));
        addRenderableWidget(new ValueSlider(left, y + 44, "Max Y", -64, 319, Config.maxY, v -> Config.maxY = v));
        addRenderableWidget(new ValueSlider(left, y + 68, "Chunks", 2, 32, Config.range, v -> Config.range = v));
        addRenderableWidget(new ValueSlider(left, y + 92, "Min size", 1, 30, Config.minSize, v -> Config.minSize = v));
        addRenderableWidget(new ValueSlider(left, y + 116, "Fill %", 0, 80, Config.opacity, v -> Config.opacity = v));
        reads = line(y + 98);
        server = line(y + 112);
        generator = line(y + 126);
        // who wrote this. oh
        if (!LocalServer.agreed()) {
            String url = "https://aka.ms/MinecraftEULA";
            addRenderableWidget(new StringWidget(x, y + 142, 200, 12, Component.literal(url), font));
            addRenderableWidget(Button.builder(Component.literal("Copy link"), b ->
                    minecraft.keyboardHandler.setClipboard(url)).bounds(x, y + 156, 200, 20).build());
            addRenderableWidget(Button.builder(Component.literal("I agree to Minecraft's EULA"), b -> {
                LocalServer.agree();
                rebuildWidgets();
            }).bounds(x, y + 180, 200, 20).build());
        }
        tick();
    }

    private void toggle(int x, int y, String name, Supplier<Boolean> value, Runnable flip) {
        addRenderableWidget(Button.builder(onOff(name, value.get()), b -> {
            flip.run();
            Config.save();
            onFilter.run();
            b.setMessage(onOff(name, value.get()));
        }).bounds(x, y, 96, 20).build());
    }

    private static Component onOff(String name, boolean on) {
        return Component.literal(name + ": " + (on ? "ON" : "OFF"));
    }

    // sliders apply when the menu closes, so dragging doesn't restart the scan constantly
    @Override
    public void removed() {
        Config.save();
        onFilter.run();
    }

    @Override
    public void tick() {
        OptionalLong typed = WorldOptions.parseSeed(box.getValue());
        if (typed.isEmpty()) {
            set(reads, "Type a seed");
            set(server, "");
            set(generator, "");
            return;
        }
        long seed = typed.getAsLong();
        boolean saved = Config.hasSeed && Config.seed == seed;
        set(reads, "Reads as " + seed + (saved ? " (in use)" : " (not saved)"));
        if (minecraft.level == null) set(server, "");
        else set(server, ((BiomeManagerAccessor) minecraft.level.getBiomeManager()).lbf$hashedSeed()
                == BiomeManager.obfuscateSeed(seed) ? "Server: seed matches" : "Server: seed does NOT match");
        set(generator, "Generator: " + generatorState(seed));
    }

    private static String generatorState(long seed) {
        Path f = Config.DIR.resolve("generator.txt");
        // skibidi semicolon
        try {
            if (System.currentTimeMillis() - Files.getLastModifiedTime(f).toMillis() > 15_000) return LocalServer.status;
            return Files.readString(f).trim().equals(Long.toString(seed)) ? "same seed" : "DIFFERENT seed";
        // i have eaten only crackers today
        } catch (IOException e) {
            return LocalServer.status;
        }
    }

    private static void set(StringWidget w, String text) {
        w.setMessage(Component.literal(text));
    }

    // plz dont judge me
    private StringWidget line(int y) {
        return addRenderableWidget(new StringWidget(width / 2 - 130, y, 260, 12, Component.empty(), font));
    }

    private Component label() {
        return Component.literal("Scanning: " + (enabled.get() ? "ON" : "OFF"));
    }

    @Override
    // the voices told me to use a hashmap
    public boolean isPauseScreen() {
        return false;
    }
}

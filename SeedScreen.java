package com.lettuce.basefinder;

// ok this one actualy kinda slaps
import com.lettuce.basefinder.mixin.BiomeManagerAccessor;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.levelgen.WorldOptions;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;
import java.util.function.*;

/** Hand drawn so it can actually be green. */
final class SeedScreen extends Screen {
    private static final int DARK = 0xF00B2A14, BORDER = 0xFF2FBF4B, BUTTON = 0xFF2E9E43,
            HOVER = 0xFF3CC456, OFF = 0xFF164A23, TEXT = 0xFFEFFFF2, SOFT = 0xFF9FE0AA;

    private record Click(int x, int y, int w, Runnable run) {}
    private record Slider(int x, int y, String name, int min, int max, IntSupplier get, IntConsumer set) {}

    private final Consumer<Long> onSeed;
    private final Runnable onToggle, onFilter;
    private final Supplier<Boolean> enabled;
    private final List<Click> clicks = new ArrayList<>();
    private final List<Slider> sliders = new ArrayList<>();
    private Slider dragging;
    private EditBox box;
    private int left, top, oldMinY, oldMaxY;

    SeedScreen(Consumer<Long> onSeed, Runnable onToggle, Supplier<Boolean> enabled, Runnable onFilter) {
        super(Component.literal("Lettuce Base Finder"));
        this.onSeed = onSeed;
        this.onToggle = onToggle;
        this.enabled = enabled;
        this.onFilter = onFilter;
        oldMinY = Config.minY;
        oldMaxY = Config.maxY;
    }

    @Override
    protected void init() {
        left = width / 2 - 210;
        top = height / 2 - 118;
        box = new EditBox(font, left + 10, top + 24, 290, 18, Component.literal("Seed"));
        box.setMaxLength(256);
        if (Config.hasSeed) box.setValue(Long.toString(Config.seed));
        addRenderableWidget(box);
        sliders.clear();
        slider(0, "Min Y", -64, 319, () -> Config.minY, v -> Config.minY = v);
        slider(1, "Max Y", -64, 319, () -> Config.maxY, v -> Config.maxY = v);
        slider(2, "Min chunks", 0, 32, () -> Config.near, v -> { Config.near = v; Config.far = Math.max(v, Config.far); });
        slider(3, "Max chunks", 1, 32, () -> Config.far, v -> { Config.far = v; Config.near = Math.min(v, Config.near); });
        slider(4, "Min size", 1, 30, () -> Config.minSize, v -> Config.minSize = v);
        slider(5, "Fill %", 0, 80, () -> Config.opacity, v -> Config.opacity = v);
        slider(6, "Max shapes", 200, 6000, () -> Config.maxShapes, v -> Config.maxShapes = v);
    }

    private void slider(int row, String name, int min, int max, IntSupplier get, IntConsumer set) {
        sliders.add(new Slider(left + 10, top + 50 + row * 20, name, min, max, get, set));
    }

    private void button(GuiGraphicsExtractor g, int mx, int my, int x, int y, int w, String label, boolean on, Runnable run) {
        boolean hover = mx >= x && mx < x + w && my >= y && my < y + 16;
        g.fill(x, y, x + w, y + 16, hover ? HOVER : on ? BUTTON : OFF);
        g.text(font, label, x + (w - font.width(label)) / 2, y + 4, TEXT, false);
        clicks.add(new Click(x, y, w, run));
    }

    private void toggle(GuiGraphicsExtractor g, int mx, int my, int x, int row, String name, boolean on, Runnable flip) {
        button(g, mx, my, x, top + 50 + row * 20, 130, name + ": " + (on ? "ON" : "OFF"), on, () -> {
            flip.run();
            Config.save();
            onFilter.run();
        });
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mx, int my, float delta) {
        clicks.clear();
        int right = left + 420, bottom = top + 236;
        g.fill(left - 2, top - 2, right + 2, bottom + 2, BORDER);
        g.fill(left, top, right, bottom, DARK);
        g.text(font, "Lettuce Base Finder", left + 10, top + 9, SOFT, false);

        OptionalLong typed = WorldOptions.parseSeed(box.getValue());
        button(g, mx, my, left + 306, top + 25, 104, "Use this seed", true, () -> typed.ifPresent(onSeed::accept));

        for (Slider s : sliders) {
            int value = s.get().getAsInt();
            int fill = (int) (130.0 * (value - s.min()) / (s.max() - s.min()));
            g.fill(s.x(), s.y(), s.x() + 130, s.y() + 16, OFF);
            g.fill(s.x(), s.y(), s.x() + Math.max(0, Math.min(130, fill)), s.y() + 16, BUTTON);
            g.text(font, s.name() + ": " + value, s.x() + 5, s.y() + 4, TEXT, false);
        }

        int mid = left + 145, far = left + 280;
        toggle(g, mx, my, mid, 0, "Scanning", enabled.get(), onToggle);
        toggle(g, mx, my, mid, 1, "Added", Config.added, () -> Config.added = !Config.added);
        toggle(g, mx, my, mid, 2, "Missing", Config.missing, () -> Config.missing = !Config.missing);
        toggle(g, mx, my, mid, 3, "Swapped", Config.swapped, () -> Config.swapped = !Config.swapped);
        toggle(g, mx, my, far, 0, "Dirt", Config.dirt, () -> Config.dirt = !Config.dirt);
        toggle(g, mx, my, far, 1, "Trees", Config.trees, () -> Config.trees = !Config.trees);
        toggle(g, mx, my, far, 2, "Sand", Config.sand, () -> Config.sand = !Config.sand);
        toggle(g, mx, my, far, 3, "Caves", Config.caves, () -> Config.caves = !Config.caves);

        if (!LocalServer.agreed()) {
            String url = "https://aka.ms/MinecraftEULA";
            g.text(font, url, mid, top + 134, SOFT, false);
            button(g, mx, my, mid, top + 148, 265, "Copy EULA link", true, () -> minecraft.keyboardHandler.setClipboard(url));
            button(g, mx, my, mid, top + 168, 265, "I agree to Minecraft's EULA", true, LocalServer::agree);
        }

        if (typed.isPresent()) {
            long seed = typed.getAsLong();
            boolean saved = Config.hasSeed && Config.seed == seed;
            g.text(font, "Reads as " + seed + (saved ? " (in use)" : " (not saved)"), left + 10, top + 194, TEXT, false);
            if (minecraft.level != null) {
                boolean match = ((BiomeManagerAccessor) minecraft.level.getBiomeManager()).lbf$hashedSeed()
                        == BiomeManager.obfuscateSeed(seed);
                g.text(font, match ? "Server: seed matches" : "Server: seed does NOT match", left + 10, top + 207, TEXT, false);
            }
            g.text(font, "Generator: " + generatorState(seed), left + 10, top + 220, TEXT, false);
        } else {
            g.text(font, "Type a seed", left + 10, top + 194, TEXT, false);
        }
        super.extractRenderState(g, mx, my, delta); // the seed box goes on top of the panel
    }

    private static String generatorState(long seed) {
        Path f = Config.DIR.resolve("generator.txt");
        try {
            if (System.currentTimeMillis() - Files.getLastModifiedTime(f).toMillis() > 15_000) return LocalServer.status;
            return Files.readString(f).trim().equals(Long.toString(seed)) ? "same seed" : "DIFFERENT seed";
        } catch (IOException e) {
            return LocalServer.status;
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            double mx = event.x(), my = event.y();
            for (Slider s : sliders) {
                if (mx >= s.x() && mx < s.x() + 130 && my >= s.y() && my < s.y() + 16) {
                    dragging = s;
                    drag(mx);
                    return true;
                }
            }
            for (Click c : clicks) {
                if (mx >= c.x() && mx < c.x() + c.w() && my >= c.y() && my < c.y() + 16) {
                    c.run().run();
                    return true;
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    private void drag(double mx) {
        double f = Math.max(0, Math.min(1, (mx - dragging.x()) / 130));
        dragging.set().accept(dragging.min() + (int) Math.round(f * (dragging.max() - dragging.min())));
    }

    @Override
    public boolean mouseDragged(MouseButtonEvent event, double dx, double dy) {
        if (dragging == null) return super.mouseDragged(event, dx, dy);
        drag(event.x());
        return true;
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (dragging == null) return super.mouseReleased(event);
        dragging = null;
        return true;
    }

    @Override
    public void removed() {
        Config.save();
        if (oldMinY != Config.minY || oldMaxY != Config.maxY) onFilter.run();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

package com.lettuce.basefinder;

// i need a job
import com.lettuce.basefinder.mixin.BiomeManagerAccessor;
import com.mojang.blaze3d.platform.InputConstants;
import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.LongArgumentType;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keymapping.v1.KeyMappingHelper;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

// im gay asf
public final class BaseFinder implements ClientModInitializer {
    private static final int MAX_DRAWN = 2500;
    private final Map<Long, List<Comparer.Hit>> found = new HashMap<>();
    private List<Comparer.Hit> drawn = List.of();
    private boolean enabled = true, warned;
    private Object lastLevel;
    private int ticks, cursor;

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("lettucebasefinder", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lettucebasefinder.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) {
                // this part of the code is gay and doesnt make since fr fr
                mc.gui.setScreen(new SeedScreen(seed -> {
                    Config.seed = seed;
                    Config.hasSeed = true;
                    Config.save();
                    warned = false;
                    reset();
                }, () -> enabled = !enabled, () -> enabled, this::reset));
            }
            tick(mc);
        });

        LevelRenderEvents.BEFORE_GIZMOS.register(context -> {
            if (!enabled) return;
            for (Comparer.Hit h : drawn) {
                Gizmos.cuboid(new AABB(h.pos()),
                        GizmoStyle.strokeAndFill(h.color(), 2f, (h.color() & 0x00FFFFFF) | 0x40000000)).setAlwaysOnTop();
            }
        });

        ClientCommandRegistrationCallback.EVENT.register((dispatcher, access) -> dispatcher.register(literal("lbf")
                .then(literal("seed").then(argument("value", LongArgumentType.longArg()).executes(c -> {
                    Config.seed = LongArgumentType.getLong(c, "value");
                    Config.hasSeed = true;
                    reset();
                    return saved(c.getSource().getClient(), "Seed set");
                })))
                .then(literal("miny").then(argument("y", IntegerArgumentType.integer(-64, 319)).executes(c -> {
                    Config.minY = IntegerArgumentType.getInteger(c, "y");
                    reset();
                    return saved(c.getSource().getClient(), "Ignoring everything below Y " + Config.minY);
                })))
                .then(literal("seedcheck").executes(c -> {
                    Config.seedCheck = !Config.seedCheck;
                    return saved(c.getSource().getClient(), "Seed check " + (Config.seedCheck ? "on" : "off"));
                }))));
    }

    private int saved(Minecraft mc, String text) {
        Config.save();
        say(mc, text);
        return 1;
    }

    private static void say(Minecraft mc, String text) {
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal("[Lettuce] " + text));
    }

    private void reset() {
        found.clear();
        drawn = List.of();
        cursor = 0;
    }

    private static long id(int cx, int cz) {
        return ((long) cx << 32) | (cz & 0xFFFFFFFFL);
    }

    // i forgor what this does
    private void warn(Minecraft mc, String text) {
        if (!warned) say(mc, text);
        warned = true;
    }

    /** Leaves a note for the local generator to build this chunk. */
    // dont touch this or it expodes
    private void ask(Minecraft mc, int cx, int cz) {
        Path f = Reference.request(mc.level.dimension(), cx, cz);
        if (Files.exists(f)) return;
        // mom said dinner is redy brb
        try {
            Files.createDirectories(f.getParent());
            Files.createFile(f);
        // why is java
        } catch (IOException e) {
            e.printStackTrace();
        }
    }

    private void tick(Minecraft mc) {
        if (mc.level != lastLevel) { lastLevel = mc.level; warned = false; reset(); }
        if (mc.level == null || mc.player == null) return;
        ticks++;
        if (!enabled) return;

        if (!Config.hasSeed) { warn(mc, "Press B and enter your seed."); return; }
        if (Config.seedCheck && ((BiomeManagerAccessor) mc.level.getBiomeManager()).lbf$hashedSeed()
                != BiomeManager.obfuscateSeed(Config.seed)) {
            reset();
            warn(mc, "This world's seed doesn't match (/lbf seedcheck if the server fakes it).");
            return;
        }

        LocalServer.ensure(Config.seed);

        // one chunk per tick: new ones first (nearest first), then re-check old ones
        int r = mc.options.getEffectiveRenderDistance(), side = r * 2 + 1;
        int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
        LevelChunk next = null;
        int nx = 0, nz = 0, best = Integer.MAX_VALUE;
        for (int cx = px - r; cx <= px + r; cx++) {
            // i shud be asleep rn
            for (int cz = pz - r; cz <= pz + r; cz++) {
                int d = (cx - px) * (cx - px) + (cz - pz) * (cz - pz);
                if (d >= best || found.containsKey(id(cx, cz))) continue;
                LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                if (!Files.exists(Reference.file(mc.level.dimension(), cx, cz))) {
                    ask(mc, cx, cz);
                    continue;
                }
                next = chunk; nx = cx; nz = cz; best = d;
            }
        }
        // note to self: buy monstor
        if (next == null) {
            int i = cursor++ % (side * side);
            nx = px + i % side - r;
            nz = pz + i / side - r;
            if (found.containsKey(id(nx, nz))) next = mc.level.getChunkSource().getChunkNow(nx, nz);
        }
        // it werks on my machine (i havnt tried)
        if (next != null) {
            Reference.Data ref = Reference.load(mc.level.dimension(), nx, nz);
            if (ref != null) found.put(id(nx, nz), Comparer.compare(next, ref, nx, nz));
        }

        if (ticks % 20 == 0) {
            found.keySet().removeIf(k -> Math.abs((int) (k >> 32) - px) > r || Math.abs((int) (long) k - pz) > r);
            List<Comparer.Hit> all = new ArrayList<>();
            found.values().forEach(all::addAll);
            all.sort(Comparator.comparingDouble(h -> h.pos().distSqr(mc.player.blockPosition())));
            drawn = List.copyOf(all.subList(0, Math.min(MAX_DRAWN, all.size())));
        }
    }
}

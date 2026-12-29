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
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import net.minecraft.core.BlockPos;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

// im gay asf
public final class BaseFinder implements ClientModInitializer {
    private final Map<Long, List<Comparer.Hit>> found = new HashMap<>();
    private Mesh mesh = Mesh.build(List.of());
    // heavy stuff happens here so the game thread doesnt have to
    private final ExecutorService worker = Executors.newSingleThreadExecutor(r -> {
        Thread t = new Thread(r, "Lettuce Base Finder");
        t.setDaemon(true);
        t.setPriority(Thread.MIN_PRIORITY);
        return t;
    });
    private final Map<Long, Integer> retryAt = new HashMap<>();
    private boolean comparing, meshing;
    private int epoch;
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
            mesh.draw();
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
        if (mc.player != null) mc.player.sendSystemMessage(Component.literal("[Lettuce Base Finder] " + text));
    }

    private void reset() {
        found.clear();
        mesh = Mesh.build(List.of());
        cursor = 0;
        epoch++;
        retryAt.clear();
    }

    private static int distance(int dx, int dz) {
        return Math.max(Math.abs(dx), Math.abs(dz));
    }

    /** New chunks first (nearest first), then re-check old ones. */
    private void scanNext(Minecraft mc, int px, int pz, int near, int far) {
        var dim = mc.level.dimension();
        LevelChunk next = null;
        int nx = 0, nz = 0, best = Integer.MAX_VALUE;
        for (int cx = px - far; cx <= px + far; cx++) {
            for (int cz = pz - far; cz <= pz + far; cz++) {
                int d = (cx - px) * (cx - px) + (cz - pz) * (cz - pz);
                long key = id(cx, cz);
                if (d >= best || distance(cx - px, cz - pz) < near || found.containsKey(key)
                        || retryAt.getOrDefault(key, 0) > ticks) continue;
                LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                if (!Files.exists(Reference.file(dim, cx, cz))) {
                    ask(mc, cx, cz);
                    retryAt.put(key, ticks + 40); // looking at the disk every tick is slow
                    continue;
                }
                next = chunk; nx = cx; nz = cz; best = d;
            }
        }
        if (next == null) {
            if (ticks % 10 != 0) return;
            int side = far * 2 + 1, i = cursor++ % (side * side);
            nx = px + i % side - far;
            nz = pz + i / side - far;
            if (found.containsKey(id(nx, nz))) next = mc.level.getChunkSource().getChunkNow(nx, nz);
        }
        if (next == null) return;
        LevelChunk chunk = next;
        int cx = nx, cz = nz, started = epoch;
        comparing = true;
        worker.execute(() -> {
            List<Comparer.Hit> result = null;
            try {
                Reference.Data ref = Reference.load(dim, cx, cz);
                if (ref != null) result = Comparer.compare(chunk, ref, cx, cz);
            } catch (RuntimeException e) {
                e.printStackTrace(); // chunk changed under us, it gets another go later
            }
            List<Comparer.Hit> hits = result;
            mc.execute(() -> {
                comparing = false;
                if (started == epoch && hits != null) found.put(id(cx, cz), hits);
            });
        });
    }

    private void remesh(Minecraft mc, int px, int pz, int near, int far) {
        found.keySet().removeIf(k -> distance((int) (k >> 32) - px, (int) (long) k - pz) > far);
        List<Comparer.Hit> all = new ArrayList<>();
        found.forEach((k, hits) -> {
            if (distance((int) (k >> 32) - px, (int) (long) k - pz) >= near) all.addAll(hits);
        });
        BlockPos from = mc.player.blockPosition();
        int started = epoch;
        meshing = true;
        worker.execute(() -> {
            Mesh built = null;
            try {
                all.sort(Comparator.comparingDouble(h -> h.pos().distSqr(from)));
                built = Mesh.build(all);
            } catch (RuntimeException e) {
                e.printStackTrace();
            }
            Mesh result = built;
            mc.execute(() -> {
                meshing = false;
                if (started == epoch && result != null) mesh = result;
            });
        });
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

        int far = Math.min(Config.far, mc.options.getEffectiveRenderDistance());
        int near = Math.min(Config.near, far);
        int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
        if (!comparing && ticks % 2 == 0) scanNext(mc, px, pz, near, far);
        if (!meshing && ticks % 30 == 0) remesh(mc, px, pz, near, far);
    }
}

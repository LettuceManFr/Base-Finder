package com.lettuce.basefinder;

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
import net.minecraft.client.server.IntegratedServer;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.lwjgl.glfw.GLFW;
import java.util.*;

import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.argument;
import static net.fabricmc.fabric.api.client.command.v2.ClientCommands.literal;

public final class BaseFinder implements ClientModInitializer {
    private static final int MAX_DRAWN = 2500;
    private final Map<Long, List<Comparer.Hit>> found = new HashMap<>();
    private final ArrayDeque<int[]> toGenerate = new ArrayDeque<>();
    private List<Comparer.Hit> drawn = List.of();
    private volatile boolean generating;
    private boolean enabled;
    private Object lastLevel;
    private IntegratedServer genServer;
    private net.minecraft.resources.ResourceKey<net.minecraft.world.level.Level> genDim;
    private int ticks, cursor;

    @Override
    public void onInitializeClient() {
        Config.load();
        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath("lettucebasefinder", "main"));
        KeyMapping key = KeyMappingHelper.registerKeyMapping(new KeyMapping(
                "key.lettucebasefinder.toggle", InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_B, category));

        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            while (key.consumeClick()) {
                enabled = !enabled;
                say(mc, enabled ? "ON" : "OFF");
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
                .then(literal("range").then(argument("chunks", IntegerArgumentType.integer(1, 16)).executes(c -> {
                    Config.range = IntegerArgumentType.getInteger(c, "chunks");
                    reset();
                    return saved(c.getSource().getClient(), "Range " + Config.range + " chunks");
                })))
                .then(literal("seedcheck").executes(c -> {
                    Config.seedCheck = !Config.seedCheck;
                    return saved(c.getSource().getClient(), "Seed check " + (Config.seedCheck ? "on" : "off"));
                }))
                .then(literal("generate").then(argument("radius", IntegerArgumentType.integer(1, 32)).executes(c -> {
                    generate(c.getSource().getClient(), IntegerArgumentType.getInteger(c, "radius"));
                    return 1;
                })))));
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

    private void generate(Minecraft mc, int radius) {
        IntegratedServer server = mc.getSingleplayerServer();
        if (server == null) { say(mc, "Run this in a singleplayer world made with your seed."); return; }
        ServerLevel level = server.getLevel(mc.level.dimension());
        if (!Config.hasSeed || level.getSeed() != Config.seed) {
            say(mc, "This world's seed doesn't match. Use /lbf seed <number>, then make a world with it.");
            return;
        }
        toGenerate.clear();
        genServer = server;
        genDim = mc.level.dimension();
        int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
        for (int x = -radius; x <= radius; x++)
            for (int z = -radius; z <= radius; z++) toGenerate.add(new int[]{px + x, pz + z});
        say(mc, "Saving " + toGenerate.size() + " chunks. Stay in this world until it says done.");
    }

    private void generateStep(Minecraft mc) {
        if (toGenerate.isEmpty() || generating) return;
        if (mc.getSingleplayerServer() != genServer) { toGenerate.clear(); return; }
        int[] c = toGenerate.poll();
        generating = true;
        genServer.execute(() -> {
            try {
                ServerLevel level = genServer.getLevel(genDim);
                Reference.save(level.getChunk(c[0], c[1]), genDim, c[0], c[1], level.getMinY(), level.getMaxY());
            } catch (Exception e) {
                e.printStackTrace();
                mc.execute(() -> say(mc, "Failed to save a chunk, check the log."));
            } finally {
                generating = false;
                if (toGenerate.isEmpty()) mc.execute(() -> say(mc, "Done. Join the server and press B."));
            }
        });
    }

    private void tick(Minecraft mc) {
        if (mc.level != lastLevel) { lastLevel = mc.level; reset(); }
        if (mc.level == null || mc.player == null) return;
        generateStep(mc);
        if (!enabled || ++ticks % 2 != 0) return;

        if (!Config.hasSeed) { enabled = false; say(mc, "Set your seed first: /lbf seed <number>"); return; }
        if (Config.seedCheck && ((BiomeManagerAccessor) mc.level.getBiomeManager()).lbf$hashedSeed()
                != BiomeManager.obfuscateSeed(Config.seed)) {
            enabled = false;
            say(mc, "This server's seed doesn't match (/lbf seedcheck if the server fakes it).");
            return;
        }

        // one chunk per step, walking the square around the player
        int r = Config.range, side = r * 2 + 1;
        int px = mc.player.getBlockX() >> 4, pz = mc.player.getBlockZ() >> 4;
        int i = cursor++ % (side * side);
        int cx = px + i % side - r, cz = pz + i / side - r;
        LevelChunk chunk = mc.level.getChunkSource().getChunkNow(cx, cz);
        long id = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
        Reference.Data ref = chunk == null ? null : Reference.load(mc.level.dimension(), cx, cz);
        if (ref == null) found.remove(id);
        else found.put(id, Comparer.compare(chunk, ref, cx, cz));

        if (ticks % 20 == 0) {
            found.keySet().removeIf(k -> Math.abs((int) (k >> 32) - px) > r || Math.abs((int) (long) k - pz) > r);
            List<Comparer.Hit> all = new ArrayList<>();
            found.values().forEach(all::addAll);
            all.sort(Comparator.comparingDouble(h -> h.pos().distSqr(mc.player.blockPosition())));
            drawn = List.copyOf(all.subList(0, Math.min(MAX_DRAWN, all.size())));
        }
    }
}

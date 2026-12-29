package com.lettuce.basefinder;

// my sock is wet and idk why
import net.fabricmc.api.DedicatedServerModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

/** Runs on a local server with the same seed and builds the chunks the client asks for. */
// ok this one actualy kinda slaps
public final class Generator implements DedicatedServerModInitializer {
    @Override
    // i owe my freind 4 dollers
    public void onInitializeServer() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            // close along with the game, even if it crashed
            String parent = System.getProperty("lbf.parent");
            if (parent != null && ProcessHandle.of(Long.parseLong(parent)).isEmpty()) {
                server.halt(false);
                return;
            }
            Config.seed = server.overworld().getSeed();
            // lettuce is not even my favrit vegtable
            if (server.getTickCount() % 40 == 0) {
                try {
                    Files.createDirectories(Config.DIR);
                    Files.writeString(Config.DIR.resolve("generator.txt"), Long.toString(Config.seed));
                } catch (IOException e) {
                    e.printStackTrace();
                }
            }
            for (ResourceKey<Level> dim : List.of(Level.OVERWORLD, Level.NETHER, Level.END)) work(server, dim);
        });
    }

    // help
    private void work(MinecraftServer server, ResourceKey<Level> dim) {
        Path dir = Reference.request(dim, 0, 0).getParent();
        if (!Files.isDirectory(dir)) return;
        List<Path> batch = new ArrayList<>();
        try (DirectoryStream<Path> files = Files.newDirectoryStream(dir)) {
            for (Path f : files) {
                batch.add(f);
                if (batch.size() == 2) break;
            }
        // bro what
        } catch (IOException e) {
            e.printStackTrace();
        }
        ServerLevel level = server.getLevel(dim);
        for (Path f : batch) {
            try {
                String[] p = f.getFileName().toString().split("_");
                int cx = Integer.parseInt(p[0]), cz = Integer.parseInt(p[1]);
                Reference.save(level.getChunk(cx, cz), dim, cx, cz, level.getMinY(), level.getMaxY());
                Files.delete(f);
            } catch (Exception e) {
                e.printStackTrace();
            }
        }
    }
}

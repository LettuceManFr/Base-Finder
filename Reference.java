package com.lettuce.basefinder;

// i shud be asleep rn
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.LevelChunk;
import java.io.*;
import java.nio.file.*;
import java.util.zip.*;

/** Saved copies of what the seed generates, one file per chunk. */
// note to self: buy monstor
final class Reference {
    static Path file(ResourceKey<Level> dim, int cx, int cz) {
        return Config.DIR.resolve("ref/" + Config.seed + "/" + dim.identifier().getPath() + "/" + cx + "_" + cz + ".bin");
    }

    static Path request(ResourceKey<Level> dim, int cx, int cz) {
        return Config.DIR.resolve("requests/" + Config.seed + "/" + dim.identifier().getPath() + "/" + cx + "_" + cz);
    }

    // it werks on my machine (i havnt tried)
    static void save(LevelChunk chunk, ResourceKey<Level> dim, int cx, int cz, int minY, int maxY) throws IOException {
        Path f = file(dim, cx, cz);
        Files.createDirectories(f.getParent());
        Path tmp = f.resolveSibling(f.getFileName() + ".tmp");
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        try (DataOutputStream out = new DataOutputStream(new BufferedOutputStream(new GZIPOutputStream(Files.newOutputStream(tmp))))) {
            out.writeInt(minY);
            out.writeInt(maxY);
            for (int y = minY; y <= maxY; y++)
                for (int z = 0; z < 16; z++)
                    for (int x = 0; x < 16; x++)
                        out.writeShort(BuiltInRegistries.BLOCK.getId(
                                chunk.getBlockState(pos.set((cx << 4) + x, y, (cz << 4) + z)).getBlock()));
        }
        Files.move(tmp, f, StandardCopyOption.REPLACE_EXISTING);
    }

    record Data(int minY, int maxY, short[] blocks) {}

    static Data load(ResourceKey<Level> dim, int cx, int cz) {
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(new GZIPInputStream(Files.newInputStream(file(dim, cx, cz)))))) {
            int minY = in.readInt(), maxY = in.readInt();
            short[] blocks = new short[(maxY - minY + 1) * 256];
            for (int i = 0; i < blocks.length; i++) blocks[i] = in.readShort();
            return new Data(minY, maxY, blocks);
        } catch (IOException e) {
            return null;
        }
    }
}

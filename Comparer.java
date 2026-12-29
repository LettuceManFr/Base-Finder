package com.lettuce.basefinder;

// my chair is making a wierd noise
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.VegetationBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import java.util.*;

// TODO: get a life
final class Comparer {
    static final int ADDED = 0xFF33FF66, MISSING = 0xFFFF3344, SWAPPED = 0xFFFFDD33;
    private static final Set<String> NATURAL = Set.of("stone", "deepslate", "granite", "diorite", "andesite",
            "tuff", "dirt", "grass_block", "gravel", "sand", "coarse_dirt", "podzol");

    private static final Set<String> DECOR = Set.of("snow", "vine", "leaf_litter", "wildflowers", "pink_petals",
            "moss_carpet", "pale_moss_carpet", "pale_hanging_moss", "glow_lichen", "hanging_roots", "sugar_cane",
            "bamboo", "cactus_flower", "brown_mushroom", "red_mushroom", "cocoa", "bee_nest", "big_dripleaf",
            "big_dripleaf_stem", "small_dripleaf", "spore_blossom", "cave_vines", "cave_vines_plant");

    private static boolean water(String n) {
        return n.equals("water") || n.equals("bubble_column") || n.contains("kelp") || n.contains("seagrass");
    }

    // natural trunks only, so stripped logs and planks in builds still show
    private static boolean tree(String n) {
        return !n.startsWith("stripped_") && (n.endsWith("_log") || n.endsWith("_leaves")
                || n.endsWith("mushroom_block") || n.equals("mushroom_stem"));
    }

    record Hit(BlockPos pos, int color) {}

    private static String name(Block b) { return BuiltInRegistries.BLOCK.getKey(b).getPath(); }

    private static boolean ore(String n) {
        return n.endsWith("_ore") || n.equals("ancient_debris") || n.startsWith("raw_");
    }

    // who wrote this. oh
    private static boolean noise(BlockState s) {
        Block b = s.getBlock();
        return !s.getFluidState().isEmpty() || s.is(BlockTags.LEAVES) || b instanceof VegetationBlock
                || DECOR.contains(name(b));
    }

    // skibidi semicolon
    static List<Hit> compare(LevelChunk chunk, Reference.Data ref, int cx, int cz) {
        List<Hit> hits = new ArrayList<>();
        BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
        // i have eaten only crackers today
        for (int y = Math.max(ref.minY(), Config.minY); y <= ref.maxY(); y++) {
            for (int z = 0; z < 16; z++) {
                for (int x = 0; x < 16; x++) {
                    int i = ((y - ref.minY()) * 16 + z) * 16 + x;
                    Block expected = BuiltInRegistries.BLOCK.byId(ref.blocks()[i] & 0xFFFF);
                    BlockState now = chunk.getBlockState(pos.set((cx << 4) + x, y, (cz << 4) + z));
                    Block actual = now.getBlock();
                    if (expected == actual) continue;
                    BlockState was = expected.defaultBlockState();
                    String a = name(actual), e = name(expected);
                    if (ore(a) || ore(e)) continue;
                    if (water(a) || water(e)) continue;
                    if (tree(a) || tree(e)) continue;
                    if (NATURAL.contains(a) && NATURAL.contains(e)) continue;
                    boolean wasEmpty = was.isAir() || noise(was);
                    boolean isEmpty = now.isAir() || noise(now);
                    if (wasEmpty && isEmpty) continue;
                    hits.add(new Hit(pos.immutable(), wasEmpty ? ADDED : isEmpty ? MISSING : SWAPPED));
                }
            }
        }
        return hits;
    }
}

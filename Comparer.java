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

    private static final Set<String> FLOW_MADE = Set.of("cobblestone", "stone", "obsidian", "basalt");
    private static final Set<String> DIRT = Set.of("dirt", "grass_block", "coarse_dirt", "podzol", "rooted_dirt",
            "mud", "dirt_path");
    private static final Set<String> SAND = Set.of("sand", "red_sand", "suspicious_sand");

    private static boolean hidden(String n, boolean empty) {
        return empty || (!Config.dirt && DIRT.contains(n)) || (!Config.sand && SAND.contains(n))
                || (!Config.trees && tree(n));
    }

    // did the seed put water or lava within two blocks of here? (same chunk only)
    private static boolean nearFluid(Reference.Data ref, int x, int y, int z) {
        for (int dy = -1; dy <= 2; dy++)
            for (int dz = -2; dz <= 2; dz++)
                for (int dx = -2; dx <= 2; dx++) {
                    int nx = x + dx, ny = y + dy, nz = z + dz;
                    if (nx < 0 || nx > 15 || nz < 0 || nz > 15 || ny < ref.minY() || ny > ref.maxY()) continue;
                    int i = ((ny - ref.minY()) * 16 + nz) * 16 + nx;
                    if (!BuiltInRegistries.BLOCK.byId(ref.blocks()[i] & 0xFFFF).defaultBlockState().getFluidState().isEmpty())
                        return true;
                }
        return false;
    }

    private static final Set<String> CAVE_DECOR = Set.of("moss_block", "pale_moss_block", "azalea",
            "flowering_azalea", "clay", "dripstone_block", "pointed_dripstone", "cobweb", "magma_block",
            "amethyst_block", "budding_amethyst", "amethyst_cluster", "small_amethyst_bud", "medium_amethyst_bud",
            "large_amethyst_bud");
    private static final Set<String> CAVE_STONE = Set.of("stone", "deepslate", "granite", "diorite", "andesite",
            "tuff", "dirt", "calcite", "smooth_basalt", "infested_stone", "infested_deepslate");

    private static boolean caveDecor(String n) {
        return CAVE_DECOR.contains(n) || n.startsWith("sculk");
    }

    private static boolean caveStone(String n) {
        return CAVE_STONE.contains(n);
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
        for (int y = Math.max(ref.minY(), Config.minY); y <= Math.min(ref.maxY(), Config.maxY); y++) {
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
                    if (water(a) || water(e) || a.equals("lava") || e.equals("lava")) continue;
                    // gravel falls once the server ticks the chunk, the generator copy never does
                    if (a.endsWith("gravel") || e.endsWith("gravel")) continue;
                    if (FLOW_MADE.contains(a) && nearFluid(ref, x, y, z)) continue;
                    if (NATURAL.contains(a) && NATURAL.contains(e)) continue;
                    boolean wasEmpty = was.isAir() || noise(was);
                    boolean isEmpty = now.isAir() || noise(now);
                    if (wasEmpty && isEmpty) continue;
                    // hide a category only when nothing else is involved, so a build in its place still shows
                    if (hidden(e, wasEmpty) && hidden(a, isEmpty)) continue;
                    if (wasEmpty ? !Config.added : isEmpty ? !Config.missing : !Config.swapped) continue;
                    if (!Config.caves) {
                        // growth and cave decoration never lines up, in either direction
                        if ((wasEmpty || caveDecor(e) || caveStone(e)) && (isEmpty || caveDecor(a) || caveStone(a))
                                && (caveDecor(a) || caveDecor(e))) continue;
                        // extra or swapped stone underground is generation noise; mined-out stone still shows
                        if (y < 60 && caveStone(a) && (wasEmpty || caveStone(e))) continue;
                    }
                    hits.add(new Hit(pos.immutable(), wasEmpty ? ADDED : isEmpty ? MISSING : SWAPPED));
                }
            }
        }
        return hits;
    }
}

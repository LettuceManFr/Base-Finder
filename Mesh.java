package com.lettuce.basefinder;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Turns touching blocks of one colour into a single shell: no inner faces, no inner lines. */
final class Mesh {
    private static final int MAX_FACES = 8000;

    private record Face(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {}
    private record Line(Vec3 from, Vec3 to, int color) {}

    private final List<Face> faces = new ArrayList<>();
    private final Set<Line> lines = new HashSet<>();

    /** hits should be sorted nearest first, so the closest shapes survive the cap. */
    static Mesh build(List<Comparer.Hit> hits) {
        Map<BlockPos, Integer> blocks = new HashMap<>();
        for (Comparer.Hit h : hits) blocks.put(h.pos(), h.color());
        Mesh mesh = new Mesh();
        Set<BlockPos> seen = new HashSet<>();
        for (Comparer.Hit h : hits) {
            if (mesh.faces.size() >= MAX_FACES) break;
            if (!seen.add(h.pos())) continue;
            // collect everything connected to this block
            List<BlockPos> group = new ArrayList<>(List.of(h.pos()));
            for (int i = 0; i < group.size(); i++) {
                for (Direction dir : Direction.values()) {
                    BlockPos next = group.get(i).relative(dir);
                    if (same(blocks, next, h.color()) && seen.add(next)) group.add(next);
                }
            }
            if (group.size() < Config.minSize) continue;
            for (BlockPos pos : group) mesh.add(blocks, pos, h.color());
        }
        return mesh;
    }

    private static boolean same(Map<BlockPos, Integer> blocks, BlockPos pos, int color) {
        Integer c = blocks.get(pos);
        return c != null && c == color;
    }

    private void add(Map<BlockPos, Integer> blocks, BlockPos pos, int color) {
        for (Direction n : Direction.values()) {
            if (same(blocks, pos.relative(n), color)) continue;
            List<Direction> sides = new ArrayList<>();
            for (Direction d : Direction.values()) if (d.getAxis() != n.getAxis()) sides.add(d);
            Direction u = sides.get(0), v = sides.get(2);
            faces.add(new Face(corner(pos, n, u, v), corner(pos, n, u.getOpposite(), v),
                    corner(pos, n, u.getOpposite(), v.getOpposite()), corner(pos, n, u, v.getOpposite()), color));
            for (Direction t : sides) {
                // no line where the surface carries on flat into the next block
                BlockPos beside = pos.relative(t);
                if (same(blocks, beside, color) && !same(blocks, beside.relative(n), color)) continue;
                Direction other = t.getAxis() == u.getAxis() ? v : u;
                Vec3 from = corner(pos, n, t, other), to = corner(pos, n, t, other.getOpposite());
                lines.add(new Line(from, to, color));
            }
        }
    }

    private static Vec3 corner(BlockPos p, Direction a, Direction b, Direction c) {
        return new Vec3(
                p.getX() + 0.5 + 0.5 * (a.getStepX() + b.getStepX() + c.getStepX()),
                p.getY() + 0.5 + 0.5 * (a.getStepY() + b.getStepY() + c.getStepY()),
                p.getZ() + 0.5 + 0.5 * (a.getStepZ() + b.getStepZ() + c.getStepZ()));
    }

    void draw() {
        int alpha = (Config.opacity * 255 / 100) << 24;
        if (alpha != 0) {
            for (Face f : faces) {
                Gizmos.rect(f.a(), f.b(), f.c(), f.d(), GizmoStyle.fill((f.color() & 0x00FFFFFF) | alpha)).setAlwaysOnTop();
            }
        }
        for (Line l : lines) Gizmos.line(l.from(), l.to(), l.color(), 2f).setAlwaysOnTop();
    }
}

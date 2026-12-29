package com.lettuce.basefinder;

// numbers r hard
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.GizmoStyle;
import net.minecraft.gizmos.Gizmos;
import net.minecraft.world.phys.Vec3;
import java.util.*;

/** Joins touching blocks into one shell, then merges flat areas into big rectangles so it's cheap to draw. */
final class Mesh {
    private record Quad(Vec3 a, Vec3 b, Vec3 c, Vec3 d, int color) {}
    private record Line(Vec3 from, Vec3 to, int color) {}
    private record Plane(Direction face, int depth, int color) {}
    private record Edge(int axis, int a, int b, int color) {}

    private final List<Quad> quads = new ArrayList<>();
    private final List<Line> lines = new ArrayList<>();

    /** hits must be sorted nearest first. Safe to run off the game thread. */
    static Mesh build(List<Comparer.Hit> hits) {
        Map<BlockPos, Integer> blocks = new HashMap<>();
        for (Comparer.Hit h : hits) blocks.put(h.pos(), h.color());
        Map<Plane, Set<Long>> planes = new LinkedHashMap<>();
        Map<Edge, TreeSet<Integer>> edges = new LinkedHashMap<>();
        Set<BlockPos> seen = new HashSet<>();
        int used = 0;
        for (Comparer.Hit h : hits) {
            if (used >= Config.maxShapes * 4) break;
            if (!seen.add(h.pos())) continue;
            List<BlockPos> group = new ArrayList<>(List.of(h.pos()));
            for (int i = 0; i < group.size(); i++) {
                for (Direction dir : Direction.values()) {
                    BlockPos next = group.get(i).relative(dir);
                    if (same(blocks, next, h.color()) && seen.add(next)) group.add(next);
                }
            }
            if (group.size() < Config.minSize) continue;
            used += group.size();
            for (BlockPos pos : group) collect(blocks, pos, h.color(), planes, edges);
        }
        Mesh mesh = new Mesh();
        planes.forEach(mesh::mergeFaces);
        edges.forEach(mesh::mergeLines);
        return mesh;
    }

    private static boolean same(Map<BlockPos, Integer> blocks, BlockPos pos, int color) {
        Integer c = blocks.get(pos);
        return c != null && c == color;
    }

    private static int get(BlockPos p, int axis) {
        return axis == 0 ? p.getX() : axis == 1 ? p.getY() : p.getZ();
    }

    private static Vec3 point(int axis, int along, int a, int b) {
        int u = axis == 0 ? 1 : 0, v = axis == 2 ? 1 : 2;
        double[] out = new double[3];
        out[axis] = along;
        out[u] = a;
        out[v] = b;
        return new Vec3(out[0], out[1], out[2]);
    }

    private static long cell(int u, int v) {
        return ((long) u << 32) | (v & 0xFFFFFFFFL);
    }

    private static void collect(Map<BlockPos, Integer> blocks, BlockPos pos, int color,
                                Map<Plane, Set<Long>> planes, Map<Edge, TreeSet<Integer>> edges) {
        for (Direction n : Direction.values()) {
            if (same(blocks, pos.relative(n), color)) continue;
            int axis = n.getAxis().ordinal();
            int u = axis == 0 ? 1 : 0, v = axis == 2 ? 1 : 2;
            int depth = get(pos, axis) + (n.getAxisDirection() == Direction.AxisDirection.POSITIVE ? 1 : 0);
            planes.computeIfAbsent(new Plane(n, depth, color), k -> new HashSet<>()).add(cell(get(pos, u), get(pos, v)));
            for (Direction t : Direction.values()) {
                int side = t.getAxis().ordinal();
                if (side == axis) continue;
                BlockPos beside = pos.relative(t);
                if (same(blocks, beside, color) && !same(blocks, beside.relative(n), color)) continue;
                int run = 3 - axis - side; // the axis the line travels along
                int[] at = {pos.getX(), pos.getY(), pos.getZ()};
                at[axis] = depth;
                if (t.getAxisDirection() == Direction.AxisDirection.POSITIVE) at[side]++;
                int ru = run == 0 ? 1 : 0, rv = run == 2 ? 1 : 2;
                edges.computeIfAbsent(new Edge(run, at[ru], at[rv], color), k -> new TreeSet<>()).add(at[run]);
            }
        }
    }

    private void mergeFaces(Plane plane, Set<Long> cells) {
        List<Long> order = new ArrayList<>(cells);
        Collections.sort(order);
        for (long start : order) {
            if (!cells.contains(start)) continue;
            int u = (int) (start >> 32), v = (int) start, width = 1, height = 1;
            while (cells.contains(cell(u, v + width))) width++;
            grow:
            while (true) {
                for (int i = 0; i < width; i++) if (!cells.contains(cell(u + height, v + i))) break grow;
                height++;
            }
            for (int i = 0; i < height; i++)
                for (int j = 0; j < width; j++) cells.remove(cell(u + i, v + j));
            int axis = plane.face().getAxis().ordinal(), d = plane.depth();
            quads.add(new Quad(point(axis, d, u, v), point(axis, d, u + height, v),
                    point(axis, d, u + height, v + width), point(axis, d, u, v + width), plane.color()));
        }
    }

    private void mergeLines(Edge e, TreeSet<Integer> starts) {
        while (!starts.isEmpty()) {
            int from = starts.pollFirst(), to = from + 1;
            while (starts.remove(to)) to++;
            lines.add(new Line(point(e.axis(), from, e.a(), e.b()), point(e.axis(), to, e.a(), e.b()), e.color()));
        }
    }

    void draw() {
        int alpha = (Config.opacity * 255 / 100) << 24;
        if (alpha != 0) {
            for (int i = 0; i < Math.min(quads.size(), Config.maxShapes); i++) {
                Quad q = quads.get(i);
                Gizmos.rect(q.a(), q.b(), q.c(), q.d(), GizmoStyle.fill((q.color() & 0x00FFFFFF) | alpha)).setAlwaysOnTop();
            }
        }
        for (int i = 0; i < Math.min(lines.size(), Config.maxShapes); i++) {
            Line l = lines.get(i);
            Gizmos.line(l.from(), l.to(), l.color(), 2f).setAlwaysOnTop();
        }
    }
}

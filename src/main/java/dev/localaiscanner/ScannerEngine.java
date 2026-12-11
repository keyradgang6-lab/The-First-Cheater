package dev.localaiscanner;

import net.fabricmc.fabric.api.client.rendering.v1.WorldRenderContext;
import net.minecraft.block.Block;
import net.minecraft.block.BlockState;
import net.minecraft.block.Blocks;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.render.RenderLayer;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.WorldRenderer;
import net.minecraft.client.util.math.MatrixStack;
import net.minecraft.registry.tag.BlockTags;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;

import java.util.*;

public final class ScannerEngine {
    // Hard upper bound: at most 256 block positions are inspected on each client tick.
    private static final int CHECKS_PER_TICK = 256;
    private static final int HORIZONTAL_RADIUS = 24;
    private static final int VERTICAL_RADIUS = 8;
    private static final int MAX_MARKERS = 320;
    private static final int MAX_RENDERED = 180;

    private final List<BlockPos> scanOffsets = createOffsets();
    private final LinkedHashMap<Long, Marker> markers = new LinkedHashMap<>();
    private int cursor;
    private int centerChunkX = Integer.MIN_VALUE;
    private int centerChunkZ = Integer.MIN_VALUE;
    private String status = "Waiting for a world";
    private String activeQuery = "";
    private Set<Long> searchMatches = Set.of();

    public void tick(MinecraftClient client) {
        if (client.world == null || client.player == null) {
            status = "Open a single-player world to scan";
            markers.clear();
            searchMatches = Set.of();
            return;
        }

        BlockPos playerPos = client.player.getBlockPos();
        int chunkX = playerPos.getX() >> 4;
        int chunkZ = playerPos.getZ() >> 4;
        if (chunkX != centerChunkX || chunkZ != centerChunkZ) {
            centerChunkX = chunkX;
            centerChunkZ = chunkZ;
            cursor = 0;
            markers.clear();
            searchMatches = Set.of();
        }

        World world = client.world;
        int inspected = 0;
        int attempts = 0;
        while (inspected < CHECKS_PER_TICK && attempts < CHECKS_PER_TICK * 3) {
            BlockPos offset = scanOffsets.get(cursor);
            cursor = (cursor + 1) % scanOffsets.size();
            attempts++;
            BlockPos pos = playerPos.add(offset);
            if (!world.isChunkLoaded(pos)) continue;
            inspected++;

            BlockState state = world.getBlockState(pos);
            int baseScore = activityWeight(state);
            if (baseScore > 0) {
                int cluster = nearbyUtilityCount(world, pos);
                int score = Math.min(100, baseScore * 12 + cluster * 7);
                markers.put(pos.asLong(), new Marker(pos.toImmutable(), score, state.getBlock()));
                if (markers.size() > MAX_MARKERS) {
                    Iterator<Long> iterator = markers.keySet().iterator();
                    if (iterator.hasNext()) {
                        Long oldest = iterator.next();
                        markers.remove(oldest);
                    }
                }
            }
        }
        status = "Local scan · " + markers.size() + " indicators · " + inspected + "/" + CHECKS_PER_TICK + " checks this tick";
        if (!activeQuery.isEmpty()) refreshMatches(client);
    }

    private static List<BlockPos> createOffsets() {
        List<BlockPos> result = new ArrayList<>();
        for (int y = -VERTICAL_RADIUS; y <= VERTICAL_RADIUS; y++) {
            for (int x = -HORIZONTAL_RADIUS; x <= HORIZONTAL_RADIUS; x++) {
                for (int z = -HORIZONTAL_RADIUS; z <= HORIZONTAL_RADIUS; z++) {
                    if (x * x + z * z <= HORIZONTAL_RADIUS * HORIZONTAL_RADIUS) {
                        result.add(new BlockPos(x, y, z));
                    }
                }
            }
        }
        result.sort(Comparator.comparingInt(p -> p.getX() * p.getX() + p.getZ() * p.getZ() + p.getY() * p.getY()));
        return List.copyOf(result);
    }

    private static int nearbyUtilityCount(World world, BlockPos center) {
        int count = 0;
        for (BlockPos p : BlockPos.iterateOutwards(center, 4, 2, 4)) {
            if (p.equals(center)) continue;
            if (activityWeight(world.getBlockState(p)) > 0) count++;
            if (count >= 8) break;
        }
        return count;
    }

    private static int activityWeight(BlockState state) {
        Block block = state.getBlock();
        if (state.isIn(BlockTags.BEDS)) return 5;
        if (block == Blocks.CHEST || block == Blocks.TRAPPED_CHEST || block == Blocks.BARREL
                || block == Blocks.ENDER_CHEST || block == Blocks.SHULKER_BOX) return 5;
        if (block == Blocks.CRAFTING_TABLE || block == Blocks.FURNACE || block == Blocks.BLAST_FURNACE
                || block == Blocks.SMOKER || block == Blocks.ANVIL || block == Blocks.ENCHANTING_TABLE
                || block == Blocks.BREWING_STAND) return 4;
        if (block == Blocks.LOOM || block == Blocks.CARTOGRAPHY_TABLE || block == Blocks.STONECUTTER
                || block == Blocks.GRINDSTONE || block == Blocks.SMITHING_TABLE || block == Blocks.FLETCHING_TABLE) return 3;
        return 0;
    }

    public List<Marker> search(String rawQuery, MinecraftClient client) {
        String query = rawQuery == null ? "" : rawQuery.trim().toLowerCase(Locale.ROOT);
        if (query.startsWith("find ")) query = query.substring(5).trim();
        activeQuery = query;
        refreshMatches(client);
        return getResults(client);
    }

    private void refreshMatches(MinecraftClient client) {
        if (activeQuery.isBlank()) {
            searchMatches = Set.of();
            return;
        }
        Set<Long> matches = new HashSet<>();
        for (Marker marker : markers.values()) {
            String name = marker.block().getName().getString().toLowerCase(Locale.ROOT);
            boolean match = activeQuery.equals("base") || activeQuery.equals("activity")
                    || activeQuery.equals("all") || name.contains(activeQuery)
                    || (activeQuery.equals("storage") && (name.contains("chest") || name.contains("barrel") || name.contains("shulker")))
                    || (activeQuery.equals("work") && marker.score() >= 36);
            if (match) matches.add(marker.pos().asLong());
        }
        searchMatches = Set.copyOf(matches);
    }

    public List<Marker> getResults(MinecraftClient client) {
        if (client.player == null) return List.of();
        BlockPos playerPos = client.player.getBlockPos();
        return markers.values().stream()
                .filter(m -> activeQuery.isBlank() || searchMatches.contains(m.pos().asLong()))
                .sorted(Comparator.<Marker>comparingInt(Marker::score).reversed()
                        .thenComparingDouble(m -> m.pos().getSquaredDistance(playerPos)))
                .limit(60)
                .toList();
    }

    public String status() { return status; }
    public int markerCount() { return markers.size(); }
    public String query() { return activeQuery; }

    public void renderHighlights(WorldRenderContext context) {
        if (context.world() == null || markers.isEmpty() || context.matrixStack() == null || context.consumers() == null) return;
        Vec3d camera = context.camera().getPos();
        MatrixStack matrices = context.matrixStack();
        VertexConsumer lines = context.consumers().getBuffer(RenderLayer.getLines());
        matrices.push();
        matrices.translate(-camera.x, -camera.y, -camera.z);

        int rendered = 0;
        for (Marker marker : markers.values()) {
            if (rendered >= MAX_RENDERED) break;
            boolean match = searchMatches.contains(marker.pos().asLong());
            if (!activeQuery.isBlank() && !match) continue;
            BlockPos p = marker.pos();
            float green = marker.score() >= 65 ? 0.05f : 0.22f;
            float alpha = match ? 1.0f : 0.82f;
            WorldRenderer.drawBox(matrices, lines,
                    p.getX() + 0.025, p.getY() + 0.025, p.getZ() + 0.025,
                    p.getX() + 0.975, p.getY() + 0.975, p.getZ() + 0.975,
                    1.0f, green, 0.04f, alpha);
            rendered++;
        }
        matrices.pop();
    }

    public record Marker(BlockPos pos, int score, Block block) {}
}

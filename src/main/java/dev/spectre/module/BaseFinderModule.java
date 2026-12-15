package dev.spectre.module;

import dev.spectre.Setting;
import dev.spectre.SpectreClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Base finder: looks at the chunks the server sent you and scores them by how many player-made blocks they contain
 * (storage, utility blocks, redstone, colored building blocks). Neighbouring chunks are merged into one base, villages
 * (bells) can be ignored, and each base gets a box, a beam and optional tracers.
 * It only reads chunks already loaded around you, so go fly around / render distance decides what you can find.
 */
public class BaseFinderModule extends Module {
    public static BaseFinderModule I;

    /** A detected base. mask bits: 1 storage, 2 utility, 4 redstone, 8 building. */
    public record Base(BlockPos center, BlockPos min, BlockPos max, int score, int mask) {}

    private static final int STORAGE = 1, UTILITY = 2, REDSTONE = 4, BUILD = 8, VILLAGE = 16;
    private static final double[] CAP = {0, 40, 20, 30, 25};

    private record Entry(int cat, double weight) {}

    private static Map<Block, Entry> table;

    private static Map<Block, Entry> table() {
        if (table != null) return table;
        Map<Block, Entry> t = new HashMap<>();
        for (Block b : BuiltInRegistries.BLOCK) {
            String p = BuiltInRegistries.BLOCK.getKey(b).getPath();
            Entry e = null;
            if (p.equals("chest") || p.equals("trapped_chest") || p.equals("barrel") || p.endsWith("shulker_box")) e = new Entry(STORAGE, 3);
            else if (p.equals("ender_chest")) e = new Entry(STORAGE, 2);
            else if (switch (p) {
                case "furnace", "blast_furnace", "smoker", "hopper", "dispenser", "dropper", "enchanting_table",
                     "brewing_stand", "beacon", "crafting_table", "smithing_table", "loom", "cartography_table",
                     "grindstone", "stonecutter", "respawn_anchor", "anvil", "chipped_anvil", "damaged_anvil" -> true;
                default -> p.endsWith("_bed");
            }) e = new Entry(UTILITY, 1);
            else if (switch (p) {
                case "observer", "piston", "sticky_piston", "repeater", "comparator", "redstone_lamp",
                     "daylight_detector", "target", "note_block", "tripwire_hook", "lever" -> true;
                default -> false;
            }) e = new Entry(REDSTONE, 2);
            else if (p.endsWith("_concrete") || p.endsWith("_glazed_terracotta") || p.endsWith("_stained_glass")) e = new Entry(BUILD, 0.5);
            else if (p.equals("bell")) e = new Entry(VILLAGE, 0);
            if (e != null) t.put(b, e);
        }
        table = t;
        return t;
    }

    private static final class ChunkInfo {
        int cx, cz, mask;
        double[] sum = new double[5];
        boolean village;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        double score() {
            double s = 0;
            for (int i = 1; i <= 4; i++) s += Math.min(CAP[i], sum[i]);
            return s;
        }
    }

    private final Setting.Num minScore = num("Score minimum", 14, 4, 80, 1);
    private final Setting.Num minCats = num("Types de blocs minimum", 2, 1, 4, 1);
    private final Setting.Bool noVillages = bool("Ignorer les villages", true);
    private final Setting.Num yMin = num("Altitude min", -64, -64, 320, 1);
    private final Setting.Num yMax = num("Altitude max", 320, -64, 320, 1);
    private final Setting.Num shown = num("Bases listées", 5, 1, 10, 1);
    private final Setting.Bool tracers = bool("Traceurs vers les bases", true);
    public final Setting.Bool beams = bool("Rayon vertical", true);
    private final Setting.Bool chat = bool("Alerte dans le chat", true);

    private final Map<Long, ChunkInfo> chunks = new HashMap<>();
    private final Map<Long, Long> lastScan = new HashMap<>();
    private final List<Long> queue = new ArrayList<>();
    private final Set<Long> alerted = new HashSet<>();
    private volatile List<Base> bases = List.of();
    private boolean dirty;
    private int tick;

    public BaseFinderModule() {
        super("Base Finder", "Finds player bases in loaded chunks");
        I = this;
    }

    public static List<Base> bases() {
        return I == null ? List.of() : I.bases;
    }

    public boolean tracersOn() {
        return tracers.get();
    }

    @Override
    protected void onEnable(Minecraft mc) {
        chunks.clear();
        lastScan.clear();
        queue.clear();
        alerted.clear();
        bases = List.of();
        tick = 0;
        SpectreClient.say(mc, "Base Finder actif : explore pour charger plus de chunks.");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;
        if (p == null || lv == null) return;
        tick++;

        if (tick % 60 == 1) refillQueue(mc);
        int budget = 3;
        long now = System.currentTimeMillis();
        while (budget-- > 0 && !queue.isEmpty()) {
            long key = queue.remove(queue.size() - 1);
            int cx = (int) (key >> 32), cz = (int) key;
            LevelChunk chunk = lv.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) {
                chunks.remove(key);
                continue;
            }
            ChunkInfo info = scan(chunk);
            if (info == null) chunks.remove(key);
            else chunks.put(key, info);
            lastScan.put(key, now);
            dirty = true;
        }
        if (dirty && tick % 20 == 0) {
            dirty = false;
            rebuild(mc);
        }
    }

    private void refillQueue(Minecraft mc) {
        int r = mc.options.renderDistance().get();
        int pcx = mc.player.getBlockX() >> 4, pcz = mc.player.getBlockZ() >> 4;
        long now = System.currentTimeMillis();
        List<long[]> todo = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dz = -r; dz <= r; dz++) {
                int cx = pcx + dx, cz = pcz + dz;
                long key = ((long) cx << 32) | (cz & 0xFFFFFFFFL);
                Long last = lastScan.get(key);
                if (last != null && now - last < 60_000L) continue;
                if (mc.level.getChunkSource().getChunkNow(cx, cz) == null) continue;
                todo.add(new long[]{key, (long) dx * dx + (long) dz * dz});
            }
        }
        // farthest first, because the queue is consumed from the end (nearest chunks are scanned first)
        todo.sort((a, b) -> Long.compare(b[1], a[1]));
        queue.clear();
        for (long[] t : todo) queue.add(t[0]);
    }

    private ChunkInfo scan(LevelChunk chunk) {
        Map<Block, Entry> t = table();
        Predicate<BlockState> test = st -> t.containsKey(st.getBlock());
        ChunkInfo info = null;
        int yLo = (int) yMin.get(), yHi = (int) yMax.get();
        LevelChunkSection[] sections = chunk.getSections();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection sec = sections[i];
            if (sec.hasOnlyAir() || !sec.maybeHas(test)) continue;
            int baseY = (chunk.getMinSectionY() + i) << 4;
            if (baseY + 15 < yLo || baseY > yHi) continue;
            for (int ly = 0; ly < 16; ly++) {
                int y = baseY + ly;
                if (y < yLo || y > yHi) continue;
                for (int lz = 0; lz < 16; lz++) {
                    for (int lx = 0; lx < 16; lx++) {
                        Entry e = t.get(sec.getBlockState(lx, ly, lz).getBlock());
                        if (e == null) continue;
                        if (info == null) {
                            info = new ChunkInfo();
                            info.cx = chunk.getPos().x;
                            info.cz = chunk.getPos().z;
                        }
                        int x = (info.cx << 4) + lx, z = (info.cz << 4) + lz;
                        if (e.cat() == VILLAGE) {
                            info.village = true;
                            continue;
                        }
                        int idx = e.cat() == STORAGE ? 1 : e.cat() == UTILITY ? 2 : e.cat() == REDSTONE ? 3 : 4;
                        info.sum[idx] += e.weight();
                        info.minX = Math.min(info.minX, x);
                        info.minY = Math.min(info.minY, y);
                        info.minZ = Math.min(info.minZ, z);
                        info.maxX = Math.max(info.maxX, x);
                        info.maxY = Math.max(info.maxY, y);
                        info.maxZ = Math.max(info.maxZ, z);
                    }
                }
            }
        }
        if (info == null) return null;
        for (int i = 1; i <= 4; i++) if (Math.min(CAP[i], info.sum[i]) >= 2) info.mask |= 1 << (i - 1);
        return info;
    }

    /** Merges neighbouring chunks (8-neighbourhood) into bases and filters them. */
    private void rebuild(Minecraft mc) {
        Set<Long> seen = new HashSet<>();
        List<Base> out = new ArrayList<>();
        for (Map.Entry<Long, ChunkInfo> en : chunks.entrySet()) {
            if (seen.contains(en.getKey()) || (en.getValue().score() < 2 && !en.getValue().village)) continue;
            List<ChunkInfo> group = new ArrayList<>();
            List<Long> stack = new ArrayList<>();
            stack.add(en.getKey());
            seen.add(en.getKey());
            while (!stack.isEmpty()) {
                long k = stack.remove(stack.size() - 1);
                ChunkInfo ci = chunks.get(k);
                group.add(ci);
                for (int dx = -1; dx <= 1; dx++) {
                    for (int dz = -1; dz <= 1; dz++) {
                        long nk = ((long) (ci.cx + dx) << 32) | ((ci.cz + dz) & 0xFFFFFFFFL);
                        ChunkInfo ni = chunks.get(nk);
                        if (ni == null || (ni.score() < 2 && !ni.village) || !seen.add(nk)) continue;
                        stack.add(nk);
                    }
                }
            }
            double score = 0;
            int mask = 0;
            boolean village = false;
            int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
            int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;
            for (ChunkInfo c : group) {
                score += c.score();
                mask |= c.mask;
                village |= c.village;
                minX = Math.min(minX, c.minX);
                minY = Math.min(minY, c.minY);
                minZ = Math.min(minZ, c.minZ);
                maxX = Math.max(maxX, c.maxX);
                maxY = Math.max(maxY, c.maxY);
                maxZ = Math.max(maxZ, c.maxZ);
            }
            if (score < minScore.get()) continue;
            if (Integer.bitCount(mask) < (int) minCats.get()) continue;
            if (noVillages.get() && village) continue;
            BlockPos min = new BlockPos(minX, minY, minZ), max = new BlockPos(maxX, maxY, maxZ);
            BlockPos center = new BlockPos((minX + maxX) / 2, (minY + maxY) / 2, (minZ + maxZ) / 2);
            out.add(new Base(center, min, max, (int) Math.round(score), mask));
        }
        out.sort((a, b) -> Integer.compare(b.score(), a.score()));
        bases = out;

        if (chat.get() && mc.player != null) {
            for (Base b : out) {
                long id = ((long) (b.center().getX() >> 5) << 32) | ((b.center().getZ() >> 5) & 0xFFFFFFFFL);
                if (alerted.add(id)) {
                    double d = Math.sqrt(mc.player.distanceToSqr(b.center().getX(), b.center().getY(), b.center().getZ()));
                    SpectreClient.say(mc, "Base possible : " + b.center().getX() + " " + b.center().getY() + " " + b.center().getZ()
                            + " (score " + b.score() + ", " + (int) d + " m)");
                }
            }
        }
    }

    // ------------------------------------------------------------------ HUD list (left side, middle)

    @Override
    public void renderHud(GuiGraphics g, Minecraft mc) {
        if (mc.player == null) return;
        List<Base> list = bases;
        int rows = Math.min(list.size(), (int) shown.get());
        int h = 14 + Math.max(1, rows) * 10 + 2;
        int w = 150;
        int x = 4, y = g.guiHeight() / 2 - h / 2;
        g.fill(x, y, x + w, y + h, 0xD00C0D10);
        g.fill(x, y, x + w, y + 1, 0xFF23252B);
        g.fill(x, y + h - 1, x + w, y + h, 0xFF23252B);
        g.fill(x, y, x + 1, y + h, 0xFF23252B);
        g.fill(x + w - 1, y, x + w, y + h, 0xFF23252B);
        g.fill(x + 1, y, x + w - 1, y + 1, 0xFFE8E8E8);
        g.drawString(mc.font, "BASE FINDER", x + 5, y + 4, 0xFFF2F2F2, false);
        if (rows == 0) {
            g.drawString(mc.font, "Aucune base trouvée", x + 5, y + 16, 0xFF7C7F88, false);
            return;
        }
        for (int i = 0; i < rows; i++) {
            Base b = list.get(i);
            int d = (int) Math.sqrt(mc.player.distanceToSqr(b.center().getX(), b.center().getY(), b.center().getZ()));
            String line = b.center().getX() + " " + b.center().getZ() + "  " + d + "m  s" + b.score();
            g.drawString(mc.font, line, x + 5, y + 16 + i * 10, 0xFFD8D8DE, false);
        }
    }
}

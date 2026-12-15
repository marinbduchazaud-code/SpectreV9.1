package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Inv;
import dev.spectre.Setting;
import dev.spectre.SpectreClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;

/**
 * Simple automation bot (no real pathfinding, it walks in a straight line and jumps):
 * - Miner une zone : breaks every block of a selected box, layer by layer from the top
 * - Miner du minerai : finds the nearest ore of your list, digs toward it and mines it
 * - Construire : fills / walls / floors / hollow box with the block in your hotbar
 */
public class BotModule extends Module {
    public static BlockPos pos1, pos2;

    private final Setting.Mode mode = mode("Mode", 0, "Miner une zone", "Miner du minerai", "Construire", "Schematic (litematica)");
    private final Setting.Mode order = mode("Ordre de minage", 0, "Couche par couche", "Plus proche");
    private final Setting.Mode shape = mode("Forme", 0, "Remplir", "Murs", "Sol", "Boîte creuse");
    private final Setting.Num reach = num("Portée", 4.2, 2.5, 5.0, 0.1);
    private final Setting.Num delay = num("Délai de pose (ticks)", 1, 0, 10, 1);
    private final Setting.Num radius = num("Rayon de recherche", 32, 8, 96, 1);
    private final Setting.Bool lava = bool("Éviter la lave", true);
    private final Setting.Bool autoTool = bool("Meilleur outil auto", true);
    private final Setting.Num minHp = num("Arrêt sous (PV)", 8, 0, 20, 1);

    // runtime state
    private final Set<Long> bad = new HashSet<>();
    private BlockPos mineTarget, walkGoal, oreTarget, lastMined;
    private int mineTicks, cd, stuck, idle, scanCd, noOre;
    private int layerY = Integer.MIN_VALUE;
    private double lastX, lastZ;
    private List<BlockPos> queue;
    private int matSlot;
    private Item matItem;
    private Set<Block> oreBlocks = Set.of();

    public BotModule() {
        super("Bot", "Mines a zone or ores, or builds");
        order.when(() -> mode.get() == 0);
        shape.when(() -> mode.get() == 2);
        radius.when(() -> mode.get() == 1);
        delay.when(() -> mode.get() == 2);
        autoTool.when(() -> mode.get() != 2);

        settings.add(new Setting.Info("Zone", BotModule::zoneText).when(() -> mode.get() == 0 || mode.get() == 2));
        button("Pos 1 : ma position", () -> setPos(1, false)).when(() -> mode.get() == 0 || mode.get() == 2);
        button("Pos 2 : ma position", () -> setPos(2, false)).when(() -> mode.get() == 0 || mode.get() == 2);

        // mode 3 is linked to the Schematic module: same file list, same origin, same builder
        settings.add(new Setting.Info("Fichier", SchematicModule::fileText).when(() -> mode.get() == 3));
        button("Fichier précédent", () -> SchematicModule.cycle(-1)).when(() -> mode.get() == 3);
        button("Fichier suivant", () -> SchematicModule.cycle(1)).when(() -> mode.get() == 3);
        button("Charger le fichier", SchematicModule::loadSelected).when(() -> mode.get() == 3);
        button("Origine : ma position", SchematicModule::setOrigin).when(() -> mode.get() == 3);
        settings.add(new Setting.Info("Plan", SchematicModule::planText).when(() -> mode.get() == 3));
        settings.add(new Setting.Blocks("Minerais à miner", Config.botOres, null, Config::save).when(() -> mode.get() == 1));
    }

    // ------------------------------------------------------------------ zone selection

    public static String zoneText() {
        if (pos1 == null || pos2 == null) return "Zone non définie";
        long sx = Math.abs(pos1.getX() - pos2.getX()) + 1L;
        long sy = Math.abs(pos1.getY() - pos2.getY()) + 1L;
        long sz = Math.abs(pos1.getZ() - pos2.getZ()) + 1L;
        return sx + " x " + sy + " x " + sz + " (" + (sx * sy * sz) + " blocs)";
    }

    /** which = 1 or 2; looked = use the block under the crosshair instead of your own position. */
    public static void setPos(int which, boolean looked) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null) return;
        BlockPos pos;
        if (looked) {
            if (mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) pos = bh.getBlockPos();
            else {
                SpectreClient.say(mc, "Aucun bloc visé.");
                return;
            }
        } else {
            pos = mc.player.blockPosition().below();
        }
        if (which == 1) pos1 = pos;
        else pos2 = pos;
        SpectreClient.say(mc, "Pos " + which + " = " + pos.getX() + " " + pos.getY() + " " + pos.getZ());
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public boolean isEnabled() {
        if (mode.get() == 3 && SchematicModule.I != null) return SchematicModule.I.isEnabled();
        return super.isEnabled();
    }

    @Override
    public void setEnabled(Minecraft mc, boolean on) {
        if (mode.get() == 3) { // schematic mode: the Schematic module does the work
            if (SchematicModule.I != null) SchematicModule.I.setEnabled(mc, on);
            return;
        }
        if (on && !canStart(mc)) return;
        super.setEnabled(mc, on);
    }

    private boolean canStart(Minecraft mc) {
        if (mc.player == null || mc.level == null) return false;
        if (mode.get() != 1 && (pos1 == null || pos2 == null)) {
            SpectreClient.say(mc, "Définis d'abord la zone : Pos 1 / Pos 2 dans les paramètres, ou /bot pos1 et /bot pos2.");
            return false;
        }
        if (mode.get() == 1 && Config.botOres.isEmpty()) {
            SpectreClient.say(mc, "Ajoute au moins un minerai à la liste.");
            return false;
        }
        return true;
    }

    @Override
    protected void onEnable(Minecraft mc) {
        bad.clear();
        mineTarget = walkGoal = oreTarget = lastMined = null;
        queue = null;
        mineTicks = cd = stuck = idle = scanCd = noOre = 0;
        layerY = Integer.MIN_VALUE;
    }

    @Override
    protected void onDisable(Minecraft mc) {
        BotNav.release(mc);
        if (mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        queue = null;
    }

    private void stop(Minecraft mc, String why) {
        SpectreClient.say(mc, why);
        setEnabled(mc, false);
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (mode.get() == 3) return;
        if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null) return;
        if (p.getHealth() < minHp.get()) {
            stop(mc, "Bot arrêté : points de vie trop bas.");
            return;
        }
        switch (mode.get()) {
            case 0 -> tickZone(mc);
            case 1 -> tickOre(mc);
            default -> tickBuild(mc);
        }
    }

    // ------------------------------------------------------------------ shared helpers

    private boolean mineable(ClientLevel lv, BlockPos pos) {
        if (bad.contains(pos.asLong())) return false;
        BlockState st = lv.getBlockState(pos);
        return !st.isAir() && st.getFluidState().isEmpty() && st.getDestroySpeed(lv, pos) >= 0f;
    }

    private static boolean lavaNear(ClientLevel lv, BlockPos pos) {
        for (Direction d : Direction.values()) {
            if (lv.getFluidState(pos.relative(d)).is(FluidTags.LAVA)) return true;
        }
        return false;
    }

    private boolean canSee(Minecraft mc, BlockPos pos) {
        Vec3 eye = mc.player.getEyePosition();
        BlockHitResult r = mc.level.clip(new ClipContext(eye, Vec3.atCenterOf(pos),
                ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
        return r.getType() == HitResult.Type.MISS || r.getBlockPos().equals(pos);
    }

    private void pickTool(Minecraft mc, BlockState state) {
        Inventory inv = mc.player.getInventory();
        int best = inv.getSelectedSlot();
        float bestSpeed = inv.getItem(best).getDestroySpeed(state);
        for (int i = 0; i < 9; i++) {
            float sp = inv.getItem(i).getDestroySpeed(state);
            if (sp > bestSpeed) {
                bestSpeed = sp;
                best = i;
            }
        }
        if (best != inv.getSelectedSlot()) Inv.select(mc, best);
    }

    /** Looks at the block and keeps breaking it. */
    private void mine(Minecraft mc, BlockPos pos) {
        LocalPlayer p = mc.player;
        Vec3 c = Vec3.atCenterOf(pos);
        BotNav.lookAtPoint(mc, c);
        Vec3 eye = p.getEyePosition();
        Direction face = Direction.getApproximateNearest(eye.x - c.x, eye.y - c.y, eye.z - c.z);
        if (autoTool.get()) pickTool(mc, mc.level.getBlockState(pos));
        mc.gameMode.continueDestroyBlock(pos, face); // starts the break by itself when needed
        p.swing(InteractionHand.MAIN_HAND);
    }

    /** True while the player is not moving even though forward is held. */
    private boolean notMoving(LocalPlayer p) {
        boolean still = p.distanceToSqr(lastX, p.getY(), lastZ) < 0.004;
        lastX = p.getX();
        lastZ = p.getZ();
        return still;
    }

    // ------------------------------------------------------------------ mode 1: mine a zone

    private void tickZone(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;
        int minX = Math.min(pos1.getX(), pos2.getX()), maxX = Math.max(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY()), maxY = Math.max(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ()), maxZ = Math.max(pos1.getZ(), pos2.getZ());
        boolean layered = order.get() == 0;
        if (layerY == Integer.MIN_VALUE) layerY = maxY;

        if (mineTarget != null && !mineable(lv, mineTarget)) {
            mineTarget = null;
            mineTicks = 0;
        }

        if (mineTarget == null) mineTarget = pickInReach(mc, minX, maxX, minY, maxY, minZ, maxZ, layered);

        if (mineTarget != null) {
            BotNav.release(mc);
            if (++mineTicks > 160) { // could not break it (protected, too slow...)
                bad.add(mineTarget.asLong());
                mineTarget = null;
                mineTicks = 0;
                mc.gameMode.stopDestroyBlock();
                return;
            }
            mine(mc, mineTarget);
            return;
        }
        mineTicks = 0;

        if (--scanCd <= 0 || walkGoal == null) {
            scanCd = 10;
            walkGoal = nearestRemaining(mc, minX, maxX, minY, maxY, minZ, maxZ, layered);
        }
        if (walkGoal == null) {
            if (layered && layerY > minY) {
                layerY--;
                scanCd = 0;
                return;
            }
            stop(mc, "Zone terminée.");
            return;
        }

        BotNav.walk(mc, walkGoal.getX() + 0.5, walkGoal.getZ() + 0.5);
        stuck = notMoving(p) ? stuck + 1 : 0;
        if (stuck > 40) { // cannot get there: skip it
            bad.add(walkGoal.asLong());
            walkGoal = null;
            stuck = 0;
            BotNav.release(mc);
        }
    }

    private BlockPos pickInReach(Minecraft mc, int minX, int maxX, int minY, int maxY, int minZ, int maxZ, boolean layered) {
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;
        Vec3 eye = p.getEyePosition();
        double reachD = reach.get();
        int r = (int) Math.ceil(reachD);
        BlockPos base = p.blockPosition();

        List<BlockPos> cands = new ArrayList<>();
        List<Double> keys = new ArrayList<>();
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = -r; dy <= r; dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    int x = base.getX() + dx, y = base.getY() + dy, z = base.getZ() + dz;
                    if (x < minX || x > maxX || y < minY || y > maxY || z < minZ || z > maxZ) continue;
                    if (layered && y != layerY) continue;
                    BlockPos pos = new BlockPos(x, y, z);
                    if (!mineable(lv, pos)) continue;
                    double d = eye.distanceTo(Vec3.atCenterOf(pos));
                    if (d > reachD) continue;
                    if (lava.get() && lavaNear(lv, pos)) {
                        bad.add(pos.asLong());
                        continue;
                    }
                    double hd = (x + 0.5 - p.getX()) * (x + 0.5 - p.getX()) + (z + 0.5 - p.getZ()) * (z + 0.5 - p.getZ());
                    // layered: farthest first, so the floor under your feet is kept until the end
                    cands.add(pos);
                    keys.add(layered ? -hd : d);
                }
            }
        }
        // test the best few candidates for line of sight
        for (int tries = 0; tries < 12 && !cands.isEmpty(); tries++) {
            int bi = 0;
            for (int i = 1; i < cands.size(); i++) if (keys.get(i) < keys.get(bi)) bi = i;
            BlockPos c = cands.get(bi);
            cands.remove(bi);
            keys.remove(bi);
            if (canSee(mc, c)) return c;
        }
        return null;
    }

    private BlockPos nearestRemaining(Minecraft mc, int minX, int maxX, int minY, int maxY, int minZ, int maxZ, boolean layered) {
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;
        int x0 = minX, x1 = maxX, z0 = minZ, z1 = maxZ, y0 = minY, y1 = maxY;
        if (layered) {
            y0 = y1 = layerY;
        } else {
            x0 = Math.max(minX, p.getBlockX() - 40);
            x1 = Math.min(maxX, p.getBlockX() + 40);
            z0 = Math.max(minZ, p.getBlockZ() - 40);
            z1 = Math.min(maxZ, p.getBlockZ() + 40);
            y0 = Math.max(minY, p.getBlockY() - 16);
            y1 = Math.min(maxY, p.getBlockY() + 16);
        }
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = y0; y <= y1; y++) {
            for (int x = x0; x <= x1; x++) {
                for (int z = z0; z <= z1; z++) {
                    m.set(x, y, z);
                    if (!mineable(lv, m)) continue;
                    double dx = x + 0.5 - p.getX(), dz = z + 0.5 - p.getZ(), dy = (y - p.getY()) * 0.5;
                    double d = dx * dx + dz * dz + dy * dy;
                    if (d < bestD) {
                        bestD = d;
                        best = m.immutable();
                    }
                }
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ mode 2: mine ores

    private void rebuildOres() {
        Set<Block> out = new HashSet<>();
        for (String s : Config.botOres) {
            Identifier id = Identifier.tryParse(s);
            if (id != null) BuiltInRegistries.BLOCK.getOptional(id).ifPresent(out::add);
        }
        oreBlocks = out;
    }

    private BlockPos findOre(Minecraft mc) {
        rebuildOres();
        if (oreBlocks.isEmpty()) return null;
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;
        int r = (int) radius.get();
        BlockPos o = p.blockPosition();
        Predicate<BlockState> test = st -> oreBlocks.contains(st.getBlock());
        BlockPos best = null;
        double bestD = Double.MAX_VALUE;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();

        for (int cx = (o.getX() - r) >> 4; cx <= (o.getX() + r) >> 4; cx++) {
            for (int cz = (o.getZ() - r) >> 4; cz <= (o.getZ() + r) >> 4; cz++) {
                LevelChunk chunk = lv.getChunkSource().getChunkNow(cx, cz);
                if (chunk == null) continue;
                LevelChunkSection[] sections = chunk.getSections();
                for (int i = 0; i < sections.length; i++) {
                    LevelChunkSection sec = sections[i];
                    if (sec.hasOnlyAir() || !sec.maybeHas(test)) continue;
                    int baseY = (chunk.getMinSectionY() + i) << 4;
                    for (int lx = 0; lx < 16; lx++) {
                        for (int ly = 0; ly < 16; ly++) {
                            for (int lz = 0; lz < 16; lz++) {
                                if (!oreBlocks.contains(sec.getBlockState(lx, ly, lz).getBlock())) continue;
                                m.set((cx << 4) + lx, baseY + ly, (cz << 4) + lz);
                                if (bad.contains(m.asLong())) continue;
                                double d = p.distanceToSqr(m.getX() + 0.5, m.getY() + 0.5, m.getZ() + 0.5);
                                if (d > (double) r * r || d >= bestD) continue;
                                bestD = d;
                                best = m.immutable();
                            }
                        }
                    }
                }
            }
        }
        return best;
    }

    private void tickOre(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;

        if (oreTarget != null && (!oreBlocks.contains(lv.getBlockState(oreTarget).getBlock()) || bad.contains(oreTarget.asLong()))) {
            oreTarget = null;
            mineTicks = 0;
        }
        if (oreTarget == null) {
            oreTarget = findOre(mc);
            stuck = 0;
            mineTicks = 0;
            if (oreTarget == null) {
                BotNav.release(mc);
                if (++noOre > 60) stop(mc, "Aucun minerai trouvé dans le rayon.");
                return;
            }
            noOre = 0;
        }

        Vec3 eye = p.getEyePosition();
        Vec3 c = Vec3.atCenterOf(oreTarget);
        BlockHitResult hit = lv.clip(new ClipContext(eye, c, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, p));
        BlockPos blocker = (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(oreTarget)) ? hit.getBlockPos() : null;

        BlockPos toMine = null;
        if (blocker == null && eye.distanceTo(c) <= reach.get()) toMine = oreTarget;
        else if (blocker != null && eye.distanceTo(Vec3.atCenterOf(blocker)) <= reach.get() - 0.2) toMine = blocker;

        if (toMine != null) {
            if (!mineable(lv, toMine) || (lava.get() && lavaNear(lv, toMine))) { // unbreakable / next to lava: skip this ore
                bad.add(oreTarget.asLong());
                oreTarget = null;
                return;
            }
            BotNav.release(mc);
            if (!toMine.equals(lastMined)) {
                lastMined = toMine;
                mineTicks = 0;
            }
            if (++mineTicks > 200) {
                bad.add(oreTarget.asLong());
                oreTarget = null;
                mc.gameMode.stopDestroyBlock();
                return;
            }
            mine(mc, toMine);
            return;
        }

        // too far: walk toward it, digging whatever is in the way
        if (p.onGround() && dropAhead(lv, p)) {
            bad.add(oreTarget.asLong());
            oreTarget = null;
            BotNav.release(mc);
            SpectreClient.say(mc, "Un minerai ignoré : le chemin descend dans le vide.");
            return;
        }

        BotNav.walk(mc, c.x, c.z);
        stuck = notMoving(p) ? stuck + 1 : 0;
        if (stuck > 12) {
            Direction f = p.getDirection();
            BlockPos front = p.blockPosition().relative(f);
            for (BlockPos q : new BlockPos[]{front.above(), front, front.below()}) {
                if (!mineable(lv, q)) continue;
                if (lava.get() && lavaNear(lv, q)) {
                    bad.add(oreTarget.asLong());
                    oreTarget = null;
                    return;
                }
                BotNav.release(mc);
                mine(mc, q);
                return;
            }
        }
        if (stuck > 80) {
            bad.add(oreTarget.asLong());
            oreTarget = null;
            stuck = 0;
        }
    }

    /** True if there is no floor within 3 blocks (or lava) just ahead of the player. */
    private boolean dropAhead(ClientLevel lv, LocalPlayer p) {
        BlockPos ahead = p.blockPosition().relative(p.getDirection());
        for (int k = 0; k <= 3; k++) {
            BlockPos q = ahead.below(k);
            if (lv.getFluidState(q).is(FluidTags.LAVA)) return true;
            if (!lv.getBlockState(q).getCollisionShape(lv, q).isEmpty()) return false;
        }
        return true;
    }

    // ------------------------------------------------------------------ mode 3: build

    private List<BlockPos> buildQueue() {
        int minX = Math.min(pos1.getX(), pos2.getX()), maxX = Math.max(pos1.getX(), pos2.getX());
        int minY = Math.min(pos1.getY(), pos2.getY()), maxY = Math.max(pos1.getY(), pos2.getY());
        int minZ = Math.min(pos1.getZ(), pos2.getZ()), maxZ = Math.max(pos1.getZ(), pos2.getZ());
        List<BlockPos> out = new ArrayList<>();
        for (int y = minY; y <= maxY; y++) {
            for (int z = minZ; z <= maxZ; z++) {
                boolean flip = ((z - minZ) & 1) == 1;
                for (int i = 0; i <= maxX - minX; i++) {
                    int x = flip ? maxX - i : minX + i;
                    boolean wall = x == minX || x == maxX || z == minZ || z == maxZ;
                    boolean floor = y == minY, roof = y == maxY;
                    boolean take = switch (shape.get()) {
                        case 0 -> true;
                        case 1 -> wall;
                        case 2 -> floor;
                        default -> wall || floor || roof;
                    };
                    if (take) out.add(new BlockPos(x, y, z));
                }
            }
        }
        return out;
    }

    private BlockHitResult findSupport(ClientLevel lv, BlockPos c, Vec3 eye) {
        for (Direction d : Direction.values()) {
            BlockPos n = c.relative(d);
            BlockState ns = lv.getBlockState(n);
            if (ns.isAir() || !ns.getFluidState().isEmpty() || ns.canBeReplaced()) continue;
            Direction face = d.getOpposite(); // face of the support block that looks at the target cell
            Vec3 loc = Vec3.atCenterOf(n).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            if (eye.distanceTo(loc) > reach.get()) continue;
            return new BlockHitResult(loc, face, n, false);
        }
        return null;
    }

    private void tickBuild(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;
        Inventory inv = p.getInventory();

        if (queue == null) {
            int slot = inv.getSelectedSlot();
            if (!(inv.getItem(slot).getItem() instanceof BlockItem)) slot = Inv.find(mc, s -> s.getItem() instanceof BlockItem);
            if (slot < 0) {
                stop(mc, "Mets des blocs dans ta barre d'action.");
                return;
            }
            matSlot = slot;
            matItem = inv.getItem(slot).getItem();
            queue = buildQueue();
            if (queue.size() > 200_000) {
                stop(mc, "Zone trop grande (maximum 200 000 blocs).");
                return;
            }
            SpectreClient.say(mc, "Construction : " + queue.size() + " blocs.");
        }

        ItemStack st = inv.getItem(matSlot);
        if (st.isEmpty() || !st.is(matItem)) {
            int alt = Inv.find(mc, s -> s.is(matItem));
            if (alt < 0) {
                stop(mc, "Plus de blocs à poser.");
                return;
            }
            matSlot = alt;
        }

        boolean ready = cd == 0;
        if (cd > 0) cd--;

        AABB body = p.getBoundingBox();
        Vec3 eye = p.getEyePosition();
        BlockPos nearest = null;
        double nearestD = Double.MAX_VALUE;
        int scanned = 0;

        for (Iterator<BlockPos> it = queue.iterator(); it.hasNext() && scanned < 500; ) {
            BlockPos c = it.next();
            if (!lv.getBlockState(c).canBeReplaced()) { // already built (or taken by something else)
                it.remove();
                continue;
            }
            scanned++;
            if (bad.contains(c.asLong())) continue;
            double d = p.distanceToSqr(c.getX() + 0.5, c.getY() + 0.5, c.getZ() + 0.5);
            if (d < nearestD) {
                nearestD = d;
                nearest = c;
            }
            if (!ready || body.intersects(new AABB(c))) continue;
            BlockHitResult hit = findSupport(lv, c, eye);
            if (hit != null) {
                Inv.select(mc, matSlot);
                BotNav.lookAtPoint(mc, hit.getLocation());
                mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
                p.swing(InteractionHand.MAIN_HAND);
                cd = (int) delay.get();
                idle = 0;
                return;
            }
        }

        if (queue.isEmpty()) {
            stop(mc, "Construction terminée.");
            return;
        }
        if (nearest == null) { // only skipped cells left
            stop(mc, "Construction terminée (certains blocs n'ont pas pu être posés).");
            return;
        }

        double hd = Math.hypot(nearest.getX() + 0.5 - p.getX(), nearest.getZ() + 0.5 - p.getZ());
        if (hd > 2.2) {
            BotNav.walk(mc, nearest.getX() + 0.5, nearest.getZ() + 0.5);
            idle = notMoving(p) ? idle + 1 : 0;
        } else {
            BotNav.release(mc);
            idle++;
        }
        if (idle > 60) { // no support / unreachable: skip that cell
            bad.add(nearest.asLong());
            idle = 0;
        }
    }
}

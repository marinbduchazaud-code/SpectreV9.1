package dev.spectre.module;

import dev.spectre.Inv;
import dev.spectre.Setting;
import dev.spectre.SpectreClient;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Set;

/**
 * Schematic builder (Litematica-style): loads a .litematic / .schem from the "schematics" folder of your game
 * directory and builds it block by block from the origin you choose. Blocks are placed with their default state
 * (stairs, logs... keep the orientation Minecraft gives them when placed; exact facing is not reproduced).
 */
public class SchematicModule extends Module {
    public static SchematicModule I;

    private record Todo(BlockPos pos, Block block) {}

    private final Setting.Num reach = num("Portée", 4.2, 2.5, 5.0, 0.1);
    private final Setting.Num delay = num("Délai de pose (ticks)", 1, 0, 10, 1);
    private final Setting.Bool refill = bool("Prendre dans l'inventaire", true);
    public final Setting.Bool preview = bool("Aperçu du plan", true);
    private final Setting.Num minHp = num("Arrêt sous (PV)", 8, 0, 20, 1);

    private final List<String> files = new ArrayList<>();
    private int fileIdx;
    private Schematic loaded;
    private String loadedName = "";
    private BlockPos origin;

    private List<Todo> queue;
    private final Set<Long> bad = new HashSet<>();
    private final Set<Block> missing = new HashSet<>();
    private int cd, idle, stuck, missingTimer;
    private double lastX, lastZ;

    public SchematicModule() {
        super("Schematic", "Builds a litematic / schem file");
        I = this;
        refreshFiles();
        settings.add(0, new Setting.Info("Fichier", () -> files.isEmpty() ? "aucun (dossier schematics)" : files.get(fileIdx)));
        settings.add(1, new Setting.Button("Fichier précédent", () -> cycle(-1)));
        settings.add(2, new Setting.Button("Fichier suivant", () -> cycle(1)));
        settings.add(3, new Setting.Button("Charger le fichier", SchematicModule::loadSelected));
        settings.add(4, new Setting.Button("Origine : ma position", SchematicModule::setOrigin));
        settings.add(5, new Setting.Info("Plan", SchematicModule::planText));
    }

    // ------------------------------------------------------------------ files / loading

    public static Path dir() {
        Path d = FabricLoader.getInstance().getGameDir().resolve("schematics");
        try {
            Files.createDirectories(d);
        } catch (IOException ignored) {
        }
        return d;
    }

    private void refreshFiles() {
        files.clear();
        try (var stream = Files.list(dir())) {
            stream.map(p -> p.getFileName().toString())
                    .filter(n -> n.toLowerCase().endsWith(".litematic") || n.toLowerCase().endsWith(".schem"))
                    .sorted(String.CASE_INSENSITIVE_ORDER)
                    .forEach(files::add);
        } catch (IOException ignored) {
        }
        fileIdx = Math.max(0, Math.min(fileIdx, files.size() - 1));
    }

    public static String fileText() {
        return I == null || I.files.isEmpty() ? "aucun (dossier schematics)" : I.files.get(I.fileIdx);
    }

    public static void cycle(int d) {
        if (I == null) return;
        I.refreshFiles();
        if (I.files.isEmpty()) return;
        I.fileIdx = ((I.fileIdx + d) % I.files.size() + I.files.size()) % I.files.size();
    }

    public static void loadSelected() {
        if (I == null) return;
        I.refreshFiles();
        if (I.files.isEmpty()) {
            SpectreClient.say(Minecraft.getInstance(), "Mets des fichiers .litematic ou .schem dans : " + dir());
            return;
        }
        load(I.files.get(I.fileIdx));
    }

    /** Used by the button and by /schem load. */
    public static void load(String name) {
        Minecraft mc = Minecraft.getInstance();
        if (I == null) return;
        try {
            Schematic s = Schematic.load(dir().resolve(name));
            if (s.cells.isEmpty()) {
                SpectreClient.say(mc, "Fichier vide ou blocs inconnus : " + name);
                return;
            }
            I.loaded = s;
            I.loadedName = name;
            SpectreClient.say(mc, name + " chargé : " + s.sizeX + " x " + s.sizeY + " x " + s.sizeZ + " (" + s.cells.size() + " blocs). Place l'origine puis active le module.");
        } catch (IOException | RuntimeException e) {
            SpectreClient.say(mc, "Impossible de lire " + name + " : " + e);
        }
    }

    public static void setOrigin() {
        Minecraft mc = Minecraft.getInstance();
        if (I == null || mc.player == null) return;
        I.origin = mc.player.blockPosition();
        SpectreClient.say(mc, "Origine = " + I.origin.getX() + " " + I.origin.getY() + " " + I.origin.getZ());
    }

    public static String planText() {
        if (I == null || I.loaded == null) return "aucun plan chargé";
        String o = I.origin == null ? "origine ?" : I.origin.getX() + " " + I.origin.getY() + " " + I.origin.getZ();
        return I.loadedName + " - " + I.loaded.cells.size() + " blocs - " + o;
    }

    /** {x1, y1, z1, x2, y2, z2} (exclusive end) of the plan in the world, or null when there is nothing to show. */
    public static int[] previewBounds() {
        if (I == null || !I.preview.get() || I.loaded == null || I.origin == null) return null;
        return new int[]{I.origin.getX(), I.origin.getY(), I.origin.getZ(),
                I.origin.getX() + I.loaded.sizeX, I.origin.getY() + I.loaded.sizeY, I.origin.getZ() + I.loaded.sizeZ};
    }

    /** Next blocks still to place (up to 300), drawn as ghost boxes while the bot runs. */
    public static List<BlockPos> ghost() {
        List<BlockPos> out = new ArrayList<>();
        if (I == null || I.queue == null || !I.preview.get()) return out;
        for (Todo t : I.queue) {
            out.add(t.pos());
            if (out.size() >= 300) break;
        }
        return out;
    }

    // ------------------------------------------------------------------ lifecycle

    @Override
    public void setEnabled(Minecraft mc, boolean on) {
        if (on) {
            if (mc.player == null || mc.level == null) return;
            if (loaded == null) {
                SpectreClient.say(mc, "Charge d'abord un fichier (paramètres du module Schematic).");
                return;
            }
            if (origin == null) {
                SpectreClient.say(mc, "Définis l'origine (bouton « Origine : ma position »).");
                return;
            }
        }
        super.setEnabled(mc, on);
    }

    @Override
    protected void onEnable(Minecraft mc) {
        bad.clear();
        missing.clear();
        cd = idle = stuck = missingTimer = 0;
        List<Todo> q = new ArrayList<>(loaded.cells.size());
        for (Schematic.Cell c : loaded.cells) {
            q.add(new Todo(origin.offset(c.x(), c.y(), c.z()), c.block()));
        }
        q.sort(Comparator.comparingInt((Todo t) -> t.pos().getY()).thenComparingInt(t -> t.pos().getZ()).thenComparingInt(t -> t.pos().getX()));
        queue = q;
        SpectreClient.say(mc, "Construction de " + loadedName + " : " + q.size() + " blocs.");
    }

    @Override
    protected void onDisable(Minecraft mc) {
        BotNav.release(mc);
        queue = null;
    }

    private void stop(Minecraft mc, String why) {
        SpectreClient.say(mc, why);
        setEnabled(mc, false);
    }

    // ------------------------------------------------------------------ building

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        ClientLevel lv = mc.level;
        if (p == null || lv == null || mc.gameMode == null || mc.screen != null || queue == null) return;
        if (p.getHealth() < minHp.get()) {
            stop(mc, "Schematic arrêté : points de vie trop bas.");
            return;
        }
        if (++missingTimer > 200) { // let the player restock, then retry those blocks
            missingTimer = 0;
            missing.clear();
        }

        boolean ready = cd == 0;
        if (cd > 0) cd--;

        AABB body = p.getBoundingBox();
        Vec3 eye = p.getEyePosition();
        BlockPos nearest = null;
        double nearestD = Double.MAX_VALUE;
        int scanned = 0;

        for (Iterator<Todo> it = queue.iterator(); it.hasNext() && scanned < 500; ) {
            Todo t = it.next();
            BlockState cur = lv.getBlockState(t.pos());
            if (cur.is(t.block())) { // already built
                it.remove();
                continue;
            }
            if (!cur.canBeReplaced()) { // something else is there: leave it
                it.remove();
                continue;
            }
            scanned++;
            if (bad.contains(t.pos().asLong()) || missing.contains(t.block())) continue;

            double d = p.distanceToSqr(t.pos().getX() + 0.5, t.pos().getY() + 0.5, t.pos().getZ() + 0.5);
            if (d < nearestD) {
                nearestD = d;
                nearest = t.pos();
            }
            if (!ready || body.intersects(new AABB(t.pos()))) continue;

            BlockHitResult hit = findSupport(lv, t.pos(), eye);
            if (hit == null) continue;
            int slot = ensureItem(mc, t.block());
            if (slot < 0) {
                missing.add(t.block());
                continue;
            }
            Inv.select(mc, slot);
            BotNav.lookAtPoint(mc, hit.getLocation());
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
            p.swing(InteractionHand.MAIN_HAND);
            cd = (int) delay.get();
            idle = 0;
            return;
        }

        if (queue.isEmpty()) {
            stop(mc, "Schematic terminé.");
            return;
        }
        if (nearest == null) {
            if (!missing.isEmpty()) {
                StringBuilder sb = new StringBuilder();
                for (Block b : missing) sb.append(b.getName().getString()).append(", ");
                stop(mc, "Il te manque : " + sb.substring(0, sb.length() - 2) + ". Récupère-les et relance.");
            } else {
                stop(mc, "Schematic terminé (certains blocs n'ont pas pu être posés).");
            }
            return;
        }

        double hd = Math.hypot(nearest.getX() + 0.5 - p.getX(), nearest.getZ() + 0.5 - p.getZ());
        if (hd > 2.2) {
            BotNav.walk(mc, nearest.getX() + 0.5, nearest.getZ() + 0.5);
            boolean still = p.distanceToSqr(lastX, p.getY(), lastZ) < 0.004;
            lastX = p.getX();
            lastZ = p.getZ();
            idle = still ? idle + 1 : 0;
        } else {
            BotNav.release(mc);
            idle++;
        }
        if (idle > 80) { // no support / unreachable: skip that cell
            bad.add(nearest.asLong());
            idle = 0;
        }
    }

    /** Hotbar slot holding this block's item; pulls it from the main inventory into slot 9 when needed. */
    private int ensureItem(Minecraft mc, Block block) {
        Item item = block.asItem();
        if (item == Items.AIR) return -1;
        int slot = Inv.find(mc, s -> s.is(item));
        if (slot >= 0) return slot;
        if (!refill.get()) return -1;
        Inventory inv = mc.player.getInventory();
        for (int i = 9; i < 36; i++) {
            if (inv.getItem(i).is(item)) {
                mc.gameMode.handleInventoryMouseClick(mc.player.inventoryMenu.containerId, i, 8, ClickType.SWAP, mc.player);
                return 8;
            }
        }
        return -1;
    }

    private BlockHitResult findSupport(ClientLevel lv, BlockPos c, Vec3 eye) {
        for (Direction d : Direction.values()) {
            BlockPos n = c.relative(d);
            BlockState ns = lv.getBlockState(n);
            if (ns.isAir() || !ns.getFluidState().isEmpty() || ns.canBeReplaced()) continue;
            Direction face = d.getOpposite();
            Vec3 loc = Vec3.atCenterOf(n).add(face.getStepX() * 0.5, face.getStepY() * 0.5, face.getStepZ() * 0.5);
            if (eye.distanceTo(loc) > reach.get()) continue;
            return new BlockHitResult(loc, face, n, false);
        }
        return null;
    }
}

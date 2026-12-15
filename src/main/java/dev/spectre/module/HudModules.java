package dev.spectre.module;

import dev.spectre.HudEditorScreen;
import dev.spectre.Setting;
import dev.spectre.Waypoints;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.client.Options;
import net.minecraft.core.BlockPos;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.phys.EntityHitResult;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

final class HudLayout {
    private HudLayout() {}

    static int rainbow(int offset) {
        return ClientSettings.accent(offset);
    }
}

class WatermarkModule extends HudModule {
    private final Setting.Bool fps = bool("FPS", false);
    private final Setting.Bool ping = bool("Ping", false);
    private final Setting.Bool user = bool("Pseudo", false);

    WatermarkModule() {
        super("Watermark", "Spectre title panel", 4, 4, false);
    }

    @Override
    protected void draw(GuiGraphics g, Minecraft mc, int left, int top) {
        Component title = Component.literal("SPECTRE").withStyle(ChatFormatting.BOLD);
        String ver = "v" + dev.spectre.SpectreClient.VERSION;
        String by = "by " + dev.spectre.SpectreClient.AUTHOR;
        List<String> extra = new ArrayList<>();
        if (fps.get()) extra.add(mc.getFps() + " fps");
        if (ping.get() && mc.player != null && mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) extra.add(info.getLatency() + " ms");
        }
        if (user.get() && mc.player != null) extra.add(mc.player.getName().getString());

        int pad = 6, logoBox = 18;
        int x = left + pad;
        h = 22;
        int width = pad + logoBox + 5 + mc.font.width(title) + 6 + mc.font.width(ver) + 9 + mc.font.width(by) + pad;
        for (String e : extra) width += 9 + mc.font.width(e);
        w = width;
        panel(g, left, top, w, h);

        // black phantom with a thin light edge so it reads on the dark panel
        dev.spectre.Logo.draw(g, x + 2, top + 3, 1, 0xFF000000, 0xFF8A8D96, 0xFFE8E8E8);
        x += logoBox + 5;
        g.drawString(mc.font, title, x, top + 7, 0xFFF2F2F2, false);
        x += mc.font.width(title) + 6;
        g.drawString(mc.font, ver, x, top + 7, 0xFF7C7F88, false);
        x += mc.font.width(ver);
        g.fill(x + 4, top + 5, x + 5, top + h - 5, 0xFF2A2C33);
        x += 9;
        g.drawString(mc.font, by, x, top + 7, 0xFFD8D8DE, false);
        x += mc.font.width(by);
        for (String e : extra) {
            g.fill(x + 4, top + 5, x + 5, top + h - 5, 0xFF2A2C33);
            x += 9;
            g.drawString(mc.font, e, x, top + 7, 0xFFB8BAC2, false);
            x += mc.font.width(e);
        }
    }
}

/** Base for panels made of "label: value" lines. */
abstract class LinesModule extends HudModule {
    LinesModule(String name, String description, int defX, int defY) {
        super(name, description, defX, defY, false);
    }

    LinesModule(String name, String description, int defX, int defY, boolean defaultOn) {
        super(name, description, defX, defY, false, defaultOn);
    }

    protected abstract List<String[]> lines(Minecraft mc);

    @Override
    protected void draw(GuiGraphics g, Minecraft mc, int left, int top) {
        List<String[]> ls = lines(mc);
        if (ls.isEmpty()) {
            if (HudEditorScreen.isOpen()) {
                w = mc.font.width(name) + 12;
                h = 14;
                panel(g, left, top, w, h);
                g.drawString(mc.font, name, left + 6, top + 3, 0xFFAAAAAA, true);
            } else {
                w = 0;
                h = 0;
            }
            return;
        }
        int maxW = 0;
        for (String[] l : ls) maxW = Math.max(maxW, mc.font.width(l[0] + ": " + l[1]));
        w = maxW + 12;
        h = ls.size() * 10 + 4;
        panel(g, left, top, w, h);

        int ly = top + 3;
        for (String[] l : ls) {
            g.drawString(mc.font, l[0] + ": ", left + 6, ly, 0xFFAAAAAA, true);
            g.drawString(mc.font, l[1], left + 6 + mc.font.width(l[0] + ": "), ly, 0xFFFFFFFF, true);
            ly += 10;
        }
    }
}

class CoordinatesModule extends LinesModule {
    CoordinatesModule() {
        super("Coordinates", "XYZ, Nether/Overworld equivalent and facing", 4, 22);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        List<String[]> out = new ArrayList<>();
        if (mc.player == null || mc.level == null) return out;
        double x = mc.player.getX(), y = mc.player.getY(), z = mc.player.getZ();
        out.add(new String[]{"XYZ", String.format("%.1f  %.1f  %.1f", x, y, z)});
        if (mc.level.dimension() == Level.OVERWORLD) {
            out.add(new String[]{"Nether", String.format("%.1f  %.1f", x / 8.0, z / 8.0)});
        } else if (mc.level.dimension() == Level.NETHER) {
            out.add(new String[]{"Overworld", String.format("%.1f  %.1f", x * 8.0, z * 8.0)});
        }
        Direction d = mc.player.getDirection();
        out.add(new String[]{"Facing", d.getName()});
        return out;
    }
}

class DeathPosModule extends LinesModule {
    private boolean has;
    private double dx, dy, dz;
    private String dim = "";

    DeathPosModule() {
        super("Last Death", "Where you last died, with distance", 4, 120);
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || !mc.player.isDeadOrDying()) return;
        has = true;
        dx = mc.player.getX();
        dy = mc.player.getY();
        dz = mc.player.getZ();
        dim = dev.spectre.Waypoints.dim(mc);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        List<String[]> out = new ArrayList<>();
        if (!has || mc.player == null) return out;
        out.add(new String[]{"Death", String.format("%.0f  %.0f  %.0f (%s)", dx, dy, dz, dim)});
        if (dim.equals(dev.spectre.Waypoints.dim(mc))) {
            double dist = Math.hypot(mc.player.getX() - dx, mc.player.getZ() - dz);
            out.add(new String[]{"Distance", String.format("%.0f blocks", dist)});
        }
        return out;
    }
}

class InfoModule extends LinesModule {
    private double prevX, prevZ, bps;
    private boolean first = true;

    InfoModule() {
        super("Info", "FPS, ping and speed in blocks per second", 4, 68);
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) {
            first = true;
            return;
        }
        double x = mc.player.getX(), z = mc.player.getZ();
        if (!first) bps = bps * 0.8 + Math.hypot(x - prevX, z - prevZ) * 20.0 * 0.2;
        first = false;
        prevX = x;
        prevZ = z;
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        List<String[]> out = new ArrayList<>();
        if (mc.player == null) return out;
        out.add(new String[]{"FPS", Integer.toString(mc.getFps())});
        if (mc.getConnection() != null) {
            var info = mc.getConnection().getPlayerInfo(mc.player.getUUID());
            if (info != null) out.add(new String[]{"Ping", info.getLatency() + " ms"});
        }
        out.add(new String[]{"Speed", String.format("%.1f b/s", bps)});
        return out;
    }
}

class ArmorModule extends HudModule {
    private static final EquipmentSlot[] SLOTS = {
            EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET
    };

    ArmorModule() {
        super("Armor", "Armor pieces with durability", 4, 104, false);
    }

    @Override
    protected void draw(GuiGraphics g, Minecraft mc, int left, int top) {
        if (mc.player == null) return;
        List<ItemStack> items = new ArrayList<>();
        for (EquipmentSlot s : SLOTS) {
            ItemStack st = mc.player.getItemBySlot(s);
            if (!st.isEmpty()) items.add(st);
        }
        if (items.isEmpty()) {
            if (HudEditorScreen.isOpen()) {
                w = mc.font.width("Armor") + 12;
                h = 14;
                panel(g, left, top, w, h);
                g.drawString(mc.font, "Armor", left + 6, top + 3, 0xFFAAAAAA, true);
            } else {
                w = 0;
                h = 0;
            }
            return;
        }

        w = 52;
        h = items.size() * 18 + 2;
        panel(g, left, top, w, h);
        int ly = top + 2;
        for (ItemStack st : items) {
            g.renderItem(st, left + 5, ly);
            g.renderItemDecorations(mc.font, st, left + 5, ly);
            if (st.isDamageableItem()) {
                int pct = 100 - (st.getDamageValue() * 100 / Math.max(1, st.getMaxDamage()));
                int color = pct > 50 ? 0xFF55FF55 : pct > 20 ? 0xFFFFFF55 : 0xFFFF5555;
                g.drawString(mc.font, pct + "%", left + 25, ly + 4, color, true);
            }
            ly += 18;
        }
    }
}

class ModuleListModule extends HudModule {
    ModuleListModule() {
        super("Module List", "Active modules (right-aligned)", -1, 2, true);
    }

    @Override
    protected void draw(GuiGraphics g, Minecraft mc, int left, int top) {
        List<Module> active = ModuleManager.all().stream()
                .filter(m -> m.isEnabled() && m.category != Category.HUD)
                .sorted(Comparator.comparingInt((Module m) -> mc.font.width(m.name)).reversed())
                .toList();

        if (active.isEmpty()) {
            if (HudEditorScreen.isOpen()) {
                w = mc.font.width("Module List") + 12;
                h = 14;
                panel(g, left, top, w, h);
                g.drawString(mc.font, "Module List", left + 6, top + 3, 0xFFAAAAAA, true);
            } else {
                w = 0;
                h = 0;
            }
            return;
        }

        int maxW = 0;
        for (Module m : active) maxW = Math.max(maxW, mc.font.width(m.name));
        w = maxW + 10;
        h = active.size() * 10;

        int right = left + w;
        int ry = top;
        int i = 0;
        for (Module m : active) {
            int tw = mc.font.width(m.name);
            int color = HudLayout.rainbow(i * 10);
            g.fill(right - tw - 8, ry, right, ry + 10, 0x90000000);
            g.fill(right - 2, ry, right, ry + 10, color);
            g.drawString(mc.font, m.name, right - tw - 5, ry + 1, color, true);
            ry += 10;
            i++;
        }
    }
}

class KeystrokesModule extends HudModule {
    KeystrokesModule() {
        super("Keystrokes", "WASD and mouse buttons", 4, 150, false, false);
    }

    @Override
    protected void draw(GuiGraphics g, Minecraft mc, int left, int top) {
        w = 60;
        h = 60;
        Options o = mc.options;
        key(g, mc, left + 21, top, 18, "W", o.keyUp.isDown());
        key(g, mc, left, top + 21, 18, "A", o.keyLeft.isDown());
        key(g, mc, left + 21, top + 21, 18, "S", o.keyDown.isDown());
        key(g, mc, left + 42, top + 21, 18, "D", o.keyRight.isDown());
        key(g, mc, left, top + 42, 29, "LMB", o.keyAttack.isDown());
        key(g, mc, left + 31, top + 42, 29, "RMB", o.keyUse.isDown());
    }

    private static void key(GuiGraphics g, Minecraft mc, int x, int y, int width, String label, boolean down) {
        g.fill(x, y, x + width, y + 18, down ? 0xC0FFFFFF : 0x90000000);
        int tx = x + (width - mc.font.width(label)) / 2;
        g.drawString(mc.font, label, tx, y + 5, down ? 0xFF000000 : 0xFFFFFFFF, false);
    }
}

class CpsModule extends LinesModule {
    private final ArrayDeque<Long> left = new ArrayDeque<>();
    private final ArrayDeque<Long> right = new ArrayDeque<>();
    private boolean prevL, prevR;

    CpsModule() {
        super("CPS", "Your clicks per second (left | right)", 4, 214, false);
    }

    @Override
    public void onTick(Minecraft mc) {
        long now = System.currentTimeMillis();
        boolean l = mc.options.keyAttack.isDown(), r = mc.options.keyUse.isDown();
        if (l && !prevL) left.add(now);
        if (r && !prevR) right.add(now);
        prevL = l;
        prevR = r;
        while (!left.isEmpty() && now - left.peekFirst() > 1000) left.pollFirst();
        while (!right.isEmpty() && now - right.peekFirst() > 1000) right.pollFirst();
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        return List.<String[]>of(new String[]{"CPS", left.size() + " | " + right.size()});
    }
}

class ClockModule extends LinesModule {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("HH:mm:ss");

    ClockModule() {
        super("Clock", "Real-time clock", 90, 4, false);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        return List.<String[]>of(new String[]{"Time", LocalTime.now().format(FMT)});
    }
}

class MemoryModule extends LinesModule {
    MemoryModule() {
        super("MemoryUsage", "Java memory used / maximum", 90, 22, false);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        Runtime rt = Runtime.getRuntime();
        long used = (rt.totalMemory() - rt.freeMemory()) / 1048576L;
        return List.<String[]>of(new String[]{"Memory", used + " / " + (rt.maxMemory() / 1048576L) + " MB"});
    }
}

class SessionModule extends LinesModule {
    private long joined = -1;

    SessionModule() {
        super("SessionInfo", "Time spent in the current world", 90, 40, false);
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null) joined = -1;
        else if (joined < 0) joined = System.currentTimeMillis();
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        if (joined < 0) return List.of();
        long s = (System.currentTimeMillis() - joined) / 1000;
        return List.<String[]>of(new String[]{"Session", String.format("%d:%02d:%02d", s / 3600, (s / 60) % 60, s % 60)});
    }
}

class PotionHudModule extends LinesModule {
    PotionHudModule() {
        super("PotionHUD", "Active potion effects with time left", 250, 4, false);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        List<String[]> out = new ArrayList<>();
        if (mc.player == null) return out;
        for (MobEffectInstance e : mc.player.getActiveEffects()) {
            String n = e.getEffect().value().getDisplayName().getString() + " " + (e.getAmplifier() + 1);
            int ticks = e.getDuration();
            String t = e.isInfiniteDuration() ? "inf" : String.format("%d:%02d", ticks / 1200, (ticks / 20) % 60);
            out.add(new String[]{n, t});
        }
        return out;
    }
}

class DirectionModule extends LinesModule {
    private static final String[] NAMES = {"N", "NE", "E", "SE", "S", "SW", "W", "NW"};

    DirectionModule() {
        super("DirectionHUD", "Compass heading", 90, 58, false);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        if (mc.player == null) return List.of();
        double heading = (mc.player.getYRot() + 180.0) % 360.0;
        if (heading < 0) heading += 360.0;
        int idx = ((int) Math.floor((heading + 22.5) / 45.0)) & 7;
        return List.<String[]>of(new String[]{"Heading", NAMES[idx] + " (" + Math.round(heading) + ")"});
    }
}

class WorldInfoModule extends LinesModule {
    private final Setting.Bool dimension = bool("Dimension", true);
    private final Setting.Bool chunk = bool("Chunk", true);
    private final Setting.Bool light = bool("Light level", true);
    private final Setting.Bool entities = bool("Entity count", true);
    private final Setting.Bool online = bool("Players online", true);
    private final Setting.Bool server = bool("Server", true);

    WorldInfoModule() {
        super("WorldInfo", "Dimension, chunk, light, entities, server", 90, 76, false);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        List<String[]> out = new ArrayList<>();
        if (mc.player == null || mc.level == null) return out;
        BlockPos pos = mc.player.blockPosition();
        if (dimension.get()) out.add(new String[]{"Dimension", Waypoints.dim(mc)});
        if (chunk.get()) out.add(new String[]{"Chunk", (pos.getX() >> 4) + "  " + (pos.getZ() >> 4)});
        if (light.get()) {
            out.add(new String[]{"Light", "block " + mc.level.getBrightness(LightLayer.BLOCK, pos)
                    + "  sky " + mc.level.getBrightness(LightLayer.SKY, pos)});
        }
        if (entities.get()) {
            int pl = 0, hostile = 0, other = 0;
            for (Entity e : mc.level.entitiesForRendering()) {
                if (e == mc.player) continue;
                if (e instanceof Player) pl++;
                else if (e instanceof Enemy) hostile++;
                else if (e instanceof LivingEntity) other++;
            }
            out.add(new String[]{"Entities", pl + " players, " + hostile + " hostile, " + other + " other"});
        }
        if (online.get() && mc.getConnection() != null) {
            out.add(new String[]{"Online", Integer.toString(mc.getConnection().getOnlinePlayers().size())});
        }
        if (server.get()) {
            var s = mc.getCurrentServer();
            out.add(new String[]{"Server", s == null ? "Singleplayer" : s.ip});
        }
        return out;
    }
}

class TargetHudModule extends HudModule {
    private LivingEntity last;
    private long seen;

    TargetHudModule() {
        super("TargetHUD", "Name, health and distance of what you aim at", 200, 120, false, false);
    }

    @Override
    protected void draw(GuiGraphics g, Minecraft mc, int left, int top) {
        long now = System.currentTimeMillis();
        if (mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof LivingEntity le) {
            last = le;
            seen = now;
        }
        if (last == null || now - seen > 3000 || !last.isAlive() || mc.player == null) {
            last = null;
            if (HudEditorScreen.isOpen()) {
                w = mc.font.width(name) + 12;
                h = 14;
                panel(g, left, top, w, h);
                g.drawString(mc.font, name, left + 6, top + 3, 0xFFAAAAAA, true);
            } else {
                w = 0;
                h = 0;
            }
            return;
        }

        String nm = last.getName().getString();
        float hp = last.getHealth(), max = Math.max(1f, last.getMaxHealth());
        String info = String.format("%.1f / %.1f   %.1f m", hp, max, mc.player.distanceTo(last));
        w = Math.max(120, Math.max(mc.font.width(nm), mc.font.width(info)) + 14);
        h = 38;
        panel(g, left, top, w, h);
        g.drawString(mc.font, nm, left + 6, top + 4, 0xFFFFFFFF, true);
        int bx = left + 6, bw = w - 12;
        float frac = Math.max(0f, Math.min(1f, hp / max));
        g.fill(bx, top + 16, bx + bw, top + 21, 0xFF2A2C33);
        int color = frac > 0.5f ? 0xFF55FF55 : frac > 0.25f ? 0xFFFFFF55 : 0xFFFF5555;
        g.fill(bx, top + 16, bx + (int) (bw * frac), top + 21, color);
        g.drawString(mc.font, info, left + 6, top + 25, 0xFFAAAAAA, true);
    }
}


class ReachModule extends LinesModule {
    ReachModule() {
        super("Reach", "Distance to the entity you aim at", 90, 40, false);
    }

    @Override
    protected List<String[]> lines(Minecraft mc) {
        String v = "-";
        if (mc.player != null && mc.hitResult instanceof net.minecraft.world.phys.EntityHitResult eh) {
            v = String.format("%.2f", Math.sqrt(eh.getEntity().getBoundingBox().distanceToSqr(mc.player.getEyePosition())));
        }
        return List.<String[]>of(new String[]{"Reach", v});
    }
}

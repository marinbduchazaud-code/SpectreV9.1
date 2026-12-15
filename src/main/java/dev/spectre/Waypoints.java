package dev.spectre;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.Level;

import java.util.ArrayList;
import java.util.List;

/** Named coordinates saved in the config, stored as "name;x;y;z;dimension". */
public final class Waypoints {
    public record Wp(String name, int x, int y, int z, String dim) {}

    private Waypoints() {}

    public static String dim(Minecraft mc) {
        if (mc.level == null) return "overworld";
        if (mc.level.dimension() == Level.NETHER) return "nether";
        if (mc.level.dimension() == Level.END) return "end";
        return "overworld";
    }

    public static List<Wp> all() {
        List<Wp> out = new ArrayList<>();
        for (String s : Config.waypoints) {
            String[] p = s.split(";");
            if (p.length != 5) continue;
            try {
                out.add(new Wp(p[0], Integer.parseInt(p[1]), Integer.parseInt(p[2]), Integer.parseInt(p[3]), p[4]));
            } catch (NumberFormatException ignored) {
            }
        }
        return out;
    }

    public static boolean add(Minecraft mc, String name) {
        if (mc.player == null || name.isBlank() || name.contains(";")) return false;
        remove(name);
        Config.waypoints.add(name.trim() + ";" + mc.player.getBlockX() + ";" + mc.player.getBlockY() + ";"
                + mc.player.getBlockZ() + ";" + dim(mc));
        Config.save();
        return true;
    }

    public static boolean remove(String name) {
        boolean removed = Config.waypoints.removeIf(s -> s.startsWith(name.trim() + ";"));
        if (removed) Config.save();
        return removed;
    }
}

package dev.spectre.module;

import dev.spectre.BlockEsp;
import dev.spectre.Config;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

public class TracersModule extends Module {
    public static TracersModule I;

    public final Setting.Bool players = bool("Joueurs", true);
    public final Setting.Bool hostile = bool("Monstres", true);
    public final Setting.Bool animals = bool("Animaux", false);
    public final Setting.Bool items = bool("Objets", false);
    public final Setting.Mode colorMode = mode("Couleur", 0, "Par type", "Distance", "Personnalisée", "Arc-en-ciel");
    public final Setting.Color playerCol = color("Couleur joueurs", 0xFF4040);
    public final Setting.Color hostileCol = color("Couleur monstres", 0xFF9020);
    public final Setting.Color animalCol = color("Couleur animaux", 0x40FF40);
    public final Setting.Color itemCol = color("Couleur objets", 0xFFFF40);
    public final Setting.Color customCol = color("Couleur unique", 0xFFFFFF);
    public final Setting.Color friendCol = color("Couleur des amis", 0x55FF55);
    public final Setting.Num thickness = num("Épaisseur", 1.0, 0.5, 4.0, 0.25).unit(" px");
    public final Setting.Num alpha = num("Opacité", 0.9, 0.1, 1.0, 0.05);
    public final Setting.Num range = num("Portée max", 128, 16, 256, 8);
    public final Setting.Mode origin = mode("Origine", 0, "Viseur", "Bas de l'écran");
    public final Setting.Mode target = mode("Cible", 0, "Corps", "Pieds", "Yeux");

    public TracersModule() {
        super("Tracers", "Lines from your crosshair to players and hostile mobs");
        I = this;
        playerCol.when(() -> colorMode.get() == 0 && players.get());
        hostileCol.when(() -> colorMode.get() == 0 && hostile.get());
        animalCol.when(() -> colorMode.get() == 0 && animals.get());
        itemCol.when(() -> colorMode.get() == 0 && items.get());
        customCol.when(() -> colorMode.get() == 2);
    }

    public int originMode() { return origin.get(); }
    public int targetMode() { return target.get(); }

    public boolean accepts(Entity e) {
        if (e instanceof Player) return players.get();
        if (e instanceof Enemy) return hostile.get();
        if (e instanceof LivingEntity) return animals.get();
        if (e instanceof ItemEntity) return items.get();
        return false;
    }

    public int color(Entity e, double dist, int index) {
        if (e instanceof Player && Config.friends.contains(e.getName().getString().toLowerCase())) return friendCol.rgb();
        switch (colorMode.get()) {
            case 1: {
                float t = (float) Mth.clamp(dist / Math.max(1.0, range.get()), 0.0, 1.0);
                return Mth.hsvToRgb(0.33f * t, 0.9f, 1f) & 0xFFFFFF;   // red close, green far
            }
            case 2:
                return customCol.rgb();
            case 3: {
                float hue = ((System.currentTimeMillis() / 20 + index * 25L) % 360) / 360f;
                return Mth.hsvToRgb(hue, 0.8f, 1f) & 0xFFFFFF;
            }
            default:
                if (e instanceof Player) return playerCol.rgb();
                if (e instanceof Enemy) return hostileCol.rgb();
                if (e instanceof ItemEntity) return itemCol.rgb();
                return animalCol.rgb();
        }
    }

    @Override public boolean isEnabled() { return BlockEsp.isTracers(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.setTracers(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}

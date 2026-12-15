package dev.spectre.module;

import dev.spectre.BlockEsp;
import dev.spectre.Config;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;

public class EntityEspModule extends Module {
    public static EntityEspModule I;

    public final Setting.Bool players = bool("Joueurs", true);
    public final Setting.Bool hostile = bool("Monstres", true);
    public final Setting.Bool animals = bool("Animaux", true);
    public final Setting.Bool items = bool("Objets", true);
    public final Setting.Color playerCol = color("Couleur joueurs", 0xFF4040);
    public final Setting.Color hostileCol = color("Couleur monstres", 0xFF9020);
    public final Setting.Color animalCol = color("Couleur animaux", 0x40FF40);
    public final Setting.Color itemCol = color("Couleur objets", 0xFFFF40);
    public final Setting.Color friendCol = color("Couleur des amis", 0x55FF55);
    public final Setting.Num fill = num("Remplissage", 0.15, 0.0, 1.0, 0.05);
    public final Setting.Bool outline = bool("Contours", true);
    public final Setting.Num range = num("Portée max", 96, 16, 256, 8);

    public EntityEspModule() {
        super("Entity ESP", "Boxes around players, mobs and dropped items");
        I = this;
        playerCol.when(players::get);
        hostileCol.when(hostile::get);
        animalCol.when(animals::get);
        itemCol.when(items::get);
    }

    /** RGB color for this entity, or -1 when it should not be drawn. */
    public int colorFor(Entity e) {
        if (e instanceof Player) {
            if (!players.get()) return -1;
            return Config.friends.contains(e.getName().getString().toLowerCase()) ? friendCol.rgb() : playerCol.rgb();
        }
        if (e instanceof Enemy) return hostile.get() ? hostileCol.rgb() : -1;
        if (e instanceof LivingEntity) return animals.get() ? animalCol.rgb() : -1;
        if (e instanceof ItemEntity) return items.get() ? itemCol.rgb() : -1;
        return -1;
    }

    @Override public boolean isEnabled() { return BlockEsp.isEntityEsp(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.setEntityEsp(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}

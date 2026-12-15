package dev.spectre.module;

import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.EntityHitResult;

public class AutoWeaponModule extends Module {
    private final Setting.Mode prefer = mode("Prefer", 0, "Sword", "Axe", "Mace");

    public AutoWeaponModule() {
        super("AutoWeapon", "Switches to your preferred weapon when you attack an entity");
    }

    private boolean matches(ItemStack s) {
        return switch (prefer.get()) {
            case 0 -> s.is(ItemTags.SWORDS);
            case 1 -> s.is(ItemTags.AXES);
            default -> s.is(Items.MACE);
        };
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.screen != null) return;
        if (!mc.options.keyAttack.isDown() || !(mc.hitResult instanceof EntityHitResult)) return;
        Inventory inv = mc.player.getInventory();
        if (matches(inv.getItem(inv.getSelectedSlot()))) return;
        for (int i = 0; i < 9; i++) {
            if (matches(inv.getItem(i))) {
                dev.spectre.Inv.select(mc, i);
                return;
            }
        }
    }
}

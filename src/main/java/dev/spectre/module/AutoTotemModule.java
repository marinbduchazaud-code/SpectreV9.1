package dev.spectre.module;

import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.Items;

/** Keeps a Totem of Undying in your offhand. */
public class AutoTotemModule extends Module {
    private final Setting.Num delay = num("Delay (ticks)", 2, 0, 20, 1);
    private final Setting.Num hp = num("PV max pour échanger", 20, 1, 20, 1);
    private int wait;

    public AutoTotemModule() {
        super("AutoTotem", "Moves a totem from your inventory to your offhand");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen != null) return;
        if (p.getOffhandItem().is(Items.TOTEM_OF_UNDYING)) return;
        if (p.getHealth() + p.getAbsorptionAmount() > hp.get()) return;
        if (++wait < delay.get()) return;
        wait = 0;

        Inventory inv = p.getInventory();
        for (int i = 0; i < 36; i++) {
            if (inv.getItem(i).is(Items.TOTEM_OF_UNDYING)) {
                int slot = i < 9 ? i + 36 : i;
                mc.gameMode.handleInventoryMouseClick(p.inventoryMenu.containerId, slot, 40, ClickType.SWAP, p);
                return;
            }
        }
    }
}

package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Inv;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

/** Throws a splash healing potion at your feet when your health is low. */
public class AutoPotModule extends Module {
    private final Setting.Num hp = num("PV max", 8, 2, 19, 1);
    private final Setting.Num cooldown = num("Délai entre deux potions (ticks)", 20, 5, 100, 5);
    private int cd, backSlot = -1, backIn;

    public AutoPotModule() {
        super("AutoPot", "Throws splash healing potions when low");
    }

    private static boolean isHealing(ItemStack s) {
        if (!s.is(Items.SPLASH_POTION)) return false;
        String n = s.getHoverName().getString().toLowerCase();
        return n.contains("heal") || n.contains("soin");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (backIn > 0 && --backIn == 0 && backSlot >= 0) {
            Inv.select(mc, backSlot);
            backSlot = -1;
        }
        if (cd > 0) {
            cd--;
            return;
        }
        if (p.getHealth() > hp.get()) return;
        int slot = Inv.find(mc, AutoPotModule::isHealing);
        if (slot < 0) return;

        backSlot = p.getInventory().getSelectedSlot();
        Inv.select(mc, slot);
        p.setXRot(90f); // throw it at your feet
        mc.gameMode.useItem(p, InteractionHand.MAIN_HAND);
        backIn = 2;
        cd = (int) cooldown.get();
    }
}

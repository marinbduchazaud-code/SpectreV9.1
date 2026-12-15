package dev.spectre.module;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.Set;

/** Eats from your hotbar when hunger gets low, then goes back to your previous slot. */
public class AutoEatModule extends Module {
    private static final Set<String> AVOID = Set.of("rotten_flesh", "spider_eye", "pufferfish", "poisonous_potato",
            "golden_apple", "enchanted_golden_apple", "chorus_fruit", "suspicious_stew");

    private boolean eating;
    private int prevSlot = -1;
    private int eatTicks;

    public AutoEatModule() {
        super("AutoEat", "Eats food from the hotbar when hunger is low");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.screen != null) return;
        Inventory inv = p.getInventory();

        if (!eating) {
            if (p.getFoodData().getFoodLevel() > 14 || p.isUsingItem()) return;
            int slot = findFood(inv);
            if (slot < 0) return;
            prevSlot = inv.getSelectedSlot();
            dev.spectre.Inv.select(mc, slot);
            mc.options.keyUse.setDown(true);
            eating = true;
            eatTicks = 0;
        } else {
            eatTicks++;
            if ((eatTicks > 5 && !p.isUsingItem()) || eatTicks > 80) finish(mc);
        }
    }

    private void finish(Minecraft mc) {
        mc.options.keyUse.setDown(false);
        if (mc.player != null && prevSlot >= 0) dev.spectre.Inv.select(mc, prevSlot);
        eating = false;
        prevSlot = -1;
    }

    private static int findFood(Inventory inv) {
        for (int i = 0; i < 9; i++) {
            ItemStack st = inv.getItem(i);
            if (st.isEmpty() || st.get(DataComponents.FOOD) == null) continue;
            String id = BuiltInRegistries.ITEM.getKey(st.getItem()).getPath();
            if (!AVOID.contains(id)) return i;
        }
        return -1;
    }

    @Override
    protected void onDisable(Minecraft mc) {
        if (eating) finish(mc);
    }
}

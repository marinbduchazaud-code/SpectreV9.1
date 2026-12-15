package dev.spectre.module;

import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ClickType;

/** Opens a chest and moves everything out (or in) with shift-clicks, one stack every few ticks. */
public class ChestStealerModule extends Module {
    private final Setting.Mode mode = mode("Mode", 0, "Vider le coffre", "Remplir le coffre");
    private final Setting.Num delay = num("Délai (ticks)", 2, 0, 20, 1);
    private final Setting.Bool close = bool("Fermer quand c'est fini", true);
    private int wait;

    public ChestStealerModule() {
        super("ChestStealer", "Moves items between you and an open chest");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.gameMode == null || mc.screen == null) return;
        if (!(p.containerMenu instanceof ChestMenu menu)) return;
        if (wait > 0) {
            wait--;
            return;
        }
        int chestSlots = menu.getRowCount() * 9;
        int from = mode.get() == 0 ? 0 : chestSlots;
        int to = mode.get() == 0 ? chestSlots : menu.slots.size();
        for (int i = from; i < to; i++) {
            if (menu.getSlot(i).getItem().isEmpty()) continue;
            mc.gameMode.handleInventoryMouseClick(menu.containerId, i, 0, ClickType.QUICK_MOVE, p);
            wait = (int) delay.get();
            return;
        }
        if (close.get()) p.closeContainer();
    }
}

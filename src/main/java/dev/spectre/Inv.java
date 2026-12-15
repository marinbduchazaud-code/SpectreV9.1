package dev.spectre;

import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;

import java.util.function.Predicate;

/**
 * Hotbar helpers that work on multiplayer servers.
 * <p>
 * Changing the selected slot only on the client is not enough online: vanilla tells the server about the new slot
 * at the start of the next tick, so an attack or a block use sent in the same tick still happens with the OLD item.
 * {@link #select} sends the slot packet immediately, so anything sent afterwards uses the new item.
 */
public final class Inv {
    private Inv() {}

    public static void select(Minecraft mc, int slot) {
        if (mc.player == null || slot < 0 || slot > 8) return;
        Inventory inv = mc.player.getInventory();
        if (inv.getSelectedSlot() == slot) return;
        inv.setSelectedSlot(slot);
        ClientPacketListener conn = mc.getConnection();
        if (conn != null) conn.send(new ServerboundSetCarriedItemPacket(slot));
    }

    /** First hotbar slot (0-8) whose stack matches, or -1. */
    public static int find(Minecraft mc, Predicate<ItemStack> test) {
        if (mc.player == null) return -1;
        Inventory inv = mc.player.getInventory();
        for (int i = 0; i < 9; i++) {
            ItemStack s = inv.getItem(i);
            if (!s.isEmpty() && test.test(s)) return i;
        }
        return -1;
    }

    public static ItemStack held(Minecraft mc) {
        if (mc.player == null) return ItemStack.EMPTY;
        Inventory inv = mc.player.getInventory();
        return inv.getItem(inv.getSelectedSlot());
    }
}

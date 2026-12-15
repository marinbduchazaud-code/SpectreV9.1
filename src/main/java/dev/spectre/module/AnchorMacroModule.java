package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Inv;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RespawnAnchorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Respawn anchor macro (hold right click):
 * 1. aiming at a block with an anchor in the hotbar -> places the anchor
 * 2. anchor not charged enough -> switches to glowstone and charges it
 * 3. anchor charged -> switches to your explosion slot and detonates it (Overworld / End only)
 */
public class AnchorMacroModule extends Module {
    private final Setting.Num charges = num("Charges", 1, 1, 4, 1);
    private final Setting.Num explodeSlot = num("Slot d'explosion", 1, 1, 9, 1);
    private final Setting.Num delay = num("Délai (ticks)", 1, 0, 10, 1);
    private final Setting.Bool hold = bool("Clic droit maintenu requis", true);
    private final Setting.Bool place = bool("Poser l'ancre automatiquement", true);

    private int cd;
    private BlockPos placed;

    public AnchorMacroModule() {
        super("Anchor Macro", "Places, charges and detonates a respawn anchor");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (hold.get() && !mc.options.keyUse.isDown()) {
            placed = null;
            return;
        }
        if (cd > 0) {
            cd--;
            return;
        }

        BlockHitResult hit = null;
        BlockPos target = null;
        if (mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK
                && mc.level.getBlockState(bh.getBlockPos()).is(Blocks.RESPAWN_ANCHOR)) {
            target = bh.getBlockPos();
            hit = bh;
        } else if (placed != null && mc.level.getBlockState(placed).is(Blocks.RESPAWN_ANCHOR)) {
            target = placed;
            hit = new BlockHitResult(Vec3.atCenterOf(placed), Direction.UP, placed, false);
        }

        if (target != null) {
            BlockState st = mc.level.getBlockState(target);
            int charge = st.getValue(RespawnAnchorBlock.CHARGE);
            if (charge < (int) charges.get()) {
                int slot = Inv.find(mc, s -> s.is(Items.GLOWSTONE));
                if (slot < 0) return;
                Inv.select(mc, slot);
            } else {
                Inv.select(mc, (int) explodeSlot.get() - 1);
                placed = null;
            }
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, hit);
            p.swing(InteractionHand.MAIN_HAND);
            cd = (int) delay.get();
            return;
        }

        if (place.get() && mc.hitResult instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
            int slot = Inv.find(mc, s -> s.is(Items.RESPAWN_ANCHOR));
            if (slot < 0) return;
            Inv.select(mc, slot);
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, bh);
            p.swing(InteractionHand.MAIN_HAND);
            placed = bh.getBlockPos().relative(bh.getDirection());
            cd = (int) delay.get();
        }
    }

    @Override
    protected void onDisable(Minecraft mc) {
        placed = null;
    }
}

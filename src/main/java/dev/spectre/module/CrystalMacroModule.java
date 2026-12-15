package dev.spectre.module;

import dev.spectre.Freecam;
import dev.spectre.Inv;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;

/**
 * Crystal macro: hold right click and aim.
 * - crosshair on obsidian/bedrock -> places an end crystal on top
 * - crosshair on an end crystal   -> hits it
 */
public class CrystalMacroModule extends Module {
    private final Setting.Mode mode = mode("Mode", 0, "Poser + casser", "Casser seulement", "Poser seulement");
    private final Setting.Num delay = num("Délai (ticks)", 1, 0, 10, 1);
    private final Setting.Bool hold = bool("Clic droit maintenu requis", true);
    private final Setting.Bool autoSwitch = bool("Prendre les cristaux", true);

    private int cd;

    public CrystalMacroModule() {
        super("Crystal Macro", "Places and breaks end crystals while you hold right click");
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null || mc.screen != null || Freecam.isEnabled()) return;
        if (hold.get() && !mc.options.keyUse.isDown()) return;
        if (cd > 0) {
            cd--;
            return;
        }

        boolean breakOn = mode.get() != 2;
        boolean placeOn = mode.get() != 1;
        HitResult hr = mc.hitResult;

        if (breakOn && hr instanceof EntityHitResult eh && eh.getEntity() instanceof EndCrystal) {
            mc.gameMode.attack(p, eh.getEntity());
            p.swing(InteractionHand.MAIN_HAND);
            cd = (int) delay.get();
            return;
        }

        if (placeOn && hr instanceof BlockHitResult bh && bh.getType() == HitResult.Type.BLOCK) {
            BlockPos pos = bh.getBlockPos();
            BlockState st = mc.level.getBlockState(pos);
            if (!st.is(Blocks.OBSIDIAN) && !st.is(Blocks.BEDROCK)) return;

            BlockPos above = pos.above();
            if (!mc.level.getBlockState(above).isAir()) return;
            AABB box = new AABB(above.getX(), above.getY(), above.getZ(), above.getX() + 1, above.getY() + 2, above.getZ() + 1);
            if (!mc.level.getEntities((Entity) null, box).isEmpty()) return;

            if (!Inv.held(mc).is(Items.END_CRYSTAL)) {
                if (!autoSwitch.get()) return;
                int slot = Inv.find(mc, s -> s.is(Items.END_CRYSTAL));
                if (slot < 0) return;
                Inv.select(mc, slot);
            }
            mc.gameMode.useItemOn(p, InteractionHand.MAIN_HAND, bh);
            p.swing(InteractionHand.MAIN_HAND);
            cd = (int) delay.get();
        }
    }
}

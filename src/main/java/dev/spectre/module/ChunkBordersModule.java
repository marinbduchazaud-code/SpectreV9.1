package dev.spectre.module;

import dev.spectre.BlockEsp;
import net.minecraft.client.Minecraft;

public class ChunkBordersModule extends Module {
    public ChunkBordersModule() {
        super("ChunkBorders", "Shows the borders of the chunk you are in");
    }

    @Override public boolean isEnabled() { return BlockEsp.isChunkBorders(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.setChunkBorders(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}

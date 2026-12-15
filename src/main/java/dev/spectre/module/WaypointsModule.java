package dev.spectre.module;

import dev.spectre.BlockEsp;
import net.minecraft.client.Minecraft;

public class WaypointsModule extends Module {
    public WaypointsModule() {
        super("Waypoints", "Tall markers on saved waypoints (/wp add <name>)");
    }

    @Override public boolean isEnabled() { return BlockEsp.isWaypoints(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.setWaypoints(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}

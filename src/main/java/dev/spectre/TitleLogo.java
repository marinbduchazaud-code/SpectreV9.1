package dev.spectre;

import dev.spectre.module.HudModule;
import dev.spectre.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.Set;

/**
 * Main-menu overlay: a light dark tint plus the in-game HUD elements that do not need a world
 * (watermark, clock, memory). They are drawn at the same positions you set in the HUD editor.
 * No module list on the menu.
 */
public final class TitleLogo {
    private static final Set<String> SAFE = Set.of("Watermark", "Clock", "MemoryUsage");

    private TitleLogo() {}

    public static void draw(GuiGraphics g) {
        Minecraft mc = Minecraft.getInstance();
        g.fill(0, 0, g.guiWidth(), g.guiHeight(), 0x40000000);
        for (HudModule m : ModuleManager.hudElements()) {
            if (!m.isEnabled() || !SAFE.contains(m.name)) continue;
            try {
                m.renderHud(g, mc);
            } catch (RuntimeException e) {
                // never break the main menu because of a HUD panel
            }
        }
    }
}

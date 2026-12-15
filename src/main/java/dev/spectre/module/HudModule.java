package dev.spectre.module;

import dev.spectre.Config;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/**
 * A HUD element: a panel with its own position and size, drawn every frame.
 * Positions are edited by dragging in the HUD editor and saved in the config.
 */
public abstract class HudModule extends Module {
    /** Saved position (left edge, or right edge when anchorRight), size, and last drawn left edge. */
    public int x, y, w, h, bx;
    public final boolean anchorRight;
    private final int defX, defY;
    private final boolean defaultOn;

    protected HudModule(String name, String description, int defX, int defY, boolean anchorRight) {
        this(name, description, defX, defY, anchorRight, true);
    }

    protected HudModule(String name, String description, int defX, int defY, boolean anchorRight, boolean defaultOn) {
        super(name, description);
        this.defaultOn = defaultOn;
        this.category = Category.HUD;
        this.defX = defX;
        this.defY = defY;
        this.anchorRight = anchorRight;
        this.enabled = defaultOn ? !Config.hudOff.contains(name) : Config.hudOn.contains(name);
        int[] p = Config.hudPos.get(name);
        this.x = p != null ? p[0] : defX;
        this.y = p != null ? p[1] : defY;
    }

    @Override
    public void setEnabled(Minecraft mc, boolean on) {
        enabled = on;
        if (defaultOn) {
            if (on) Config.hudOff.remove(name);
            else Config.hudOff.add(name);
        } else {
            if (on) Config.hudOn.add(name);
            else Config.hudOn.remove(name);
        }
        Config.save();
    }

    @Override
    public void reset() {
        // HUD elements stay as they are between worlds
    }

    public void resetPosition() {
        x = defX;
        y = defY;
        Config.hudPos.remove(name);
    }

    public void moveTo(int left, int top) {
        y = top;
        x = anchorRight ? left + w : left;
        bx = left;
    }

    public void savePosition() {
        Config.hudPos.put(name, new int[]{x, y});
        Config.save();
    }

    @Override
    public final void renderHud(GuiGraphics g, Minecraft mc) {
        int edge = anchorRight ? (x < 0 ? g.guiWidth() - 2 : x) : x;
        bx = anchorRight ? edge - w : edge;
        draw(g, mc, bx, y);
    }

    protected abstract void draw(GuiGraphics g, Minecraft mc, int left, int top);

    protected void panel(GuiGraphics g, int left, int top, int width, int height) {
        g.fill(left, top, left + width, top + height, 0xD00C0D10);
        g.fill(left, top, left + width, top + 1, 0xFF23252B);
        g.fill(left, top + height - 1, left + width, top + height, 0xFF23252B);
        g.fill(left, top, left + 1, top + height, 0xFF23252B);
        g.fill(left + width - 1, top, left + width, top + height, 0xFF23252B);
        g.fill(left + 1, top, left + width - 1, top + 1, HudLayout.rainbow(0)); // thin accent line
    }
}

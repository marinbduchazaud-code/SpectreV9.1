package dev.spectre;

import dev.spectre.module.HudModule;
import dev.spectre.module.ModuleManager;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.List;

/**
 * HUD editor: drag any panel with the left mouse button, positions are saved.
 * <p>
 * The editor draws the HUD panels itself (the in-game HUD layer is skipped while it is open), so the size and
 * position used for dragging always match what you see. Dragging is polled from the mouse state each frame.
 */
public class HudEditorScreen extends Screen {
    private static boolean open;
    private static final int SNAP = 5;

    private HudModule dragging;
    private int offX, offY;
    private boolean wasDown;

    public HudEditorScreen() {
        super(Component.literal("HUD Editor"));
    }

    public static boolean isOpen() {
        return open;
    }

    @Override
    protected void init() {
        open = true;
        // a click that opened this screen must not start a drag
        wasDown = KeyBinds.mouseDown(Minecraft.getInstance(), 0);
        this.addRenderableWidget(Button.builder(Component.literal("Terminé"), b -> this.onClose())
                .bounds(this.width / 2 - 102, this.height - 28, 100, 20).build());
        this.addRenderableWidget(Button.builder(Component.literal("Réinitialiser"), b -> {
            for (HudModule m : ModuleManager.hudElements()) m.resetPosition();
            Config.save();
        }).bounds(this.width / 2 + 2, this.height - 28, 100, 20).build());
    }

    @Override
    public void removed() {
        open = false;
        for (HudModule m : ModuleManager.hudElements()) m.savePosition();
        Config.save();
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        super.render(g, mouseX, mouseY, partial);

        Minecraft mc = Minecraft.getInstance();
        g.fill(0, 0, this.width, this.height, 0x50000000);

        // draw every enabled element ourselves; this also refreshes its size (w, h) and left edge (bx)
        List<HudModule> all = ModuleManager.hudElements().stream().filter(HudModule::isEnabled).toList();
        for (HudModule m : all) m.renderHud(g, mc);
        List<HudModule> els = all.stream().filter(m -> m.w > 0 && m.h > 0).toList();

        boolean down = KeyBinds.mouseDown(mc, 0);
        if (down && !wasDown && dragging == null) {
            for (int i = els.size() - 1; i >= 0; i--) {
                HudModule m = els.get(i);
                if (mouseX >= m.bx && mouseX <= m.bx + m.w && mouseY >= m.y && mouseY <= m.y + m.h) {
                    dragging = m;
                    offX = mouseX - m.bx;
                    offY = mouseY - m.y;
                    break;
                }
            }
        }

        boolean snapX = false, snapY = false;
        if (down && dragging != null) {
            int nl = Mth.clamp(mouseX - offX, 0, Math.max(0, this.width - dragging.w));
            int nt = Mth.clamp(mouseY - offY, 0, Math.max(0, this.height - dragging.h));
            // snap to the screen edges and center lines
            int cx = (this.width - dragging.w) / 2, cy = (this.height - dragging.h) / 2;
            if (Math.abs(nl) < SNAP) nl = 0;
            else if (Math.abs(nl - (this.width - dragging.w)) < SNAP) nl = this.width - dragging.w;
            else if (Math.abs(nl - cx) < SNAP) { nl = cx; snapX = true; }
            if (Math.abs(nt) < SNAP) nt = 0;
            else if (Math.abs(nt - (this.height - dragging.h)) < SNAP) nt = this.height - dragging.h;
            else if (Math.abs(nt - cy) < SNAP) { nt = cy; snapY = true; }
            dragging.moveTo(nl, nt);
        }
        if (!down && dragging != null) {
            dragging.savePosition();
            dragging = null;
        }
        wasDown = down;

        if (snapX) g.fill(this.width / 2, 0, this.width / 2 + 1, this.height, 0x80FFFFFF);
        if (snapY) g.fill(0, this.height / 2, this.width, this.height / 2 + 1, 0x80FFFFFF);

        for (HudModule m : els) {
            boolean hover = mouseX >= m.bx && mouseX <= m.bx + m.w && mouseY >= m.y && mouseY <= m.y + m.h;
            int color = (m == dragging) ? 0xFFFFFF55 : hover ? 0xFFFFFFFF : 0xFF55AAFF;
            int x1 = m.bx - 1, y1 = m.y - 1, x2 = m.bx + m.w + 1, y2 = m.y + m.h + 1;
            g.fill(x1, y1, x2, y1 + 1, color);
            g.fill(x1, y2 - 1, x2, y2, color);
            g.fill(x1, y1, x1 + 1, y2, color);
            g.fill(x2 - 1, y1, x2, y2, color);
            g.drawString(mc.font, m.name, x1, y1 - 10, color, true);
        }

        String hint = "Glisse les panneaux avec le clic gauche - ÉCHAP pour enregistrer et fermer";
        g.drawString(mc.font, hint, this.width / 2 - mc.font.width(hint) / 2, 8, 0xFFFFFFFF, true);
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}

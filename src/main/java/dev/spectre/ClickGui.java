package dev.spectre;

import dev.spectre.module.Category;
import dev.spectre.module.HudModule;
import dev.spectre.module.Module;
import dev.spectre.module.ModuleManager;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.IntConsumer;

/**
 * SPECTRE ClickGUI: category sidebar, searchable module cards, settings panel on the right.
 * Mouse input is polled each frame (left/right edge detection) so it does not depend on Screen event signatures.
 */
public class ClickGui extends Screen {
    private static final int SIDE = 100;
    private static final int RIGHT = 156;
    private static final int TOP = 26;
    private static final int FOOT = 14;
    private static final int CARD_H = 42;
    private static final int GAP = 6;

    private static final int C_BORDER = 0xFF262830;
    private static final int C_PANEL = 0xF2101114;
    private static final int C_SIDE = 0xF20B0C0F;
    private static final int C_CARD = 0xFF16181C;
    private static final int C_CARD_HOVER = 0xFF1D2025;
    private static final int C_FIELD = 0xFF1A1C21;
    private static final int C_TEXT = 0xFFF2F2F2;
    private static final int C_DIM = 0xFF868995;
    private static final int C_ACCENT = 0xFFE8E8E8;
    private static final int[] PALETTE = {
            0xFFFFFF, 0xC8C8C8, 0x808080, 0x303030, 0xFF4040, 0xFF9020, 0xFFD700, 0xFFFF40,
            0x55FF55, 0x33FFFF, 0x3050FF, 0x8A2BE2, 0xAA00FF, 0xFF55FF, 0xFF2D95, 0xC07040};
    private static final String[] SORTS = {"Par défaut", "A - Z", "Activés"};

    private static final Map<Category, String[]> ICONS = new HashMap<>();
    static {
        ICONS.put(Category.COMBAT, new String[]{".#####.", "#..#..#", "#..#..#", "###.###", "#..#..#", "#..#..#", ".#####."});
        ICONS.put(Category.MOVEMENT, new String[]{"...#...", "...##..", "#######", "...##..", "...#..."});
        ICONS.put(Category.RENDER, new String[]{".#####.", "#.###.#", "#.###.#", ".#####."});
        ICONS.put(Category.PLAYER, new String[]{"..###..", ".#####.", "..###..", ".......", ".#####.", "#######", "#.....#"});
        ICONS.put(Category.HUD, new String[]{"#######", "#.....#", "#.###.#", "#.....#", "#######"});
        ICONS.put(Category.MISC, new String[]{".#####.", "#.....#", "#######", "#.....#", ".#####."});
        ICONS.put(Category.EXPLOIT, new String[]{"..###..", "..#....", ".###...", "...#...", "..#...."});
        ICONS.put(Category.CONFIGS, new String[]{"###....", "#######", "#.....#", "#.....#", "#######"});
    }

    private static Category cat = Category.COMBAT;
    private static boolean settingsPage;
    private static Module selected;
    private static int sortMode;

    private final Map<Module, Float> anim = new HashMap<>();
    private EditBox search;
    private EditBox blockInput;
    private int scroll, panelScroll;
    private float openT;
    private boolean wasL, wasR;
    private Setting.Num dragging;
    private int dragX, dragW;
    private IntConsumer hueSetter;
    private int hueX, hueW;
    private Runnable hueDone;
    private Object openColor;                  // Setting.Color or a block id String
    private Setting.Mode openDrop;
    private int dropX, dropY, dropW;
    private boolean listening;
    private long blockErrorUntil;
    private int px, py, pw, ph;

    public ClickGui() {
        super(Component.literal("Spectre"));
    }

    @Override
    protected void init() {
        pw = Math.min(this.width - 16, 600);
        ph = Math.min(this.height - 16, 312);
        px = (this.width - pw) / 2;
        py = (this.height - ph) / 2;

        search = new EditBox(this.font, px + SIDE + 30, py + 9, 150, 12, Component.literal("Search"));
        search.setHint(Component.literal("Rechercher un module..."));
        search.setBordered(false);
        this.addRenderableWidget(search);

        blockInput = new EditBox(this.font, 0, -100, 100, 12, Component.literal("Block"));
        blockInput.setHint(Component.literal("ex: gold_ore"));
        blockInput.setMaxLength(64);
        this.addRenderableWidget(blockInput);

        Minecraft mc = Minecraft.getInstance();
        wasL = KeyBinds.mouseDown(mc, 0);
        wasR = KeyBinds.mouseDown(mc, 1);
        openT = 0f;
        listening = false;
    }

    @Override
    public void removed() {
        Config.save();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public boolean shouldCloseOnEsc() {
        return !listening;
    }

    // Mouse wheel (no @Override on purpose: a signature change just disables scrolling)
    public boolean mouseScrolled(double x, double y, double scrollX, double scrollY) {
        int d = -(int) Math.signum(scrollY);
        if (x >= px + pw - RIGHT) panelScroll = Math.max(0, panelScroll + d * 14);
        else scroll += d;
        return true;
    }

    // ------------------------------------------------------------------ small drawing helpers

    private static boolean in(int mx, int my, int x, int y, int w, int h) {
        return mx >= x && mx < x + w && my >= y && my < y + h;
    }

    private static int mix(int a, int b, float t) {
        int r = (int) Mth.lerp(t, (a >> 16) & 255, (b >> 16) & 255);
        int g = (int) Mth.lerp(t, (a >> 8) & 255, (b >> 8) & 255);
        int bl = (int) Mth.lerp(t, a & 255, b & 255);
        return 0xFF000000 | (r << 16) | (g << 8) | bl;
    }

    private static String fit(Font f, String s, int max) {
        if (f.width(s) <= max) return s;
        while (s.length() > 1 && f.width(s + "..") > max) s = s.substring(0, s.length() - 1);
        return s + "..";
    }

    /** Rounded rectangle (corners cut by one pixel). */
    private static void rr(GuiGraphics g, int x, int y, int w, int h, int c) {
        g.fill(x + 1, y, x + w - 1, y + h, c);
        g.fill(x, y + 1, x + w, y + h - 1, c);
    }

    private static void box(GuiGraphics g, int x, int y, int w, int h, int border, int fill) {
        rr(g, x, y, w, h, border);
        rr(g, x + 1, y + 1, w - 2, h - 2, fill);
    }

    private static void pill(GuiGraphics g, int x, int y, float a) {
        rr(g, x, y, 22, 11, mix(0xFF33363E, 0xFFE8E8E8, a));
        int kx = x + 2 + (int) (a * 11);
        rr(g, kx, y + 2, 7, 7, mix(0xFF8C8F98, 0xFF101216, a));
    }

    private static void icon(GuiGraphics g, String[] rows, int x, int y, int color) {
        for (int r = 0; r < rows.length; r++) {
            for (int c = 0; c < rows[r].length(); c++) {
                if (rows[r].charAt(c) == '#') g.fill(x + c, y + r, x + c + 1, y + r + 1, color);
            }
        }
    }

    private static void gear(GuiGraphics g, int x, int y, int color) {
        g.fill(x + 3, y, x + 6, y + 9, color);
        g.fill(x, y + 3, x + 9, y + 6, color);
        g.fill(x + 1, y + 1, x + 8, y + 8, color);
        g.fill(x + 3, y + 3, x + 6, y + 6, 0xFF16181C);
    }

    private static int hsv(float h) {
        return Mth.hsvToRgb(Mth.clamp(h, 0f, 0.999f), 0.85f, 1f) & 0xFFFFFF;
    }

    // ------------------------------------------------------------------ data

    private List<Module> visible() {
        if (settingsPage) return List.of(ModuleManager.CLIENT);
        if (cat == Category.CONFIGS) return List.of();
        String q = search.getValue().trim().toLowerCase();
        List<Module> out = new ArrayList<>();
        for (Module m : ModuleManager.all()) {
            if (q.isEmpty() ? m.category == cat : m.name.toLowerCase().contains(q)) out.add(m);
        }
        if (sortMode == 1) out.sort(Comparator.comparing(m -> m.name.toLowerCase()));
        else if (sortMode == 2) out.sort(Comparator.comparing((Module m) -> !m.isEnabled()));
        return out;
    }

    private static String shortId(String id) {
        return id.startsWith("minecraft:") ? id.substring(10) : id;
    }

    private int settingHeight(Setting s) {
        if (s instanceof Setting.Bool) return 19;
        if (s instanceof Setting.Num) return 28;
        if (s instanceof Setting.Mode) return 33;
        if (s instanceof Setting.Button) return 21;
        if (s instanceof Setting.Info) return 14;
        if (s instanceof Setting.Color c) return 21 + (openColor == c ? 44 : 0);
        if (s instanceof Setting.Blocks b) {
            int h = 18 + b.ids.size() * 15 + 22;
            if (openColor instanceof String id && b.ids.contains(id)) h += 44;
            h += suggestions().size() * 12;
            return h + 4;
        }
        return 0;
    }

    private List<Identifier> suggestions() {
        List<Identifier> out = new ArrayList<>();
        String t = blockInput == null ? "" : blockInput.getValue().trim().toLowerCase();
        if (t.length() < 2) return out;
        String needle = t.contains(":") ? t.substring(t.indexOf(':') + 1) : t;
        for (Identifier id : BuiltInRegistries.BLOCK.keySet()) {
            if (id.getPath().contains(needle)) {
                out.add(id);
                if (out.size() >= 4) break;
            }
        }
        return out;
    }

    // ------------------------------------------------------------------ main render

    @Override
    public void render(GuiGraphics g, int mx, int my, float partial) {
        Minecraft mc = Minecraft.getInstance();
        Font font = this.font;

        openT = Math.min(1f, openT + 0.12f);
        float e = 1f - (1f - openT) * (1f - openT);
        int y0 = py + (int) ((1f - e) * 14f);

        boolean dl = KeyBinds.mouseDown(mc, 0);
        boolean dr = KeyBinds.mouseDown(mc, 1);
        boolean cl = dl && !wasL;
        boolean cr = dr && !wasR;
        wasL = dl;
        wasR = dr;

        // an open dropdown takes the click first
        if (openDrop != null && (cl || cr)) {
            Setting.Mode md = openDrop;
            for (int i = 0; i < md.options.length; i++) {
                if (in(mx, my, dropX, dropY + i * 14, dropW, 14)) md.set(i);
            }
            openDrop = null;
            Config.save();
            cl = false;
            cr = false;
        }

        // ---- window
        box(g, px - 1, y0 - 1, pw + 2, ph + 2, C_BORDER, C_PANEL);

        // ---- sidebar
        rr(g, px, y0, SIDE, ph, C_SIDE);
        g.fill(px + SIDE - 1, y0 + 4, px + SIDE, y0 + ph - 4, C_BORDER);
        Logo.draw(g, px + 12, y0 + 10, 2, 0xFFE8E8E8, 0xFF2A2C33, 0xFF101216);
        g.drawString(font, Component.literal("SPECTRE").withStyle(ChatFormatting.BOLD), px + 46, y0 + 14, C_TEXT, false);
        g.drawString(font, "V" + SpectreClient.VERSION, px + 46, y0 + 26, C_DIM, false);

        Category[] cats = Category.values();
        int step = Math.min(22, Math.max(15, (ph - 50 - 46) / cats.length));
        int cy = y0 + 48;
        for (Category c : cats) {
            boolean sel = c == cat && !settingsPage && search.getValue().isBlank();
            boolean hover = in(mx, my, px + 5, cy, SIDE - 11, step - 2);
            if (sel) {
                rr(g, px + 5, cy, SIDE - 11, step - 2, 0xFF1B1D22);
                g.fill(px + 5, cy + 3, px + 7, cy + step - 5, C_ACCENT);
            } else if (hover) {
                rr(g, px + 5, cy, SIDE - 11, step - 2, 0xFF131519);
            }
            String[] ic = ICONS.get(c);
            if (ic != null) icon(g, ic, px + 13, cy + (step - 2 - ic.length) / 2, sel ? C_TEXT : C_DIM);
            g.drawString(font, c.label, px + 26, cy + (step - 10) / 2 + 1, sel ? C_TEXT : C_DIM, false);
            if (cl && hover) {
                cat = c;
                settingsPage = false;
                scroll = 0;
                search.setValue("");
                selected = null;
            }
            cy += step;
        }

        int by = y0 + ph - FOOT - 38;
        boolean hSet = in(mx, my, px + 5, by, SIDE - 11, 16);
        if (settingsPage) rr(g, px + 5, by, SIDE - 11, 16, 0xFF1B1D22);
        else if (hSet) rr(g, px + 5, by, SIDE - 11, 16, 0xFF131519);
        gear(g, px + 12, by + 4, settingsPage ? C_TEXT : C_DIM);
        g.drawString(font, "Paramètres", px + 26, by + 4, settingsPage ? C_TEXT : C_DIM, false);
        if (cl && hSet) {
            settingsPage = true;
            selected = ModuleManager.CLIENT;
            scroll = 0;
            panelScroll = 0;
        }
        boolean hQuit = in(mx, my, px + 5, by + 18, SIDE - 11, 16);
        if (hQuit) rr(g, px + 5, by + 18, SIDE - 11, 16, 0xFF131519);
        g.drawString(font, "x", px + 14, by + 22, 0xFFD06060, false);
        g.drawString(font, "Quitter", px + 26, by + 22, C_DIM, false);
        if (cl && hQuit) {
            this.onClose();
            return;
        }

        // ---- top bar
        int cx = px + SIDE + 8;
        int rx = px + pw - RIGHT;
        int cw = rx - cx - 8;
        rr(g, cx, y0 + 6, 176, 15, C_FIELD);
        box(g, cx + 5, y0 + 10, 5, 5, C_DIM, C_FIELD);
        g.fill(cx + 9, y0 + 14, cx + 11, y0 + 16, C_DIM);
        search.setX(cx + 18);
        search.setY(y0 + 9);

        List<Module> list = visible();
        int total = ModuleManager.all().size();
        String cnt = "Modules : " + total;
        g.drawString(font, cnt, rx - 8 - font.width(cnt) - 14, y0 + 10, C_DIM, false);
        boolean hClose = in(mx, my, rx - 20, y0 + 6, 14, 14);
        g.drawString(font, "x", rx - 16, y0 + 10, hClose ? C_TEXT : C_DIM, false);
        if (cl && hClose) {
            this.onClose();
            return;
        }

        // ---- content header
        String q = search.getValue().trim();
        String title = settingsPage ? "Paramètres" : q.isEmpty() ? cat.label : "Recherche";
        String sub = settingsPage ? "Réglages généraux du client." : q.isEmpty() ? cat.subtitle : "Tous les modules";
        String[] hic = settingsPage ? ICONS.get(Category.HUD) : ICONS.get(cat);
        if (hic != null) icon(g, hic, cx + 2, y0 + 36, C_TEXT);
        g.drawString(font, Component.literal(title).withStyle(ChatFormatting.BOLD), cx + 16, y0 + 33, C_TEXT, false);
        g.drawString(font, sub, cx + 16, y0 + 44, C_DIM, false);

        int hx = cx + cw;
        if (!settingsPage && cat != Category.CONFIGS) {
            String sl = SORTS[sortMode] + " v";
            int sw = font.width(sl) + 14;
            boolean hs = in(mx, my, hx - sw, y0 + 32, sw, 16);
            box(g, hx - sw, y0 + 32, sw, 16, C_BORDER, hs ? 0xFF22252B : C_FIELD);
            g.drawString(font, sl, hx - sw + 7, y0 + 36, C_TEXT, false);
            if (cl && hs) sortMode = (sortMode + 1) % SORTS.length;
            hx -= sw + 6;
        }
        if (cat == Category.HUD && !settingsPage) {
            String hl = "Éditeur HUD";
            int hw2 = font.width(hl) + 14;
            boolean hh = in(mx, my, hx - hw2, y0 + 32, hw2, 16);
            box(g, hx - hw2, y0 + 32, hw2, 16, C_BORDER, hh ? 0xFF22252B : C_FIELD);
            g.drawString(font, hl, hx - hw2 + 7, y0 + 36, C_TEXT, false);
            if (cl && hh) {
                mc.setScreen(new HudEditorScreen());
                return;
            }
        }

        // ---- content area
        int areaTop = y0 + 58;
        int areaBottom = y0 + ph - FOOT - 2;
        if (cat == Category.CONFIGS && !settingsPage) {
            renderProfiles(g, mc, font, mx, my, cx, cw, areaTop, cl);
        } else {
            renderCards(g, mc, font, mx, my, list, cx, cw, areaTop, areaBottom, cl, cr);
        }

        // ---- right panel
        rr(g, rx, y0, px + pw - rx, ph, 0xF20C0D10);
        g.fill(rx, y0 + 4, rx + 1, y0 + ph - 4, C_BORDER);
        if (selected != null && (settingsPage || cat != Category.CONFIGS)) {
            renderSettings(g, mc, font, mx, my, y0, rx, cl, cr, dl);
        } else {
            blockInput.setY(-100);
            g.drawString(font, "Aucun module sélectionné", rx + 10, y0 + 12, C_DIM, false);
        }

        // ---- footer
        g.fill(px + 6, y0 + ph - FOOT, px + pw - 6, y0 + ph - FOOT + 1, C_BORDER);
        g.drawString(font, "SPECTRE CLIENT | V" + SpectreClient.VERSION, px + 10, y0 + ph - FOOT + 4, C_DIM, false);
        String made = "Made with \u2665 for Minecraft";
        g.drawString(font, made, px + pw - 10 - font.width(made), y0 + ph - FOOT + 4, C_DIM, false);

        // ---- dropdown overlay
        if (openDrop != null) {
            Setting.Mode md = openDrop;
            box(g, dropX, dropY, dropW, md.options.length * 14, 0xFF3A3D45, 0xFF15171B);
            for (int i = 0; i < md.options.length; i++) {
                boolean hv = in(mx, my, dropX, dropY + i * 14, dropW, 14);
                if (hv) g.fill(dropX + 1, dropY + i * 14, dropX + dropW - 1, dropY + i * 14 + 14, 0xFF2A2D35);
                g.drawString(font, md.options[i], dropX + 6, dropY + i * 14 + 3, i == md.get() ? C_TEXT : C_DIM, false);
            }
        }

        super.render(g, mx, my, partial);
    }

    // ------------------------------------------------------------------ cards

    private void renderCards(GuiGraphics g, Minecraft mc, Font font, int mx, int my, List<Module> list,
                             int cx, int cw, int areaTop, int areaBottom, boolean cl, boolean cr) {
        if (selected == null || (!list.contains(selected) && !settingsPage)) {
            if (!list.isEmpty()) selected = list.get(0);
            else if (!settingsPage) selected = null;
        }
        int cardW = (cw - GAP) / 2;
        int visRows = Math.max(1, (areaBottom - areaTop + GAP) / (CARD_H + GAP));
        int totalRows = (list.size() + 1) / 2;
        int maxScroll = Math.max(0, totalRows - visRows);
        scroll = Mth.clamp(scroll, 0, maxScroll);

        int from = scroll * 2;
        int to = Math.min(list.size(), (scroll + visRows) * 2);
        for (int i = from; i < to; i++) {
            Module m = list.get(i);
            int idx = i - from;
            int x = cx + (idx % 2) * (cardW + GAP);
            int y = areaTop + (idx / 2) * (CARD_H + GAP);
            boolean hover = in(mx, my, x, y, cardW, CARD_H);
            boolean overPill = in(mx, my, x + cardW - 30, y + 5, 26, 15);
            boolean overGear = in(mx, my, x + cardW - 20, y + CARD_H - 18, 16, 14);
            boolean isHud = m instanceof HudModule;

            float target = m.isEnabled() ? 1f : 0f;
            float a = anim.getOrDefault(m, target);
            a += (target - a) * 0.3f;
            anim.put(m, a);

            box(g, x - 1, y - 1, cardW + 2, CARD_H + 2, m == selected ? C_ACCENT : C_BORDER, hover ? C_CARD_HOVER : C_CARD);

            // icon tile
            box(g, x + 6, y + 8, 22, 22, 0xFF2A2C33, 0xFF101114);
            String letter = m.name.substring(0, 1).toUpperCase();
            g.drawString(font, letter, x + 17 - font.width(letter) / 2, y + 15, mix(C_DIM, C_TEXT, a), false);

            g.drawString(font, fit(font, m.name, cardW - 70), x + 35, y + 7, C_TEXT, false);
            g.drawString(font, fit(font, m.desc(), cardW - 42), x + 35, y + 18, C_DIM, false);
            pill(g, x + cardW - 30, y + 7, a);

            int key = m.key();
            if (key >= 0) {
                String kn = KeyBinds.name(key);
                int kw = font.width(kn) + 8;
                box(g, x + 35, y + 29, kw, 11, 0xFF33363E, 0xFF1A1C21);
                g.drawString(font, kn, x + 39, y + 31, C_TEXT, false);
            }
            gear(g, x + cardW - 17, y + CARD_H - 16, overGear || m == selected ? C_TEXT : C_DIM);

            if (hover && cl) {
                if (overPill) {
                    m.toggle(mc);
                } else {
                    selected = m;
                    panelScroll = 0;
                    openColor = null;
                }
            }
            if (hover && cr && !isHud) m.toggle(mc);
            else if (hover && cr) m.toggle(mc);
        }
        if (list.isEmpty()) {
            String msg = cat == Category.EXPLOIT && search.getValue().isBlank()
                    ? "Aucun module dans cette catégorie." : "Aucun module trouvé.";
            g.drawString(font, msg, cx, areaTop + 4, C_DIM, false);
        }
        if (maxScroll > 0) {
            String sc = (scroll + 1) + " / " + (maxScroll + 1);
            g.drawString(font, sc, cx + cw - font.width(sc), areaBottom - 8, C_DIM, false);
        }
    }

    // ------------------------------------------------------------------ profiles page

    private void renderProfiles(GuiGraphics g, Minecraft mc, Font font, int mx, int my, int cx, int cw, int top, boolean cl) {
        boolean hs = in(mx, my, cx, top, cw, 18);
        box(g, cx, top, cw, 18, C_BORDER, hs ? 0xFF22252B : C_CARD);
        String t = "+ Sauvegarder la configuration actuelle";
        g.drawString(font, t, cx + (cw - font.width(t)) / 2, top + 5, C_TEXT, false);
        List<String> profiles = Config.profiles();
        if (cl && hs) {
            int n = 1;
            while (profiles.contains("profil-" + n)) n++;
            Config.saveProfile("profil-" + n);
            profiles = Config.profiles();
        }
        int y = top + 24;
        for (String name : profiles) {
            if (y > py + ph - FOOT - 22) break;
            boolean hl = in(mx, my, cx, y, cw - 50, 20);
            boolean hd = in(mx, my, cx + cw - 46, y, 46, 20);
            box(g, cx, y, cw - 50, 20, C_BORDER, hl ? C_CARD_HOVER : C_CARD);
            g.drawString(font, name, cx + 8, y + 6, C_TEXT, false);
            g.drawString(font, "Charger", cx + cw - 50 - 8 - font.width("Charger"), y + 6, C_DIM, false);
            box(g, cx + cw - 46, y, 46, 20, C_BORDER, hd ? 0xFF3A2020 : C_CARD);
            g.drawString(font, "Suppr.", cx + cw - 41, y + 6, 0xFFD06060, false);
            if (cl && hl) {
                if (Config.loadProfile(name)) SpectreClient.say(mc, "Profil chargé : " + name);
            }
            if (cl && hd) {
                Config.deleteProfile(name);
                return;
            }
            y += 24;
        }
        if (profiles.isEmpty()) g.drawString(font, "Aucun profil sauvegardé.", cx, top + 28, C_DIM, false);
    }

    // ------------------------------------------------------------------ settings panel

    private void renderSettings(GuiGraphics g, Minecraft mc, Font font, int mx, int my, int y0, int rx,
                                boolean cl, boolean cr, boolean dl) {
        Module m = selected;
        int w = RIGHT - 18;
        int x = rx + 9;

        // header
        box(g, x, y0 + 10, 22, 22, 0xFF2A2C33, 0xFF101114);
        String letter = m.name.substring(0, 1).toUpperCase();
        g.drawString(font, letter, x + 11 - font.width(letter) / 2, y0 + 17, C_TEXT, false);
        g.drawString(font, fit(font, m.name, w - 56), x + 29, y0 + 12, C_TEXT, false);
        g.drawString(font, fit(font, m.desc(), w - 29), x + 29, y0 + 23, C_DIM, false);
        if (m != ModuleManager.CLIENT) {
            float a = m.isEnabled() ? 1f : 0f;
            pill(g, x + w - 22, y0 + 10, a);
            if (cl && in(mx, my, x + w - 24, y0 + 8, 26, 15)) m.toggle(mc);
        }

        g.drawString(font, "Paramètres", x, y0 + 42, C_TEXT, false);
        g.fill(x + font.width("Paramètres") + 6, y0 + 46, x + w, y0 + 47, C_BORDER);

        int footerY = y0 + ph - FOOT;
        int resetY = footerY - 24;
        int keyY = resetY - 24;
        int listTop = y0 + 54;
        int listH = keyY - 6 - listTop;

        // content height + scrolling
        int content = 0;
        for (Setting s : m.settings) if (s.shown()) content += settingHeight(s);
        panelScroll = Mth.clamp(panelScroll, 0, Math.max(0, content - listH));

        boolean blocksVisible = false;
        g.enableScissor(x - 3, listTop, x + w + 3, listTop + listH);
        int sy = listTop - panelScroll;
        for (Setting s : m.settings) {
            if (!s.shown()) continue;
            int sh = settingHeight(s);
            boolean onScreen = sy + sh > listTop && sy < listTop + listH;
            boolean click = cl && onScreen && in(mx, my, x - 3, listTop, w + 6, listH);
            boolean rclick = cr && onScreen && in(mx, my, x - 3, listTop, w + 6, listH);
            if (onScreen) {
                if (s instanceof Setting.Blocks b) blocksVisible |= drawBlocks(g, font, b, mx, my, x, sy, w, click);
                else drawSetting(g, font, s, mx, my, x, sy, w, click, rclick, dl);
            }
            sy += sh;
        }
        g.disableScissor();
        if (!blocksVisible) blockInput.setY(-100);
        if (m.settings.stream().noneMatch(Setting::shown)) g.drawString(font, "Aucun paramètre", x, listTop + 2, C_DIM, false);

        // finish drags
        if (dragging != null && !dl) {
            dragging = null;
            Config.save();
        }
        if (hueSetter != null) {
            if (dl) hueSetter.accept(hsv((mx - hueX) / (float) hueW));
            else {
                hueSetter = null;
                if (hueDone != null) hueDone.run();
            }
        }

        // keybind row
        g.drawString(font, "Keybind", x, keyY + 5, C_TEXT, false);
        String kn = listening ? "..." : KeyBinds.name(m.key());
        int kw = Math.max(54, font.width(kn) + 14);
        boolean hk = in(mx, my, x + w - kw, keyY, kw, 17);
        box(g, x + w - kw, keyY, kw, 17, listening ? C_ACCENT : 0xFF33363E, hk ? 0xFF22252B : C_FIELD);
        g.drawString(font, kn, x + w - kw + (kw - font.width(kn)) / 2, keyY + 5, C_TEXT, false);
        if (hk && cl) listening = true;
        if (hk && cr) {
            m.setKey(-1);
            listening = false;
        }
        if (listening) {
            int k = KeyBinds.pressedKey();
            if (k >= 0) {
                listening = false;
                if (k == 256) { /* escape: cancel */ }
                else if (k == 259 || k == 261) m.setKey(-1);
                else m.setKey(k);
            }
        }

        // reset button
        boolean hr = in(mx, my, x, resetY, w, 18);
        box(g, x, resetY, w, 18, 0xFF33363E, hr ? 0xFF22252B : C_FIELD);
        String rl = "Réinitialiser";
        g.drawString(font, rl, x + (w - font.width(rl)) / 2, resetY + 5, C_TEXT, false);
        if (hr && cl) m.resetSettings();
    }

    /** Draws one non-block setting at y and handles its clicks. */
    private void drawSetting(GuiGraphics g, Font font, Setting s, int mx, int my, int x, int y, int w,
                             boolean cl, boolean cr, boolean dl) {
        if (s instanceof Setting.Bool b) {
            g.drawString(font, fit(font, b.label(), w - 30), x, y + 3, C_TEXT, false);
            pill(g, x + w - 22, y + 1, b.get() ? 1f : 0f);
            if (cl && in(mx, my, x, y, w, 15)) {
                b.toggle();
                Config.save();
            }
        } else if (s instanceof Setting.Num n) {
            g.drawString(font, fit(font, n.label(), w - 40), x, y, C_TEXT, false);
            String v = n.text();
            g.drawString(font, v, x + w - font.width(v), y, C_TEXT, false);
            int ty = y + 15;
            if (cl && in(mx, my, x - 3, ty - 5, w + 6, 13)) {
                dragging = n;
                dragX = x;
                dragW = w;
            }
            if (dragging == n && dl) {
                double t = Mth.clamp((mx - dragX) / (double) dragW, 0.0, 1.0);
                n.set(n.min + t * (n.max - n.min));
            }
            float frac = (float) Mth.clamp((n.get() - n.min) / (n.max - n.min), 0.0, 1.0);
            rr(g, x, ty, w, 4, 0xFF2A2C33);
            rr(g, x, ty, Math.max(2, (int) (w * frac)), 4, C_ACCENT);
            int kx = x + (int) (w * frac) - 3;
            rr(g, kx, ty - 2, 6, 8, 0xFFFFFFFF);
        } else if (s instanceof Setting.Mode md) {
            g.drawString(font, fit(font, md.label(), w), x, y, C_TEXT, false);
            boolean hv = in(mx, my, x, y + 11, w, 16);
            box(g, x, y + 11, w, 16, 0xFF33363E, hv ? 0xFF22252B : C_FIELD);
            g.drawString(font, fit(font, md.current(), w - 20), x + 6, y + 16, C_TEXT, false);
            g.drawString(font, "v", x + w - 11, y + 16, C_DIM, false);
            if (hv && cl) {
                openDrop = md;
                dropX = x;
                dropY = y + 28;
                dropW = w;
            }
            if (hv && cr) md.cycle(-1);
        } else if (s instanceof Setting.Button bt) {
            boolean hv = in(mx, my, x, y, w, 17);
            box(g, x, y, w, 17, 0xFF33363E, hv ? 0xFF22252B : C_FIELD);
            String l = fit(font, bt.label(), w - 8);
            g.drawString(font, l, x + (w - font.width(l)) / 2, y + 5, C_TEXT, false);
            if (hv && cl) bt.run();
        } else if (s instanceof Setting.Info inf) {
            g.drawString(font, fit(font, inf.label() + " : " + inf.text(), w), x, y + 2, C_DIM, false);
        } else if (s instanceof Setting.Color c) {
            g.drawString(font, fit(font, c.label(), w - 34), x, y + 3, C_TEXT, false);
            boolean hv = in(mx, my, x + w - 28, y, 28, 14);
            box(g, x + w - 28, y, 28, 14, openColor == c ? C_ACCENT : 0xFF33363E, 0xFF000000 | c.rgb());
            if (hv && cl) openColor = openColor == c ? null : c;
            if (openColor == c) {
                palette(g, mx, my, x, y + 19, w, cl, c.rgb(), v -> {
                    c.set(v);
                    Config.save();
                }, Config::save);
            }
        }
    }

    /** 16 preset colors in two rows plus a hue strip. Height 44. */
    private void palette(GuiGraphics g, int mx, int my, int x, int y, int w, boolean cl, int current,
                         IntConsumer set, Runnable done) {
        int cell = w / 8;
        for (int i = 0; i < PALETTE.length; i++) {
            int cxp = x + (i % 8) * cell, cyp = y + (i / 8) * 13;
            boolean sel = (current & 0xFFFFFF) == PALETTE[i];
            box(g, cxp, cyp, cell - 2, 11, sel ? C_ACCENT : 0xFF2A2C33, 0xFF000000 | PALETTE[i]);
            if (cl && in(mx, my, cxp, cyp, cell - 2, 11)) set.accept(PALETTE[i]);
        }
        int hy = y + 28;
        for (int i = 0; i < w; i++) g.fill(x + i, hy, x + i + 1, hy + 8, 0xFF000000 | hsv(i / (float) w));
        if (cl && in(mx, my, x, hy - 2, w, 12)) {
            hueSetter = set;
            hueX = x;
            hueW = w;
            hueDone = done;
        }
    }

    /** Block list editor. Returns true when the text field is placed on screen. */
    private boolean drawBlocks(GuiGraphics g, Font font, Setting.Blocks b, int mx, int my, int x, int y, int w, boolean cl) {
        g.drawString(font, b.label(), x, y + 2, C_TEXT, false);
        String c = Integer.toString(b.ids.size());
        g.drawString(font, c, x + w - font.width(c), y + 2, C_DIM, false);
        int ry = y + 16;
        String remove = null;
        for (String id : new ArrayList<>(b.ids)) {
            int rgb = 0xFFFFFF;
            if (b.colors != null) {
                Integer custom = b.colors.get(id);
                Identifier ident = Identifier.tryParse(id);
                rgb = custom != null ? custom : ident != null ? BlockEsp.defaultColor(ident) : 0xFFFFFF;
            }
            if (b.colors != null) {
                boolean hs = in(mx, my, x, ry, 12, 12);
                box(g, x, ry, 12, 12, openColor instanceof String s && s.equals(id) ? C_ACCENT : 0xFF33363E, 0xFF000000 | rgb);
                if (cl && hs) openColor = openColor instanceof String s && s.equals(id) ? null : id;
            }
            g.drawString(font, fit(font, shortId(id), w - 36), x + (b.colors != null ? 17 : 2), ry + 2, C_TEXT, false);
            boolean hx = in(mx, my, x + w - 12, ry, 12, 12);
            g.drawString(font, "x", x + w - 9, ry + 2, hx ? 0xFFFF6060 : C_DIM, false);
            if (cl && hx) remove = id;
            ry += 15;

            if (b.colors != null && openColor instanceof String s && s.equals(id)) {
                final String bid = id;
                palette(g, mx, my, x, ry + 2, w, cl, rgb, v -> {
                    b.colors.put(bid, v);
                    b.changed();
                }, b::changed);
                ry += 44;
            }
        }
        if (remove != null) {
            b.ids.remove(remove);
            if (b.colors != null) b.colors.remove(remove);
            if (openColor instanceof String s && s.equals(remove)) openColor = null;
            b.changed();
        }

        // add row
        blockInput.setX(x);
        blockInput.setY(ry + 3);
        blockInput.setWidth(w - 18);
        boolean hp = in(mx, my, x + w - 14, ry + 2, 14, 14);
        box(g, x + w - 14, ry + 2, 14, 14, 0xFF33363E, hp ? 0xFF22252B : C_FIELD);
        g.drawString(font, "+", x + w - 10, ry + 5, C_TEXT, false);
        boolean add = cl && hp;
        ry += 20;

        for (Identifier id : suggestions()) {
            boolean hs = in(mx, my, x, ry, w, 12);
            if (hs) g.fill(x, ry, x + w, ry + 12, 0xFF2A2D35);
            g.drawString(font, fit(font, shortId(id.toString()), w - 4), x + 3, ry + 2, C_DIM, false);
            if (cl && hs) blockInput.setValue(id.toString());
            ry += 12;
        }
        if (System.currentTimeMillis() < blockErrorUntil) {
            g.drawString(font, "Bloc inconnu", x, ry, 0xFFFF6060, false);
        }

        if (add) {
            String t = blockInput.getValue().trim().toLowerCase();
            Identifier id = t.isEmpty() ? null : Identifier.tryParse(t.contains(":") ? t : "minecraft:" + t);
            if (id != null && BuiltInRegistries.BLOCK.containsKey(id)) {
                b.ids.add(id.toString());
                b.changed();
                blockInput.setValue("");
            } else {
                blockErrorUntil = System.currentTimeMillis() + 1500;
            }
        }
        return true;
    }
}

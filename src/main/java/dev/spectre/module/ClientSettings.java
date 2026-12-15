package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Setting;
import net.minecraft.util.Mth;

/** General client options (the "Paramètres" page). Not a toggleable module. */
public final class ClientSettings extends Module {
    public static ClientSettings I;

    private final Setting.Color accent;
    private final Setting.Bool rainbow;

    public ClientSettings() {
        super("Client", "General client settings");
        I = this;
        category = Category.MISC;
        settings.add(new Setting.Bool("Afficher le HUD", () -> Config.showHud, v -> Config.showHud = v, true));
        accent = color("Couleur d'accent", 0xE8E8E8);
        rainbow = bool("Accent arc-en-ciel", false);
    }

    /** Accent color (ARGB) for HUD panels and the module list. */
    public static int accent(int offset) {
        if (I == null) return 0xFFE8E8E8;
        if (I.rainbow.get()) {
            float hue = ((System.currentTimeMillis() / 15 + offset * 6L) % 360) / 360f;
            return 0xFF000000 | Mth.hsvToRgb(hue, 0.55f, 1f);
        }
        return 0xFF000000 | I.accent.rgb();
    }
}

package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Freecam;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;

public class FreecamModule extends Module {
    public static FreecamModule I;

    public final Setting.Num sprint;
    public final Setting.Num inertia;
    public final Setting.Bool interact;
    public final Setting.Num reach;
    public final Setting.Bool autoTool;
    public final Setting.Bool marker;

    public FreecamModule() {
        super("Freecam", "Detached camera, your body stays put");
        I = this;
        settings.add(new Setting.Num("Speed", 0.1, 3, 0.1, () -> Config.freecamSpeed, v -> Config.freecamSpeed = v, 0.8));
        sprint = num("Multiplicateur sprint", 2.0, 1.0, 5.0, 0.25);
        inertia = num("Inertie", 0.0, 0.0, 0.9, 0.05);
        interact = bool("Casser / poser depuis la caméra", true);
        reach = num("Portée d'interaction", 4.5, 2.0, 6.0, 0.5);
        autoTool = bool("Meilleur outil auto", true);
        marker = bool("Afficher mon joueur", true);
        reach.when(interact::get);
        autoTool.when(interact::get);
    }

    @Override public boolean isEnabled() { return Freecam.isEnabled(); }

    @Override
    public void setEnabled(Minecraft mc, boolean on) {
        if (on) Freecam.enable(mc);
        else Freecam.disable(mc);
    }

    @Override public void reset() { Freecam.reset(Minecraft.getInstance()); }
}

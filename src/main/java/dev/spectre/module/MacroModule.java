package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Setting;
import dev.spectre.SpectreClient;
import net.minecraft.client.Minecraft;

import java.util.ArrayList;
import java.util.List;

/**
 * One-key macro: runs the commands / messages of /macro set <a; b; c> one after another.
 * Bind it to a key in the menu; it switches itself off when the list is done.
 */
public class MacroModule extends Module {
    private final Setting.Num delay = num("Délai entre actions (ticks)", 10, 1, 100, 1);
    private final List<String> pending = new ArrayList<>();
    private int wait;

    public MacroModule() {
        super("Macro", "Runs a list of commands with one key");
        settings.add(0, new Setting.Info("Macro", () -> Config.macroText.isEmpty() ? "vide (/macro set ...)" : Config.macroText));
    }

    @Override
    protected void onEnable(Minecraft mc) {
        pending.clear();
        for (String part : Config.macroText.split(";")) {
            if (!part.trim().isEmpty()) pending.add(part.trim());
        }
        wait = 0;
        if (pending.isEmpty()) {
            SpectreClient.say(mc, "Macro vide. Utilise /macro set <commande ; commande ; ...>");
        }
    }

    @Override
    public void onTick(Minecraft mc) {
        if (mc.player == null || mc.getConnection() == null) return;
        if (--wait > 0) return;
        if (pending.isEmpty()) {
            setEnabled(mc, false);
            return;
        }
        String s = pending.remove(0);
        if (s.startsWith("/")) mc.getConnection().sendCommand(s.substring(1));
        else mc.getConnection().sendChat(s);
        wait = (int) delay.get();
    }
}

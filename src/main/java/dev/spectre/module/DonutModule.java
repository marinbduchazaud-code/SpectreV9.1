package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Setting;
import dev.spectre.SpectreClient;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashSet;
import java.util.Set;

/**
 * Server utility for economy-style SMP servers: repeats a command on a timer (default "/sell all") and warns you
 * when another player comes close. Change the command with /donut cmd <text>.
 */
public class DonutModule extends Module {
    private final Setting.Bool autoCmd = bool("Commande automatique", true);
    private final Setting.Num interval = num("Intervalle (secondes)", 30, 5, 600, 5);
    private final Setting.Info cmdInfo;
    private final Setting.Bool alert = bool("Alerte joueur proche", true);
    private final Setting.Num radius = num("Rayon d'alerte", 48, 8, 128, 4);

    private int ticks;
    private final Set<String> warned = new HashSet<>();

    public DonutModule() {
        super("Donut", "Auto command and nearby-player alert");
        cmdInfo = new Setting.Info("Commande", () -> Config.donutCmd);
        settings.add(1, cmdInfo);
        interval.when(autoCmd::get);
        cmdInfo.when(autoCmd::get);
        radius.when(alert::get);
    }

    @Override
    protected void onEnable(Minecraft mc) {
        ticks = 0;
        warned.clear();
    }

    @Override
    public void onTick(Minecraft mc) {
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) return;

        if (autoCmd.get() && ++ticks >= (int) interval.get() * 20) {
            ticks = 0;
            String cmd = Config.donutCmd.trim();
            if (cmd.startsWith("/")) cmd = cmd.substring(1);
            if (!cmd.isEmpty() && mc.getConnection() != null) mc.getConnection().sendCommand(cmd);
        }

        if (alert.get()) {
            Set<String> near = new HashSet<>();
            double r2 = radius.get() * radius.get();
            for (Player o : mc.level.players()) {
                if (o == p) continue;
                String name = o.getName().getString();
                if (Config.friends.contains(name.toLowerCase())) continue;
                if (p.distanceToSqr(o) > r2) continue;
                near.add(name);
                if (warned.add(name)) {
                    SpectreClient.say(mc, name + " est à " + (int) p.distanceTo(o) + " blocs !");
                }
            }
            warned.retainAll(near); // warn again if the player leaves and comes back
        }
    }
}

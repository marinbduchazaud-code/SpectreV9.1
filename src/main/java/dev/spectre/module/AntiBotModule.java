package dev.spectre.module;

/** When on, combat modules ignore "players" that are not in the server's player list (NPCs, fake bots). */
public class AntiBotModule extends Module {
    private static AntiBotModule instance;

    public AntiBotModule() {
        super("AntiBot", "Combat modules ignore fake players that are not in the tab list");
        instance = this;
    }

    static boolean active() {
        return instance != null && instance.enabled;
    }
}

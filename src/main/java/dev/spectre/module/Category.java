package dev.spectre.module;

public enum Category {
    COMBAT("Combat", "Améliore tes performances en combat."),
    MOVEMENT("Movement", "Déplacements et mobilité."),
    RENDER("Render", "Affichage, ESP et traceurs."),
    PLAYER("Player", "Utilitaires pour ton joueur."),
    HUD("HUD", "Éléments affichés à l'écran."),
    MISC("Misc", "Bots, repères et divers."),
    EXPLOIT("Exploit", "Aucun module pour le moment."),
    CONFIGS("Configs", "Sauvegarde et charge tes profils.");

    public final String label;
    public final String subtitle;

    Category(String label, String subtitle) {
        this.label = label;
        this.subtitle = subtitle;
    }
}

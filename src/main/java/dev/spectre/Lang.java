package dev.spectre;

import java.util.Map;

/** French texts for the menu. Setting keys in the config keep their original names; only the display changes. */
public final class Lang {
    private Lang() {}

    private static final Map<String, String> DESC = Map.ofEntries(
            Map.entry("KillAura", "Attaque automatiquement la cible la plus proche."),
            Map.entry("AimAssist", "Aide à viser les cibles avec précision."),
            Map.entry("TriggerBot", "Frappe ce que ton viseur pointe."),
            Map.entry("AutoClicker", "Clique automatiquement à ta place."),
            Map.entry("AutoWeapon", "Prend ton arme préférée quand tu frappes."),
            Map.entry("AntiBot", "Ignore les faux joueurs hors tab list."),
            Map.entry("AutoMace", "Frappe à la masse en pleine chute."),
            Map.entry("Crystal Macro", "Pose et casse les cristaux en un clic."),
            Map.entry("Anchor Macro", "Charge et fait exploser l'ancre."),
            Map.entry("Fly", "Vol façon créatif (risque de kick)."),
            Map.entry("Speed", "Déplacements plus rapides."),
            Map.entry("Jesus", "Marche sur l'eau et la lave."),
            Map.entry("Step", "Monte les blocs sans sauter."),
            Map.entry("Spider", "Escalade les murs."),
            Map.entry("Glide", "Chute lente dans les airs."),
            Map.entry("LongJump", "Saut beaucoup plus long."),
            Map.entry("HighJump", "Saut beaucoup plus haut."),
            Map.entry("AirJump", "Re-saute en plein air."),
            Map.entry("AutoJump", "Saute en continu en avançant."),
            Map.entry("Parkour", "Saute au bord des blocs."),
            Map.entry("AutoSprint", "Sprinte automatiquement."),
            Map.entry("AutoWalk", "Maintient la touche avancer."),
            Map.entry("Sneak", "Maintient la touche accroupi."),
            Map.entry("Block ESP", "Surligne des blocs à travers les murs."),
            Map.entry("Entity ESP", "Boîtes autour des joueurs et mobs."),
            Map.entry("Tracers", "Lignes vers les joueurs et mobs."),
            Map.entry("Freecam", "Caméra libre, ton corps reste en place."),
            Map.entry("Fullbright", "Vision nocturne côté client."),
            Map.entry("Zoom", "Réduit le champ de vision."),
            Map.entry("AutoTool", "Choisit le meilleur outil pour miner."),
            Map.entry("AutoEat", "Mange quand la faim est basse."),
            Map.entry("AutoTotem", "Garde un totem en main secondaire."),
            Map.entry("AutoRespawn", "Réapparaît instantanément."),
            Map.entry("FastPlace", "Pose un bloc à chaque tick."),
            Map.entry("AntiAFK", "Évite le kick pour inactivité."),
            Map.entry("Twerk", "Spam de la touche accroupi."),
            Map.entry("Spin", "Fait tourner ton personnage."),
            Map.entry("Derp", "Tête dans toutes les directions."),
            Map.entry("SwingSpam", "Bras en mouvement non-stop."),
            Map.entry("Jitter", "Ton personnage tremble."),
            Map.entry("Dance", "Danse : accroupi, saut et rotation."),
            Map.entry("Waypoints", "Repères sur tes points sauvegardés."),
            Map.entry("ChunkBorders", "Affiche les bords du chunk."),
            Map.entry("Bot", "Mine une zone, des minerais ou construit."),
            Map.entry("Freelook", "Regarde autour sans tourner ton joueur."),
            Map.entry("Donut", "Commande auto et alerte joueur proche."),
            Map.entry("Velocity", "Réduit le recul reçu."),
            Map.entry("AutoPot", "Lance une potion de soin quand tes PV sont bas."),
            Map.entry("WTap", "Relance le sprint à chaque coup (plus de recul)."),
            Map.entry("BowAimbot", "Vise à l'arc avec chute et anticipation."),
            Map.entry("AutoShield", "Lève le bouclier quand un ennemi approche."),
            Map.entry("ChestStealer", "Vide ou remplit un coffre automatiquement."),
            Map.entry("AutoFish", "Pêche automatique."),
            Map.entry("Macro", "Enchaîne des commandes avec une touche."),
            Map.entry("Reach", "Distance jusqu'à l'entité visée."),
            Map.entry("Base Finder", "Détecte les bases de joueurs (coffres, redstone...)."),
            Map.entry("Schematic", "Construit un fichier litematic / schem."),
            Map.entry("Watermark", "Bandeau Spectre en haut à gauche."),
            Map.entry("Coordinates", "Coordonnées XYZ et direction."),
            Map.entry("Info", "FPS, ping et vitesse."),
            Map.entry("Armor", "Armure avec durabilité."),
            Map.entry("Last Death", "Dernière mort et distance."),
            Map.entry("Keystrokes", "Touches WASD et boutons souris."),
            Map.entry("CPS", "Clics par seconde (gauche | droit)."),
            Map.entry("Clock", "Heure réelle."),
            Map.entry("MemoryUsage", "Mémoire Java utilisée."),
            Map.entry("SessionInfo", "Temps passé dans le monde."),
            Map.entry("DirectionHUD", "Boussole."),
            Map.entry("WorldInfo", "Dimension, chunk, lumière, serveur."),
            Map.entry("PotionHUD", "Effets de potion actifs."),
            Map.entry("TargetHUD", "Nom et vie de ta cible."),
            Map.entry("Module List", "Liste des modules actifs."),
            Map.entry("Client", "Réglages généraux du client.")
    );

    private static final Map<String, String> SETTING = Map.ofEntries(
            Map.entry("Radius", "Rayon"),
            Map.entry("Fill opacity", "Opacité du remplissage"),
            Map.entry("Outlines", "Contours"),
            Map.entry("Speed", "Vitesse"),
            Map.entry("Block interactions", "Interactions avec les blocs"),
            Map.entry("Height", "Hauteur"),
            Map.entry("Boost", "Impulsion"),
            Map.entry("Range", "Portée"),
            Map.entry("Delay (ticks)", "Délai (ticks)"),
            Map.entry("Prefer", "Arme préférée"),
            Map.entry("Fall speed", "Vitesse de chute"),
            Map.entry("Dimension", "Dimension"),
            Map.entry("Chunk", "Chunk"),
            Map.entry("Light level", "Niveau de lumière"),
            Map.entry("Entity count", "Nombre d'entités"),
            Map.entry("Players online", "Joueurs en ligne"),
            Map.entry("Server", "Serveur")
    );

    public static String desc(String module, String fallback) {
        return DESC.getOrDefault(module, fallback);
    }

    public static String setting(String name) {
        return SETTING.getOrDefault(name, name);
    }
}

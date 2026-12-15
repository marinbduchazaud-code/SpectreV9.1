package dev.spectre;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.List;
import java.util.Set;

/** Simple JSON config stored in config/spectre.json. */
public final class Config {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();
    private static final Path FILE = FabricLoader.getInstance().getConfigDir().resolve("spectre.json");

    /** Incremented on every change so the ESP knows when to rebuild its block lookup. */
    public static int version = 0;

    public static int radius = 24;
    public static float fillAlpha = 0.25f;
    public static boolean outlines = true;
    public static double freecamSpeed = 0.8;
    public static boolean freecamBlockInteractions = true;
    public static boolean singleplayerOnly = false;
    public static boolean showHud = true;
    public static float flySpeed = 0.05f;
    public static double speed = 0.35;
    public static double stepHeight = 1.0;
    public static int cps = 8;
    public static float spinSpeed = 25f;
    public static double jumpBoost = 0.8;
    public static final Set<String> hudOff = new LinkedHashSet<>();
    public static final Map<String, int[]> hudPos = new LinkedHashMap<>();
    public static final List<String> waypoints = new ArrayList<>();
    public static final Map<String, Double> extra = new LinkedHashMap<>();
    public static final Set<String> hudOn = new LinkedHashSet<>();
    public static double auraRange = 3.5;
    public static float aimSpeed = 8f;
    public static float aimFov = 60f;
    public static final Set<String> friends = new LinkedHashSet<>();
    /** Per-block ESP color overrides ("minecraft:diamond_ore" -> 0xRRGGBB). */
    public static final Map<String, Integer> blockColors = new LinkedHashMap<>();
    /** Ores the mining bot looks for. */
    /** Command sent by the Donut module's auto command (with or without the leading slash). */
    public static String donutCmd = "/sell all";
    /** Commands / messages of the Macro module, separated by ";". */
    public static String macroText = "";
    public static final Set<String> botOres = new LinkedHashSet<>(List.of(
            "minecraft:diamond_ore", "minecraft:deepslate_diamond_ore"));
    public static final Set<String> blocks = new LinkedHashSet<>(List.of(
            "minecraft:diamond_ore",
            "minecraft:deepslate_diamond_ore",
            "minecraft:ancient_debris",
            "minecraft:emerald_ore",
            "minecraft:deepslate_emerald_ore",
            "minecraft:spawner",
            "minecraft:chest"
    ));

    private static final class Data {
        int radius = 24;
        float fillAlpha = 0.25f;
        boolean outlines = true;
        double freecamSpeed = 0.8;
        boolean freecamBlockInteractions = true;
        boolean singleplayerOnly = false;
        boolean showHud = true;
        float flySpeed = 0.05f;
        double speed = 0.35;
        double stepHeight = 1.0;
        int cps = 8;
        float spinSpeed = 25f;
        double jumpBoost = 0.8;
        List<String> hudOff = new ArrayList<>();
        Map<String, int[]> hudPos = new LinkedHashMap<>();
        List<String> waypoints = new ArrayList<>();
        Map<String, Double> extra = new LinkedHashMap<>();
        List<String> hudOn = new ArrayList<>();
        double auraRange = 3.5;
        float aimSpeed = 8f;
        float aimFov = 60f;
        List<String> friends = new ArrayList<>();
        List<String> blocks = new ArrayList<>();
        Map<String, Integer> blockColors = new LinkedHashMap<>();
        List<String> botOres = new ArrayList<>();
        String donutCmd = "/sell all";
        String macroText = "";
    }

    private Config() {}

    public static void load() {
        if (!Files.exists(FILE)) {
            save();
            return;
        }
        try {
            Data d = GSON.fromJson(Files.readString(FILE), Data.class);
            if (d == null) return;
            radius = Math.max(4, Math.min(128, d.radius));
            fillAlpha = Math.max(0f, Math.min(1f, d.fillAlpha));
            outlines = d.outlines;
            freecamSpeed = Math.max(0.05, Math.min(5.0, d.freecamSpeed));
            freecamBlockInteractions = d.freecamBlockInteractions;
            singleplayerOnly = d.singleplayerOnly;
            showHud = d.showHud;
            flySpeed = Math.max(0.01f, Math.min(1f, d.flySpeed));
            speed = Math.max(0.05, Math.min(3.0, d.speed));
            stepHeight = Math.max(0.6, Math.min(10.0, d.stepHeight));
            cps = Math.max(1, Math.min(20, d.cps));
            spinSpeed = Math.max(1f, Math.min(180f, d.spinSpeed));
            jumpBoost = Math.max(0.42, Math.min(3.0, d.jumpBoost));
            hudOff.clear();
            if (d.hudOff != null) hudOff.addAll(d.hudOff);
            hudPos.clear();
            if (d.hudPos != null) hudPos.putAll(d.hudPos);
            waypoints.clear();
            if (d.waypoints != null) waypoints.addAll(d.waypoints);
            extra.clear();
            if (d.extra != null) extra.putAll(d.extra);
            hudOn.clear();
            if (d.hudOn != null) hudOn.addAll(d.hudOn);
            auraRange = Math.max(1.0, Math.min(6.0, d.auraRange));
            aimSpeed = Math.max(0.5f, Math.min(60f, d.aimSpeed));
            aimFov = Math.max(5f, Math.min(180f, d.aimFov));
            friends.clear();
            if (d.friends != null) friends.addAll(d.friends);
            if (d.blocks != null) {
                blocks.clear();
                blocks.addAll(d.blocks);
            }
            if (d.donutCmd != null) donutCmd = d.donutCmd;
            if (d.macroText != null) macroText = d.macroText;
            blockColors.clear();
            if (d.blockColors != null) blockColors.putAll(d.blockColors);
            if (d.botOres != null && !d.botOres.isEmpty()) {
                botOres.clear();
                botOres.addAll(d.botOres);
            }
            version++;
        } catch (Exception e) {
            System.err.println("[Spectre] Could not read config, using defaults: " + e);
        }
    }

    public static void save() {
        Data d = new Data();
        d.radius = radius;
        d.fillAlpha = fillAlpha;
        d.outlines = outlines;
        d.freecamSpeed = freecamSpeed;
        d.freecamBlockInteractions = freecamBlockInteractions;
        d.singleplayerOnly = singleplayerOnly;
        d.showHud = showHud;
        d.flySpeed = flySpeed;
        d.speed = speed;
        d.stepHeight = stepHeight;
        d.cps = cps;
        d.spinSpeed = spinSpeed;
        d.jumpBoost = jumpBoost;
        d.hudOff = new ArrayList<>(hudOff);
        d.hudPos = new LinkedHashMap<>(hudPos);
        d.waypoints = new ArrayList<>(waypoints);
        d.extra = new LinkedHashMap<>(extra);
        d.hudOn = new ArrayList<>(hudOn);
        d.auraRange = auraRange;
        d.aimSpeed = aimSpeed;
        d.aimFov = aimFov;
        d.friends = new ArrayList<>(friends);
        d.blocks = new ArrayList<>(blocks);
        d.blockColors = new LinkedHashMap<>(blockColors);
        d.botOres = new ArrayList<>(botOres);
        d.donutCmd = donutCmd;
        d.macroText = macroText;
        try {
            Files.writeString(FILE, GSON.toJson(d));
        } catch (IOException e) {
            System.err.println("[Spectre] Could not save config: " + e);
        }
    }

    // ------------------------------------------------------------------ profiles

    private static Path profilesDir() {
        return FabricLoader.getInstance().getConfigDir().resolve("spectre-profiles");
    }

    /** Profile name used for a server address (loaded automatically when you join it). */
    public static String serverProfileName(String ip) {
        return "srv-" + ip.toLowerCase().replaceAll("[^a-z0-9.-]", "_");
    }

    public static List<String> profiles() {
        List<String> out = new ArrayList<>();
        try {
            Path dir = profilesDir();
            if (!Files.isDirectory(dir)) return out;
            try (var stream = Files.list(dir)) {
                stream.map(p -> p.getFileName().toString())
                        .filter(n -> n.endsWith(".json"))
                        .map(n -> n.substring(0, n.length() - 5))
                        .sorted()
                        .forEach(out::add);
            }
        } catch (IOException e) {
            System.err.println("[Spectre] Could not list profiles: " + e);
        }
        return out;
    }

    public static boolean saveProfile(String name) {
        try {
            save();
            Files.createDirectories(profilesDir());
            Files.copy(FILE, profilesDir().resolve(name + ".json"), java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            return true;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Spectre] Could not save profile: " + e);
            return false;
        }
    }

    public static boolean loadProfile(String name) {
        try {
            Path src = profilesDir().resolve(name + ".json");
            if (!Files.exists(src)) return false;
            Files.copy(src, FILE, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            load();
            return true;
        } catch (IOException | RuntimeException e) {
            System.err.println("[Spectre] Could not load profile: " + e);
            return false;
        }
    }

    public static boolean deleteProfile(String name) {
        try {
            return Files.deleteIfExists(profilesDir().resolve(name + ".json"));
        } catch (IOException e) {
            return false;
        }
    }

    public static void changed() {
        version++;
        save();
    }
}

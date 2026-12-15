package dev.spectre.module;

import dev.spectre.Config;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;

public final class ModuleManager {
    private static final List<Module> MODULES = new ArrayList<>();

    private ModuleManager() {}

    public static void init() {
        MODULES.clear();

        // Combat (off by default; friends are never targeted)
        MODULES.add(new KillAuraModule().in(Category.COMBAT));
        MODULES.add(new AimAssistModule().in(Category.COMBAT));
        MODULES.add(new TriggerBotModule().in(Category.COMBAT));
        MODULES.add(new AutoClickerModule().in(Category.COMBAT));
        MODULES.add(new AutoWeaponModule().in(Category.COMBAT));
        MODULES.add(new AntiBotModule().in(Category.COMBAT));
        MODULES.add(new AutoMaceModule().in(Category.COMBAT));
        MODULES.add(new VelocityModule().in(Category.COMBAT));
        MODULES.add(new AutoPotModule().in(Category.COMBAT));
        MODULES.add(new WTapModule().in(Category.COMBAT));
        MODULES.add(new BowAimbotModule().in(Category.COMBAT));
        MODULES.add(new AutoShieldModule().in(Category.COMBAT));
        MODULES.add(new CrystalMacroModule().in(Category.COMBAT));
        MODULES.add(new AnchorMacroModule().in(Category.COMBAT));

        // Movement
        MODULES.add(new FlyModule().in(Category.MOVEMENT));
        MODULES.add(new SpeedModule().in(Category.MOVEMENT));
        MODULES.add(new JesusModule().in(Category.MOVEMENT));
        MODULES.add(new StepModule().in(Category.MOVEMENT));
        MODULES.add(new SpiderModule().in(Category.MOVEMENT));
        MODULES.add(new GlideModule().in(Category.MOVEMENT));
        MODULES.add(new LongJumpModule().in(Category.MOVEMENT));
        MODULES.add(new HighJumpModule().in(Category.MOVEMENT));
        MODULES.add(new AirJumpModule().in(Category.MOVEMENT));
        MODULES.add(new AutoJumpModule().in(Category.MOVEMENT));
        MODULES.add(new ParkourModule().in(Category.MOVEMENT));
        MODULES.add(new SprintModule().in(Category.MOVEMENT));
        MODULES.add(new AutoWalkModule().in(Category.MOVEMENT));
        MODULES.add(new SneakModule().in(Category.MOVEMENT));

        // Render
        MODULES.add(new BlockEspModule().in(Category.RENDER));
        MODULES.add(new EntityEspModule().in(Category.RENDER));
        MODULES.add(new TracersModule().in(Category.RENDER));
        MODULES.add(new BaseFinderModule().in(Category.RENDER));
        MODULES.add(new FreelookModule().in(Category.RENDER));
        MODULES.add(new FreecamModule().in(Category.RENDER));
        MODULES.add(new FullbrightModule().in(Category.RENDER));
        MODULES.add(new ZoomModule().in(Category.RENDER));

        // Player
        MODULES.add(new AutoToolModule().in(Category.PLAYER));
        MODULES.add(new AutoEatModule().in(Category.PLAYER));
        MODULES.add(new AutoTotemModule().in(Category.PLAYER));
        MODULES.add(new ChestStealerModule().in(Category.PLAYER));
        MODULES.add(new AutoFishModule().in(Category.PLAYER));
        MODULES.add(new AutoRespawnModule().in(Category.PLAYER));
        MODULES.add(new FastPlaceModule().in(Category.PLAYER));
        MODULES.add(new AntiAfkModule().in(Category.PLAYER));
        MODULES.add(new TwerkModule().in(Category.PLAYER));
        MODULES.add(new SpinModule().in(Category.PLAYER));
        MODULES.add(new DerpModule().in(Category.PLAYER));
        MODULES.add(new SwingSpamModule().in(Category.PLAYER));
        MODULES.add(new JitterModule().in(Category.PLAYER));
        MODULES.add(new DanceModule().in(Category.PLAYER));

        // Misc
        MODULES.add(new DonutModule().in(Category.MISC));
        MODULES.add(new MacroModule().in(Category.MISC));
        MODULES.add(new BotModule().in(Category.MISC));
        MODULES.add(new SchematicModule().in(Category.MISC));
        MODULES.add(new WaypointsModule().in(Category.MISC));
        MODULES.add(new ChunkBordersModule().in(Category.MISC));

        // HUD (order = drawing order)
        MODULES.add(new WatermarkModule());
        MODULES.add(new CoordinatesModule());
        MODULES.add(new InfoModule());
        MODULES.add(new ArmorModule());
        MODULES.add(new ReachModule());
        MODULES.add(new DeathPosModule());
        MODULES.add(new KeystrokesModule());
        MODULES.add(new CpsModule());
        MODULES.add(new ClockModule());
        MODULES.add(new MemoryModule());
        MODULES.add(new SessionModule());
        MODULES.add(new DirectionModule());
        MODULES.add(new WorldInfoModule());
        MODULES.add(new PotionHudModule());
        MODULES.add(new TargetHudModule());
        MODULES.add(new ModuleListModule());

        configure();
    }

    /** Exposes the existing Config values of older modules as ClickGUI settings. */
    private static void configure() {
        add("Fly", new Setting.Num("Speed", 0.01, 1, 0.01, () -> Config.flySpeed, v -> Config.flySpeed = (float) v));
        add("Speed", new Setting.Num("Speed", 0.05, 3, 0.05, () -> Config.speed, v -> Config.speed = v));
        add("Step", new Setting.Num("Height", 0.6, 5, 0.1, () -> Config.stepHeight, v -> Config.stepHeight = v));
        add("HighJump", new Setting.Num("Boost", 0.42, 3, 0.02, () -> Config.jumpBoost, v -> Config.jumpBoost = v));
        add("Spin", new Setting.Num("Speed", 1, 180, 1, () -> Config.spinSpeed, v -> Config.spinSpeed = (float) v));
    }

    /** Settings page of the menu ("Paramètres"). */
    public static final Module CLIENT = new ClientSettings();

    private static void add(String module, Setting s) {
        Module m = find(module);
        if (m != null) m.settings.add(s);
    }

    public static List<Module> all() {
        return MODULES;
    }

    public static List<HudModule> hudElements() {
        List<HudModule> out = new ArrayList<>();
        for (Module m : MODULES) {
            if (m instanceof HudModule hm) out.add(hm);
        }
        return out;
    }

    public static List<Module> inCategory(Category c) {
        return MODULES.stream().filter(m -> m.category == c).toList();
    }

    public static Module find(String name) {
        String n = name.trim().replace(" ", "").toLowerCase();
        for (Module m : MODULES) {
            if (m.name.replace(" ", "").toLowerCase().equals(n)) return m;
        }
        return null;
    }

    public static void tick(Minecraft mc) {
        for (Module m : MODULES) {
            if (m.isEnabled()) m.onTick(mc);
        }
    }

    public static void renderHud(GuiGraphics g, Minecraft mc) {
        for (Module m : MODULES) {
            if (!m.isEnabled()) continue;
            try {
                m.renderHud(g, mc);
            } catch (RuntimeException e) {
                // one broken panel must not hide the whole HUD: report it once and keep going
                if (hudErrors.add(m.name)) {
                    System.err.println("[Spectre] HUD error in " + m.name + ": " + e);
                    e.printStackTrace();
                    dev.spectre.SpectreClient.say(mc, "Erreur HUD dans " + m.name + " : " + e);
                }
            }
        }
    }

    private static final java.util.Set<String> hudErrors = new java.util.HashSet<>();

    public static void resetAll() {
        for (Module m : MODULES) m.reset();
    }
}

package dev.spectre.module;

import dev.spectre.BlockEsp;
import dev.spectre.Config;
import dev.spectre.Setting;
import net.minecraft.client.Minecraft;

public class BlockEspModule extends Module {
    public static BlockEspModule I;

    public final Setting.Bool tracers;
    public final Setting.Num tracerMax;
    public final Setting.Num tracerWidth;
    public final Setting.Num tracerAlpha;

    public BlockEspModule() {
        super("Block ESP", "Highlights chosen blocks through walls");
        I = this;
        settings.add(new Setting.Num("Radius", 4, 128, 1, () -> Config.radius, v -> Config.radius = (int) v, 24));
        settings.add(new Setting.Num("Fill opacity", 0, 1, 0.05, () -> Config.fillAlpha, v -> Config.fillAlpha = (float) v, 0.25));
        settings.add(new Setting.Bool("Outlines", () -> Config.outlines, v -> Config.outlines = v, true));
        tracers = bool("Traceurs vers les blocs", false);
        tracerMax = num("Nombre de traceurs", 8, 1, 40, 1);
        tracerWidth = num("Épaisseur des traceurs", 1.0, 0.5, 4.0, 0.25).unit(" px");
        tracerAlpha = num("Opacité des traceurs", 0.8, 0.1, 1.0, 0.05);
        tracerMax.when(tracers::get);
        tracerWidth.when(tracers::get);
        tracerAlpha.when(tracers::get);
        button("Préréglage : stockage", BlockEspModule::presetStorage);
        button("Préréglage : minerais", BlockEspModule::presetOres);
        button("Tout effacer", () -> {
            Config.blocks.clear();
            Config.blockColors.clear();
            Config.changed();
        });
        settings.add(new Setting.Blocks("Blocs surlignés", Config.blocks, Config.blockColors, Config::changed));
    }

    private static void add(String id, int rgb) {
        Config.blocks.add(id);
        if (rgb >= 0) Config.blockColors.put(id, rgb);
    }

    /** Chests, barrels, shulker boxes, ender chests... each with its own color. */
    private static void presetStorage() {
        add("minecraft:chest", 0xFFA030);
        add("minecraft:trapped_chest", 0xFF4040);
        add("minecraft:barrel", 0xB07040);
        add("minecraft:ender_chest", 0xAA00FF);
        for (net.minecraft.world.level.block.Block b : net.minecraft.core.registries.BuiltInRegistries.BLOCK) {
            net.minecraft.resources.Identifier id = net.minecraft.core.registries.BuiltInRegistries.BLOCK.getKey(b);
            if (id.getPath().endsWith("shulker_box")) add(id.toString(), 0xFF55FF);
        }
        Config.changed();
    }

    private static void presetOres() {
        for (String id : new String[]{"diamond_ore", "deepslate_diamond_ore", "ancient_debris", "emerald_ore",
                "deepslate_emerald_ore", "gold_ore", "deepslate_gold_ore", "nether_gold_ore", "iron_ore", "deepslate_iron_ore"}) {
            add("minecraft:" + id, -1);
        }
        Config.changed();
    }

    @Override public boolean isEnabled() { return BlockEsp.isEnabled(); }
    @Override public void setEnabled(Minecraft mc, boolean on) { BlockEsp.set(mc, on); }
    @Override public void reset() { BlockEsp.reset(); }
}

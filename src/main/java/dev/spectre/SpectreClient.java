package dev.spectre;

import com.mojang.blaze3d.platform.InputConstants;
import dev.spectre.module.Category;
import dev.spectre.module.Module;
import dev.spectre.module.ModuleManager;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.keybinding.v1.KeyBindingHelper;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.hud.HudElementRegistry;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderEvents;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.TitleScreen;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

public class SpectreClient implements ClientModInitializer {
    public static final String MOD_ID = "spectre";
    public static final String VERSION = "3.0.0";
    public static final String AUTHOR = "Moxa766";

    @Override
    public void onInitializeClient() {
        Config.load();
        ModuleManager.init();

        KeyMapping.Category category = KeyMapping.Category.register(Identifier.fromNamespaceAndPath(MOD_ID, "main"));
        KeyMapping espKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.spectre.esp", InputConstants.Type.KEYSYM, InputConstants.KEY_B, category));
        KeyMapping freecamKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.spectre.freecam", InputConstants.Type.KEYSYM, InputConstants.KEY_V, category));
        KeyMapping guiKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("key.spectre.gui", InputConstants.Type.KEYSYM, InputConstants.KEY_RSHIFT, category));

        KeyMapping hudKey = KeyBindingHelper.registerKeyBinding(
                new KeyMapping("Spectre HUD Editor", InputConstants.Type.KEYSYM, -1, category));

        ClientTickEvents.END_CLIENT_TICK.register(client -> {
            KeyBinds.tick(client);
            while (hudKey.consumeClick()) {
                if (client.screen == null && client.level != null) client.setScreen(new HudEditorScreen());
            }
            while (espKey.consumeClick()) BlockEsp.toggle(client);
            while (freecamKey.consumeClick()) Freecam.toggle(client);
            while (guiKey.consumeClick()) {
                if (client.screen == null && client.level != null) client.setScreen(new ClickGui());
            }
            Freecam.tick(client);
            BlockEsp.tick(client);
            ModuleManager.tick(client);
        });

        WorldRenderEvents.BEFORE_TRANSLUCENT.register(BlockEsp::render);
        ClientCommandRegistrationCallback.EVENT.register(Commands::register);

        // Meteor-style HUD: watermark, coordinates, info, armor, module list
        HudElementRegistry.addLast(Identifier.fromNamespaceAndPath(MOD_ID, "hud"), (graphics, deltaTracker) -> {
            Minecraft mc = Minecraft.getInstance();
            if (!Config.showHud || mc.options.hideGui || mc.level == null) return;
            if (mc.screen instanceof HudEditorScreen) return; // the editor draws the panels itself
            ModuleManager.renderHud(graphics, mc);
        });

        // Logo on the main menu
        ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
            if (screen instanceof TitleScreen) {
                ScreenEvents.afterRender(screen).register((scr, graphics, mouseX, mouseY, tickDelta) -> TitleLogo.draw(graphics));
            }
        });

        ClientPlayConnectionEvents.DISCONNECT.register((handler, client) -> ModuleManager.resetAll());
        // a profile saved with /serverprofile save is loaded automatically when you join that server
        ClientPlayConnectionEvents.JOIN.register((handler, sender, client) -> {
            if (client.getCurrentServer() == null) return;
            String name = Config.serverProfileName(client.getCurrentServer().ip);
            if (Config.profiles().contains(name) && Config.loadProfile(name)) {
                say(client, "Profil du serveur chargé : " + name);
            }
        });
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> BlockEsp.close());
    }

    /** Chat message only you can see. */
    public static void say(Minecraft mc, String message) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal("[Spectre] " + message), false);
    }

    /** Small status line above the hotbar. */
    public static void status(Minecraft mc, String message) {
        if (mc.player != null) mc.player.displayClientMessage(Component.literal(message), true);
    }

    /** Cheats are allowed everywhere (singleplayer and multiplayer). */
    public static boolean allowed(Minecraft mc) {
        return true;
    }
}

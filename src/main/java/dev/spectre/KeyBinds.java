package dev.spectre;

import dev.spectre.module.Module;
import dev.spectre.module.ModuleManager;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

/**
 * Per-module key bindings, edited in the ClickGUI (Keybind row). Keys are polled straight from GLFW so this does not
 * depend on Minecraft's key event signatures, and it works while the player is in the world with no screen open.
 */
public final class KeyBinds {
    private static final Map<Module, Boolean> DOWN = new HashMap<>();

    private KeyBinds() {}

    /** GLFW window handle of the game window (0 if unavailable). */
    public static long window() {
        return GLFW.glfwGetCurrentContext();
    }

    public static boolean isDown(long window, int key) {
        return window != 0 && key >= 0 && GLFW.glfwGetKey(window, key) == GLFW.GLFW_PRESS;
    }

    /** Mouse button state straight from GLFW (0 = left, 1 = right); falls back to Minecraft's own flag. */
    public static boolean mouseDown(Minecraft mc, int button) {
        long w = window();
        if (w != 0) return GLFW.glfwGetMouseButton(w, button) == GLFW.GLFW_PRESS;
        return button == 0 ? mc.mouseHandler.isLeftPressed() : mc.mouseHandler.isRightPressed();
    }

    public static void tick(Minecraft mc) {
        long w = window();
        if (w == 0) return;
        for (Module m : ModuleManager.all()) {
            int key = m.key();
            if (key < 0) {
                DOWN.remove(m);
                continue;
            }
            boolean down = isDown(w, key);
            boolean was = DOWN.getOrDefault(m, false);
            DOWN.put(m, down);
            if (down && !was && mc.screen == null && mc.player != null) m.toggle(mc);
        }
    }

    /** First key currently held (for the "press a key" capture), or -1. */
    public static int pressedKey() {
        long w = window();
        if (w == 0) return -1;
        for (int k = GLFW.GLFW_KEY_SPACE; k <= GLFW.GLFW_KEY_LAST; k++) {
            if (GLFW.glfwGetKey(w, k) == GLFW.GLFW_PRESS) return k;
        }
        return -1;
    }

    public static String name(int key) {
        if (key < 0) return "AUCUNE";
        if (key >= GLFW.GLFW_KEY_A && key <= GLFW.GLFW_KEY_Z) return String.valueOf((char) key);
        if (key >= GLFW.GLFW_KEY_0 && key <= GLFW.GLFW_KEY_9) return String.valueOf((char) key);
        if (key >= GLFW.GLFW_KEY_F1 && key <= GLFW.GLFW_KEY_F12) return "F" + (key - GLFW.GLFW_KEY_F1 + 1);
        return switch (key) {
            case GLFW.GLFW_KEY_RIGHT_SHIFT -> "RSHIFT";
            case GLFW.GLFW_KEY_LEFT_SHIFT -> "LSHIFT";
            case GLFW.GLFW_KEY_RIGHT_CONTROL -> "RCTRL";
            case GLFW.GLFW_KEY_LEFT_CONTROL -> "LCTRL";
            case GLFW.GLFW_KEY_RIGHT_ALT -> "RALT";
            case GLFW.GLFW_KEY_LEFT_ALT -> "LALT";
            case GLFW.GLFW_KEY_TAB -> "TAB";
            case GLFW.GLFW_KEY_SPACE -> "ESPACE";
            case GLFW.GLFW_KEY_ENTER -> "ENTRÉE";
            case GLFW.GLFW_KEY_UP -> "HAUT";
            case GLFW.GLFW_KEY_DOWN -> "BAS";
            case GLFW.GLFW_KEY_LEFT -> "GAUCHE";
            case GLFW.GLFW_KEY_RIGHT -> "DROITE";
            case GLFW.GLFW_KEY_INSERT -> "INSER";
            case GLFW.GLFW_KEY_HOME -> "DÉBUT";
            case GLFW.GLFW_KEY_END -> "FIN";
            case GLFW.GLFW_KEY_PAGE_UP -> "PGUP";
            case GLFW.GLFW_KEY_PAGE_DOWN -> "PGDN";
            case GLFW.GLFW_KEY_GRAVE_ACCENT -> "`";
            case GLFW.GLFW_KEY_COMMA -> ",";
            case GLFW.GLFW_KEY_PERIOD -> ".";
            case GLFW.GLFW_KEY_SEMICOLON -> ";";
            case GLFW.GLFW_KEY_MINUS -> "-";
            case GLFW.GLFW_KEY_EQUAL -> "=";
            default -> {
                if (key >= GLFW.GLFW_KEY_KP_0 && key <= GLFW.GLFW_KEY_KP_9) yield "NUM" + (key - GLFW.GLFW_KEY_KP_0);
                yield "KEY" + key;
            }
        };
    }
}

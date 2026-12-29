package com.qtutils.client.features.lists;

import com.qtutils.client.featuremanager.core.Guard;
import com.mojang.blaze3d.platform.InputConstants;
import com.qtutils.client.chat.ServerChat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonInfo;
import net.minecraft.network.chat.Component;

import java.util.List;

/**
 * Runs the player's keybinds. The keyboard and mouse mixins call it for every key and button. Nothing runs while a menu is open.
 */
public final class KeybindHooks {

    private static final int RELEASED = 0;
    private static final int PRESSED = 1;

    private static final Guard GUARD = new Guard("Keybinds");
    private static final KeyPresses KEYS = new KeyPresses();
    //Text to open the chat with, or null
    private static String toType;

    private KeybindHooks() {
    }

    public static void onKey(int action, KeyEvent event) {
        List<Keybind> binds = ListStore.shared().keybinds();
        if (!binds.isEmpty()) GUARD.run(() -> handle(binds, action, InputConstants.getKey(event).getName(), event.modifiers()));
    }

    public static void onButton(MouseButtonInfo button, int action) {
        List<Keybind> binds = ListStore.shared().keybinds();
        if (!binds.isEmpty()) GUARD.run(() -> handle(binds, action, nameOf(button.button()), button.modifiers()));
    }

    //The game's name of a mouse button
    public static String nameOf(int button) {
        return InputConstants.Type.MOUSE.getOrCreate(button).getName();
    }

    private static void handle(List<Keybind> binds, int action, String key, int modifiers) {
        Minecraft client = Minecraft.getInstance();
        boolean inGame = client.player != null && client.gui.screen() == null && client.gui.overlay() == null;
        if (action == RELEASED) {
            Keybind bind = KEYS.release(key);
            if (bind != null && inGame) run(bind);
        } else if (action == PRESSED && inGame) {
            Keybind bind = KEYS.press(binds, key, modifiers);
            if (bind != null) run(bind);
        }
    }

    private static void run(Keybind bind) {
        if (bind.action == Keybind.Action.TYPE) {
            toType = bind.text;
            return;
        }
        String text = bind.text.trim();
        if (text.startsWith("/")) ServerChat.sendCommand(text.substring(1).trim());
        else ServerChat.sendMessage(text);
    }

    //The chat opens at the end of the tick: opened at once, it would also get the letter of the key that was pressed
    public static void tick(Minecraft client) {
        String text = toType;
        toType = null;
        if (text != null && client.player != null && client.gui.screen() == null) {
            client.gui.setScreen(new ChatScreen(text, false));
        }
    }

    /**
     * Returns how a keybind's key is written, such as {@code Ctrl+E}.
     *
     * @param bind the keybind
     * @return the text, or an empty one without a key
     */
    public static String label(Keybind bind) {
        if (bind.key.isEmpty()) return "";
        StringBuilder text = new StringBuilder();
        if ((bind.modifiers & Keybind.CTRL) != 0) text.append("Ctrl+");
        if ((bind.modifiers & Keybind.SHIFT) != 0) text.append("Shift+");
        if ((bind.modifiers & Keybind.ALT) != 0) text.append("Alt+");
        try {
            text.append(InputConstants.getKey(bind.key).getDisplayName().getString());
        } catch (IllegalArgumentException e) {
            //A key name the game does not know, from an edited file
            text.append('?');
        }
        return text.toString();
    }

    /**
     * Finds what else uses a keybind's key.
     *
     * @param bind the keybind
     * @return the command of another keybind or the name of one of the game's controls, or {@code null}
     */
    public static String usedBy(Keybind bind) {
        if (bind.key.isEmpty()) return null;
        Keybind other = KeyPresses.sameKey(ListStore.shared().keybinds(), bind);
        if (other != null) return other.text;
        if (bind.modifiers != 0) return null;
        for (KeyMapping mapping : Minecraft.getInstance().options.keyMappings) {
            if (mapping.saveString().equals(bind.key)) return Component.translatable(mapping.getName()).getString();
        }
        return null;
    }
}

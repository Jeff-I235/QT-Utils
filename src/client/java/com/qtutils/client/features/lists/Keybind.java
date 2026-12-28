package com.qtutils.client.features.lists;

/**
 * One line of the Keybinds list: a key and the command it sends or types. Plain data that the lists menu edits and
 * {@link ListStore} saves. No game code.
 */
public final class Keybind {

    //The modifier bits the game gives with each key press
    public static final int SHIFT = 1;
    public static final int CTRL = 2;
    public static final int ALT = 4;
    public static final int MAX_TEXT = 256;

    private static final int MODIFIERS = SHIFT | CTRL | ALT;

    //What the key does with the text
    public enum Action { SEND, TYPE }

    //When it does it
    public enum Moment { PRESS, RELEASE }

    public boolean on = true;
    public String text = "";
    //The game's name of the key, such as key.keyboard.v, or empty for none
    public String key = "";
    public int modifiers;
    public Action action = Action.SEND;
    public Moment moment = Moment.PRESS;

    //Puts a value that was missing or damaged in the saved file back to its default
    void repair() {
        if (text == null) text = "";
        if (text.length() > MAX_TEXT) text = text.substring(0, MAX_TEXT);
        if (key == null) key = "";
        modifiers &= MODIFIERS;
        if (action == null) action = Action.SEND;
        if (moment == null) moment = Moment.PRESS;
    }

    //Whether nothing was filled in
    boolean isBlank() {
        return text.isBlank() && key.isEmpty();
    }

    /**
     * Sets the key, or no key.
     *
     * @param key  the game's name of the key, or an empty text for none
     * @param held the modifiers held with it
     */
    public void setKey(String key, int held) {
        this.key = key;
        this.modifiers = key.isEmpty() ? 0 : heldWith(key, held);
    }

    /**
     * Returns the modifiers held besides the key itself, since pressing Shift also counts as holding it.
     *
     * @param key  the key pressed
     * @param held every modifier held
     * @return the other modifiers
     */
    static int heldWith(String key, int held) {
        int other = held & MODIFIERS;
        if (key.endsWith(".shift")) other &= ~SHIFT;
        if (key.endsWith(".control")) other &= ~CTRL;
        if (key.endsWith(".alt")) other &= ~ALT;
        return other;
    }

    //Whether a key is a modifier, which can be held for another key or be the key itself
    public static boolean isModifier(String key) {
        return heldWith(key, MODIFIERS) != MODIFIERS;
    }
}

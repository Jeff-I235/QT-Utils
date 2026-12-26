package com.qtutils.client.gui.model;

import java.util.Collection;
import java.util.HashSet;
import java.util.Set;

/**
 * Which groups and subgroups of the settings window's sidebar are folded, so their entries are
 * hidden under the heading. A group is a heading such as End; a subgroup is a name inside it such
 * as Golem. No game code.
 */
public final class FoldState {

    private final Set<String> folded = new HashSet<>();

    /**
     * Returns the key of a group.
     *
     * @param group the group's name
     * @return the key
     */
    public static String groupKey(String group) {
        return "group:" + group;
    }

    /**
     * Returns the key of a subgroup. The same subgroup name in two groups is two keys.
     *
     * @param group    the group's name
     * @param subgroup the subgroup's name
     * @return the key
     */
    public static String subgroupKey(String group, String subgroup) {
        return "sub:" + group + "/" + subgroup;
    }

    /**
     * Tells whether a group or subgroup is folded.
     *
     * @param key the key from {@link #groupKey} or {@link #subgroupKey}
     * @return {@code true} if its entries are hidden
     */
    public boolean isFolded(String key) {
        return folded.contains(key);
    }

    /**
     * Folds it if it is open and opens it if it is folded.
     *
     * @param key the key
     */
    public void toggle(String key) {
        if (!folded.remove(key)) folded.add(key);
    }

    /**
     * Opens one group or subgroup.
     *
     * @param key the key
     */
    public void expand(String key) {
        folded.remove(key);
    }

    /**
     * Opens everything.
     */
    public void expandAll() {
        folded.clear();
    }

    /**
     * Folds the given groups and subgroups.
     *
     * @param keys every key that can be folded
     */
    public void collapseAll(Collection<String> keys) {
        folded.addAll(keys);
    }
}

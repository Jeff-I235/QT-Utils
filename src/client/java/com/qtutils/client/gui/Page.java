package com.qtutils.client.gui;

import com.qtutils.client.gui.model.SearchMatcher;

import java.util.ArrayList;
import java.util.List;

/**
 * One page of the settings window: a feature's settings, a part of them, or the Theme page. The
 * sidebar lists pages under their group, and under a subgroup inside it when they have one.
 */
abstract class Page {

    /**
     * Returns an id that stays the same when the window is rebuilt.
     *
     * @return the id
     */
    abstract String key();

    /**
     * Returns the page title.
     *
     * @return the title
     */
    abstract String title();

    /**
     * Returns the line under the title.
     *
     * @return the description, possibly empty
     */
    abstract String description();

    /**
     * Returns the sidebar group the page sits under.
     *
     * @return the group name, or an empty text to sit above the groups without a heading
     */
    abstract String group();

    /**
     * Returns the subgroup the page sits under inside its group, such as Golem.
     *
     * @return the subgroup, or {@code null} to sit straight under the group
     */
    String subgroup() {
        return null;
    }

    /**
     * Tells whether the page's name gets the [AYOR] tag, in the sidebar and above the rows.
     *
     * @return {@code true} for a page of a use-at-your-own-risk feature
     */
    boolean risky() {
        return false;
    }

    /**
     * Returns every row of the page, in order.
     *
     * @return the rows
     */
    abstract List<Row> rows();

    /**
     * Tells whether the window draws the page title and description above the rows. A page that
     * draws its own heading says no.
     *
     * @return {@code true} to draw the header
     */
    boolean showHeader() {
        return true;
    }

    /**
     * Tells whether the sidebar should show the page as switched off.
     *
     * @return {@code true} to dim it
     */
    boolean isDimmed() {
        return false;
    }

    /**
     * Tells whether the page fits what was typed in the search box.
     *
     * @param query the search text
     * @return {@code true} if the page or any of its rows matches
     */
    boolean matches(String query) {
        if (pageMatches(query)) return true;
        for (Row row : rows()) {
            if (rowMatches(row, query)) return true;
        }
        return false;
    }

    /**
     * Returns the rows to show for a search. A page that matches as a whole shows every row;
     * otherwise only the rows that match.
     *
     * @param query the search text
     * @return the rows to show
     */
    List<Row> visibleRows(String query) {
        if (pageMatches(query)) return rows();
        List<Row> shown = new ArrayList<>();
        for (Row row : rows()) {
            if (rowMatches(row, query)) shown.add(row);
        }
        return shown;
    }

    //A row counts together with where it is, so "golem arrows" finds the arrows on the golem's page
    private boolean rowMatches(Row row, String query) {
        String subgroup = subgroup();
        return SearchMatcher.matches(query, row.name(), row.description(), title(), group(), subgroup == null ? "" : subgroup);
    }

    private boolean pageMatches(String query) {
        String subgroup = subgroup();
        return SearchMatcher.matches(query, title(), description(), group(), subgroup == null ? "" : subgroup);
    }
}

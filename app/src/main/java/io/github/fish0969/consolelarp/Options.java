package io.github.fish0969.consolelarp;

import java.util.ArrayList;
import java.util.List;

/**
 * What can be done with the chosen app when OK is held: it gets another place, or all apps get another order.
 * Every style draws this in its own way, here is only what the buttons do.
 */
final class Options {

    static final int MOVE = 0, FIRST = 1, LAST_OPENED = 2, NAMES = 3, OWN = 4;
    private static final int[] WORDS = {R.string.option_move, R.string.option_first, R.string.order_last, R.string.order_names, R.string.order_own};

    private final Menu menu;
    /** The one that it is about, also while this goes away and something else is chosen already. */
    Apps.Item app;
    /** The ones that there are for this app. */
    final List<Integer> rows = new ArrayList<>();
    int chosen;
    /** Where the light is on its way to the chosen one, and how much of everything is seen, from 0 to 1. */
    float position, seen;
    /** Left and right move the app now. The others still have this far to go to their new places, from 1 or -1 to 0. */
    boolean carrying;
    float carried;
    private boolean open;

    Options(Menu menu) {
        this.menu = menu;
    }

    boolean isOpen() {
        return open || carrying;
    }

    void show() {
        app = menu.chosen();
        rows.clear();
        if (menu.canCarry()) rows.add(MOVE);
        for (int row = FIRST; row <= OWN; row++) rows.add(row);
        chosen = 0;
        position = 0;
        carrying = false;
        open = true;
        menu.changed(name(0));
    }

    /** @return false when nothing is open, then the button belongs to the menu */
    boolean go(int x, int y) {
        if (!open && !carrying) return false;
        if (carrying) {
            if (x != 0) menu.carry(x);
        } else if (x != 0) {
            back();
        } else if (chosen + y >= 0 && chosen + y < rows.size()) {
            chosen += y;
            menu.changed(name(chosen));
        }
        return true;
    }

    boolean press() {
        if (!open) return back();
        open = false;
        menu.arrange(rows.get(chosen));
        return true;
    }

    /** Closes it, or lets go of the app. */
    boolean back() {
        if (!open && !carrying) return false;
        open = carrying = false;
        menu.changed(menu.chosen().name);
        return true;
    }

    /** The apps were loaded again, so this does not belong to one of them any more. */
    void close() {
        open = carrying = false;
        seen = carried = 0;
    }

    boolean animate(float seconds) {
        seen = Motion.approach(seen, open ? 1 : 0, seconds);
        position = Motion.approach(position, chosen, seconds);
        carried = Motion.approach(carried, 0, seconds);
        return seen != (open ? 1 : 0) || position != chosen || carried != 0;
    }

    String name(int row) {
        return menu.getContext().getString(WORDS[rows.get(row)]);
    }

    /** How far down a row is. The orders have a line with their title above them. */
    float down(float row, float high, float title) {
        return row * high + title * Math.min(1, Math.max(0, row - rows.indexOf(LAST_OPENED) + 1));
    }

    /** The order that is used now has a mark. */
    boolean isMarked(int row) {
        return rows.get(row) == LAST_OPENED + menu.facts.order;
    }
}

package io.github.micaui.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;
import org.junit.jupiter.api.Test;

class LayoutTest {
    @Test
    void growRedistributesAfterMaximaAndAccountsForPaddingAndGap() {
        var frame = arrange(UI.row("root").width(51).padding(2).gap(2).children(
                UI.button("a", "A").width(10).maxWidth(12).grow(1),
                UI.button("b", "B").width(10).grow(1),
                UI.button("c", "C").width(10).grow(1)));
        Rect a = frame.view("a").bounds();
        Rect b = frame.view("b").bounds();
        Rect c = frame.view("c").bounds();
        assertEquals(List.of(12, 16, 15), List.of(a.width(), b.width(), c.width()));
        assertEquals(a.right() + 2, b.x());
        assertEquals(b.right() + 2, c.x());
        assertEquals(frame.view("root").bounds().right() - 2, c.right());
    }

    @Test
    void remainderFollowsWeightsAndBreaksTiesInChildOrder() {
        var row = UI.row("root").width(22).children(
                UI.button("a", "A").width(10).grow(1), UI.button("b", "B").width(10).grow(4));
        var weighted = arrange(row);
        assertEquals(10, weighted.view("a").bounds().width());
        assertEquals(12, weighted.view("b").bounds().width());

        var tied = arrange(UI.row("root").width(21).children(
                UI.button("a", "A").width(10).grow(1), UI.button("b", "B").width(10).grow(1)));
        assertEquals(11, tied.view("a").bounds().width());
        assertEquals(10, tied.view("b").bounds().width());
    }

    @Test
    void columnShrinkHonorsMinimumAndRedistributesRemainingDeficit() {
        var frame = arrange(UI.column("root").height(32).padding(2).gap(1).children(
                UI.button("a", "A").height(20).minHeight(16).shrink(1),
                UI.button("b", "B").height(20).minHeight(8).shrink(1)));
        Rect a = frame.view("a").bounds();
        Rect b = frame.view("b").bounds();
        assertEquals(16, a.height());
        assertEquals(11, b.height());
        assertEquals(a.bottom() + 1, b.y());
        assertEquals(frame.view("root").bounds().bottom() - 2, b.bottom());
    }

    @Test
    void gridUsesLargestChildPerTrackAndKeepsTheShortFinalRow() {
        var frame = arrange(UI.grid("root", 2).padding(1).gap(3).children(
                UI.label("a", "A").width(8).height(6),
                UI.label("b", "B").width(12).height(14),
                UI.label("c", "C").width(20).height(9)));
        Rect grid = frame.view("root").bounds();
        Rect a = frame.view("a").bounds();
        assertEquals(37, grid.width());
        assertEquals(28, grid.height());
        assertEquals(new Rect(a.x() + 23, a.y(), 12, 14), frame.view("b").bounds());
        assertEquals(new Rect(a.x(), a.y() + 17, 20, 9), frame.view("c").bounds());
    }

    @Test
    void clippedSlotRetainsItsDimensionsButLosesInput() {
        var frame = arrange(UI.column("root").maxWidth(12).children(UI.slot("slot", 0)));
        var slot = frame.view("slot");
        assertEquals(18, slot.bounds().width());
        assertEquals(12, slot.clip().width());
        assertFalse(slot.visible());
        assertNull(frame.slotAt(slot.bounds().x() + 1, slot.bounds().y() + 1));
        assertThrows(IllegalArgumentException.class, () -> UI.slot("bad", 1).width(12).build());
    }

    private static UiSession.Frame arrange(UI.Builder root) {
        var session = new UiSession(List.of(new UiSession.Window("main", "", root.build(), 0, 0, false)),
                String::length);
        session.resize(160, 120);
        return session.frame();
    }
}

package io.github.micaui.core;

import java.util.List;
import java.util.function.ToIntFunction;

/** Shared fixture layout. Slot order is part of the demo menu contract. */
public final class WasherUi {
    public static final int INPUT = 0;
    public static final int OUTPUT = 1;
    public static final int SERVICE = 2;
    public static final int PLAYER_START = 3;
    public static final int PLAYER_END = PLAYER_START + 36;
    public static final String SERVICE_WINDOW = "service";
    public static final String INFO_WINDOW = "info";
    public static final String DIALOG_WINDOW = "dialog";
    public static final String POPUP_WINDOW = "popup";

    private WasherUi() {}

    public static UiSession open(ToIntFunction<String> textWidth) {
        var main = UI.panel("washer").padding(8).gap(6)
                .children(UI.label("title", "Ore Washer"),
                        UI.row("machine").gap(7).children(UI.slot("input", INPUT),
                                UI.progressArrow("progress"), UI.slot("output", OUTPUT)),
                        UI.row("actions").gap(5).children(UI.button("show-service", "Service"),
                                UI.button("show-info", "Info")),
                        UI.row("more-actions").gap(5).children(UI.button("show-dialog", "Dialog"),
                                UI.button("show-popup", "Menu")),
                        UI.label("inventory-label", "Inventory"), UI.playerInventory(PLAYER_START))
                .build();
        var service = UI.panel("service-body").padding(6).gap(4)
                .children(UI.label("service-label", "Service slot"), UI.slot("service-slot", SERVICE))
                .build();
        var info = UI.panel("info-body").padding(6).children(UI.label("info-label", "Preview machine"))
                .build();
        var dialog = UI.panel("dialog-body").padding(6).gap(4).children(
                UI.label("dialog-label", "Modal window"), UI.button("dialog-menu", "Menu"),
                UI.button("close-dialog", "Close")).build();
        var popup = UI.panel("popup-body").padding(6).children(UI.button("close-popup", "Done")).build();
        var sideTab = UI.panel("side-tab-body").padding(2).children(UI.button("side-service", "S")).build();

        UiSession session = new UiSession(List.of(
                new UiSession.Window("main", "", main, 0, 0, false),
                UiSession.Window.sideTab("side-tab", sideTab, 178, 10),
                new UiSession.Window(SERVICE_WINDOW, "Service", service, 0, 4, true),
                new UiSession.Window(INFO_WINDOW, "Info", info, 119, 10, true),
                new UiSession.Window(DIALOG_WINDOW, "Dialog", dialog, 50, 20, true, true),
                new UiSession.Window(POPUP_WINDOW, "Menu", popup, 100, 45, true, false, true)), textWidth);
        session.configureWindow(SERVICE_WINDOW, true, true);
        return session;
    }

    public static void action(UiSession session, String widgetId) {
        switch (widgetId) {
            case "show-service", "side-service" -> session.toggle(SERVICE_WINDOW);
            case "show-info" -> session.toggle(INFO_WINDOW);
            case "show-dialog", "close-dialog" -> session.toggle(DIALOG_WINDOW);
            case "show-popup", "dialog-menu", "close-popup" -> session.toggle(POPUP_WINDOW);
            default -> throw new IllegalArgumentException("Unknown action: " + widgetId);
        }
    }
}

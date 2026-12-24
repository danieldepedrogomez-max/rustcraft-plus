package com.rustcraft.ui.menu;

import java.util.List;

/**
 * Centralized slot layout definitions for every RustCraft+ GUI menu.
 * Pure Java constants so unit tests (MenuLayoutTest) can guarantee
 * zero overlapping slots and valid inventory bounds.
 */
public final class MenuLayout {
    private MenuLayout() {}

    // Main Clan Menu (54 slots)
    public static final int MAIN_SIZE = 54;
    public static final int MAIN_BANNER = 4;
    public static final int MAIN_INFO = 10;
    public static final int MAIN_MEMBERS = 12;
    public static final int MAIN_ROLES = 14;
    public static final int MAIN_MAINTENANCE = 16;
    public static final int MAIN_TREASURY = 19;
    public static final int MAIN_SHOP = 21;
    public static final int MAIN_UPGRADES = 23;
    public static final int MAIN_WAR = 25;
    public static final int MAIN_TASKS = 29;
    public static final int MAIN_BOARD = 31;
    public static final int MAIN_SETTINGS = 33;
    public static final int MAIN_DRAGON_EGG = 34;
    public static final int MAIN_TP = 48;
    public static final int MAIN_CLOSE = 49;
    public static final int MAIN_HELP = 50;

    public static List<Integer> mainInteractiveSlots() {
        return List.of(
                MAIN_BANNER,
                MAIN_INFO, MAIN_MEMBERS, MAIN_ROLES, MAIN_MAINTENANCE,
                MAIN_TREASURY, MAIN_SHOP, MAIN_UPGRADES, MAIN_WAR,
                MAIN_TASKS, MAIN_BOARD, MAIN_SETTINGS, MAIN_DRAGON_EGG,
                MAIN_TP, MAIN_CLOSE, MAIN_HELP
        );
    }

    // No-Clan Menu (27 slots)
    public static final int NOCLAN_SIZE = 27;
    public static final int NOCLAN_CREATE_HINT = 11;
    public static final int NOCLAN_INVITES_START = 13;
    public static final int NOCLAN_INVITES_END = 16;
    public static final int NOCLAN_CLOSE = 22;

    // Info Menu (27 slots)
    public static final int INFO_SIZE = 27;
    public static final int INFO_LEVEL = 10;
    public static final int INFO_COMBAT = 12;
    public static final int INFO_ECONOMY = 14;
    public static final int INFO_TERRITORY = 16;
    public static final int INFO_BACK = 22;

    public static List<Integer> infoInteractiveSlots() {
        return List.of(INFO_LEVEL, INFO_COMBAT, INFO_ECONOMY, INFO_TERRITORY, INFO_BACK);
    }

    // Treasury Menu (27 slots: Withdraw on LEFT [10k <- 1k <- 100], Deposit on RIGHT [100 -> 1k -> 10k])
    public static final int TREASURY_SIZE = 27;
    public static final int TREASURY_SUMMARY = 4;
    public static final int TREASURY_WD_10K = 10;
    public static final int TREASURY_WD_1K = 11;
    public static final int TREASURY_WD_100 = 12;
    public static final int TREASURY_CENTER_DIVIDER = 13;
    public static final int TREASURY_DEP_100 = 14;
    public static final int TREASURY_DEP_1K = 15;
    public static final int TREASURY_DEP_10K = 16;
    public static final int TREASURY_WD_CUSTOM = 20;
    public static final int TREASURY_BACK = 22;
    public static final int TREASURY_DEP_CUSTOM = 24;

    public static List<Integer> treasuryInteractiveSlots() {
        return List.of(
                TREASURY_SUMMARY,
                TREASURY_WD_10K, TREASURY_WD_1K, TREASURY_WD_100, TREASURY_WD_CUSTOM,
                TREASURY_DEP_100, TREASURY_DEP_1K, TREASURY_DEP_10K, TREASURY_DEP_CUSTOM,
                TREASURY_BACK
        );
    }

    // Settings Menu (27 slots)
    public static final int SETTINGS_SIZE = 27;
    public static final int SETTINGS_CHAT_MODE = 11;
    public static final int SETTINGS_HUD_TOGGLE = 13;
    public static final int SETTINGS_BORDER = 15;
    public static final int SETTINGS_DISBAND = 26;
    public static final int SETTINGS_BACK = 22;

    public static List<Integer> settingsInteractiveSlots() {
        return List.of(SETTINGS_CHAT_MODE, SETTINGS_HUD_TOGGLE, SETTINGS_BORDER, SETTINGS_BACK, SETTINGS_DISBAND);
    }

    // Confirm Menu (27 slots)
    public static final int CONFIRM_SIZE = 27;
    public static final int CONFIRM_SUMMARY = 13;
    public static final List<Integer> CONFIRM_ACCEPT_SLOTS = List.of(10, 11, 12);
    public static final List<Integer> CONFIRM_CANCEL_SLOTS = List.of(14, 15, 16);

    // Maintenance Menu (54 slots)
    public static final int MAINT_SIZE = 54;
    public static final int MAINT_CLOCK = 4;
    public static final int MAINT_BORDER_BTN = 48;
    public static final int MAINT_BACK = 49;

    // Members / War / Action Menus
    public static final int LIST_SIZE = 54;
    public static final int LIST_BACK = 49;
    public static final int MEMBER_ACTION_SIZE = 27;
    public static final int MEMBER_ACTION_HEAD = 4;
    public static final int MEMBER_ACTION_KICK = 11;
    public static final int MEMBER_ACTION_LEAD = 15;
    public static final int MEMBER_ACTION_BACK = 22;
}

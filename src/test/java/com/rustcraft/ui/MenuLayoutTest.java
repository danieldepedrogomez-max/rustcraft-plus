package com.rustcraft.ui;

import com.rustcraft.ui.menu.MenuLayout;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;

class MenuLayoutTest {

    @Test
    void mainMenuSlotsDoNotOverlapAndStayInBounds() {
        assertValidSlots(MenuLayout.MAIN_SIZE, MenuLayout.mainInteractiveSlots());
    }

    @Test
    void infoMenuSlotsDoNotOverlapAndStayInBounds() {
        assertValidSlots(MenuLayout.INFO_SIZE, MenuLayout.infoInteractiveSlots());
    }

    @Test
    void treasuryMenuSlotsDoNotOverlapAndStayInBounds() {
        assertValidSlots(MenuLayout.TREASURY_SIZE, MenuLayout.treasuryInteractiveSlots());
    }

    @Test
    void settingsMenuSlotsDoNotOverlapAndStayInBounds() {
        assertValidSlots(MenuLayout.SETTINGS_SIZE, MenuLayout.settingsInteractiveSlots());
    }

    @Test
    void confirmMenuSlotsDoNotOverlapAndStayInBounds() {
        List<Integer> all = new ArrayList<>();
        all.add(MenuLayout.CONFIRM_SUMMARY);
        all.addAll(MenuLayout.CONFIRM_ACCEPT_SLOTS);
        all.addAll(MenuLayout.CONFIRM_CANCEL_SLOTS);
        assertValidSlots(MenuLayout.CONFIRM_SIZE, all);
    }

    private void assertValidSlots(int inventorySize, List<Integer> slots) {
        assertThat(inventorySize % 9).isZero();
        Set<Integer> unique = new HashSet<>(slots);
        assertThat(unique).as("No duplicate/overlapping GUI slots allowed").hasSameSizeAs(slots);
        for (int slot : slots) {
            assertThat(slot).isGreaterThanOrEqualTo(0).isLessThan(inventorySize);
        }
    }
}

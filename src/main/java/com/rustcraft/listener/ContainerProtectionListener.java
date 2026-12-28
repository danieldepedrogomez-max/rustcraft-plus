package com.rustcraft.listener;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ContainerLock;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.LandmineService;
import com.rustcraft.service.LockService;
import com.rustcraft.service.ProtectionService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.service.SpecialItemService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Container;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;

public class ContainerProtectionListener implements Listener {
    private final ProtectionService protectionService;
    private final LockService lockService;
    private final LandmineService landmineService;
    private final ClanService clanService;
    private final ResupplyService resupplyService;
    private final SpecialItemService specialItemService;

    public ContainerProtectionListener(ProtectionService protectionService, LockService lockService,
                                       LandmineService landmineService, ClanService clanService,
                                       ResupplyService resupplyService, SpecialItemService specialItemService) {
        this.protectionService = protectionService;
        this.lockService = lockService;
        this.landmineService = landmineService;
        this.clanService = clanService;
        this.resupplyService = resupplyService;
        this.specialItemService = specialItemService;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK || event.getHand() != EquipmentSlot.HAND) {
            return;
        }

        Block clicked = event.getClickedBlock();
        if (clicked == null) return;
        Player player = event.getPlayer();

        // Shift + Right-Click with empty hand:
        // 1) Disarms an allied Landmine on/above the block & refunds it
        // 2) Removes a Padlock on a container/door & refunds it
        if (player.isSneaking() && player.getInventory().getItemInMainHand().getType() == Material.AIR) {
            if (landmineService != null && landmineService.tryDisarmNear(player, clicked.getLocation())) {
                event.setCancelled(true);
                if (specialItemService != null) {
                    giveOrDrop(player, specialItemService.createLandmine());
                }
                return;
            }
            if (lockService != null && LockService.isLockable(clicked) && lockService.getLock(clicked.getLocation()) != null) {
                event.setCancelled(true);
                if (lockService.removeLockByPlayer(player, clicked) && specialItemService != null) {
                    giveOrDrop(player, specialItemService.createClanLock());
                }
                return;
            }
        }

        // Upper half (BARRIER hitbox) of the 2-block-tall Clan Tool Cupboard: forward right-click to the Barrel below!
        if (clanService != null && clanService.isClanChestTop(clicked.getLocation())) {
            event.setCancelled(true);
            Block bottomBarrel = clicked.getRelative(BlockFace.DOWN);
            if (!protectionService.canInteractContainer(player, bottomBarrel)) {
                return;
            }
            if (bottomBarrel.getState() instanceof Container container) {
                player.openInventory(container.getInventory());
            }
            return;
        }

        // Check containers (chests, barrels, shulkers)
        if (isContainer(clicked.getType())) {
            if (!protectionService.canInteractContainer(player, clicked)) {
                event.setCancelled(true);
            }
            return;
        }

        // Check locked doors / trapdoors / gates
        if (lockService != null && LockService.isLockable(clicked)) {
            ContainerLock lock = lockService.getLock(clicked.getLocation());
            if (lock != null && !lockService.canAccess(player, lock)) {
                event.setCancelled(true);
                protectionService.canInteractContainer(player, clicked); // sends lock-access-denied message
            }
        }
    }

    /**
     * Prevents hoppers / hopper minecarts from extracting items out of padlocked containers or the Clan Barrel.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopperMove(org.bukkit.event.inventory.InventoryMoveItemEvent event) {
        Location srcLoc = event.getSource().getLocation();
        if (srcLoc == null) return;
        if (clanService != null && clanService.isClanChest(srcLoc)) {
            event.setCancelled(true);
            return;
        }
        if (lockService != null && lockService.getLock(srcLoc) != null) {
            event.setCancelled(true);
        }
    }

    /**
     * Prevents redstone signals (levers, pressure plates, buttons, observers) from opening locked doors/trapdoors/gates.
     */
    @EventHandler(priority = EventPriority.HIGH)
    public void onRedstoneLockedDoor(org.bukkit.event.block.BlockRedstoneEvent event) {
        if (lockService == null || event.getNewCurrent() == event.getOldCurrent()) return;
        Block b = event.getBlock();
        if (LockService.isLockable(b) && lockService.getLock(b.getLocation()) != null) {
            event.setNewCurrent(event.getOldCurrent());
        }
    }

    private void giveOrDrop(Player player, ItemStack stack) {
        if (stack == null) return;
        for (ItemStack extra : player.getInventory().addItem(stack).values()) {
            player.getWorld().dropItemNaturally(player.getLocation(), extra);
        }
    }

    /**
     * Immediately recalculates full protection duration from ALL materials inside the Clan Barrel
     * the moment a clan member closes the barrel (live Rust TC feedback!).
     */
    @EventHandler(priority = EventPriority.MONITOR)
    public void onBarrelClose(InventoryCloseEvent event) {
        if (resupplyService == null || clanService == null) return;
        Location loc = event.getInventory().getLocation();
        if (loc == null) return;
        if (clanService.isClanChest(loc)) {
            Clan clan = clanService.getClanAtLocation(loc);
            if (clan != null) {
                resupplyService.recalculateTotalCoverage(clan, true);
            }
        }
    }

    private boolean isContainer(Material type) {
        return type == Material.CHEST
                || type == Material.TRAPPED_CHEST
                || type == Material.BARREL
                || type == Material.SHULKER_BOX
                || type.name().endsWith("_SHULKER_BOX")
                || type == Material.FURNACE
                || type == Material.BLAST_FURNACE
                || type == Material.SMOKER
                || type == Material.HOPPER
                || type == Material.DISPENSER
                || type == Material.DROPPER
                || type == Material.BREWING_STAND
                || type == Material.CRAFTER
                || type == Material.DECORATED_POT
                || type == Material.CHISELED_BOOKSHELF
                || type == Material.LECTERN;
    }
}

package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ClanPermission;
import com.rustcraft.domain.model.ContainerLock;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.HudService;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.block.Block;
import org.bukkit.block.Container;
import org.bukkit.block.DoubleChest;
import org.bukkit.block.data.Openable;
import org.bukkit.entity.Player;
import org.bukkit.inventory.InventoryHolder;

import java.util.*;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Rust-style Padlock service for chests, barrels, shulkers, and doors inside clan territories.
 * Unlocked containers can be raided by enemies (Rust-style); locked containers restrict access
 * exclusively to authorized clan members (OPEN_LOCKED_CHESTS) until removed or blown up with C4.
 */
public class LockService {
    private final ClanService clanService;
    private final LocalizationService localizationService;
    private final SqliteClanRepository repository;

    private final Map<String, ContainerLock> locks = new ConcurrentHashMap<>();
    private HudService hudService;
    private BlockVisualService blockVisualService;

    public LockService(ClanService clanService, LocalizationService localizationService, SqliteClanRepository repository) {
        this.clanService = clanService;
        this.localizationService = localizationService;
        this.repository = repository;
    }

    public void setHudService(HudService hudService) { this.hudService = hudService; }
    public void setBlockVisualService(BlockVisualService blockVisualService) { this.blockVisualService = blockVisualService; }

    public void initialize() {
        locks.clear();
        List<ContainerLock> loaded = repository.loadAllLocks().join();
        if (loaded != null) {
            for (ContainerLock l : loaded) {
                locks.put(l.key(), l);
            }
        }
    }

    public static boolean isLockable(Block block) {
        if (block == null) return false;
        Material type = block.getType();
        if (type == Material.CHEST || type == Material.TRAPPED_CHEST || type == Material.BARREL
                || type == Material.SHULKER_BOX || type.name().endsWith("_SHULKER_BOX")) {
            return true;
        }
        return block.getBlockData() instanceof Openable && (type.name().endsWith("_DOOR") || type.name().endsWith("_TRAPDOOR") || type.name().endsWith("_GATE"));
    }

    public ContainerLock getLock(Location loc) {
        if (loc == null || loc.getWorld() == null) return null;
        ContainerLock direct = locks.get(ContainerLock.keyFor(loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ()));
        if (direct != null) return direct;

        Block b = loc.getBlock();
        if (!isLockable(b)) return null;

        Material type = b.getType();
        // Handle double chests: check the sibling half as well
        if ((type == Material.CHEST || type == Material.TRAPPED_CHEST) && b.getState() instanceof Container c) {
            InventoryHolder holder = c.getInventory().getHolder();
            if (holder instanceof DoubleChest dc) {
                if (dc.getLeftSide() instanceof Container left) {
                    Location ll = left.getLocation();
                    ContainerLock found = locks.get(ContainerLock.keyFor(ll.getWorld().getName(), ll.getBlockX(), ll.getBlockY(), ll.getBlockZ()));
                    if (found != null) return found;
                }
                if (dc.getRightSide() instanceof Container right) {
                    Location rl = right.getLocation();
                    ContainerLock found = locks.get(ContainerLock.keyFor(rl.getWorld().getName(), rl.getBlockX(), rl.getBlockY(), rl.getBlockZ()));
                    if (found != null) return found;
                }
            }
        }
        // Handle 2-block tall doors (Bisected): check the sibling UP/DOWN half
        if (type.name().endsWith("_DOOR") && b.getBlockData() instanceof org.bukkit.block.data.Bisected bisected) {
            Block other = bisected.getHalf() == org.bukkit.block.data.Bisected.Half.TOP
                    ? b.getRelative(org.bukkit.block.BlockFace.DOWN)
                    : b.getRelative(org.bukkit.block.BlockFace.UP);
            ContainerLock found = locks.get(ContainerLock.keyFor(other.getWorld().getName(), other.getX(), other.getY(), other.getZ()));
            if (found != null) return found;
        }
        return null;
    }

    public boolean placeLock(Player player, Block target) {
        if (player == null || target == null) return false;
        if (!isLockable(target)) {
            localizationService.sendMessage(player, "lock-invalid-block");
            return false;
        }
        if (clanService.isClanChest(target.getLocation())) {
            localizationService.sendMessage(player, "lock-already-locked");
            return false;
        }
        Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());
        Clan territoryClan = clanService.getClanAtLocation(target.getLocation());
        if (playerClan == null || territoryClan == null || !playerClan.getId().equals(territoryClan.getId())) {
            localizationService.sendMessage(player, "lock-must-be-in-territory");
            return false;
        }
        if (!playerClan.hasPermission(player.getUniqueId(), ClanPermission.PLACE_LOCKS)) {
            localizationService.sendMessage(player, "no-permission");
            return false;
        }
        if (getLock(target.getLocation()) != null) {
            localizationService.sendMessage(player, "lock-already-locked");
            return false;
        }

        Location loc = target.getLocation();
        ContainerLock lock = new ContainerLock(
                loc.getWorld().getName(), loc.getBlockX(), loc.getBlockY(), loc.getBlockZ(),
                playerClan.getId(), player.getUniqueId(), System.currentTimeMillis()
        );
        locks.put(lock.key(), lock);
        repository.saveLock(lock);

        if (hudService != null) hudService.playSoundAt(loc, "lock-click", 1.1f);
        if (blockVisualService != null) blockVisualService.updateLockVisual(lock);
        localizationService.sendMessage(player, "lock-placed");
        return true;
    }

    public boolean removeLockByPlayer(Player player, Block target) {
        if (player == null || target == null) return false;
        ContainerLock lock = getLock(target.getLocation());
        if (lock == null) return false;

        Clan clan = clanService.getClanById(lock.clanId());
        boolean stillMember = clan != null && clan.isMember(player.getUniqueId());
        boolean allowed = (stillMember && lock.ownerUuid().equals(player.getUniqueId()))
                || (clan != null && clan.hasPermission(player.getUniqueId(), ClanPermission.PLACE_LOCKS));
        if (!allowed) {
            localizationService.sendMessage(player, "lock-access-denied");
            return false;
        }

        removeLock(lock);
        if (hudService != null) hudService.playSoundAt(target.getLocation(), "lock-click", 0.8f);
        localizationService.sendMessage(player, "lock-removed");
        return true;
    }

    public void removeLock(ContainerLock lock) {
        if (lock == null) return;
        locks.remove(lock.key());
        repository.deleteLock(lock.world(), lock.x(), lock.y(), lock.z());
        if (blockVisualService != null) blockVisualService.removeLockVisual(lock.key());
    }

    public void removeLocksInRadius(Location center, double radius) {
        if (center == null || center.getWorld() == null) return;
        String w = center.getWorld().getName();
        double rSq = radius * radius;
        for (ContainerLock lock : new ArrayList<>(locks.values())) {
            if (!lock.world().equalsIgnoreCase(w)) continue;
            double dx = (lock.x() + 0.5) - center.getX();
            double dy = (lock.y() + 0.5) - center.getY();
            double dz = (lock.z() + 0.5) - center.getZ();
            if ((dx * dx + dy * dy + dz * dz) <= rSq) {
                removeLock(lock);
            }
        }
    }

    public boolean canAccess(Player player, ContainerLock lock) {
        if (lock == null) return true;
        if (player == null) return false;
        Clan clan = clanService.getClanById(lock.clanId());
        if (clan == null) {
            removeLock(lock);
            return true;
        }
        if (!clan.isMember(player.getUniqueId())) {
            return false;
        }
        if (lock.ownerUuid().equals(player.getUniqueId())) return true;
        return clan.hasPermission(player.getUniqueId(), ClanPermission.OPEN_LOCKED_CHESTS);
    }

    public void purgeClan(UUID clanId) {
        if (clanId == null) return;
        for (ContainerLock lock : new ArrayList<>(locks.values())) {
            if (clanId.equals(lock.clanId())) {
                removeLock(lock);
            }
        }
    }

    public Collection<ContainerLock> getAllLocks() {
        return Collections.unmodifiableCollection(locks.values());
    }
}

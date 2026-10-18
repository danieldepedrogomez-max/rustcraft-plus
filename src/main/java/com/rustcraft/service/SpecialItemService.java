package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.NamedTextColor;
import net.kyori.adventure.text.format.TextDecoration;
import org.bukkit.*;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;

import java.io.File;
import java.io.FileWriter;
import java.io.IOException;
import java.io.PrintWriter;
import java.text.SimpleDateFormat;
import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SpecialItemService implements Listener {
    private final JavaPlugin plugin;
    private final ClanService clanService;
    private final ProtectionService protectionService;
    private final LocalizationService localizationService;
    private final Logger logger;

    private final NamespacedKey specialIdKey;
    private final NamespacedKey instanceUuidKey;

    // Anti-duplication register: tracked instance UUIDs
    private final Set<String> registeredInstances = ConcurrentHashMap.newKeySet();

    // Cooldowns: playerUuid_itemType -> lastUseMillis
    private final Map<String, Long> itemCooldowns = new ConcurrentHashMap<>();

    // Rate-limiting for suspicious activity log to prevent disk flood from hoppers
    private final Map<String, Long> logThrottle = new ConcurrentHashMap<>();
    private final Object fileWriteLock = new Object();
    private File suspiciousLogFile;

    public SpecialItemService(JavaPlugin plugin, ClanService clanService, ProtectionService protectionService, LocalizationService localizationService) {
        this.plugin = plugin;
        this.clanService = clanService;
        this.protectionService = protectionService;
        this.localizationService = localizationService;
        this.logger = plugin.getLogger();
        this.specialIdKey = new NamespacedKey(plugin, "rc_special_id");
        this.instanceUuidKey = new NamespacedKey(plugin, "rc_special_uuid");

        initSuspiciousLog();
    }

    // Legacy constructor for backwards compatibility with tests if needed
    public SpecialItemService(JavaPlugin plugin, ClanService clanService) {
        this(plugin, clanService, null, null);
    }

    private void initSuspiciousLog() {
        File dataDir = plugin.getDataFolder();
        if (!dataDir.exists()) {
            dataDir.mkdirs();
        }
        this.suspiciousLogFile = new File(dataDir, "suspicious_activity.log");
    }

    /**
     * Asynchronous, rate-limited suspicious activity logger.
     * Never performs synchronous file I/O on the main server thread.
     */
    public void logSuspicious(String message) {
        long now = System.currentTimeMillis();
        Long lastLogged = logThrottle.get(message);
        if (lastLogged != null && (now - lastLogged) < 10000L) {
            return; // Throttled (max once per 10s per unique event)
        }
        logThrottle.put(message, now);

        logger.warning("[ANTI-EXPLOIT] " + message);
        File targetFile = this.suspiciousLogFile;
        if (targetFile == null) return;

        CompletableFuture.runAsync(() -> {
            synchronized (fileWriteLock) {
                try (PrintWriter writer = new PrintWriter(new FileWriter(targetFile, true))) {
                    String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date(now));
                    writer.println("[" + time + "] " + message);
                } catch (IOException e) {
                    logger.log(Level.WARNING, "Failed to write to suspicious_activity.log", e);
                }
            }
        });
    }

    private void stampSpecialMeta(ItemMeta meta, String specialId) {
        String uuid = UUID.randomUUID().toString();
        meta.setMaxStackSize(1);
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, specialId);
        meta.getPersistentDataContainer().set(instanceUuidKey, PersistentDataType.STRING, uuid);
        registeredInstances.add(uuid);
    }

    // 1. C4 EXPLOSIVE
    public ItemStack createC4Explosive() {
        ItemStack item = new ItemStack(Material.TNT, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("C4 Explosivo Militar", NamedTextColor.RED, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Explosivo de demolición de alta potencia.", NamedTextColor.GRAY),
                Component.text("Detonación retardada tras ser colocado.", NamedTextColor.DARK_RED)
        ));
        stampSpecialMeta(meta, "C4_EXPLOSIVE");
        item.setItemMeta(meta);
        return item;
    }

    // 2. ADVANCED KEY
    public ItemStack createAdvancedKey() {
        ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Llave de Cofre Avanzado", NamedTextColor.GOLD, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Abre cofres avanzados en estructuras militares.", NamedTextColor.YELLOW)
        ));
        stampSpecialMeta(meta, "ADVANCED_KEY");
        item.setItemMeta(meta);
        return item;
    }

    // 3. CLAN BANNER
    public ItemStack createClanBanner(String clanName) {
        ItemStack item = new ItemStack(Material.RED_BANNER, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Estandarte Sagrado: " + clanName, NamedTextColor.DARK_AQUA, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Clic derecho: Otorga Regeneración II a aliados cercanos.", NamedTextColor.AQUA)
        ));
        stampSpecialMeta(meta, "CLAN_BANNER");
        item.setItemMeta(meta);
        return item;
    }

    // 4. RELIC BERSERK
    public ItemStack createRelicBerserk() {
        ItemStack item = new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Reliquia del Berserk", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Pasivo: Otorga Fuerza II y Velocidad en combate.", NamedTextColor.LIGHT_PURPLE)
        ));
        stampSpecialMeta(meta, "RELIC_BERSERK");
        item.setItemMeta(meta);
        return item;
    }

    // 5. DRAGON EGG CORE
    public ItemStack createDragonEggCore() {
        ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA, 1);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Núcleo del Dragón", NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Recompensa del Huevo del Dragón.", NamedTextColor.GRAY),
                Component.text("Clic derecho: Escudo místico (Resistencia II y Absorción).", NamedTextColor.DARK_PURPLE)
        ));
        stampSpecialMeta(meta, "DRAGON_EGG_CORE");
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createByType(String type, String clanName) {
        return switch (type.toUpperCase()) {
            case "C4", "C4_EXPLOSIVE" -> createC4Explosive();
            case "KEY", "ADVANCED_KEY" -> createAdvancedKey();
            case "BANNER", "CLAN_BANNER" -> createClanBanner(clanName != null ? clanName : "Clan");
            case "BERSERK", "RELIC_BERSERK" -> createRelicBerserk();
            case "CORE", "DRAGON_EGG_CORE" -> createDragonEggCore();
            default -> null;
        };
    }

    public String getSpecialId(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        return pdc.get(specialIdKey, PersistentDataType.STRING);
    }

    public String getInstanceUuid(ItemStack item) {
        if (item == null || !item.hasItemMeta()) return null;
        PersistentDataContainer pdc = item.getItemMeta().getPersistentDataContainer();
        return pdc.get(instanceUuidKey, PersistentDataType.STRING);
    }

    public boolean isSpecialItem(ItemStack item) {
        return getSpecialId(item) != null;
    }

    private boolean checkCooldown(Player player, String itemType, long cooldownSeconds) {
        String key = player.getUniqueId() + "_" + itemType;
        long now = System.currentTimeMillis();
        long expiresAt = itemCooldowns.getOrDefault(key, 0L);
        if (now < expiresAt) {
            long remSeconds = Math.max(1, (expiresAt - now) / 1000L);
            if (localizationService != null) {
                localizationService.sendMessage(player, "special-item-cooldown", "{SECONDS}", String.valueOf(remSeconds));
            }
            return false;
        }
        itemCooldowns.put(key, now + (cooldownSeconds * 1000L));
        return true;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerUseSpecialItem(PlayerInteractEvent event) {
        if (event.getHand() != EquipmentSlot.HAND) return;
        ItemStack item = event.getItem();
        if (item == null) return;

        String specialId = getSpecialId(item);
        if (specialId == null) return;

        Player player = event.getPlayer();

        // Anti-dupe stack check
        if (item.getAmount() > 1) {
            logSuspicious("Jugador " + player.getName() + " tenía un stack mayor a 1 de objeto especial " + specialId + " (UUID=" + getInstanceUuid(item) + "). Corregido a 1.");
            item.setAmount(1);
        }

        if (specialId.equals("C4_EXPLOSIVE") && event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
            event.setCancelled(true);

            Block targetBlock = event.getClickedBlock().getRelative(event.getBlockFace());
            // Enforce territory raid rules (cannot raid offline clans or Dragon Egg protected bases)
            if (protectionService != null && !protectionService.canPlaceBlock(player, targetBlock, Material.TNT)) {
                return;
            }

            if (!checkCooldown(player, "C4_EXPLOSIVE", 5)) {
                return;
            }

            item.subtract(1);
            Location placeLoc = targetBlock.getLocation().add(0.5, 0, 0.5);
            if (placeLoc.getWorld() != null) {
                TNTPrimed tnt = placeLoc.getWorld().spawn(placeLoc, TNTPrimed.class);
                tnt.setFuseTicks(80); // 4 second fuse
                tnt.setYield(6.0f); // High power C4 explosion
                if (localizationService != null) {
                    localizationService.sendMessage(player, "special-c4-planted");
                }
            }
        } else if (specialId.equals("CLAN_BANNER") && (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            event.setCancelled(true);
            Clan clan = clanService.getClanByPlayer(player.getUniqueId());
            if (clan == null) {
                if (localizationService != null) localizationService.sendMessage(player, "clan-not-in-clan");
                return;
            }
            if (!checkCooldown(player, "CLAN_BANNER", 60)) {
                return;
            }
            for (Player online : Bukkit.getOnlinePlayers()) {
                if (clan.isMember(online.getUniqueId()) && online.getWorld().equals(player.getWorld())
                        && online.getLocation().distanceSquared(player.getLocation()) <= 400) { // 20 blocks radius
                    online.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 200, 1));
                }
            }
            if (localizationService != null) {
                localizationService.sendMessage(player, "special-banner-used");
            }
        } else if (specialId.equals("DRAGON_EGG_CORE") && (event.getAction() == Action.RIGHT_CLICK_AIR || event.getAction() == Action.RIGHT_CLICK_BLOCK)) {
            event.setCancelled(true);
            if (!checkCooldown(player, "DRAGON_EGG_CORE", 120)) {
                return;
            }
            player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 300, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 600, 1));
            if (localizationService != null) {
                localizationService.sendMessage(player, "special-core-used");
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBerserkCombat(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player attacker) {
            checkAndApplyBerserk(attacker);
        }
        if (event.getEntity() instanceof Player defender) {
            checkAndApplyBerserk(defender);
        }
    }

    private void checkAndApplyBerserk(Player player) {
        ItemStack mainHand = player.getInventory().getItemInMainHand();
        ItemStack offHand = player.getInventory().getItemInOffHand();

        if ("RELIC_BERSERK".equals(getSpecialId(mainHand)) || "RELIC_BERSERK".equals(getSpecialId(offHand))) {
            String key = player.getUniqueId() + "_RELIC_BERSERK";
            long now = System.currentTimeMillis();
            long expiresAt = itemCooldowns.getOrDefault(key, 0L);
            if (now >= expiresAt) {
                itemCooldowns.put(key, now + 30000L); // 30s cooldown
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 120, 1));
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 120, 0));
                if (localizationService != null) {
                    localizationService.sendMessage(player, "special-berserk-triggered");
                }
            }
        }
    }

    /**
     * Anti-duplication scanner on inventory interaction:
     * Detects cloned items sharing the same instance UUID across open inventories and destroys duplicates.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;

        Set<String> seenUuids = new HashSet<>();
        scanInventoryForDuplicates(player, player.getInventory(), seenUuids);
        Inventory top = event.getView().getTopInventory();
        if (top != null && top != player.getInventory()) {
            scanInventoryForDuplicates(player, top, seenUuids);
        }
    }

    private void scanInventoryForDuplicates(Player actor, Inventory inv, Set<String> seenUuids) {
        ItemStack[] contents = inv.getContents();
        for (int i = 0; i < contents.length; i++) {
            ItemStack item = contents[i];
            if (item == null || !isSpecialItem(item)) continue;

            if (item.getAmount() > 1) {
                logSuspicious("Stack ilegal (>1) de " + getSpecialId(item) + " detectado en inventario de " + actor.getName() + ". Reducido a 1.");
                item.setAmount(1);
            }

            String uuid = getInstanceUuid(item);
            if (uuid != null) {
                if (!seenUuids.add(uuid)) {
                    // Duplicate UUID found! Destroy cloned item
                    inv.setItem(i, null);
                    logSuspicious("Objeto especial duplicado eliminado (" + getSpecialId(item) + ", UUID=" + uuid + ") en posesión de " + actor.getName());
                }
            }
        }
    }

    /**
     * Anti-exploit: Prevent hoppers from illicitly sucking special items across territory boundaries.
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onHopperMoveSpecialItem(InventoryMoveItemEvent event) {
        ItemStack item = event.getItem();
        if (isSpecialItem(item)) {
            Location srcLoc = event.getSource().getLocation();
            Location destLoc = event.getDestination().getLocation();

            if (srcLoc != null && destLoc != null) {
                Clan srcClan = clanService.getClanAtLocation(srcLoc);
                Clan destClan = clanService.getClanAtLocation(destLoc);

                if (srcClan != null && (destClan == null || !srcClan.getId().equals(destClan.getId()))) {
                    event.setCancelled(true);
                    logSuspicious("Intento de transferir objeto especial " + getSpecialId(item) + " fuera del territorio del clan " + srcClan.getName() + " mediante tolva.");
                }
            }
        }
    }
}

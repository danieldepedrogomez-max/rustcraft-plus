package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.Territory;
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
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.player.PlayerInteractEvent;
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
import java.util.concurrent.ConcurrentHashMap;
import java.util.logging.Level;
import java.util.logging.Logger;

public class SpecialItemService implements Listener {
    private final JavaPlugin plugin;
    private final ClanService clanService;
    private final Logger logger;

    private final NamespacedKey specialIdKey;
    private final NamespacedKey instanceUuidKey;

    // Anti-duplication register: tracked instance UUIDs
    private final Set<String> registeredInstances = ConcurrentHashMap.newKeySet();

    // Cooldowns: playerUuid -> lastBerserkUseMillis
    private final Map<UUID, Long> relicCooldowns = new ConcurrentHashMap<>();

    private File suspiciousLogFile;

    public SpecialItemService(JavaPlugin plugin, ClanService clanService) {
        this.plugin = plugin;
        this.clanService = clanService;
        this.logger = plugin.getLogger();
        this.specialIdKey = new NamespacedKey(plugin, "rc_special_id");
        this.instanceUuidKey = new NamespacedKey(plugin, "rc_special_uuid");

        initSuspiciousLog();
    }

    private void initSuspiciousLog() {
        File dataDir = plugin.getDataFolder();
        if (!dataDir.exists()) dataDir.mkdirs();
        this.suspiciousLogFile = new File(dataDir, "suspicious_activity.log");
        if (!suspiciousLogFile.exists()) {
            try {
                suspiciousLogFile.createNewFile();
            } catch (IOException e) {
                logger.log(Level.WARNING, "Could not create suspicious_activity.log", e);
            }
        }
    }

    public void logSuspicious(String message) {
        logger.warning("[ANTI-EXPLOIT] " + message);
        try (PrintWriter writer = new PrintWriter(new FileWriter(suspiciousLogFile, true))) {
            String time = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
            writer.println("[" + time + "] " + message);
        } catch (IOException ignored) {}
    }

    // 1. C4 EXPLOSIVE
    public ItemStack createC4Explosive() {
        ItemStack item = new ItemStack(Material.TNT);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("C4 Explosivo Militar", NamedTextColor.RED, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Explosivo de demolición de alta potencia.", NamedTextColor.GRAY),
                Component.text("Detonación retardada tras ser colocado.", NamedTextColor.DARK_RED)
        ));

        String uuid = UUID.randomUUID().toString();
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, "C4_EXPLOSIVE");
        meta.getPersistentDataContainer().set(instanceUuidKey, PersistentDataType.STRING, uuid);
        registeredInstances.add(uuid);

        item.setItemMeta(meta);
        return item;
    }

    // 2. ADVANCED KEY
    public ItemStack createAdvancedKey() {
        ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Llave de Cofre Avanzado", NamedTextColor.GOLD, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Abre cofres avanzados en estructuras militares.", NamedTextColor.YELLOW)
        ));

        String uuid = UUID.randomUUID().toString();
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, "ADVANCED_KEY");
        meta.getPersistentDataContainer().set(instanceUuidKey, PersistentDataType.STRING, uuid);
        registeredInstances.add(uuid);

        item.setItemMeta(meta);
        return item;
    }

    // 3. CLAN BANNER
    public ItemStack createClanBanner(String clanName) {
        ItemStack item = new ItemStack(Material.RED_BANNER);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Estandarte Sagrado: " + clanName, NamedTextColor.DARK_AQUA, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Otorga Regeneración a miembros en el territorio.", NamedTextColor.AQUA)
        ));

        String uuid = UUID.randomUUID().toString();
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, "CLAN_BANNER");
        meta.getPersistentDataContainer().set(instanceUuidKey, PersistentDataType.STRING, uuid);
        registeredInstances.add(uuid);

        item.setItemMeta(meta);
        return item;
    }

    // 4. RELIC BERSERK
    public ItemStack createRelicBerserk() {
        ItemStack item = new ItemStack(Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Reliquia del Berserk", NamedTextColor.DARK_PURPLE, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Pasivo: Otorga Fuerza II y Velocidad en combate.", NamedTextColor.LIGHT_PURPLE)
        ));

        String uuid = UUID.randomUUID().toString();
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, "RELIC_BERSERK");
        meta.getPersistentDataContainer().set(instanceUuidKey, PersistentDataType.STRING, uuid);
        registeredInstances.add(uuid);

        item.setItemMeta(meta);
        return item;
    }

    // 5. DRAGON EGG CORE
    public ItemStack createDragonEggCore() {
        ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA);
        ItemMeta meta = item.getItemMeta();
        meta.displayName(Component.text("Núcleo del Dragón", NamedTextColor.LIGHT_PURPLE, TextDecoration.BOLD));
        meta.lore(List.of(
                Component.text("Recompensa del Huevo del Dragón.", NamedTextColor.GRAY),
                Component.text("Otorga defensas místicas al clan.", NamedTextColor.DARK_PURPLE)
        ));

        String uuid = UUID.randomUUID().toString();
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, "DRAGON_EGG_CORE");
        meta.getPersistentDataContainer().set(instanceUuidKey, PersistentDataType.STRING, uuid);
        registeredInstances.add(uuid);

        item.setItemMeta(meta);
        return item;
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

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onPlayerUseSpecialItem(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null) return;

        String specialId = getSpecialId(item);
        if (specialId == null) return;

        Player player = event.getPlayer();

        if (specialId.equals("C4_EXPLOSIVE") && event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null) {
            event.setCancelled(true);
            item.subtract(1);

            Location placeLoc = event.getClickedBlock().getRelative(event.getBlockFace()).getLocation().add(0.5, 0, 0.5);
            TNTPrimed tnt = placeLoc.getWorld().spawn(placeLoc, TNTPrimed.class);
            tnt.setFuseTicks(80); // 4 second fuse
            tnt.setYield(6.0f); // Powerful explosion
            player.sendMessage(ChatColor.RED + "¡C4 colocado y armado! Detonación en 4 segundos...");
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
            long now = System.currentTimeMillis();
            long lastUse = relicCooldowns.getOrDefault(player.getUniqueId(), 0L);
            if (now - lastUse >= 30000L) { // 30s cooldown
                relicCooldowns.put(player.getUniqueId(), now);
                player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 120, 1));
                player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 120, 0));
                player.sendMessage(ChatColor.DARK_PURPLE + "¡El poder de la Reliquia del Berserk se ha desatado!");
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
                    // Item moving outside clan territory!
                    event.setCancelled(true);
                    logSuspicious("Intento de transferir objeto especial " + getSpecialId(item) + " fuera del territorio del clan " + srcClan.getName() + " mediante tolva.");
                }
            }
        }
    }
}

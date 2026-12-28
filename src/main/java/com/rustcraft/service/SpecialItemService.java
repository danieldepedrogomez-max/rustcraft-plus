package com.rustcraft.service;

import com.rustcraft.domain.model.Clan;
import com.rustcraft.domain.model.ContainerLock;
import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.CustomModelIds;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.Theme;
import com.rustcraft.ui.WorldEffectsService;
import net.kyori.adventure.text.Component;
import net.kyori.adventure.text.format.TextDecoration;
import net.kyori.adventure.text.minimessage.MiniMessage;
import org.bukkit.*;
import org.bukkit.attribute.Attribute;
import org.bukkit.block.Block;
import org.bukkit.entity.Player;
import org.bukkit.entity.TNTPrimed;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.entity.EntityDamageByEntityEvent;
import org.bukkit.event.entity.EntityDamageEvent;
import org.bukkit.event.inventory.CraftItemEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryMoveItemEvent;
import org.bukkit.event.inventory.PrepareItemCraftEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemFlag;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.ShapedRecipe;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataContainer;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.potion.PotionEffect;
import org.bukkit.potion.PotionEffectType;
import org.bukkit.scheduler.BukkitTask;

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

/**
 * Manages all 11 RustCraft+ special items backed by PersistentDataContainer anti-duplication UUIDs:
 * 1. C4_EXPLOSIVE     2. ADVANCED_KEY    3. CLAN_BANNER      4. RELIC_BERSERK (True Passive!)
 * 5. DRAGON_EGG_CORE  6. MEDICAL_SYRINGE 7. AIRDROP_FLARE    8. LANDMINE
 * 9. RAID_RADAR      10. CLAN_HAMMER    11. CLAN_LOCK
 */
public class SpecialItemService implements Listener {
    private static final MiniMessage MM = MiniMessage.miniMessage();

    private final JavaPlugin plugin;
    private final ClanService clanService;
    private final ProtectionService protectionService;
    private final LocalizationService localizationService;
    private final Logger logger;

    private WorldEffectsService worldEffectsService;
    private BlockVisualService blockVisualService;
    private HudService hudService;
    private LockService lockService;
    private AirdropService airdropService;
    private LandmineService landmineService;
    private ResupplyService resupplyService;

    private final NamespacedKey specialIdKey;
    private final NamespacedKey instanceUuidKey;
    private final List<NamespacedKey> registeredRecipeKeys = new ArrayList<>();
    private final Map<String, Long> itemCooldowns = new ConcurrentHashMap<>();
    private final Map<String, Long> logThrottle = new ConcurrentHashMap<>();
    private final Object fileWriteLock = new Object();
    private File suspiciousLogFile;
    private BukkitTask passiveRelicTask;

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

    public SpecialItemService(JavaPlugin plugin, ClanService clanService) {
        this(plugin, clanService, null, null);
    }

    public void setWorldEffectsService(WorldEffectsService worldEffectsService) { this.worldEffectsService = worldEffectsService; }
    public void setBlockVisualService(BlockVisualService blockVisualService) { this.blockVisualService = blockVisualService; }
    public void setHudService(HudService hudService) { this.hudService = hudService; }
    public void setLockService(LockService lockService) { this.lockService = lockService; }
    public void setAirdropService(AirdropService airdropService) { this.airdropService = airdropService; }
    public void setLandmineService(LandmineService landmineService) { this.landmineService = landmineService; }
    public void setResupplyService(ResupplyService resupplyService) { this.resupplyService = resupplyService; }

    /**
     * Starts lightweight 40-tick (2s) passive ticker for the Berserk Relic and registers
     * balanced survival crafting recipes for RustCraft+ utility/tactical gear.
     */
    public void start() {
        stop();
        registerCraftingRecipes();
        this.passiveRelicTask = Bukkit.getScheduler().runTaskTimer(plugin, () -> {
            for (Player p : Bukkit.getOnlinePlayers()) {
                boolean holdingRelic = "RELIC_BERSERK".equals(getSpecialId(p.getInventory().getItemInOffHand()))
                        || "RELIC_BERSERK".equals(getSpecialId(p.getInventory().getItemInMainHand()));
                if (holdingRelic) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 70, 1, true, false, true));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 70, 0, true, false, true));
                }
                if ("HAZMAT_MASK".equals(getSpecialId(p.getInventory().getHelmet()))) {
                    p.removePotionEffect(PotionEffectType.POISON);
                    p.removePotionEffect(PotionEffectType.WITHER);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false, false));
                }
                // Full Hazmat Suit 4/4 bonus: Speed I + Fire Resistance
                if (hasFullSet(p, "HAZMAT_MASK", "HAZMAT_CHESTPLATE", "HAZMAT_LEGGINGS", "HAZMAT_BOOTS")) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 70, 0, true, false, true));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.FIRE_RESISTANCE, 70, 0, true, false, true));
                }
                // Full Scrap Armor 4/4 bonus: Resistance I
                if (hasFullSet(p, "SCRAP_HELMET", "SCRAP_CHESTPLATE", "SCRAP_LEGGINGS", "SCRAP_BOOTS")) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 70, 0, true, false, true));
                }
            }
        }, 40L, 40L);
    }

    public void stop() {
        if (passiveRelicTask != null) {
            passiveRelicTask.cancel();
            passiveRelicTask = null;
        }
        for (NamespacedKey key : registeredRecipeKeys) {
            Bukkit.removeRecipe(key);
        }
        registeredRecipeKeys.clear();
    }

    private void registerCraftingRecipes() {
        // 1. Armored Padlock (CLAN_LOCK)
        addRecipe("craft_clan_lock", createClanLock(),
                new String[]{" I ", "IHI", " N "},
                Map.of('I', Material.IRON_INGOT, 'H', Material.TRIPWIRE_HOOK, 'N', Material.IRON_NUGGET));

        // 2. Clan Hammer (CLAN_HAMMER)
        addRecipe("craft_clan_hammer", createClanHammer(),
                new String[]{"IBI", " S ", " S "},
                Map.of('I', Material.IRON_INGOT, 'B', Material.BRICK, 'S', Material.STICK));

        // 3. Medical Syringe (MEDICAL_SYRINGE)
        addRecipe("craft_medical_syringe", createMedicalSyringe(),
                new String[]{"  A", " G ", "M  "},
                Map.of('A', Material.AMETHYST_SHARD, 'G', Material.GLASS, 'M', Material.GLISTERING_MELON_SLICE));

        // 4. Tactical Landmine (LANDMINE)
        addRecipe("craft_landmine", createLandmine(),
                new String[]{" R ", "GPG", " I "},
                Map.of('R', Material.REDSTONE, 'G', Material.GUNPOWDER, 'P', Material.HEAVY_WEIGHTED_PRESSURE_PLATE, 'I', Material.IRON_INGOT));

        // 5. Military C4 (C4_EXPLOSIVE)
        addRecipe("craft_c4_explosive", createC4Explosive(),
                new String[]{"RCR", "TTT", "ITI"},
                Map.of('R', Material.REDSTONE, 'C', Material.CLOCK, 'T', Material.TNT, 'I', Material.IRON_INGOT));

        // 6. Sacred Clan Banner (CLAN_BANNER)
        addRecipe("craft_clan_banner", createClanBanner("Clan"),
                new String[]{" G ", "GBG", " A "},
                Map.of('G', Material.GOLD_INGOT, 'B', Material.RED_BANNER, 'A', Material.GOLDEN_APPLE));

        // 7. Dragon Egg Core (DRAGON_EGG_CORE — endgame craftable relic)
        addRecipe("craft_dragon_core", createDragonEggCore(),
                new String[]{"OEO", "EHE", "ONO"},
                Map.of('O', Material.OBSIDIAN, 'E', Material.ENDER_EYE, 'H', Material.HEART_OF_THE_SEA, 'N', Material.NETHER_STAR));

        // 8. Rust Cleaver (RUST_CLEAVER — Phase 5 heavy axe)
        addRecipe("craft_rust_cleaver", createRustCleaver(),
                new String[]{"IC ", "IS ", " S "},
                Map.of('I', Material.IRON_BLOCK, 'C', Material.COPPER_INGOT, 'S', Material.STICK));

        // 9. Scrap Blade (SCRAP_BLADE — Phase 5 fast machete)
        addRecipe("craft_scrap_blade", createScrapBlade(),
                new String[]{"  I", " CI", "S  "},
                Map.of('I', Material.IRON_INGOT, 'C', Material.COPPER_INGOT, 'S', Material.STICK));

        // 10. Riot Shield (RIOT_SHIELD — Phase 5 armored shield)
        addRecipe("craft_riot_shield", createRiotShield(),
                new String[]{"IGI", "ISI", " I "},
                Map.of('I', Material.IRON_INGOT, 'G', Material.GLASS_PANE, 'S', Material.SHIELD));
    }

    private void addRecipe(String keyName, ItemStack result, String[] shape, Map<Character, Material> ingredients) {
        NamespacedKey key = new NamespacedKey(plugin, keyName);
        Bukkit.removeRecipe(key);
        ShapedRecipe recipe = new ShapedRecipe(key, result);
        recipe.shape(shape);
        for (Map.Entry<Character, Material> e : ingredients.entrySet()) {
            recipe.setIngredient(e.getKey(), e.getValue());
        }
        if (Bukkit.addRecipe(recipe)) {
            registeredRecipeKeys.add(key);
        }
    }

    @EventHandler(priority = EventPriority.HIGH)
    public void onPrepareSpecialCraft(PrepareItemCraftEvent event) {
        ItemStack result = event.getInventory().getResult();
        if (result == null) return;
        String specialId = getSpecialId(result);
        if (specialId == null) return;
        String clanName = "Clan";
        if (!event.getViewers().isEmpty() && event.getViewers().get(0) instanceof Player p) {
            Clan c = clanService.getClanByPlayer(p.getUniqueId());
            if (c != null) clanName = c.getName();
        }
        ItemStack fresh = createByType(specialId, clanName);
        if (fresh != null) {
            event.getInventory().setResult(fresh);
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCraftSpecialItem(CraftItemEvent event) {
        ItemStack result = event.getRecipe().getResult();
        String specialId = getSpecialId(result);
        if (specialId == null) return;
        // Prevent shift-click crafting multiple copies sharing a single PDC UUID
        if (event.isShiftClick()) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player p && localizationService != null) {
                localizationService.sendMessage(p, "craft-single-click-only");
            }
            return;
        }
        if (event.getWhoClicked() instanceof Player p) {
            Clan c = clanService.getClanByPlayer(p.getUniqueId());
            ItemStack fresh = createByType(specialId, c != null ? c.getName() : "Clan");
            if (fresh != null) {
                event.setCurrentItem(fresh);
            }
        }
    }

    private void initSuspiciousLog() {
        File dataDir = plugin.getDataFolder();
        if (!dataDir.exists()) dataDir.mkdirs();
        this.suspiciousLogFile = new File(dataDir, "suspicious_activity.log");
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onCrafterCraft(org.bukkit.event.block.CrafterCraftEvent event) {
        if (isSpecialItem(event.getResult())) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onPlayerQuit(org.bukkit.event.player.PlayerQuitEvent event) {
        String prefix = event.getPlayer().getUniqueId().toString() + "_";
        itemCooldowns.keySet().removeIf(k -> k.startsWith(prefix));
    }

    public void logSuspicious(String message) {
        long now = System.currentTimeMillis();
        Long lastLogged = logThrottle.get(message);
        if (lastLogged != null && (now - lastLogged) < 10000L) return;
        if (logThrottle.size() > 128) {
            logThrottle.entrySet().removeIf(e -> (now - e.getValue()) >= 60_000L);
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

    private String stampSpecialMeta(ItemMeta meta, String specialId) {
        String uuid = UUID.randomUUID().toString();
        meta.setMaxStackSize(1);
        meta.setEnchantmentGlintOverride(true);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        Integer cmd = CustomModelIds.cmdForSpecialId(specialId);
        if (cmd != null) {
            BlockVisualService.applyCustomModelData(meta, cmd);
        }
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, specialId);
        meta.getPersistentDataContainer().set(instanceUuidKey, PersistentDataType.STRING, uuid);
        return uuid.substring(0, 8).toUpperCase(Locale.ROOT);
    }

    private void ensureCustomModelData(ItemStack item, String specialId) {
        Integer cmd = CustomModelIds.cmdForSpecialId(specialId);
        if (cmd == null || item == null || !item.hasItemMeta()) return;
        boolean changed = false;
        if ("RELIC_BERSERK".equals(specialId) && item.getType() == Material.NETHERITE_UPGRADE_SMITHING_TEMPLATE) {
            item.setType(Material.ECHO_SHARD);
            changed = true;
        }
        ItemMeta meta = item.getItemMeta();
        if (changed) {
            meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
            String uuid = getInstanceUuid(item);
            String shortId = uuid != null && uuid.length() >= 8 ? uuid.substring(0, 8).toUpperCase(Locale.ROOT) : "BERSERK";
            meta.lore(List.of(
                    styled("<metal>Tipo:</metal> <relic>Reliquia Pasiva</relic>"),
                    styled("<metal>En mano o secundaria:</metal> <white>Fuerza II + Velocidad persistente</white>"),
                    styled("<metal>En barra rápida:</metal> <warn>Se activa al recibir daño o combatir</warn>"),
                    styled("<dark_gray>ID #" + shortId + " · Pasiva</dark_gray>")
            ));
        }
        if (meta.getCustomModelDataComponent().getFloats().isEmpty()) {
            BlockVisualService.applyCustomModelData(meta, cmd);
            changed = true;
        }
        if (changed) {
            item.setItemMeta(meta);
        }
    }

    private Component styled(String mini) {
        return MM.deserialize(mini, Theme.paletteResolver())
                .decorationIfAbsent(TextDecoration.ITALIC, TextDecoration.State.FALSE);
    }

    // 1. C4 EXPLOSIVE
    public ItemStack createC4Explosive() {
        ItemStack item = new ItemStack(Material.TNT, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "C4_EXPLOSIVE");
        meta.displayName(styled("<blood><bold>💣 C4 Explosivo Militar</bold></blood>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rust>Explosivo de Asedio</rust>"),
                styled("<metal>Efecto:</metal> <white>Detonación 4s · Destruye candados cercanos</white>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho sobre un bloque enemigo</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Único</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 2. ADVANCED KEY
    public ItemStack createAdvancedKey() {
        ItemStack item = new ItemStack(Material.TRIPWIRE_HOOK, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "ADVANCED_KEY");
        meta.displayName(styled("<money><bold>🔑 Tarjeta Militar Avanzada</bold></money>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <warn>Llave Militar</warn>"),
                styled("<metal>Efecto:</metal> <white>Abre cajas militares cerradas en estructuras</white>"),
                styled("<dark_gray>ID #" + shortId + " · Se consume al abrir</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 3. CLAN BANNER
    public ItemStack createClanBanner(String clanName) {
        ItemStack item = new ItemStack(Material.RED_BANNER, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "CLAN_BANNER");
        meta.displayName(styled("<rad><bold>⚑ Estandarte Sagrado</bold></rad> <metal>· " + clanName + "</metal>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rad>Soporte de Clan</rad>"),
                styled("<metal>Efecto:</metal> <white>Regeneración II a aliados (radio 20m)</white>"),
                styled("<metal>Propietario:</metal> <rust>" + clanName + "</rust>"),
                styled("<dark_gray>ID #" + shortId + " · Cooldown 60s</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 4. RELIC BERSERK (TRUE PASSIVE!)
    public ItemStack createRelicBerserk() {
        ItemStack item = new ItemStack(Material.ECHO_SHARD, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "RELIC_BERSERK");
        meta.displayName(styled("<relic><bold>⚡ Reliquia del Berserk</bold></relic>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <relic>Reliquia Pasiva</relic>"),
                styled("<metal>Mano secundaria:</metal> <white>Fuerza II + Velocidad persistente</white>"),
                styled("<metal>En barra rápida:</metal> <warn>Se activa al recibir daño o combatir</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Pasiva</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 5. DRAGON EGG CORE
    public ItemStack createDragonEggCore() {
        ItemStack item = new ItemStack(Material.HEART_OF_THE_SEA, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "DRAGON_EGG_CORE");
        meta.displayName(styled("<relic><bold>✦ Núcleo del Dragón</bold></relic>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <relic>Reliquia Suprema</relic>"),
                styled("<metal>Efecto:</metal> <white>Resistencia II + Absorción II</white>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho para activar escudo místico</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Cooldown 120s</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 6. MEDICAL SYRINGE
    public ItemStack createMedicalSyringe() {
        ItemStack item = new ItemStack(Material.AMETHYST_SHARD, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "MEDICAL_SYRINGE");
        meta.displayName(styled("<rad><bold>💉 Jeringa Médica</bold></rad>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rad>Botiquín de Combate</rad>"),
                styled("<metal>Efecto:</metal> <white>+4 corazones al instante + Regeneración II (5s)</white>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho (se consume · Cooldown 20s)</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Consumible</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 7. AIRDROP FLARE
    public ItemStack createAirdropFlare() {
        ItemStack item = new ItemStack(Material.BLAZE_ROD, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "AIRDROP_FLARE");
        meta.displayName(styled("<rust><bold>🔥 Bengala de Airdrop</bold></rust>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rust>Señal de Suministros</rust>"),
                styled("<metal>Efecto:</metal> <white>Solicita un Airdrop militar en tu posición (20s)</white>"),
                styled("<metal>Aviso:</metal> <blood>Visible globalmente en BossBar</blood>"),
                styled("<dark_gray>ID #" + shortId + " · Consumible</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 8. LANDMINE
    public ItemStack createLandmine() {
        ItemStack item = new ItemStack(Material.HEAVY_WEIGHTED_PRESSURE_PLATE, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "LANDMINE");
        meta.displayName(styled("<blood><bold>💥 Mina Terrestre</bold></blood>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <blood>Defensa Perimetral</blood>"),
                styled("<metal>Efecto:</metal> <white>Detona al pisarla enemigos (aliados a salvo)</white>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho en el suelo de tu territorio</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Armado 3s</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 9. RAID RADAR
    public ItemStack createRaidRadar() {
        ItemStack item = new ItemStack(Material.RECOVERY_COMPASS, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "RAID_RADAR");
        meta.displayName(styled("<rad><bold>📡 Radar de Raideo</bold></rad>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rad>Reconocimiento Táctico</rad>"),
                styled("<metal>Efecto:</metal> <white>Revela enemigos a ≤45 bloques con Glowing (8s)</white>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho (Cooldown 45s)</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Reutilizable</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 10. CLAN HAMMER
    public ItemStack createClanHammer() {
        ItemStack item = new ItemStack(Material.BRICK, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "CLAN_HAMMER");
        meta.displayName(styled("<warn><bold>🔨 Martillo de Clan</bold></warn>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <warn>Herramienta de Base</warn>"),
                styled("<metal>En Barril de Clan:</metal> <white>Recarga mantenimiento desde tu inventario</white>"),
                styled("<metal>En bloques/cofres:</metal> <white>Inspecciona protección, base y candado</white>"),
                styled("<dark_gray>ID #" + shortId + " · Herramienta</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 11. CLAN LOCK (PADLOCK)
    public ItemStack createClanLock() {
        ItemStack item = new ItemStack(Material.IRON_NUGGET, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "CLAN_LOCK");
        meta.displayName(styled("<money><bold>🔒 Candado Blindado</bold></money>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <money>Seguridad de Contenedores</money>"),
                styled("<metal>Efecto:</metal> <white>Bloquea un cofre, barril o puerta para tu clan</white>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho en cofre/puerta · Shift+Clic mano vacía quita</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Recuperable</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 12. RUST CLEAVER (Phase 5)
    public ItemStack createRustCleaver() {
        ItemStack item = new ItemStack(Material.IRON_AXE, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "RUST_CLEAVER");
        meta.displayName(styled("<rust><bold>🪓 Hacha de Chatarra</bold></rust>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rust>Arma Pesada</rust>"),
                styled("<metal>Habilidad:</metal> <white>Sangrado/Wither I (3s) al golpear</white>"),
                styled("<metal>Cooldown:</metal> <warn>10s</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 13. SCRAP BLADE (Phase 5)
    public ItemStack createScrapBlade() {
        ItemStack item = new ItemStack(Material.IRON_SWORD, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "SCRAP_BLADE");
        meta.displayName(styled("<warn><bold>🗡 Machete Oxidado</bold></warn>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <warn>Arma Rápida</warn>"),
                styled("<metal>Habilidad:</metal> <white>Lentitud I (2s) al golpear · Velocidad al matar</white>"),
                styled("<metal>Cooldown:</metal> <warn>8s</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 14. BOLT CROSSBOW (Phase 5)
    public ItemStack createBoltCrossbow() {
        ItemStack item = new ItemStack(Material.CROSSBOW, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "BOLT_CROSSBOW");
        meta.addEnchant(org.bukkit.enchantments.Enchantment.PIERCING, 2, true);
        meta.displayName(styled("<rust><bold>🏹 Ballesta de Asedio</bold></rust>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rust>Arma a Distancia</rust>"),
                styled("<metal>Habilidad:</metal> <white>Shift+Clic Der. carga virote incendiario</white>"),
                styled("<metal>Cooldown:</metal> <warn>18s</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 15. FLAMETHROWER (Phase 5)
    public ItemStack createFlamethrower() {
        ItemStack item = new ItemStack(Material.BLAZE_POWDER, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "FLAMETHROWER");
        meta.displayName(styled("<blood><bold>🔥 Soplete de Asalto</bold></blood>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <blood>Asalto Térmico</blood>"),
                styled("<metal>Efecto:</metal> <white>Cono de llamas (6m) que quema enemigos</white>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho (Cooldown 12s · Sin romper bloques)</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 16. RIOT SHIELD (Phase 5)
    public ItemStack createRiotShield() {
        ItemStack item = new ItemStack(Material.SHIELD, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "RIOT_SHIELD");
        meta.displayName(styled("<metal><bold>🛡 Escudo Antidisturbios</bold></metal>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <metal>Defensa Táctica</metal>"),
                styled("<metal>Habilidad:</metal> <white>Bloquear un golpe cuerpo a cuerpo empuja al atacante</white>"),
                styled("<metal>Cooldown:</metal> <warn>6s</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    private boolean hasFullSet(Player p, String helm, String chest, String legs, String boots) {
        return helm.equals(getSpecialId(p.getInventory().getHelmet()))
                && chest.equals(getSpecialId(p.getInventory().getChestplate()))
                && legs.equals(getSpecialId(p.getInventory().getLeggings()))
                && boots.equals(getSpecialId(p.getInventory().getBoots()));
    }

    private void applyArmorAsset(ItemMeta meta, String assetName, org.bukkit.inventory.EquipmentSlot slot) {
        org.bukkit.inventory.meta.components.EquippableComponent eq = meta.getEquippable();
        eq.setSlot(slot);
        eq.setModel(new NamespacedKey("rustcraft", assetName));
        meta.setEquippable(eq);
    }

    // 17. HAZMAT MASK (Phase 5)
    public ItemStack createHazmatMask() {
        ItemStack item = new ItemStack(Material.CHAINMAIL_HELMET, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "HAZMAT_MASK");
        applyArmorAsset(meta, "hazmat", org.bukkit.inventory.EquipmentSlot.HEAD);
        meta.displayName(styled("<rad><bold>☣ Máscara Hazmat</bold></rad>"));
        meta.lore(List.of(
                styled("<metal>Set:</metal> <rad>Traje Hazmat (Casco)</rad>"),
                styled("<metal>Pasiva:</metal> <white>Inmunidad a Veneno y Wither + Visión Nocturna</white>"),
                styled("<metal>Set 4/4:</metal> <warn>Velocidad I + Resistencia al Fuego</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createHazmatPiece(String id, Material mat, org.bukkit.inventory.EquipmentSlot slot, String title) {
        ItemStack item = new ItemStack(mat, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, id);
        applyArmorAsset(meta, "hazmat", slot);
        meta.displayName(styled("<rad><bold>☣ " + title + "</bold></rad>"));
        meta.lore(List.of(
                styled("<metal>Set:</metal> <rad>Traje Hazmat</rad>"),
                styled("<metal>Set 4/4:</metal> <warn>Velocidad I + Resistencia al Fuego</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createScrapPiece(String id, Material mat, org.bukkit.inventory.EquipmentSlot slot, String title) {
        ItemStack item = new ItemStack(mat, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, id);
        applyArmorAsset(meta, "scrap", slot);
        meta.displayName(styled("<rust><bold>🛡 " + title + "</bold></rust>"));
        meta.lore(List.of(
                styled("<metal>Set:</metal> <rust>Armadura de Chatarra Pesada</rust>"),
                styled("<metal>Set 4/4:</metal> <warn>Resistencia I pasiva en PvP/raids</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    public ItemStack createByType(String type, String clanName) {
        return switch (type.toUpperCase(Locale.ROOT)) {
            case "C4", "C4_EXPLOSIVE" -> createC4Explosive();
            case "KEY", "ADVANCED_KEY" -> createAdvancedKey();
            case "BANNER", "CLAN_BANNER" -> createClanBanner(clanName != null ? clanName : "Clan");
            case "BERSERK", "RELIC_BERSERK" -> createRelicBerserk();
            case "CORE", "DRAGON_EGG_CORE" -> createDragonEggCore();
            case "SYRINGE", "MEDICAL_SYRINGE" -> createMedicalSyringe();
            case "FLARE", "AIRDROP_FLARE" -> createAirdropFlare();
            case "LANDMINE", "MINE" -> createLandmine();
            case "RADAR", "RAID_RADAR" -> createRaidRadar();
            case "HAMMER", "CLAN_HAMMER" -> createClanHammer();
            case "LOCK", "CLAN_LOCK", "PADLOCK" -> createClanLock();
            case "CLEAVER", "RUST_CLEAVER" -> createRustCleaver();
            case "BLADE", "SCRAP_BLADE" -> createScrapBlade();
            case "CROSSBOW", "BOLT_CROSSBOW" -> createBoltCrossbow();
            case "FLAMETHROWER", "TORCH" -> createFlamethrower();
            case "SHIELD", "RIOT_SHIELD" -> createRiotShield();
            case "HAZMAT", "HAZMAT_MASK" -> createHazmatMask();
            case "HAZMAT_CHEST", "HAZMAT_CHESTPLATE" -> createHazmatPiece("HAZMAT_CHESTPLATE", Material.CHAINMAIL_CHESTPLATE, org.bukkit.inventory.EquipmentSlot.CHEST, "Peto Hazmat");
            case "HAZMAT_LEGS", "HAZMAT_LEGGINGS" -> createHazmatPiece("HAZMAT_LEGGINGS", Material.CHAINMAIL_LEGGINGS, org.bukkit.inventory.EquipmentSlot.LEGS, "Pantalones Hazmat");
            case "HAZMAT_BOOTS" -> createHazmatPiece("HAZMAT_BOOTS", Material.CHAINMAIL_BOOTS, org.bukkit.inventory.EquipmentSlot.FEET, "Botas Hazmat");
            case "SCRAP_HELMET" -> createScrapPiece("SCRAP_HELMET", Material.IRON_HELMET, org.bukkit.inventory.EquipmentSlot.HEAD, "Casco de Chatarra");
            case "SCRAP_CHEST", "SCRAP_CHESTPLATE" -> createScrapPiece("SCRAP_CHESTPLATE", Material.IRON_CHESTPLATE, org.bukkit.inventory.EquipmentSlot.CHEST, "Pechera de Chatarra");
            case "SCRAP_LEGS", "SCRAP_LEGGINGS" -> createScrapPiece("SCRAP_LEGGINGS", Material.IRON_LEGGINGS, org.bukkit.inventory.EquipmentSlot.LEGS, "Grebas de Chatarra");
            case "SCRAP_BOOTS" -> createScrapPiece("SCRAP_BOOTS", Material.IRON_BOOTS, org.bukkit.inventory.EquipmentSlot.FEET, "Botas de Chatarra");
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

    private void clearCooldown(Player player, String itemType) {
        if (player == null || itemType == null) return;
        itemCooldowns.remove(player.getUniqueId() + "_" + itemType);
    }

    private boolean isInSpawnSafeZone(Location loc) {
        if (loc == null || loc.getWorld() == null) return false;
        if (plugin instanceof com.rustcraft.RustCraftPlugin rcp
                && rcp.getStructureService() != null
                && (rcp.getStructureService().isInsideMonument(loc, 0)
                || rcp.getStructureService().isInsideProtectedStructure(loc, 0))) {
            return true;
        }
        if (loc.getWorld().getEnvironment() != World.Environment.NORMAL) return false;
        int safeRadius = Math.max(0, plugin.getConfig().getInt("protection.spawn-safe-radius", 72));
        if (safeRadius <= 0) return false;
        Location spawn = loc.getWorld().getSpawnLocation();
        return !com.rustcraft.domain.service.StructureDistributionValidator.isOutsideSpawnExclusion(
                loc.getBlockX(), loc.getBlockZ(), spawn.getBlockX(), spawn.getBlockZ(), safeRadius);
    }

    private void sendSpawnBlocked(Player player) {
        player.sendMessage(MM.deserialize(
                "<#E85D04><bold>PIPIRODMC</bold></#E85D04> <#64748B>»</#64748B> <#EF4444>No puedes usar ese objeto dentro de la Zona Segura del Spawn."));
        if (hudService != null) hudService.playSound(player, "error");
    }

    @EventHandler(priority = EventPriority.NORMAL)
    public void onPlayerUseSpecialItem(PlayerInteractEvent event) {
        ItemStack item = event.getItem();
        if (item == null) return;

        String specialId = getSpecialId(item);
        if (specialId == null) return;

        if (event.getHand() != EquipmentSlot.HAND) {
            event.setCancelled(true);
            return;
        }

        Player player = event.getPlayer();
        ensureCustomModelData(item, specialId);

        if (item.getAmount() > 1) {
            logSuspicious("Jugador " + player.getName() + " tenía un stack >1 de " + specialId + ". Corregido a 1.");
            item.setAmount(1);
        }

        boolean rightClickBlock = event.getAction() == Action.RIGHT_CLICK_BLOCK && event.getClickedBlock() != null;
        boolean rightClickAny = rightClickBlock || event.getAction() == Action.RIGHT_CLICK_AIR;

        switch (specialId) {
            case "C4_EXPLOSIVE" -> {
                if (!rightClickBlock) return;
                event.setCancelled(true);
                Block targetBlock = event.getClickedBlock().getRelative(event.getBlockFace());
                if (isInSpawnSafeZone(targetBlock.getLocation())) {
                    sendSpawnBlocked(player);
                    return;
                }
                if (protectionService != null && !protectionService.canPlaceBlock(player, targetBlock, Material.TNT)) return;
                if (!checkCooldown(player, "C4_EXPLOSIVE", 5)) return;

                item.subtract(1);
                Location placeLoc = targetBlock.getLocation().add(0.5, 0, 0.5);
                if (placeLoc.getWorld() != null) {
                    TNTPrimed tnt = placeLoc.getWorld().spawn(placeLoc, TNTPrimed.class);
                    tnt.setSource(player);
                    if (tnt.getFuseTicks() < 80) {
                        tnt.setFuseTicks(80);
                    }
                    tnt.setYield(6.0f);
                    if (worldEffectsService != null) worldEffectsService.attachC4Effects(tnt);
                    if (blockVisualService != null) blockVisualService.attachC4Model(tnt);
                    if (hudService != null) hudService.playSoundAt(placeLoc, "c4-plant", 1.0f);
                    // C4 blows up padlocks within 3.5 blocks upon detonation ONLY if not protected (Dragon Egg / offline)
                    if (lockService != null) {
                        int fuseDelay = Math.max(1, tnt.getFuseTicks());
                        Bukkit.getScheduler().runTaskLater(plugin, () -> {
                            Location boom = tnt.getLocation();
                            if (boom.getWorld() == null) return;
                            long now = System.currentTimeMillis();
                            boolean allowOffline = plugin.getConfig().getBoolean("protection.offline-raid-allowed", false);
                            double rSq = 3.5 * 3.5;
                            for (ContainerLock lock : new java.util.ArrayList<>(lockService.getAllLocks())) {
                                if (!lock.world().equals(boom.getWorld().getName())) continue;
                                double dx = (lock.x() + 0.5) - boom.getX();
                                double dy = (lock.y() + 0.5) - boom.getY();
                                double dz = (lock.z() + 0.5) - boom.getZ();
                                if (dx * dx + dy * dy + dz * dz > rSq) continue;
                                Location lockLoc = new Location(boom.getWorld(), lock.x(), lock.y(), lock.z());
                                Clan targetClan = clanService.getClanAtLocation(lockLoc);
                                if (targetClan != null) {
                                    if (targetClan.isDragonEggProtected()) continue;
                                    if (!allowOffline && protectionService != null
                                            && targetClan.isProtectionActive(now)
                                            && !protectionService.isAnyClanMemberOnline(targetClan)) {
                                        continue;
                                    }
                                }
                                lockService.removeLock(lock);
                            }
                        }, fuseDelay);
                    }
                    if (localizationService != null) localizationService.sendMessage(player, "special-c4-planted");
                }
            }
            case "CLAN_BANNER" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                Clan clan = clanService.getClanByPlayer(player.getUniqueId());
                if (clan == null) {
                    if (localizationService != null) localizationService.sendMessage(player, "clan-not-in-clan");
                    return;
                }
                if (!checkCooldown(player, "CLAN_BANNER", 60)) return;
                for (Player online : Bukkit.getOnlinePlayers()) {
                    if (clan.isMember(online.getUniqueId()) && online.getWorld().equals(player.getWorld())
                            && online.getLocation().distanceSquared(player.getLocation()) <= 400) {
                        online.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 200, 1));
                    }
                }
                if (worldEffectsService != null) worldEffectsService.playBannerEffect(player.getLocation());
                if (localizationService != null) localizationService.sendMessage(player, "special-banner-used");
            }
            case "DRAGON_EGG_CORE" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                if (!checkCooldown(player, "DRAGON_EGG_CORE", 120)) return;
                player.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 300, 1));
                player.addPotionEffect(new PotionEffect(PotionEffectType.ABSORPTION, 600, 1));
                if (worldEffectsService != null) worldEffectsService.playDragonCoreEffect(player);
                if (localizationService != null) localizationService.sendMessage(player, "special-core-used");
            }
            case "MEDICAL_SYRINGE" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                if (!checkCooldown(player, "MEDICAL_SYRINGE", 20)) return;
                item.subtract(1);
                var maxHealthAttr = player.getAttribute(Attribute.MAX_HEALTH);
                double maxHp = maxHealthAttr != null ? maxHealthAttr.getValue() : 20.0;
                player.setHealth(Math.min(maxHp, player.getHealth() + 8.0));
                player.addPotionEffect(new PotionEffect(PotionEffectType.REGENERATION, 100, 1));
                player.getWorld().spawnParticle(Particle.HAPPY_VILLAGER, player.getLocation().add(0, 1, 0), 14, 0.4, 0.5, 0.4, 0.05);
                if (hudService != null) hudService.playSound(player, "gui-confirm", 1.4f);
                if (localizationService != null) localizationService.sendMessage(player, "special-syringe-used");
            }
            case "AIRDROP_FLARE" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                if (airdropService == null) return;
                Location targetLoc = rightClickBlock ? event.getClickedBlock().getLocation().add(0.5, 1, 0.5) : player.getLocation();
                if (isInSpawnSafeZone(targetLoc)) {
                    sendSpawnBlocked(player);
                    return;
                }
                if (!checkCooldown(player, "AIRDROP_FLARE", 120)) return;
                if (airdropService.callAirdrop(player, targetLoc)) {
                    item.subtract(1);
                } else {
                    clearCooldown(player, "AIRDROP_FLARE");
                }
            }
            case "LANDMINE" -> {
                if (!rightClickBlock || landmineService == null) return;
                event.setCancelled(true);
                Block above = event.getClickedBlock().getRelative(event.getBlockFace());
                Location mineLoc = above.getLocation().add(0.5, 0.0, 0.5);
                if (landmineService.placeMine(player, mineLoc)) {
                    item.subtract(1);
                }
            }
            case "RAID_RADAR" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                if (!checkCooldown(player, "RAID_RADAR", 45)) return;
                Clan ownClan = clanService.getClanByPlayer(player.getUniqueId());
                int detected = 0;
                double radiusSq = 45.0 * 45.0;
                for (Player other : Bukkit.getOnlinePlayers()) {
                    if (other.getUniqueId().equals(player.getUniqueId())) continue;
                    if (other.getGameMode() == org.bukkit.GameMode.SPECTATOR || !player.canSee(other)) continue;
                    if (!other.getWorld().equals(player.getWorld())) continue;
                    if (other.getLocation().distanceSquared(player.getLocation()) > radiusSq) continue;
                    if (ownClan != null && ownClan.isMember(other.getUniqueId())) continue;
                    other.addPotionEffect(new PotionEffect(PotionEffectType.GLOWING, 160, 0, false, false, true));
                    detected++;
                }
                if (hudService != null) hudService.playSound(player, "radar-ping", 1.0f);
                // Expanding radar pulse ring
                Location c = player.getLocation().add(0, 0.5, 0);
                Particle.DustOptions dust = new Particle.DustOptions(Color.fromRGB(0x9BE15D), 1.4f);
                for (int i = 0; i < 24; i++) {
                    double a = (2.0 * Math.PI * i) / 24.0;
                    player.spawnParticle(Particle.DUST, c.getX() + Math.cos(a) * 5.0, c.getY(), c.getZ() + Math.sin(a) * 5.0, 1, 0, 0, 0, 0, dust);
                }
                if (localizationService != null) {
                    localizationService.sendMessage(player, "special-radar-scan", "{COUNT}", String.valueOf(detected));
                }
            }
            case "CLAN_HAMMER" -> {
                if (!rightClickBlock) return;
                event.setCancelled(true);
                Block clicked = event.getClickedBlock();
                Clan atLoc = clanService.getClanAtLocation(clicked.getLocation());
                Clan playerClan = clanService.getClanByPlayer(player.getUniqueId());
                if ((clanService.isClanChest(clicked.getLocation()) || clanService.isClanChestTop(clicked.getLocation()))
                        && atLoc != null && playerClan != null
                        && atLoc.getId().equals(playerClan.getId()) && resupplyService != null) {
                    int deposited = resupplyService.quickDepositUpkeep(player, playerClan);
                    ResupplyService.ResupplyNeedsReport rep = resupplyService.getNeedsReport(playerClan);
                    if (hudService != null) hudService.playSound(player, "gui-confirm", 1.2f);
                    if (localizationService != null) {
                        localizationService.sendMessage(player, "special-hammer-refill",
                                "{COUNT}", String.valueOf(deposited),
                                "{TIME}", rep.remainingTimeString(),
                                "{BLOCKS}", String.valueOf(rep.footprint().totalBuildingBlocks()),
                                "{CONTAINERS}", String.valueOf(rep.footprint().containers()));
                    }
                } else {
                    String owner = atLoc != null ? atLoc.getName() : "—";
                    ContainerLock lock = lockService != null ? lockService.getLock(clicked.getLocation()) : null;
                    String lockState = lock != null ? "🔒" : "🔓";
                    if (localizationService != null) {
                        localizationService.sendMessage(player, "special-hammer-inspect",
                                "{CLAN}", owner, "{LOCK}", lockState);
                    }
                }
            }
            case "CLAN_LOCK" -> {
                if (!rightClickBlock || lockService == null) return;
                event.setCancelled(true);
                if (isInSpawnSafeZone(event.getClickedBlock().getLocation())) {
                    sendSpawnBlocked(player);
                    return;
                }
                if (lockService.placeLock(player, event.getClickedBlock())) {
                    item.subtract(1);
                }
            }
            case "FLAMETHROWER" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                if (isInSpawnSafeZone(player.getLocation())) {
                    sendSpawnBlocked(player);
                    return;
                }
                if (!checkCooldown(player, "FLAMETHROWER", 12)) return;
                Location eye = player.getEyeLocation();
                org.bukkit.util.Vector dir = eye.getDirection().normalize();
                for (double d = 1.0; d <= 6.0; d += 0.8) {
                    Location point = eye.clone().add(dir.clone().multiply(d));
                    eye.getWorld().spawnParticle(Particle.FLAME, point, 4, 0.25, 0.25, 0.25, 0.02);
                    eye.getWorld().spawnParticle(Particle.SMOKE, point, 2, 0.2, 0.2, 0.2, 0.01);
                }
                Clan ownClan = clanService.getClanByPlayer(player.getUniqueId());
                for (org.bukkit.entity.Entity e : player.getNearbyEntities(6.5, 4.0, 6.5)) {
                    if (!(e instanceof org.bukkit.entity.LivingEntity target) || e.equals(player)) continue;
                    if (isInSpawnSafeZone(target.getLocation())) continue;
                    if (target instanceof Player tp) {
                        if (tp.getGameMode() == org.bukkit.GameMode.CREATIVE || tp.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
                        if (ownClan != null && ownClan.isMember(tp.getUniqueId())) continue;
                    }
                    org.bukkit.util.Vector toTarget = target.getLocation().toVector().subtract(player.getLocation().toVector());
                    if (toTarget.lengthSquared() < 0.01) continue;
                    if (toTarget.normalize().dot(dir) < 0.55) continue;
                    double hpBefore = target.getHealth();
                    target.damage(4.0, player);
                    if (target.isDead() || target.getHealth() < hpBefore) {
                        target.setFireTicks(Math.max(target.getFireTicks(), 80));
                    }
                }
                player.getWorld().playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 0.85f);
            }
            case "BOLT_CROSSBOW" -> {
                if (!rightClickAny || !player.isSneaking()) return;
                if (!checkCooldown(player, "BOLT_CROSSBOW_LOAD", 18)) return;
                itemCooldowns.put(player.getUniqueId() + "_INCENDIARY_READY", System.currentTimeMillis() + 30_000L);
                player.getWorld().playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 1.0f, 0.9f);
                player.getWorld().spawnParticle(Particle.FLAME, player.getEyeLocation().add(player.getLocation().getDirection()), 8, 0.15, 0.15, 0.15, 0.02);
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBoltCrossbowShoot(org.bukkit.event.entity.EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player shooter)) return;
        if (!"BOLT_CROSSBOW".equals(getSpecialId(event.getBow()))) return;
        String readyKey = shooter.getUniqueId() + "_INCENDIARY_READY";
        Long expires = itemCooldowns.remove(readyKey);
        if (expires != null && System.currentTimeMillis() <= expires) {
            event.getProjectile().setFireTicks(120);
        }
    }

    @EventHandler(priority = EventPriority.MONITOR)
    public void onScrapBladeKill(org.bukkit.event.entity.EntityDeathEvent event) {
        Player killer = event.getEntity().getKiller();
        if (killer == null) return;
        if ("SCRAP_BLADE".equals(getSpecialId(killer.getInventory().getItemInMainHand()))) {
            killer.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 80, 0, true, false, true));
        }
    }

    /**
     * Passive Berserk Relic combat trigger: activates whenever a player carrying RELIC_BERSERK
     * anywhere in their hotbar (slots 0..8) or offhand attacks OR takes any damage!
     */
    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBerserkCombat(EntityDamageByEntityEvent event) {
        if (event.getDamager() instanceof Player attacker) {
            checkAndApplyBerserk(attacker);
            String heldId = getSpecialId(attacker.getInventory().getItemInMainHand());
            if ("RUST_CLEAVER".equals(heldId) && event.getEntity() instanceof org.bukkit.entity.LivingEntity target) {
                String key = attacker.getUniqueId() + "_RUST_CLEAVER";
                long now = System.currentTimeMillis();
                if (now >= itemCooldowns.getOrDefault(key, 0L)) {
                    itemCooldowns.put(key, now + 10_000L);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 60, 0, true, true, true));
                    attacker.getWorld().playSound(target.getLocation(), Sound.ENTITY_IRON_GOLEM_HURT, 0.8f, 0.7f);
                }
            } else if ("SCRAP_BLADE".equals(heldId) && event.getEntity() instanceof org.bukkit.entity.LivingEntity target) {
                String key = attacker.getUniqueId() + "_SCRAP_BLADE";
                long now = System.currentTimeMillis();
                if (now >= itemCooldowns.getOrDefault(key, 0L)) {
                    itemCooldowns.put(key, now + 8_000L);
                    target.addPotionEffect(new PotionEffect(PotionEffectType.SLOWNESS, 40, 0, true, true, true));
                }
            }
        }
        if (event.getEntity() instanceof Player defender) {
            checkAndApplyBerserk(defender);
            if (defender.isBlocking() && event.getDamager() instanceof org.bukkit.entity.LivingEntity meleeAttacker) {
                boolean hasRiot = "RIOT_SHIELD".equals(getSpecialId(defender.getInventory().getItemInOffHand()))
                        || "RIOT_SHIELD".equals(getSpecialId(defender.getInventory().getItemInMainHand()));
                if (hasRiot) {
                    String key = defender.getUniqueId() + "_RIOT_SHIELD";
                    long now = System.currentTimeMillis();
                    if (now >= itemCooldowns.getOrDefault(key, 0L)) {
                        itemCooldowns.put(key, now + 6_000L);
                        org.bukkit.util.Vector kb = meleeAttacker.getLocation().toVector()
                                .subtract(defender.getLocation().toVector()).setY(0.35).normalize().multiply(0.9);
                        meleeAttacker.setVelocity(kb);
                        meleeAttacker.damage(2.0, defender);
                        defender.getWorld().playSound(defender.getLocation(), Sound.ITEM_SHIELD_BLOCK, 1.0f, 0.8f);
                    }
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBerserkDamaged(EntityDamageEvent event) {
        if (event.getEntity() instanceof Player victim && event.getFinalDamage() > 0) {
            checkAndApplyBerserk(victim);
        }
    }

    private void checkAndApplyBerserk(Player player) {
        if (!hasBerserkRelicEquipped(player)) return;
        String key = player.getUniqueId() + "_RELIC_BERSERK";
        long now = System.currentTimeMillis();
        long expiresAt = itemCooldowns.getOrDefault(key, 0L);
        if (now >= expiresAt) {
            itemCooldowns.put(key, now + 15000L); // 15s surge cooldown
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 120, 1));
            player.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 120, 0));
            if (worldEffectsService != null) worldEffectsService.playBerserkEffect(player);
            if (localizationService != null) localizationService.sendMessage(player, "special-berserk-triggered");
        }
    }

    private boolean hasBerserkRelicEquipped(Player player) {
        if ("RELIC_BERSERK".equals(getSpecialId(player.getInventory().getItemInOffHand()))) return true;
        for (int slot = 0; slot < 9; slot++) {
            if ("RELIC_BERSERK".equals(getSpecialId(player.getInventory().getItem(slot)))) return true;
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onInventoryClick(InventoryClickEvent event) {
        if (!(event.getWhoClicked() instanceof Player player)) return;
        ItemStack hotbar = event.getHotbarButton() >= 0 ? player.getInventory().getItem(event.getHotbarButton()) : null;
        if (!isSpecialItem(event.getCurrentItem()) && !isSpecialItem(event.getCursor()) && !isSpecialItem(hotbar)) {
            return;
        }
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

            String specialId = getSpecialId(item);
            ensureCustomModelData(item, specialId);

            if (item.getAmount() > 1) {
                logSuspicious("Stack ilegal (>1) de " + specialId + " en inventario de " + actor.getName() + ". Reducido a 1.");
                item.setAmount(1);
            }

            String uuid = getInstanceUuid(item);
            if (uuid != null && !seenUuids.add(uuid)) {
                inv.setItem(i, null);
                logSuspicious("Objeto especial duplicado eliminado (" + specialId + ", UUID=" + uuid + ") en posesión de " + actor.getName());
            }
        }
    }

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
                    logSuspicious("Intento de transferir " + getSpecialId(item) + " fuera de " + srcClan.getName() + " vía tolva.");
                }
            }
        }
    }
}

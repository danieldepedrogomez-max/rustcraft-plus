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

    private static final int FLAMETHROWER_MAX_USES = 30;
    private static final double FLAMETHROWER_RANGE = 8.5;

    private final NamespacedKey specialIdKey;
    private final NamespacedKey instanceUuidKey;
    private final NamespacedKey flameFuelKey;
    private final NamespacedKey loreSignatureKey;
    private static final Set<String> ENCHANTABLE_WEAPONS = Set.of("RUST_CLEAVER", "SCRAP_BLADE", "BOLT_CROSSBOW", "RIOT_SHIELD");
    private static final Set<String> SPECIAL_HELMETS = Set.of("HAZMAT_MASK", "VAULT_VISOR", "OUTLAW_HAT", "ARCTIC_HOOD");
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
        this.flameFuelKey = new NamespacedKey(plugin, "rc_flame_fuel");
        this.loreSignatureKey = new NamespacedKey(plugin, "rc_lore_signature");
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
                ItemStack main = p.getInventory().getItemInMainHand();
                ItemStack off = p.getInventory().getItemInOffHand();
                ItemStack helmet = p.getInventory().getHelmet();
                String mainId = getSpecialId(main);
                String offId = getSpecialId(off);
                String helmetId = getSpecialId(helmet);
                if (mainId != null) ensureCustomModelData(main, mainId);
                if (offId != null) ensureCustomModelData(off, offId);
                if (helmetId != null) ensureCustomModelData(helmet, helmetId);
                for (ItemStack worn : new ItemStack[]{p.getInventory().getChestplate(),
                        p.getInventory().getLeggings(), p.getInventory().getBoots()}) {
                    String wornId = getSpecialId(worn);
                    if (wornId != null) ensureCustomModelData(worn, wornId);
                }

                boolean holdingRelic = "RELIC_BERSERK".equals(offId) || "RELIC_BERSERK".equals(mainId);
                if (holdingRelic) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 70, 0, true, false, true));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 70, 0, true, false, true));
                }
                if ("HAZMAT_MASK".equals(helmetId)) {
                    p.removePotionEffect(PotionEffectType.POISON);
                    p.removePotionEffect(PotionEffectType.WITHER);
                    p.addPotionEffect(new PotionEffect(PotionEffectType.NIGHT_VISION, 260, 0, true, false, false));
                }
                if ("POWER_T60_HELMET".equals(helmetId)) {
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
                // Full T-60 Power Armor 4/4 bonus: Resistance I + Strength I
                if (hasFullSet(p, "POWER_T60_HELMET", "POWER_T60_CHESTPLATE", "POWER_T60_LEGGINGS", "POWER_T60_BOOTS")) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 70, 0, true, false, true));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 70, 0, true, false, true));
                }
                // Full Vault Suit 4/4 bonus: Haste I + Speed I
                if (hasFullSet(p, "VAULT_VISOR", "VAULT_CHESTPLATE", "VAULT_LEGGINGS", "VAULT_BOOTS")) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.HASTE, 70, 0, true, false, true));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 70, 0, true, false, true));
                }
                // Full Outlaw (Wasteland Ghoul) 4/4 bonus: Speed I + Jump Boost I
                if (hasFullSet(p, "OUTLAW_HAT", "OUTLAW_CHESTPLATE", "OUTLAW_LEGGINGS", "OUTLAW_BOOTS")) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.SPEED, 70, 0, true, false, true));
                    p.addPotionEffect(new PotionEffect(PotionEffectType.JUMP_BOOST, 70, 0, true, false, true));
                }
                // Full Arctic Suit 4/4 bonus: Resistance I + Freeze Immunity
                if (hasFullSet(p, "ARCTIC_HOOD", "ARCTIC_CHESTPLATE", "ARCTIC_LEGGINGS", "ARCTIC_BOOTS")) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.RESISTANCE, 70, 0, true, false, true));
                    if (p.getFreezeTicks() > 0) p.setFreezeTicks(0);
                }
                // Full Roadsign Raider 4/4 bonus: Strength I
                if (hasFullSet(p, "ROADSIGN_HELMET", "ROADSIGN_CHESTPLATE", "ROADSIGN_LEGGINGS", "ROADSIGN_BOOTS")) {
                    p.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 70, 0, true, false, true));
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

        // 11. Rocket Launcher (ROCKET_LAUNCHER — Heavy Siege RPG)
        addRecipe("craft_rocket_launcher", createRocketLauncher(),
                new String[]{"IOI", "RBR", " I "},
                Map.of('I', Material.IRON_BLOCK, 'O', Material.OBSIDIAN, 'R', Material.REDSTONE_BLOCK, 'B', Material.BLAZE_ROD));

        // 12. Siege Rocket Ammo (ROCKET_AMMO — Stackable x16 ammo for Rocket Launcher)
        addRecipe("craft_rocket_ammo", createRocketAmmo(),
                new String[]{" I ", "GTG", " R "},
                Map.of('I', Material.IRON_INGOT, 'G', Material.GUNPOWDER, 'T', Material.TNT, 'R', Material.REDSTONE));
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
        // Prevent shift-click crafting multiple copies sharing a single PDC UUID (stackable ammo allowed)
        if (event.isShiftClick() && !isStackableSpecialItem(specialId)) {
            event.setCancelled(true);
            if (event.getWhoClicked() instanceof Player p && localizationService != null) {
                localizationService.sendMessage(p, "craft-single-click-only");
            }
            return;
        }
        if (event.getWhoClicked() instanceof Player p && !isStackableSpecialItem(specialId)) {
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

    private static boolean isStackableSpecialItem(String specialId) {
        return "ROCKET_AMMO".equals(specialId);
    }

    private String stampSpecialMeta(ItemMeta meta, String specialId) {
        String uuid = UUID.randomUUID().toString();
        meta.setMaxStackSize(1);
        // Enchantable gear keeps the vanilla glint (only visible once enchanted)
        meta.setEnchantmentGlintOverride(isEnchantableSpecial(specialId) ? null : false);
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
                    styled("<metal>En mano o secundaria:</metal> <white>Fuerza I + Velocidad I persistente</white>"),
                    styled("<metal>En barra rápida:</metal> <warn>Se activa al recibir daño o combatir</warn>"),
                    styled("<dark_gray>ID #" + shortId + " · Pasiva</dark_gray>")
            ));
        }
        if ("RELIC_BERSERK".equals(specialId) && meta.hasLore()
                && meta.lore().stream().anyMatch(line -> line.toString().contains("Fuerza II"))) {
            meta.lore(meta.lore().stream()
                    .map(line -> line.replaceText(b -> b.matchLiteral("Fuerza II + Velocidad persistente")
                            .replacement("Fuerza I + Velocidad I persistente")))
                    .toList());
            changed = true;
        }
        // Migrate existing special items: enchantable gear follows vanilla glint, the rest never glints
        if (isEnchantableSpecial(specialId)) {
            if (meta.hasEnchantmentGlintOverride()) {
                meta.setEnchantmentGlintOverride(null);
                changed = true;
            }
        } else if (!meta.hasEnchantmentGlintOverride() || meta.getEnchantmentGlintOverride()) {
            meta.setEnchantmentGlintOverride(false);
            changed = true;
        }
        // Migrate existing 3D helmets so they render as 3D models on head instead of 2D armor
        if (is3DHelmetId(specialId)) {
            org.bukkit.inventory.meta.components.EquippableComponent eq = meta.getEquippable();
            if (eq.getModel() != null || eq.getSlot() != org.bukkit.inventory.EquipmentSlot.HEAD) {
                apply3DHelmetEquippable(meta);
                changed = true;
            }
        }
        if (meta.getCustomModelDataComponent().getFloats().isEmpty()) {
            BlockVisualService.applyCustomModelData(meta, cmd);
            changed = true;
        }
        // Migrate existing flamethrowers to finite non-rechargeable fuel uses
        if ("FLAMETHROWER".equals(specialId) && !meta.getPersistentDataContainer().has(flameFuelKey, PersistentDataType.INTEGER)) {
            meta.getPersistentDataContainer().set(flameFuelKey, PersistentDataType.INTEGER, FLAMETHROWER_MAX_USES);
            String uuid = meta.getPersistentDataContainer().get(instanceUuidKey, PersistentDataType.STRING);
            String shortId = uuid != null && uuid.length() >= 8 ? uuid.substring(0, 8).toUpperCase(Locale.ROOT) : "FLAME";
            meta.lore(buildFlamethrowerLore(FLAMETHROWER_MAX_USES, shortId));
            changed = true;
        }
        if (changed) {
            item.setItemMeta(meta);
        }
        refreshSpecialItem(item);
    }

    private static boolean isSpecialArmor(String id) {
        return id != null && (SPECIAL_HELMETS.contains(id) || id.endsWith("_HELMET")
                || id.endsWith("_CHESTPLATE") || id.endsWith("_LEGGINGS") || id.endsWith("_BOOTS"));
    }

    private static boolean isEnchantableSpecial(String id) {
        return isSpecialArmor(id) || (id != null && ENCHANTABLE_WEAPONS.contains(id));
    }

    private static String armorMaterialName(Material material) {
        String name = material.name();
        if (name.startsWith("CHAINMAIL_")) return "Cota de malla";
        if (name.startsWith("IRON_")) return "Hierro";
        if (name.startsWith("DIAMOND_")) return "Diamante";
        return name.startsWith("NETHERITE_") ? "Netherite" : name;
    }

    /**
     * Rebuilds name and lore of enchantable gear: description, material, abilities, enchantments, ID.
     * Keeps UUID, damage and enchantments. Does nothing if the item is already up to date.
     */
    private void refreshSpecialItem(ItemStack item) {
        String id = getSpecialId(item);
        if (!isEnchantableSpecial(id)) return;
        ItemMeta meta = item.getItemMeta();

        // Old crossbows carried Piercing as a real enchantment; it is now applied when shooting
        boolean legacy = !meta.getPersistentDataContainer().has(loreSignatureKey, PersistentDataType.STRING);
        if (legacy && "BOLT_CROSSBOW".equals(id)
                && meta.getEnchantLevel(org.bukkit.enchantments.Enchantment.PIERCING) == 2) {
            meta.removeEnchant(org.bukkit.enchantments.Enchantment.PIERCING);
        }

        List<Map.Entry<org.bukkit.enchantments.Enchantment, Integer>> enchants = new ArrayList<>(meta.getEnchants().entrySet());
        enchants.sort(Comparator.comparing(e -> e.getKey().getKey().toString()));
        StringBuilder signature = new StringBuilder("2");
        enchants.forEach(e -> signature.append('|').append(e.getKey().getKey()).append(':').append(e.getValue()));

        // Bump the leading "1" whenever item descriptions change, so existing pieces refresh
        if (signature.toString().equals(meta.getPersistentDataContainer().get(loreSignatureKey, PersistentDataType.STRING))) {
            return;
        }
        ItemStack template = buildByType(id, null);
        if (template == null) return;
        ItemMeta base = template.getItemMeta();

        List<Component> lore = new ArrayList<>(base.lore());
        String uuid = meta.getPersistentDataContainer().get(instanceUuidKey, PersistentDataType.STRING);
        Component footer = lore.remove(lore.size() - 1);
        if (uuid != null && uuid.length() >= 8) {
            String templateShortId = base.getPersistentDataContainer().get(instanceUuidKey, PersistentDataType.STRING)
                    .substring(0, 8).toUpperCase(Locale.ROOT);
            String shortId = uuid.substring(0, 8).toUpperCase(Locale.ROOT);
            footer = footer.replaceText(b -> b.matchLiteral(templateShortId).replacement(shortId));
        }
        if (isSpecialArmor(id)) {
            lore.add(1, styled("<metal>Material:</metal> <white>" + armorMaterialName(item.getType()) + "</white>"));
        }
        for (Map.Entry<org.bukkit.enchantments.Enchantment, Integer> e : enchants) {
            lore.add(e.getKey().displayName(e.getValue()).decoration(TextDecoration.ITALIC, TextDecoration.State.FALSE));
        }
        lore.add(footer);

        meta.displayName(base.displayName());
        meta.lore(lore);
        meta.addItemFlags(ItemFlag.HIDE_ENCHANTS);
        meta.getPersistentDataContainer().set(loreSignatureKey, PersistentDataType.STRING, signature.toString());
        item.setItemMeta(meta);
    }

    @EventHandler(priority = EventPriority.MONITOR, ignoreCancelled = true)
    public void onEnchantSpecialItem(org.bukkit.event.enchantment.EnchantItemEvent event) {
        if (!isSpecialItem(event.getItem())) return;
        Inventory table = event.getInventory();
        // Enchantments are applied after the event, so refresh on the next tick
        Bukkit.getScheduler().runTask(plugin, () -> {
            ItemStack item = table.getItem(0);
            if (item != null && isSpecialItem(item)) refreshSpecialItem(item);
        });
    }

    /** Special items can be repaired or enchanted on the anvil, never renamed. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onAnvilSpecialItem(org.bukkit.event.inventory.PrepareAnvilEvent event) {
        ItemStack first = event.getInventory().getItem(0);
        ItemStack result = event.getResult();
        if (first == null || !isSpecialItem(first) || result == null || result.getType().isAir()) return;
        ItemStack second = event.getInventory().getItem(1);
        if (second == null || second.getType().isAir()) {
            event.setResult(null);
            return;
        }
        ItemStack fixed = result.clone();
        ItemMeta meta = fixed.getItemMeta();
        meta.displayName(first.getItemMeta().displayName());
        fixed.setItemMeta(meta);
        refreshSpecialItem(fixed);
        event.setResult(fixed);
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onGrindstoneSpecialItem(org.bukkit.event.inventory.PrepareGrindstoneEvent event) {
        ItemStack result = event.getResult();
        if (result == null || !isSpecialItem(result)) return;
        ItemStack fixed = result.clone();
        refreshSpecialItem(fixed);
        event.setResult(fixed);
    }

    /** Smithing would change the material (e.g. diamond to netherite) or add trims. */
    @EventHandler(priority = EventPriority.HIGHEST)
    public void onSmithingSpecialItem(org.bukkit.event.inventory.PrepareSmithingEvent event) {
        for (int slot = 0; slot < 3; slot++) {
            ItemStack input = event.getInventory().getItem(slot);
            if (input != null && isSpecialItem(input)) {
                event.setResult(null);
                return;
            }
        }
    }

    /** The result slot of these inventories copies the input UUID and is not a duplicate. */
    private static boolean isPreviewSlot(Inventory inv, int slot) {
        return switch (inv.getType()) {
            case ANVIL, GRINDSTONE -> slot == 2;
            case SMITHING -> slot == 3;
            default -> false;
        };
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
                styled("<metal>Mano secundaria:</metal> <white>Fuerza I + Velocidad I persistente</white>"),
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
                styled("<metal>Habilidad:</metal> <white>Sangrado/Wither I (6s) al golpear</white>"),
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
        meta.getPersistentDataContainer().set(flameFuelKey, PersistentDataType.INTEGER, FLAMETHROWER_MAX_USES);
        meta.displayName(styled("<blood><bold>🔥 Soplete de Asalto</bold></blood>"));
        meta.lore(buildFlamethrowerLore(FLAMETHROWER_MAX_USES, shortId));
        item.setItemMeta(meta);
        return item;
    }

    private List<Component> buildFlamethrowerLore(int fuel, String shortId) {
        String fuelColor = fuel > (FLAMETHROWER_MAX_USES / 2) ? "rad" : (fuel > 6 ? "warn" : "blood");
        return List.of(
                styled("<metal>Tipo:</metal> <blood>Asalto Térmico</blood>"),
                styled("<metal>Efecto:</metal> <white>Llamarada sostenida (8.5m) que abrasa enemigos</white>"),
                styled("<metal>Combustible:</metal> <" + fuelColor + ">" + fuel + "/" + FLAMETHROWER_MAX_USES + "</" + fuelColor + "> <metal>· Sin recarga</metal>"),
                styled("<metal>Uso:</metal> <warn>Clic derecho (se gasta al usar)</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        );
    }

    private int getFlamethrowerFuel(ItemMeta meta) {
        if (meta == null) return 0;
        Integer stored = meta.getPersistentDataContainer().get(flameFuelKey, PersistentDataType.INTEGER);
        if (stored == null) return FLAMETHROWER_MAX_USES;
        return Math.max(0, Math.min(FLAMETHROWER_MAX_USES, stored));
    }

    private void fireFlamethrowerStream(Player player) {
        World startWorld = player.getWorld();
        final int totalPulses = 5;
        final int[] pulse = {0};

        startWorld.playSound(player.getLocation(), Sound.ITEM_FIRECHARGE_USE, 1.0f, 0.75f);
        startWorld.playSound(player.getLocation(), Sound.ENTITY_BLAZE_SHOOT, 0.9f, 0.9f);

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            if (!player.isOnline() || player.isDead() || !player.getWorld().equals(startWorld) || pulse[0] >= totalPulses) {
                task.cancel();
                return;
            }
            if (isInSpawnSafeZone(player.getLocation())) {
                task.cancel();
                return;
            }
            pulse[0]++;

            Location eye = player.getEyeLocation();
            org.bukkit.util.Vector dir = eye.getDirection().normalize();
            World world = eye.getWorld();
            double maxDist = FLAMETHROWER_RANGE;

            // Widening cone of dense flame particles that stops cleanly at solid walls
            for (double d = 0.8; d <= maxDist; d += 0.55) {
                Location point = eye.clone().add(dir.clone().multiply(d));
                if (point.getBlock().getType().isSolid()) {
                    maxDist = d;
                    world.spawnParticle(Particle.FLAME, point, 6, 0.25, 0.25, 0.25, 0.04);
                    world.spawnParticle(Particle.SMOKE, point, 3, 0.2, 0.2, 0.2, 0.02);
                    break;
                }
                double spread = 0.08 + (d / FLAMETHROWER_RANGE) * 0.65;
                int flames = 4 + (int) Math.round((d / FLAMETHROWER_RANGE) * 5.0);
                world.spawnParticle(Particle.FLAME, point, flames, spread, spread * 0.75, spread, 0.03);
                world.spawnParticle(Particle.SMALL_FLAME, point, 2, spread * 0.8, spread * 0.6, spread * 0.8, 0.02);
                if (d > 2.0 && (pulse[0] % 2 == 0)) {
                    world.spawnParticle(Particle.SMOKE, point, 2, spread * 0.9, spread * 0.7, spread * 0.9, 0.01);
                }
                if (d > 3.5 && Math.random() < 0.35) {
                    world.spawnParticle(Particle.LAVA, point, 1, spread * 0.5, spread * 0.5, spread * 0.5, 0.01);
                }
            }

            if (pulse[0] % 2 == 1) {
                world.playSound(eye, Sound.ENTITY_BLAZE_SHOOT, 0.55f, 0.8f + (pulse[0] * 0.06f));
            }

            // Damage enemies inside the actual cone up to the blocked wall distance
            Clan ownClan = clanService.getClanByPlayer(player.getUniqueId());
            double maxDistSq = (maxDist + 0.75) * (maxDist + 0.75);
            for (org.bukkit.entity.Entity e : player.getNearbyEntities(maxDist + 0.8, 4.5, maxDist + 0.8)) {
                if (!(e instanceof org.bukkit.entity.LivingEntity target) || e.equals(player)) continue;
                if (isInSpawnSafeZone(target.getLocation())) continue;
                if (target instanceof Player tp) {
                    if (tp.getGameMode() == org.bukkit.GameMode.CREATIVE || tp.getGameMode() == org.bukkit.GameMode.SPECTATOR) continue;
                    if (ownClan != null && ownClan.isMember(tp.getUniqueId())) continue;
                }
                Location targetCenter = target.getLocation().add(0, target.getHeight() * 0.5, 0);
                org.bukkit.util.Vector toTarget = targetCenter.toVector().subtract(eye.toVector());
                double distSq = toTarget.lengthSquared();
                if (distSq < 0.01 || distSq > maxDistSq) continue;
                if (toTarget.normalize().dot(dir) < 0.72) continue;

                double hpBefore = target.getHealth();
                target.damage(3.0, player);
                if (target.isDead() || target.getHealth() < hpBefore) {
                    target.setFireTicks(Math.max(target.getFireTicks(), 100));
                }
            }
        }, 0L, 2L);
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

    // 17. ROCKET LAUNCHER (3D Siege RPG)
    public ItemStack createRocketLauncher() {
        ItemStack item = new ItemStack(Material.NETHERITE_SCRAP, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "ROCKET_LAUNCHER");
        meta.displayName(styled("<blood><bold>🚀 Lanzacohetes de Asedio</bold></blood>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <blood>Artillería Pesada</blood>"),
                styled("<metal>Efecto:</metal> <white>Dispara un cohete explosivo de largo alcance</white>"),
                styled("<metal>Munición:</metal> <warn>Requiere Cohete de Asedio en inventario</warn>"),
                styled("<metal>Recarga:</metal> <warn>4s entre disparos</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Asedio</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    // 18. ROCKET AMMO (Stackable x16 3D Warhead)
    public ItemStack createRocketAmmo() {
        ItemStack item = new ItemStack(Material.FIREWORK_STAR, 1);
        ItemMeta meta = item.getItemMeta();
        meta.setMaxStackSize(16);
        meta.setEnchantmentGlintOverride(false);
        meta.addItemFlags(ItemFlag.HIDE_ATTRIBUTES, ItemFlag.HIDE_ENCHANTS, ItemFlag.HIDE_ADDITIONAL_TOOLTIP);
        Integer cmd = CustomModelIds.cmdForSpecialId("ROCKET_AMMO");
        if (cmd != null) {
            BlockVisualService.applyCustomModelData(meta, cmd);
        }
        meta.getPersistentDataContainer().set(specialIdKey, PersistentDataType.STRING, "ROCKET_AMMO");
        meta.displayName(styled("<rust><bold>🧨 Cohete de Asedio</bold></rust>"));
        meta.lore(List.of(
                styled("<metal>Tipo:</metal> <rust>Munición Explosiva</rust>"),
                styled("<metal>Uso:</metal> <white>Munición para el Lanzacohetes de Asedio</white>"),
                styled("<dark_gray>Apilable x16 · Se consume al disparar</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    private boolean consumeRocketAmmo(Player player) {
        if (player.getGameMode() == GameMode.CREATIVE) return true;
        Inventory inv = player.getInventory();
        for (int i = 0; i < inv.getSize(); i++) {
            ItemStack stack = inv.getItem(i);
            if (stack != null && "ROCKET_AMMO".equals(getSpecialId(stack))) {
                if (stack.getAmount() > 1) {
                    stack.setAmount(stack.getAmount() - 1);
                } else {
                    inv.setItem(i, null);
                }
                return true;
            }
        }
        return false;
    }

    private int countRocketAmmo(Player player) {
        int total = 0;
        for (ItemStack stack : player.getInventory().getContents()) {
            if (stack != null && "ROCKET_AMMO".equals(getSpecialId(stack))) {
                total += stack.getAmount();
            }
        }
        return total;
    }

    private void fireRocketProjectile(Player shooter) {
        Location eye = shooter.getEyeLocation();
        World world = eye.getWorld();
        if (world == null) return;

        org.bukkit.util.Vector dir = eye.getDirection().normalize();
        Location startLoc = eye.clone().add(dir.clone().multiply(1.1));
        org.bukkit.util.Vector vel = dir.clone().multiply(1.45);

        // Launch sound, smoke backblast & slight recoil
        world.playSound(eye, Sound.ENTITY_FIREWORK_ROCKET_LAUNCH, 1.3f, 0.7f);
        world.playSound(eye, Sound.ENTITY_GENERIC_EXPLODE, 0.65f, 1.5f);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, eye.clone().subtract(dir.clone().multiply(0.8)), 8, 0.25, 0.25, 0.25, 0.04);
        world.spawnParticle(Particle.FLAME, startLoc, 10, 0.2, 0.2, 0.2, 0.06);
        shooter.setVelocity(shooter.getVelocity().add(dir.clone().multiply(-0.28)));

        // Visual 3D flying rocket ItemDisplay
        org.bukkit.entity.ItemDisplay rocketVisual = world.spawn(startLoc, org.bukkit.entity.ItemDisplay.class, d -> {
            d.setPersistent(false);
            d.setItemStack(createRocketAmmo());
            d.setItemDisplayTransform(org.bukkit.entity.ItemDisplay.ItemDisplayTransform.FIXED);
            d.setTransformation(new org.bukkit.util.Transformation(
                    new org.joml.Vector3f(0f, 0f, 0f),
                    new org.joml.AxisAngle4f(0f, 0f, 1f, 0f),
                    new org.joml.Vector3f(0.95f, 0.95f, 0.95f),
                    new org.joml.AxisAngle4f(0f, 0f, 1f, 0f)
            ));
        });

        Clan shooterClan = clanService.getClanByPlayer(shooter.getUniqueId());
        final Location current = startLoc.clone();
        final int[] ticks = {0};
        final int maxTicks = 45;

        Bukkit.getScheduler().runTaskTimer(plugin, task -> {
            ticks[0]++;
            if (!world.equals(current.getWorld()) || ticks[0] > maxTicks) {
                if (rocketVisual.isValid()) rocketVisual.remove();
                detonateRocket(shooter, current);
                task.cancel();
                return;
            }

            // Subtle realistic rocket arc
            vel.setY(vel.getY() - 0.012);

            // Sub-stepped collision detection (3 sub-steps/tick) to never tunnel through 1-block walls
            org.bukkit.util.Vector step = vel.clone().multiply(1.0 / 3.0);
            boolean impacted = false;
            for (int s = 0; s < 3; s++) {
                current.add(step);
                if (!world.isChunkLoaded(current.getBlockX() >> 4, current.getBlockZ() >> 4)) {
                    if (rocketVisual.isValid()) rocketVisual.remove();
                    task.cancel();
                    return;
                }
                Block hitBlock = current.getBlock();
                if (hitBlock.getType().isSolid()) {
                    current.subtract(step.clone().multiply(0.5));
                    impacted = true;
                    break;
                }
                for (org.bukkit.entity.Entity e : world.getNearbyEntities(current, 1.0, 1.0, 1.0)) {
                    if (!(e instanceof org.bukkit.entity.LivingEntity target) || e.equals(shooter)) continue;
                    if (target instanceof Player tp) {
                        if (tp.getGameMode() == GameMode.SPECTATOR) continue;
                        if (shooterClan != null && shooterClan.isMember(tp.getUniqueId())) continue;
                    }
                    impacted = true;
                    break;
                }
                if (impacted) break;
            }

            if (impacted) {
                if (rocketVisual.isValid()) rocketVisual.remove();
                detonateRocket(shooter, current);
                task.cancel();
                return;
            }

            if (rocketVisual.isValid()) {
                Location oriented = current.clone();
                oriented.setDirection(vel);
                rocketVisual.teleport(oriented);
            }

            // Blazing rocket exhaust trail
            world.spawnParticle(Particle.FLAME, current, 4, 0.08, 0.08, 0.08, 0.02);
            world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, current, 3, 0.12, 0.12, 0.12, 0.01);
            world.spawnParticle(Particle.SMOKE, current, 2, 0.10, 0.10, 0.10, 0.01);
        }, 1L, 1L);
    }

    private void detonateRocket(Player shooter, Location impactLoc) {
        World world = impactLoc.getWorld();
        if (world == null) return;
        if (isInSpawnSafeZone(impactLoc)) {
            world.spawnParticle(Particle.SMOKE, impactLoc, 16, 0.4, 0.4, 0.4, 0.05);
            world.playSound(impactLoc, Sound.BLOCK_FIRE_EXTINGUISH, 1.0f, 1.0f);
            return;
        }
        world.spawnParticle(Particle.EXPLOSION_EMITTER, impactLoc, 1, 0.2, 0.2, 0.2, 0);
        world.spawnParticle(Particle.FLAME, impactLoc, 24, 0.9, 0.9, 0.9, 0.12);
        world.spawnParticle(Particle.CAMPFIRE_COSY_SMOKE, impactLoc, 12, 0.7, 0.7, 0.7, 0.05);
        // Routes through EntityExplodeEvent -> BlockProtectionListener -> ProtectionService.filterExplosion
        world.createExplosion(impactLoc, 4.0f, false, true, shooter);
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

    /**
     * Clears the 2D humanoid armor asset_id on custom 3D helmets while keeping HEAD equippability,
     * so Minecraft 1.21.4+/26.x renders the full 3D item model on the player's head (CustomHeadLayer).
     */
    private void apply3DHelmetEquippable(ItemMeta meta) {
        org.bukkit.inventory.meta.components.EquippableComponent eq = meta.getEquippable();
        eq.setSlot(org.bukkit.inventory.EquipmentSlot.HEAD);
        eq.setModel(null);
        meta.setEquippable(eq);
    }

    // 17. HAZMAT MASK (Phase 5)
    public ItemStack createHazmatMask() {
        ItemStack item = new ItemStack(Material.CHAINMAIL_HELMET, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, "HAZMAT_MASK");
        apply3DHelmetEquippable(meta);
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
        if (slot == org.bukkit.inventory.EquipmentSlot.HEAD) {
            apply3DHelmetEquippable(meta);
        } else {
            applyArmorAsset(meta, "hazmat", slot);
        }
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
        if (slot == org.bukkit.inventory.EquipmentSlot.HEAD) {
            apply3DHelmetEquippable(meta);
        } else {
            applyArmorAsset(meta, "scrap", slot);
        }
        meta.displayName(styled("<rust><bold>🛡 " + title + "</bold></rust>"));
        meta.lore(List.of(
                styled("<metal>Set:</metal> <rust>Armadura de Chatarra Pesada</rust>"),
                styled("<metal>Set 4/4:</metal> <warn>Resistencia I pasiva en PvP/raids</warn>"),
                styled("<dark_gray>ID #" + shortId + " · Fase 5</dark_gray>")
        ));
        item.setItemMeta(meta);
        return item;
    }

    private static boolean is3DHelmetId(String specialId) {
        return "HAZMAT_MASK".equals(specialId)
                || "SCRAP_HELMET".equals(specialId)
                || "POWER_T60_HELMET".equals(specialId)
                || "VAULT_VISOR".equals(specialId)
                || "OUTLAW_HAT".equals(specialId)
                || "ARCTIC_HOOD".equals(specialId)
                || "ROADSIGN_HELMET".equals(specialId);
    }

    public ItemStack createArmorSetPiece(String id, Material mat, org.bukkit.inventory.EquipmentSlot slot,
                                         String assetName, String colorTag, String icon, String title,
                                         String setLabel, String bonusText, String extraPassive) {
        ItemStack item = new ItemStack(mat, 1);
        ItemMeta meta = item.getItemMeta();
        String shortId = stampSpecialMeta(meta, id);
        if (slot == org.bukkit.inventory.EquipmentSlot.HEAD) {
            apply3DHelmetEquippable(meta);
        } else {
            applyArmorAsset(meta, assetName, slot);
        }
        meta.displayName(styled("<" + colorTag + "><bold>" + icon + " " + title + "</bold></" + colorTag + ">"));
        List<Component> lore = new ArrayList<>();
        lore.add(styled("<metal>Set:</metal> <" + colorTag + ">" + setLabel + "</" + colorTag + ">"));
        if (extraPassive != null && !extraPassive.isEmpty()) {
            lore.add(styled("<metal>Pasiva:</metal> <white>" + extraPassive + "</white>"));
        }
        lore.add(styled("<metal>Set 4/4:</metal> <warn>" + bonusText + "</warn>"));
        lore.add(styled("<dark_gray>ID #" + shortId + " · Armadura Especial</dark_gray>"));
        meta.lore(lore);
        item.setItemMeta(meta);
        return item;
    }

    public List<ItemStack> createArmorSetBundle(String setKey) {
        if (setKey == null) return List.of();
        return switch (setKey.toLowerCase(Locale.ROOT)) {
            case "set_hazmat" -> List.of(
                    createByType("HAZMAT_MASK", null), createByType("HAZMAT_CHESTPLATE", null),
                    createByType("HAZMAT_LEGGINGS", null), createByType("HAZMAT_BOOTS", null));
            case "set_scrap" -> List.of(
                    createByType("SCRAP_HELMET", null), createByType("SCRAP_CHESTPLATE", null),
                    createByType("SCRAP_LEGGINGS", null), createByType("SCRAP_BOOTS", null));
            case "set_t60", "set_power_t60" -> List.of(
                    createByType("POWER_T60_HELMET", null), createByType("POWER_T60_CHESTPLATE", null),
                    createByType("POWER_T60_LEGGINGS", null), createByType("POWER_T60_BOOTS", null));
            case "set_vault", "set_vault_suit" -> List.of(
                    createByType("VAULT_VISOR", null), createByType("VAULT_CHESTPLATE", null),
                    createByType("VAULT_LEGGINGS", null), createByType("VAULT_BOOTS", null));
            case "set_outlaw" -> List.of(
                    createByType("OUTLAW_HAT", null), createByType("OUTLAW_CHESTPLATE", null),
                    createByType("OUTLAW_LEGGINGS", null), createByType("OUTLAW_BOOTS", null));
            case "set_arctic", "set_arctic_suit" -> List.of(
                    createByType("ARCTIC_HOOD", null), createByType("ARCTIC_CHESTPLATE", null),
                    createByType("ARCTIC_LEGGINGS", null), createByType("ARCTIC_BOOTS", null));
            case "set_roadsign" -> List.of(
                    createByType("ROADSIGN_HELMET", null), createByType("ROADSIGN_CHESTPLATE", null),
                    createByType("ROADSIGN_LEGGINGS", null), createByType("ROADSIGN_BOOTS", null));
            default -> List.of();
        };
    }

    public ItemStack createByType(String type, String clanName) {
        ItemStack item = buildByType(type, clanName);
        if (item != null && isSpecialItem(item)) refreshSpecialItem(item);
        return item;
    }

    private ItemStack buildByType(String type, String clanName) {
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
            case "ROCKET_LAUNCHER", "RPG", "LAUNCHER" -> createRocketLauncher();
            case "ROCKET_AMMO", "ROCKET", "AMMO" -> createRocketAmmo();
            case "HAZMAT", "HAZMAT_MASK" -> createHazmatMask();
            case "HAZMAT_CHEST", "HAZMAT_CHESTPLATE" -> createHazmatPiece("HAZMAT_CHESTPLATE", Material.CHAINMAIL_CHESTPLATE, org.bukkit.inventory.EquipmentSlot.CHEST, "Peto Hazmat");
            case "HAZMAT_LEGS", "HAZMAT_LEGGINGS" -> createHazmatPiece("HAZMAT_LEGGINGS", Material.CHAINMAIL_LEGGINGS, org.bukkit.inventory.EquipmentSlot.LEGS, "Pantalones Hazmat");
            case "HAZMAT_BOOTS" -> createHazmatPiece("HAZMAT_BOOTS", Material.CHAINMAIL_BOOTS, org.bukkit.inventory.EquipmentSlot.FEET, "Botas Hazmat");
            case "SCRAP_HELMET" -> createScrapPiece("SCRAP_HELMET", Material.IRON_HELMET, org.bukkit.inventory.EquipmentSlot.HEAD, "Casco de Chatarra");
            case "SCRAP_CHEST", "SCRAP_CHESTPLATE" -> createScrapPiece("SCRAP_CHESTPLATE", Material.IRON_CHESTPLATE, org.bukkit.inventory.EquipmentSlot.CHEST, "Pechera de Chatarra");
            case "SCRAP_LEGS", "SCRAP_LEGGINGS" -> createScrapPiece("SCRAP_LEGGINGS", Material.IRON_LEGGINGS, org.bukkit.inventory.EquipmentSlot.LEGS, "Grebas de Chatarra");
            case "SCRAP_BOOTS" -> createScrapPiece("SCRAP_BOOTS", Material.IRON_BOOTS, org.bukkit.inventory.EquipmentSlot.FEET, "Botas de Chatarra");

            // Servoarmadura T-60 (Fallout — Endgame Netherite)
            case "T60_HELMET", "POWER_T60_HELMET" -> createArmorSetPiece("POWER_T60_HELMET", Material.NETHERITE_HELMET, EquipmentSlot.HEAD,
                    "power_t60", "metal", "⚙", "Casco Servoarmadura T-60", "Servoarmadura T-60", "Resistencia I + Fuerza I", "Faro Táctico (Visión Nocturna)");
            case "T60_CHEST", "POWER_T60_CHESTPLATE" -> createArmorSetPiece("POWER_T60_CHESTPLATE", Material.NETHERITE_CHESTPLATE, EquipmentSlot.CHEST,
                    "power_t60", "metal", "⚙", "Torso Servoarmadura T-60", "Servoarmadura T-60", "Resistencia I + Fuerza I", null);
            case "T60_LEGS", "POWER_T60_LEGGINGS" -> createArmorSetPiece("POWER_T60_LEGGINGS", Material.NETHERITE_LEGGINGS, EquipmentSlot.LEGS,
                    "power_t60", "metal", "⚙", "Piernas Servoarmadura T-60", "Servoarmadura T-60", "Resistencia I + Fuerza I", null);
            case "T60_BOOTS", "POWER_T60_BOOTS" -> createArmorSetPiece("POWER_T60_BOOTS", Material.NETHERITE_BOOTS, EquipmentSlot.FEET,
                    "power_t60", "metal", "⚙", "Botas Servoarmadura T-60", "Servoarmadura T-60", "Resistencia I + Fuerza I", null);

            // Traje del Refugio 111 (Fallout — Early-Mid Chainmail)
            case "VAULT_VISOR", "VAULT_HELMET" -> createArmorSetPiece("VAULT_VISOR", Material.CHAINMAIL_HELMET, EquipmentSlot.HEAD,
                    "vault_suit", "money", "⚡", "Gafas Pip-Tech del Refugio", "Traje del Refugio 111", "Prisa Minera I + Velocidad I", null);
            case "VAULT_CHEST", "VAULT_CHESTPLATE" -> createArmorSetPiece("VAULT_CHESTPLATE", Material.CHAINMAIL_CHESTPLATE, EquipmentSlot.CHEST,
                    "vault_suit", "money", "⚡", "Mono del Refugio 111", "Traje del Refugio 111", "Prisa Minera I + Velocidad I", null);
            case "VAULT_LEGS", "VAULT_LEGGINGS" -> createArmorSetPiece("VAULT_LEGGINGS", Material.CHAINMAIL_LEGGINGS, EquipmentSlot.LEGS,
                    "vault_suit", "money", "⚡", "Pantalón del Refugio 111", "Traje del Refugio 111", "Prisa Minera I + Velocidad I", null);
            case "VAULT_BOOTS" -> createArmorSetPiece("VAULT_BOOTS", Material.CHAINMAIL_BOOTS, EquipmentSlot.FEET,
                    "vault_suit", "money", "⚡", "Botas del Refugio 111", "Traje del Refugio 111", "Prisa Minera I + Velocidad I", null);

            // Set de Forastero / Yermo (The Ghoul — Mid Iron)
            case "OUTLAW_HAT", "OUTLAW_HELMET" -> createArmorSetPiece("OUTLAW_HAT", Material.IRON_HELMET, EquipmentSlot.HEAD,
                    "outlaw", "rust", "🤠", "Sombrero de Forastero", "Atuendo de Forastero", "Velocidad I + Salto I", null);
            case "OUTLAW_CHEST", "OUTLAW_CHESTPLATE" -> createArmorSetPiece("OUTLAW_CHESTPLATE", Material.IRON_CHESTPLATE, EquipmentSlot.CHEST,
                    "outlaw", "rust", "🧥", "Gabardina de Forastero", "Atuendo de Forastero", "Velocidad I + Salto I", null);
            case "OUTLAW_LEGS", "OUTLAW_LEGGINGS" -> createArmorSetPiece("OUTLAW_LEGGINGS", Material.IRON_LEGGINGS, EquipmentSlot.LEGS,
                    "outlaw", "rust", "👖", "Pantalones de Forastero", "Atuendo de Forastero", "Velocidad I + Salto I", null);
            case "OUTLAW_BOOTS" -> createArmorSetPiece("OUTLAW_BOOTS", Material.IRON_BOOTS, EquipmentSlot.FEET,
                    "outlaw", "rust", "👢", "Botas de Forastero", "Atuendo de Forastero", "Velocidad I + Salto I", null);

            // Traje Ártico (Rust — Mid-Late Diamond)
            case "ARCTIC_HOOD", "ARCTIC_HELMET" -> createArmorSetPiece("ARCTIC_HOOD", Material.DIAMOND_HELMET, EquipmentSlot.HEAD,
                    "arctic_suit", "rad", "❄", "Capucha Ártica", "Traje Ártico", "Resistencia I + Inmunidad a Congelación", null);
            case "ARCTIC_CHEST", "ARCTIC_CHESTPLATE" -> createArmorSetPiece("ARCTIC_CHESTPLATE", Material.DIAMOND_CHESTPLATE, EquipmentSlot.CHEST,
                    "arctic_suit", "rad", "❄", "Parka Ártica", "Traje Ártico", "Resistencia I + Inmunidad a Congelación", null);
            case "ARCTIC_LEGS", "ARCTIC_LEGGINGS" -> createArmorSetPiece("ARCTIC_LEGGINGS", Material.DIAMOND_LEGGINGS, EquipmentSlot.LEGS,
                    "arctic_suit", "rad", "❄", "Pantalón Térmico Ártico", "Traje Ártico", "Resistencia I + Inmunidad a Congelación", null);
            case "ARCTIC_BOOTS" -> createArmorSetPiece("ARCTIC_BOOTS", Material.DIAMOND_BOOTS, EquipmentSlot.FEET,
                    "arctic_suit", "rad", "❄", "Botas Polares Árticas", "Traje Ártico", "Resistencia I + Inmunidad a Congelación", null);

            // Roadsign Raider (Rust — Mid Iron PvP)
            case "ROADSIGN_HELMET" -> createArmorSetPiece("ROADSIGN_HELMET", Material.IRON_HELMET, EquipmentSlot.HEAD,
                    "roadsign", "blood", "🛑", "Casco Coffee Can", "Armadura Roadsign Raider", "Fuerza I en PvP/Raids", null);
            case "ROADSIGN_CHEST", "ROADSIGN_CHESTPLATE" -> createArmorSetPiece("ROADSIGN_CHESTPLATE", Material.IRON_CHESTPLATE, EquipmentSlot.CHEST,
                    "roadsign", "blood", "🛑", "Chaleco de Señales STOP", "Armadura Roadsign Raider", "Fuerza I en PvP/Raids", null);
            case "ROADSIGN_LEGS", "ROADSIGN_LEGGINGS" -> createArmorSetPiece("ROADSIGN_LEGGINGS", Material.IRON_LEGGINGS, EquipmentSlot.LEGS,
                    "roadsign", "blood", "🛑", "Kilt de Señales", "Armadura Roadsign Raider", "Fuerza I en PvP/Raids", null);
            case "ROADSIGN_BOOTS" -> createArmorSetPiece("ROADSIGN_BOOTS", Material.IRON_BOOTS, EquipmentSlot.FEET,
                    "roadsign", "blood", "🛑", "Botas Roadsign", "Armadura Roadsign Raider", "Fuerza I en PvP/Raids", null);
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

        // In Bukkit/Paper, RIGHT_CLICK_AIR starts cancelled by default (useInteractedBlock == DENY).
        // Only ignore block interactions that another plugin genuinely cancelled.
        if (event.getAction() == Action.RIGHT_CLICK_BLOCK
                && event.useInteractedBlock() == org.bukkit.event.Event.Result.DENY
                && event.useItemInHand() == org.bukkit.event.Event.Result.DENY) {
            return;
        }

        if (event.getHand() != EquipmentSlot.HAND) {
            // Allow Riot Shield blocking, Berserk Relic holding, and Crossbow use in offhand
            if ("RIOT_SHIELD".equals(specialId) || "RELIC_BERSERK".equals(specialId) || "BOLT_CROSSBOW".equals(specialId)) {
                return;
            }
            event.setCancelled(true);
            return;
        }

        Player player = event.getPlayer();
        ensureCustomModelData(item, specialId);

        if (item.getAmount() > 1 && !isStackableSpecialItem(specialId)) {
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
                // Tiny anti-spam lock while the current flame burst is active (350ms), NOT a cooldown
                String burstKey = player.getUniqueId() + "_FLAMETHROWER_BURST";
                long now = System.currentTimeMillis();
                if (now < itemCooldowns.getOrDefault(burstKey, 0L)) return;

                ItemMeta meta = item.getItemMeta();
                int fuel = getFlamethrowerFuel(meta);
                if (fuel <= 0) {
                    item.subtract(1);
                    player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 0.9f);
                    player.sendActionBar(styled("<blood>🔥 Soplete agotado</blood>"));
                    return;
                }

                itemCooldowns.put(burstKey, now + 350L);
                fireFlamethrowerStream(player);

                int remaining = fuel - 1;
                if (remaining <= 0) {
                    item.subtract(1);
                    player.playSound(player.getLocation(), Sound.ENTITY_ITEM_BREAK, 1.0f, 0.9f);
                    player.sendActionBar(styled("<blood>🔥 ¡Última carga! Soplete agotado</blood>"));
                } else {
                    String uuid = meta.getPersistentDataContainer().get(instanceUuidKey, PersistentDataType.STRING);
                    String shortId = uuid != null && uuid.length() >= 8 ? uuid.substring(0, 8).toUpperCase(Locale.ROOT) : "FLAME";
                    meta.getPersistentDataContainer().set(flameFuelKey, PersistentDataType.INTEGER, remaining);
                    meta.lore(buildFlamethrowerLore(remaining, shortId));
                    item.setItemMeta(meta);
                    String fuelColor = remaining > (FLAMETHROWER_MAX_USES / 2) ? "rad" : (remaining > 6 ? "warn" : "blood");
                    player.sendActionBar(styled("<rust>🔥 Combustible:</rust> <" + fuelColor + ">" + remaining + "/" + FLAMETHROWER_MAX_USES + "</" + fuelColor + ">"));
                }
            }
            case "ROCKET_LAUNCHER" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                if (isInSpawnSafeZone(player.getLocation())) {
                    sendSpawnBlocked(player);
                    return;
                }
                if (!checkCooldown(player, "ROCKET_LAUNCHER", 4)) return;
                if (!consumeRocketAmmo(player)) {
                    clearCooldown(player, "ROCKET_LAUNCHER");
                    if (hudService != null) hudService.playSound(player, "error");
                    player.sendActionBar(styled("<blood>🚀 Sin munición: necesitas Cohetes de Asedio</blood>"));
                    return;
                }
                fireRocketProjectile(player);
                int left = countRocketAmmo(player);
                player.sendActionBar(styled("<rust>🚀 ¡Cohete disparado!</rust> <metal>· Munición restante:</metal> <warn>" + left + "</warn>"));
            }
            case "ROCKET_AMMO" -> {
                if (!rightClickAny) return;
                event.setCancelled(true);
                player.sendActionBar(styled("<metal>🧨 Munición de Cohete · Úsala con el</metal> <blood>Lanzacohetes de Asedio</blood>"));
            }
            case "BOLT_CROSSBOW" -> {
                if (!rightClickAny || !player.isSneaking()) return;
                if (!checkCooldown(player, "BOLT_CROSSBOW_LOAD", 18)) return;
                itemCooldowns.put(player.getUniqueId() + "_INCENDIARY_READY", System.currentTimeMillis() + 30_000L);
                player.getWorld().playSound(player.getLocation(), Sound.ITEM_CROSSBOW_LOADING_END, 1.0f, 0.9f);
                player.getWorld().spawnParticle(Particle.FLAME, player.getEyeLocation().add(player.getLocation().getDirection()), 8, 0.15, 0.15, 0.15, 0.02);
                player.sendActionBar(styled("<rust>🔥 Virote incendiario listo (30s)</rust>"));
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGH, ignoreCancelled = true)
    public void onBoltCrossbowShoot(org.bukkit.event.entity.EntityShootBowEvent event) {
        if (!(event.getEntity() instanceof Player shooter)) return;
        if (!"BOLT_CROSSBOW".equals(getSpecialId(event.getBow()))) return;
        // Built-in Piercing II; a higher vanilla enchantment is kept
        if (event.getProjectile() instanceof org.bukkit.entity.AbstractArrow arrow && arrow.getPierceLevel() < 2) {
            arrow.setPierceLevel(2);
        }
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
                    target.addPotionEffect(new PotionEffect(PotionEffectType.WITHER, 120, 0, true, true, true));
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
            player.addPotionEffect(new PotionEffect(PotionEffectType.STRENGTH, 120, 0));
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
            if (item == null || isPreviewSlot(inv, i) || !isSpecialItem(item)) continue;

            String specialId = getSpecialId(item);
            ensureCustomModelData(item, specialId);

            if (isStackableSpecialItem(specialId)) {
                continue;
            }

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

package com.rustcraft;

import com.rustcraft.command.ClanCommand;
import com.rustcraft.command.RustCraftCommand;
import com.rustcraft.hook.DynmapHook;
import com.rustcraft.hook.PlaceholderApiHook;
import com.rustcraft.hook.WorldEditHook;
import com.rustcraft.hook.WorldGuardHook;
import com.rustcraft.listener.BlockProtectionListener;
import com.rustcraft.listener.ClanChatListener;
import com.rustcraft.listener.ContainerProtectionListener;
import com.rustcraft.listener.PlayerConnectionListener;
import com.rustcraft.listener.WarCombatListener;
import com.rustcraft.service.*;
import com.rustcraft.storage.DatabaseManager;
import com.rustcraft.storage.SqliteClanRepository;
import com.rustcraft.ui.BlockVisualService;
import com.rustcraft.ui.FloatingTitleService;
import com.rustcraft.ui.HudService;
import com.rustcraft.ui.ResourcePackService;
import com.rustcraft.ui.WorldEffectsService;
import com.rustcraft.ui.menu.ChatPromptManager;
import com.rustcraft.ui.menu.ExternalMenuBridgeListener;
import com.rustcraft.ui.menu.MenuManager;
import org.bukkit.command.PluginCommand;
import org.bukkit.plugin.PluginManager;
import org.bukkit.plugin.java.JavaPlugin;

public final class RustCraftPlugin extends JavaPlugin {
    private static RustCraftPlugin instance;

    private DatabaseManager databaseManager;
    private SqliteClanRepository clanRepository;
    private ConfigService configService;
    private LocalizationService localizationService;
    private ClanService clanService;
    private ClanProgressionService progressionService;
    private ClanManagementService managementService;
    private LockService lockService;
    private ProtectionService protectionService;
    private ResupplyService resupplyService;
    private WarService warService;
    private StructureService structureService;
    private EconomyService economyService;
    private SpecialItemService specialItemService;
    private AirdropService airdropService;
    private LandmineService landmineService;
    private HudService hudService;
    private WorldEffectsService worldEffectsService;
    private ResourcePackService resourcePackService;
    private BlockVisualService blockVisualService;
    private FloatingTitleService floatingTitleService;
    private ChatPromptManager chatPromptManager;
    private MenuManager menuManager;
    private ExternalMenuBridgeListener externalMenuBridgeListener;
    private DynmapHook dynmapHook;
    private WorldEditHook worldEditHook;
    private WorldGuardHook worldGuardHook;
    private MetricsService metricsService;
    private AnnouncementService announcementService;

    private boolean vaultHooked = false;
    private boolean worldEditHooked = false;
    private boolean worldGuardHooked = false;
    private boolean placeholderApiHooked = false;

    @Override
    public void onEnable() {
        instance = this;
        long startTime = System.currentTimeMillis();

        getLogger().info("==========================================");
        getLogger().info(" RustCraft+ v" + getPluginMeta().getVersion() + " (Paper API 26.2 / Java 21)");
        getLogger().info(" Optimized for Debian VM & Raspberry Pi 4");
        getLogger().info("==========================================");

        // 1. Configuration & Localization
        this.configService = new ConfigService(this);
        this.localizationService = new LocalizationService(this, configService);

        // 2. Storage & Database (SQLite + HikariCP + safe schema migrations)
        this.databaseManager = new DatabaseManager(getDataFolder(), getLogger());
        this.clanRepository = new SqliteClanRepository(databaseManager, getLogger());

        // 3. Core & Progression Services
        this.clanService = new ClanService(this, configService, localizationService, clanRepository);
        this.clanService.initialize();

        this.progressionService = new ClanProgressionService(configService, localizationService, clanService, clanRepository);
        this.clanService.setProgressionService(progressionService);

        this.managementService = new ClanManagementService(localizationService, clanService, clanRepository);
        this.managementService.setProgressionService(progressionService);

        this.lockService = new LockService(clanService, localizationService, clanRepository);
        this.lockService.initialize();

        this.protectionService = new ProtectionService(clanService, configService, localizationService);
        this.protectionService.setLockService(lockService);
        this.protectionService.setProgressionService(progressionService);

        this.resupplyService = new ResupplyService(this, configService, localizationService, clanService, clanRepository);
        this.resupplyService.setProgressionService(progressionService);

        this.warService = new WarService(this, configService, localizationService, clanService, clanRepository);
        this.warService.setProgressionService(progressionService);
        this.clanService.setWarService(warService);

        this.economyService = new EconomyService(this, configService, localizationService, clanService, clanRepository);
        this.economyService.initialize();
        this.economyService.setProgressionService(progressionService);
        this.managementService.setEconomyService(economyService);
        this.warService.setEconomyService(economyService);
        this.resupplyService.setEconomyService(economyService);

        this.specialItemService = new SpecialItemService(this, clanService, protectionService, localizationService);
        this.protectionService.setSpecialItemService(specialItemService);
        this.economyService.setSpecialItemService(specialItemService);

        this.structureService = new StructureService(this, configService, clanService, clanRepository);
        this.structureService.setSpecialItemService(specialItemService);
        this.structureService.setLocalizationService(localizationService);
        this.structureService.setProgressionService(progressionService);
        this.protectionService.setStructureService(structureService);

        // 4. Visual, HUD, World Effects, Resource Pack, Tactical & GUI Services
        this.resourcePackService = new ResourcePackService(this, configService, localizationService);
        this.hudService = new HudService(this, configService, localizationService, clanService, warService);
        this.hudService.setResourcePackService(resourcePackService);

        this.blockVisualService = new BlockVisualService(this, configService, clanService, structureService, resourcePackService);
        this.blockVisualService.setLockService(lockService);

        this.worldEffectsService = new WorldEffectsService(
                this, configService, localizationService, clanService, warService, structureService, hudService);
        this.worldEffectsService.setBlockVisualService(blockVisualService);

        this.floatingTitleService = new FloatingTitleService(this, localizationService, structureService);

        this.airdropService = new AirdropService(this, localizationService, configService, specialItemService, hudService, blockVisualService);
        this.landmineService = new LandmineService(this, clanService, localizationService, clanRepository, hudService, blockVisualService);
        this.landmineService.initialize();
        this.blockVisualService.setLandmineService(landmineService);

        this.resourcePackService.setOnPlayerPackLoaded(player -> {
            blockVisualService.syncVisibilityForPlayer(player);
            hudService.refreshWarBossBars();
        });
        this.chatPromptManager = new ChatPromptManager(this, localizationService);
        this.menuManager = new MenuManager(this, chatPromptManager);

        // Cross-wire visual & tactical hooks
        this.clanService.setHudService(hudService);
        this.clanService.setWorldEffectsService(worldEffectsService);
        this.clanService.setLockService(lockService);
        this.clanService.setLandmineService(landmineService);
        this.clanService.setResupplyService(resupplyService);
        this.progressionService.setHudService(hudService);
        this.progressionService.setWorldEffectsService(worldEffectsService);
        this.lockService.setHudService(hudService);
        this.lockService.setBlockVisualService(blockVisualService);
        this.warService.setHudService(hudService);
        this.warService.setWorldEffectsService(worldEffectsService);
        this.resupplyService.setHudService(hudService);
        this.resupplyService.setWorldEffectsService(worldEffectsService);
        this.protectionService.setHudService(hudService);
        this.protectionService.setWorldEffectsService(worldEffectsService);
        this.specialItemService.setWorldEffectsService(worldEffectsService);
        this.specialItemService.setBlockVisualService(blockVisualService);
        this.specialItemService.setHudService(hudService);
        this.specialItemService.setLockService(lockService);
        this.specialItemService.setAirdropService(airdropService);
        this.specialItemService.setLandmineService(landmineService);
        this.specialItemService.setResupplyService(resupplyService);
        this.structureService.setHudService(hudService);
        this.structureService.setWorldEffectsService(worldEffectsService);
        this.structureService.setBlockVisualService(blockVisualService);
        this.structureService.setFloatingTitleService(floatingTitleService);
        this.structureService.rehydrateLoadedChunks();

        // Start scheduled tasks
        this.warService.initialize();
        this.resupplyService.start();
        this.specialItemService.start();
        this.landmineService.start();
        this.hudService.start();
        this.worldEffectsService.start();
        this.blockVisualService.start();
        this.floatingTitleService.start();
        this.menuManager.start();

        // 5. Soft-Dependencies Checking
        checkSoftDependencies();

        // 6. Listeners Registration
        PluginManager pm = getServer().getPluginManager();
        ClanChatListener chatListener = new ClanChatListener(clanService, configService, localizationService);
        chatListener.setChatPromptManager(chatPromptManager);

        pm.registerEvents(new BlockProtectionListener(protectionService), this);
        pm.registerEvents(new ContainerProtectionListener(protectionService, lockService, landmineService, clanService, resupplyService, specialItemService), this);
        PlayerConnectionListener connectionListener = new PlayerConnectionListener(clanService, hudService, worldEffectsService, structureService, managementService);
        connectionListener.setAirdropService(airdropService);
        pm.registerEvents(connectionListener, this);
        pm.registerEvents(new WarCombatListener(warService, economyService), this);
        pm.registerEvents(structureService, this);
        pm.registerEvents(specialItemService, this);
        pm.registerEvents(chatListener, this);
        pm.registerEvents(hudService, this);
        pm.registerEvents(worldEffectsService, this);
        pm.registerEvents(resourcePackService, this);
        pm.registerEvents(blockVisualService, this);
        pm.registerEvents(floatingTitleService, this);
        pm.registerEvents(menuManager, this);
        this.externalMenuBridgeListener = new ExternalMenuBridgeListener(this, configService);
        pm.registerEvents(externalMenuBridgeListener, this);
        this.externalMenuBridgeListener.start();

        this.announcementService = new AnnouncementService(this);
        pm.registerEvents(announcementService, this);

        // 7. Commands Registration
        ClanCommand clanCommand = new ClanCommand(
                clanService, configService, localizationService, chatListener,
                resupplyService, warService, economyService, menuManager, hudService,
                worldEffectsService, resourcePackService);
        PluginCommand clanCmd = getCommand("clan");
        if (clanCmd != null) {
            clanCmd.setExecutor(clanCommand);
            clanCmd.setTabCompleter(clanCommand);
        }

        RustCraftCommand rustCraftCommand = new RustCraftCommand(this, configService, localizationService);
        PluginCommand rcCmd = getCommand("rustcraft");
        if (rcCmd != null) {
            rcCmd.setExecutor(rustCraftCommand);
            rcCmd.setTabCompleter(rustCraftCommand);
        }

        long elapsed = System.currentTimeMillis() - startTime;
        getLogger().info("RustCraft+ successfully loaded in " + elapsed + " ms.");
    }

    @Override
    public void onDisable() {
        getLogger().info("Disabling RustCraft+...");

        if (announcementService != null) {
            announcementService.stop();
            announcementService.cleanupServerLinks();
        }
        if (externalMenuBridgeListener != null) externalMenuBridgeListener.stop();
        if (menuManager != null) menuManager.stop();
        if (airdropService != null) airdropService.stop();
        if (landmineService != null) landmineService.stop();
        if (specialItemService != null) specialItemService.stop();
        if (blockVisualService != null) blockVisualService.stop();
        if (floatingTitleService != null) floatingTitleService.stop();
        if (worldEffectsService != null) worldEffectsService.stop();
        if (hudService != null) hudService.stop();
        if (resourcePackService != null) resourcePackService.clear();
        if (clanService != null) clanService.cancelAllTeleports();
        if (dynmapHook != null) dynmapHook.cleanup();
        if (resupplyService != null) resupplyService.stop();
        if (warService != null) warService.stop();
        if (databaseManager != null) databaseManager.close();

        getLogger().info("RustCraft+ successfully disabled.");
    }

    private void checkSoftDependencies() {
        PluginManager pm = getServer().getPluginManager();

        if (pm.isPluginEnabled("Vault") && economyService.isVaultAvailable()) {
            vaultHooked = true;
            getLogger().info("[Hooks] Vault detected and Economy provider linked!");
        } else {
            getLogger().warning("[Hooks] Vault or Economy provider not found. Economy commands require an active Vault economy.");
        }

        this.worldEditHook = new WorldEditHook(this);
        this.worldEditHooked = this.worldEditHook.initialize();
        if (worldEditHooked) {
            this.structureService.setWorldEditHook(worldEditHook);
            int schems = worldEditHook.countInstalledSchematics();
            getLogger().info("[Hooks] WorldEdit detected! Schematic engine enabled (" + schems
                    + " .schem files loaded from plugins/RustCraftPlus/schematics/).");
        } else {
            getLogger().warning("[Hooks] WorldEdit not found! Schematic structure engine disabled.");
        }

        this.worldGuardHook = new WorldGuardHook(this);
        this.worldGuardHooked = this.worldGuardHook.initialize();
        if (worldGuardHooked) {
            this.structureService.setWorldGuardHook(worldGuardHook);
            getLogger().info("[Hooks] WorldGuard detected! Monument protection enabled.");
        } else {
            getLogger().info("[Hooks] WorldGuard not found. Monument region protection disabled.");
        }

        if (pm.isPluginEnabled("PlaceholderAPI")) {
            placeholderApiHooked = PlaceholderApiHook.register(this);
            if (placeholderApiHooked) {
                getLogger().info("[Hooks] PlaceholderAPI detected! Expansion registered.");
            }
        } else {
            getLogger().warning("[Hooks] PlaceholderAPI not found. Placeholders will not be registered.");
        }

        this.dynmapHook = new DynmapHook(this);
        this.dynmapHook.initialize();
        this.clanService.setDynmapHook(dynmapHook);

        this.metricsService = new MetricsService(this, configService);
        this.metricsService.start();
    }

    public static RustCraftPlugin getInstance() { return instance; }
    public ClanService getClanService() { return clanService; }
    public ClanProgressionService getProgressionService() { return progressionService; }
    public ClanManagementService getManagementService() { return managementService; }
    public LockService getLockService() { return lockService; }
    public ProtectionService getProtectionService() { return protectionService; }
    public ResupplyService getResupplyService() { return resupplyService; }
    public WarService getWarService() { return warService; }
    public StructureService getStructureService() { return structureService; }
    public ConfigService getConfigService() { return configService; }
    public LocalizationService getLocalizationService() { return localizationService; }
    public EconomyService getEconomyService() { return economyService; }
    public SpecialItemService getSpecialItemService() { return specialItemService; }
    public LandmineService getLandmineService() { return landmineService; }
    public AirdropService getAirdropService() { return airdropService; }
    public WorldEditHook getWorldEditHook() { return worldEditHook; }
    public WorldGuardHook getWorldGuardHook() { return worldGuardHook; }
    public HudService getHudService() { return hudService; }
    public WorldEffectsService getWorldEffectsService() { return worldEffectsService; }
    public ResourcePackService getResourcePackService() { return resourcePackService; }
    public BlockVisualService getBlockVisualService() { return blockVisualService; }
    public FloatingTitleService getFloatingTitleService() { return floatingTitleService; }
    public MenuManager getMenuManager() { return menuManager; }
    public DynmapHook getDynmapHook() { return dynmapHook; }
    public MetricsService getMetricsService() { return metricsService; }
    public AnnouncementService getAnnouncementService() { return announcementService; }
    public boolean isVaultHooked() { return vaultHooked; }
    public boolean isWorldEditHooked() { return worldEditHooked; }
    public boolean isWorldGuardHooked() { return worldGuardHooked; }
    public boolean isPlaceholderApiHooked() { return placeholderApiHooked; }
}

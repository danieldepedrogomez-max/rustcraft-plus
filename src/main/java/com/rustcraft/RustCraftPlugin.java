package com.rustcraft;

import com.rustcraft.command.ClanCommand;
import com.rustcraft.command.RustCraftCommand;
import com.rustcraft.hook.DynmapHook;
import com.rustcraft.hook.PlaceholderApiHook;
import com.rustcraft.listener.BlockProtectionListener;
import com.rustcraft.listener.ClanChatListener;
import com.rustcraft.listener.ContainerProtectionListener;
import com.rustcraft.listener.PlayerConnectionListener;
import com.rustcraft.listener.WarCombatListener;
import com.rustcraft.service.ClanService;
import com.rustcraft.service.ConfigService;
import com.rustcraft.service.EconomyService;
import com.rustcraft.service.LocalizationService;
import com.rustcraft.service.MetricsService;
import com.rustcraft.service.ProtectionService;
import com.rustcraft.service.ResupplyService;
import com.rustcraft.service.SpecialItemService;
import com.rustcraft.service.StructureService;
import com.rustcraft.service.WarService;
import com.rustcraft.storage.DatabaseManager;
import com.rustcraft.storage.SqliteClanRepository;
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
    private ProtectionService protectionService;
    private ResupplyService resupplyService;
    private WarService warService;
    private StructureService structureService;
    private EconomyService economyService;
    private SpecialItemService specialItemService;
    private DynmapHook dynmapHook;
    private MetricsService metricsService;

    private boolean vaultHooked = false;
    private boolean worldEditHooked = false;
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

        // 2. Storage & Database (SQLite + HikariCP)
        this.databaseManager = new DatabaseManager(getDataFolder(), getLogger());
        this.clanRepository = new SqliteClanRepository(databaseManager, getLogger());

        // 3. Core Services
        this.clanService = new ClanService(this, configService, localizationService, clanRepository);
        this.clanService.initialize();

        this.protectionService = new ProtectionService(clanService, configService, localizationService);
        this.resupplyService = new ResupplyService(this, configService, localizationService, clanService, clanRepository);

        this.warService = new WarService(this, configService, localizationService, clanService, clanRepository);
        this.clanService.setWarService(warService);

        this.economyService = new EconomyService(this, configService, localizationService, clanService, clanRepository);
        this.warService.setEconomyService(economyService);
        this.resupplyService.setEconomyService(economyService);

        this.warService.initialize();
        this.resupplyService.start();

        this.specialItemService = new SpecialItemService(this, clanService, protectionService, localizationService);
        this.structureService = new StructureService(this, configService, clanService, clanRepository);

        // 4. Soft-Dependencies Checking
        checkSoftDependencies();

        // 5. Listeners Registration
        PluginManager pm = getServer().getPluginManager();
        ClanChatListener chatListener = new ClanChatListener(clanService, configService);
        pm.registerEvents(new BlockProtectionListener(protectionService), this);
        pm.registerEvents(new ContainerProtectionListener(protectionService), this);
        pm.registerEvents(new PlayerConnectionListener(clanService), this);
        pm.registerEvents(new WarCombatListener(warService), this);
        pm.registerEvents(structureService, this);
        pm.registerEvents(specialItemService, this);
        pm.registerEvents(chatListener, this);

        // 6. Commands Registration
        ClanCommand clanCommand = new ClanCommand(clanService, configService, localizationService, chatListener, resupplyService, warService, economyService);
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

        if (clanService != null) {
            clanService.cancelAllTeleports();
        }

        if (dynmapHook != null) {
            dynmapHook.cleanup();
        }

        if (resupplyService != null) {
            resupplyService.stop();
        }

        if (warService != null) {
            warService.stop();
        }

        if (databaseManager != null) {
            databaseManager.close();
        }

        getLogger().info("RustCraft+ successfully disabled.");
    }

    private void checkSoftDependencies() {
        PluginManager pm = getServer().getPluginManager();

        if (pm.isPluginEnabled("Vault") && economyService.isVaultAvailable()) {
            vaultHooked = true;
            getLogger().info("[Hooks] Vault detected and Economy provider linked!");
        } else {
            getLogger().warning("[Hooks] Vault or Economy provider not found. Economy commands (/clan deposit, withdraw, bounty) will require an active Vault economy.");
        }

        if (pm.isPluginEnabled("WorldEdit") || pm.isPluginEnabled("FastAsyncWorldEdit")) {
            worldEditHooked = true;
            getLogger().info("[Hooks] WorldEdit detected! Schematic structure generation enabled.");
        } else {
            getLogger().warning("[Hooks] WorldEdit not found. Using built-in procedural structure generator.");
        }

        if (pm.isPluginEnabled("PlaceholderAPI")) {
            placeholderApiHooked = PlaceholderApiHook.register(this);
            if (placeholderApiHooked) {
                getLogger().info("[Hooks] PlaceholderAPI detected! Expansion registered (%rustcraft_clan%, %rustcraft_clan_level%, %rustcraft_clan_kills%, %rustcraft_war_status%, %rustcraft_clan_value%).");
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

    public static RustCraftPlugin getInstance() {
        return instance;
    }

    public ClanService getClanService() {
        return clanService;
    }

    public ProtectionService getProtectionService() {
        return protectionService;
    }

    public ResupplyService getResupplyService() {
        return resupplyService;
    }

    public WarService getWarService() {
        return warService;
    }

    public StructureService getStructureService() {
        return structureService;
    }

    public ConfigService getConfigService() {
        return configService;
    }

    public LocalizationService getLocalizationService() {
        return localizationService;
    }

    public boolean isVaultHooked() {
        return vaultHooked;
    }

    public boolean isWorldEditHooked() {
        return worldEditHooked;
    }

    public boolean isPlaceholderApiHooked() {
        return placeholderApiHooked;
    }

    public EconomyService getEconomyService() {
        return economyService;
    }

    public SpecialItemService getSpecialItemService() {
        return specialItemService;
    }

    public DynmapHook getDynmapHook() {
        return dynmapHook;
    }

    public MetricsService getMetricsService() {
        return metricsService;
    }
}

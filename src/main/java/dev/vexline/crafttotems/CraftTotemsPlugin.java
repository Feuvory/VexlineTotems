package dev.vexline.crafttotems;

import dev.vexline.crafttotems.command.TotemCommand;
import dev.vexline.crafttotems.database.Database;
import dev.vexline.crafttotems.gui.TotemMenu;
import dev.vexline.crafttotems.hook.PlaceholderHook;
import dev.vexline.crafttotems.hook.WorldGuardHook;
import dev.vexline.crafttotems.listener.*;
import dev.vexline.crafttotems.manager.*;
import dev.vexline.crafttotems.totem.PassiveService;
import dev.vexline.crafttotems.totem.TotemItemFactory;
import dev.vexline.crafttotems.totem.UltimateService;
import dev.vexline.crafttotems.util.AntiAbuseTracker;
import dev.vexline.crafttotems.util.Keys;
import dev.vexline.crafttotems.util.Messages;
import org.bukkit.Bukkit;
import org.bukkit.entity.Player;
import org.bukkit.plugin.java.JavaPlugin;

public final class CraftTotemsPlugin extends JavaPlugin {
    private Keys keys;
    private Messages messages;
    private TotemItemFactory itemFactory;
    private Database database;
    private ProfileManager profileManager;
    private CooldownManager cooldownManager;
    private SeasonManager seasonManager;
    private TotemManager totemManager;
    private PassiveService passiveService;
    private UltimateService ultimateService;
    private WorldGuardHook worldGuardHook;
    private PlaceholderHook placeholderHook;
    private BloodFrostManager bloodFrostManager;
    private HudManager hudManager;
    private EventManager eventManager;
    private TotemMenu totemMenu;
    private AntiAbuseTracker antiAbuseTracker;

    @Override
    public void onEnable() {
        this.keys = new Keys(this);
        saveDefaultConfig();
        this.messages = new Messages(this);
        this.itemFactory = new TotemItemFactory(this);
        itemFactory.registerRecipes();

        this.database = new Database(this);
        database.open();
        this.profileManager = new ProfileManager(this, database);
        this.cooldownManager = new CooldownManager(this);
        this.seasonManager = new SeasonManager(this);
        this.antiAbuseTracker = new AntiAbuseTracker(this);
        this.totemManager = new TotemManager(this, profileManager, itemFactory);
        this.passiveService = new PassiveService(this);
        this.ultimateService = new UltimateService(this);
        this.worldGuardHook = new WorldGuardHook(this);
        this.hudManager = new HudManager(this);
        this.eventManager = new EventManager(this);
        this.bloodFrostManager = new BloodFrostManager(this, database, itemFactory);
        bloodFrostManager.loadStateAsync();
        this.totemMenu = new TotemMenu(this);
        this.placeholderHook = new PlaceholderHook(this);
        placeholderHook.register();

        TotemProtectionListener protectionListener = new TotemProtectionListener(this);
        WindListener windListener = new WindListener(this);

        var pm = Bukkit.getPluginManager();
        pm.registerEvents(new PlayerLifecycleListener(this), this);
        pm.registerEvents(new GuiListener(this), this);
        pm.registerEvents(protectionListener, this);
        pm.registerEvents(new HarvestListener(this, antiAbuseTracker), this);
        pm.registerEvents(new ForgeListener(this), this);
        pm.registerEvents(new CauldronListener(this), this);
        pm.registerEvents(windListener, this);
        pm.registerEvents(new CombatAndUltListener(this), this);

        TotemCommand command = new TotemCommand(this);
        if (getCommand("totem") != null) {
            getCommand("totem").setExecutor(command);
            getCommand("totem").setTabCompleter(command);
        }

        for (Player player : Bukkit.getOnlinePlayers()) {
            profileManager.loadAsync(player);
        }

        Bukkit.getScheduler().runTaskTimer(this, seasonManager::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            passiveService.tick();
            protectionListener.auditOffhands();
        }, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, eventManager::tick, 20L, 20L);
        Bukkit.getScheduler().runTaskTimer(this, () -> Bukkit.getOnlinePlayers()
                .forEach(player -> dev.vexline.crafttotems.util.Cosmetic.aura(this, player)), 4L, 4L);
        long hudInterval = Math.max(5L, getConfig().getLong("hud.update-interval-ticks", 10L));
        Bukkit.getScheduler().runTaskTimer(this, hudManager::tick, hudInterval, hudInterval);
        Bukkit.getScheduler().runTaskTimer(this, profileManager::saveAll, 100L, 100L);
        Bukkit.getScheduler().runTaskTimer(this, windListener::tickExploration, 100L, 100L);
        Bukkit.getScheduler().runTaskTimer(this, () -> {
            antiAbuseTracker.cleanup();
            cooldownManager.cleanup();
            ultimateService.cleanupBuffs();
        }, 1200L, 1200L);

        getLogger().info("CraftTotems enabled. Seasonal archetypes, SQLite storage and integrations initialized.");
    }

    @Override
    public void onDisable() {
        itemFactory.unregisterRecipes();
        if (placeholderHook != null) placeholderHook.unregister();
        if (bloodFrostManager != null) bloodFrostManager.shutdown();
        if (hudManager != null) hudManager.clearAll();
        if (passiveService != null) {
            for (Player player : Bukkit.getOnlinePlayers()) passiveService.removeAll(player);
        }
        Bukkit.getScheduler().cancelTasks(this);
        if (profileManager != null) profileManager.saveAll();
        if (database != null) database.close();
    }

    public void reloadPluginConfig() {
        reloadConfig();
        messages.reload();
        itemFactory.registerRecipes();
        placeholderHook.register();
    }

    public boolean isPlaceholderApiEnabled() {
        return placeholderHook != null && placeholderHook.isRegistered();
    }

    public Keys keys() { return keys; }
    public Messages messages() { return messages; }
    public TotemItemFactory items() { return itemFactory; }
    public Database database() { return database; }
    public ProfileManager profileManager() { return profileManager; }
    public CooldownManager cooldowns() { return cooldownManager; }
    public SeasonManager seasons() { return seasonManager; }
    public TotemManager totems() { return totemManager; }
    public PassiveService passives() { return passiveService; }
    public UltimateService ultimates() { return ultimateService; }
    public WorldGuardHook worldGuard() { return worldGuardHook; }
    public PlaceholderHook placeholders() { return placeholderHook; }
    public BloodFrostManager bloodFrost() { return bloodFrostManager; }
    public EventManager events() { return eventManager; }
    public HudManager hud() { return hudManager; }
    public TotemMenu menu() { return totemMenu; }
    public AntiAbuseTracker antiAbuse() { return antiAbuseTracker; }
}

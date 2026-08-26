package hu.nodayy.minespawn;

import org.bukkit.Bukkit;
import org.bukkit.ChatColor;
import org.bukkit.Location;
import org.bukkit.World;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.command.TabExecutor;
import org.bukkit.configuration.ConfigurationSection;
import org.bukkit.configuration.file.FileConfiguration;
import org.bukkit.configuration.file.YamlConfiguration;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.player.PlayerQuitEvent;
import org.bukkit.event.player.PlayerCommandPreprocessEvent;
import org.bukkit.event.player.PlayerTeleportEvent;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.scheduler.BukkitTask;

import java.io.File;
import java.io.IOException;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import java.util.logging.Level;

/** Saves player positions in the configured world and provides lobby/world commands. */
public final class Main extends JavaPlugin implements Listener, TabExecutor {
    private File dataFile;
    private FileConfiguration data;
    private BukkitTask saveTask;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadData();
        Bukkit.getPluginManager().registerEvents(this, this);

        registerCommand("lobby");
        registerCommand("spawn");
        registerCommand("vilag");
        registerCommand("minespawn");
        startSaveTask();
    }

    @Override
    public void onDisable() {
        if (saveTask != null) {
            saveTask.cancel();
        }
        savePositionsInWorld();
        saveData();
    }

    private void registerCommand(String name) {
        if (getCommand(name) == null) {
            getLogger().severe("Missing command declaration: " + name);
            return;
        }
        getCommand(name).setExecutor(this);
        getCommand(name).setTabCompleter(this);
    }

    private void loadData() {
        dataFile = new File(getDataFolder(), "data.yml");
        data = YamlConfiguration.loadConfiguration(dataFile);
    }

    private void saveData() {
        try {
            data.save(dataFile);
        } catch (IOException exception) {
            getLogger().log(Level.SEVERE, "Could not save data.yml", exception);
        }
    }

    private void startSaveTask() {
        if (saveTask != null) {
            saveTask.cancel();
        }
        long period = Math.max(1, getConfig().getLong("position-save-interval-minutes", 5)) * 60L * 20L;
        saveTask = Bukkit.getScheduler().runTaskTimer(this, () -> {
            savePositionsInWorld();
            saveData();
        }, period, period);
    }

    private void savePositionsInWorld() {
        for (Player player : Bukkit.getOnlinePlayers()) {
            if (isTrackedWorld(player.getWorld())) {
                savePosition(player, player.getLocation());
            }
        }
    }

    /** Every value under worlds: is a world whose last position should be retained. */
    private boolean isTrackedWorld(World world) {
        return configuredWorldNames().stream().anyMatch(world.getName()::equalsIgnoreCase);
    }

    private void savePosition(Player player, Location location) {
        data.set("last-positions." + player.getUniqueId() + "." + location.getWorld().getName(), location);
    }

    private Location getSavedPosition(UUID uuid, World world) {
        Location location = data.getLocation("last-positions." + uuid + "." + world.getName());
        return location != null && location.getWorld() != null ? location : null;
    }

    private Set<String> configuredWorldNames() {
        ConfigurationSection worlds = getConfig().getConfigurationSection("worlds");
        if (worlds == null) {
            return Collections.emptySet();
        }

        Set<String> names = new HashSet<>();
        for (String key : worlds.getKeys(false)) {
            String name = worlds.getString(key);
            if (name != null && !name.isBlank()) {
                names.add(name);
            }
        }
        return names;
    }

    private Location configuredLocation(String path) {
        String worldName = getConfig().getString(path + ".world");
        World world = worldName == null ? null : Bukkit.getWorld(worldName);
        if (world == null) {
            return null;
        }
        return new Location(world,
                getConfig().getDouble(path + ".x"),
                getConfig().getDouble(path + ".y"),
                getConfig().getDouble(path + ".z"),
                (float) getConfig().getDouble(path + ".yaw", 0),
                (float) getConfig().getDouble(path + ".pitch", 0));
    }

    @EventHandler
    public void onQuit(PlayerQuitEvent event) {
        if (isTrackedWorld(event.getPlayer().getWorld())) {
            savePosition(event.getPlayer(), event.getPlayer().getLocation());
            saveData();
        }
    }

    @EventHandler
    public void onTeleport(PlayerTeleportEvent event) {
        if (isTrackedWorld(event.getFrom().getWorld()) && !event.getFrom().getWorld().equals(event.getTo().getWorld())) {
            savePosition(event.getPlayer(), event.getFrom());
            saveData();
        }

    }

    /**
     * Bukkit commands must normally be declared in plugin.yml. This event lets every
     * key under {@code worlds:} act as a command too, so adding
     * {@code remenyhc: remenyhc} enables /remenyhc without changing the JAR.
     */
    @EventHandler
    public void onConfiguredWorldCommand(PlayerCommandPreprocessEvent event) {
        String input = event.getMessage();
        String[] parts = input.substring(1).split("\\s+", 2);
        if (parts.length != 1 || isBuiltInCommand(parts[0])) {
            return;
        }

        String configKey = findWorldConfigKey(parts[0]);
        if (configKey == null) {
            return;
        }

        event.setCancelled(true);
        teleportToConfiguredWorld(event.getPlayer(), configKey);
    }

    private boolean isBuiltInCommand(String command) {
        return command.equalsIgnoreCase("lobby")
                || command.equalsIgnoreCase("spawn")
                || command.equalsIgnoreCase("vilag")
                || command.equalsIgnoreCase("minespawn");
    }

    private String findWorldConfigKey(String command) {
        ConfigurationSection worlds = getConfig().getConfigurationSection("worlds");
        if (worlds == null) {
            return null;
        }
        for (String key : worlds.getKeys(false)) {
            if (key.equalsIgnoreCase(command)) {
                return key;
            }
        }
        return null;
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (command.getName().equalsIgnoreCase("minespawn")) {
            if (!sender.hasPermission("minespawn.admin")) {
                send(sender, "messages.no-permission");
                return true;
            }
            if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
                reloadConfig();
                startSaveTask();
                send(sender, "messages.reloaded");
            } else {
                sender.sendMessage(color("&eHasználat: /minespawn reload"));
            }
            return true;
        }

        if (!(sender instanceof Player player)) {
            sender.sendMessage(color("&cEzt a parancsot csak játékos használhatja."));
            return true;
        }

        return switch (command.getName().toLowerCase()) {
            case "lobby" -> teleport(player, "locations.lobby", "messages.lobby");
            case "spawn" -> teleportToCurrentWorldSpawn(player);
            case "vilag" -> teleportToLastPosition(player);
            default -> false;
        };
    }

    private boolean teleport(Player player, String locationPath, String messagePath) {
        Location destination = configuredLocation(locationPath);
        if (destination == null) {
            send(player, "messages.world-not-found");
            return true;
        }
        player.teleport(destination);
        send(player, messagePath);
        return true;
    }

    private boolean teleportToLastPosition(Player player) {
        return teleportToConfiguredWorld(player, "vilag");
    }

    /** /spawn always belongs to the world the player is currently in. */
    private boolean teleportToCurrentWorldSpawn(Player player) {
        String worldKey = findWorldConfigKeyByWorldName(player.getWorld().getName());
        Location destination = worldKey == null ? null : configuredLocation("locations." + worldKey + "-spawn");
        if (destination == null) {
            destination = player.getWorld().getSpawnLocation();
        }
        player.teleport(destination);
        send(player, "messages.spawn");
        return true;
    }

    private boolean teleportToConfiguredWorld(Player player, String worldKey) {
        World vilag = Bukkit.getWorld(getConfig().getString("worlds." + worldKey));
        if (vilag == null) {
            send(player, "messages.world-not-found");
            return true;
        }
        Location destination = getSavedPosition(player.getUniqueId(), vilag);
        if (destination == null) {
            destination = configuredLocation("locations." + worldKey + "-spawn");
            if (destination == null) {
                destination = vilag.getSpawnLocation();
            }
            player.teleport(destination);
            send(player, "messages.vilag-no-position");
            return true;
        }
        player.teleport(destination);
        send(player, "messages.vilag-last-position");
        return true;
    }

    private String findWorldConfigKeyByWorldName(String worldName) {
        ConfigurationSection worlds = getConfig().getConfigurationSection("worlds");
        if (worlds == null) {
            return null;
        }
        for (String key : worlds.getKeys(false)) {
            String configuredWorld = worlds.getString(key);
            if (configuredWorld != null && configuredWorld.equalsIgnoreCase(worldName)) {
                return key;
            }
        }
        return null;
    }

    private void send(CommandSender sender, String path) {
        String message = getConfig().getString(path, "");
        if (!message.isEmpty()) {
            sender.sendMessage(color(message));
        }
    }

    private String color(String message) {
        return ChatColor.translateAlternateColorCodes('&', message);
    }

    @Override
    public java.util.List<String> onTabComplete(CommandSender sender, Command command, String alias, String[] args) {
        if (command.getName().equalsIgnoreCase("minespawn") && args.length == 1 && sender.hasPermission("minespawn.admin")) {
            return Collections.singletonList("reload");
        }
        return Collections.emptyList();
    }
}

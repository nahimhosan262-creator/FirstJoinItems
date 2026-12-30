package com.firstjoinitems;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.Command;
import org.bukkit.command.CommandExecutor;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.Listener;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.InventoryClickEvent;
import org.bukkit.event.inventory.InventoryCloseEvent;
import org.bukkit.event.player.PlayerDropItemEvent;
import org.bukkit.event.player.PlayerJoinEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.InventoryHolder;
import org.bukkit.inventory.ItemStack;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class FirstJoinItems extends JavaPlugin
        implements Listener, CommandExecutor {

    private NamespacedKey protectedKey;

    private static final String GUI_TITLE = "First Join Items";

    private static class MenuHolder implements InventoryHolder {
        private Inventory inventory;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    @Override
    public void onEnable() {
        protectedKey = new NamespacedKey(this, "starter_item");

        getCommand("fi").setExecutor(this);
        getServer().getPluginManager().registerEvents(this, this);

        getConfig().addDefault("starter-items", new ArrayList<>());
        getConfig().options().copyDefaults(true);
        saveConfig();

        getLogger().info("FirstJoinItems enabled!");
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {

        if (!(sender instanceof Player player)) {
            sender.sendMessage("Only players can use this command.");
            return true;
        }

        if (!player.hasPermission("firstjoinitems.admin")) {
            player.sendMessage("§cYou don't have permission!");
            return true;
        }

        openMenu(player);
        return true;
    }

    private void openMenu(Player player) {
        MenuHolder holder = new MenuHolder();

        Inventory gui = Bukkit.createInventory(
                holder, 54, GUI_TITLE
        );

        holder.inventory = gui;

        List<?> items = getConfig().getList("starter-items");

        if (items != null) {
            for (int i = 0; i < Math.min(items.size(), 54); i++) {
                Object object = items.get(i);

                if (object instanceof ItemStack item
                        && item.getType() != Material.AIR) {
                    gui.setItem(i, item.clone());
                }
            }
        }

        player.openInventory(gui);
        player.sendMessage("§aEdit your Starter Items and close the GUI to save.");
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (!(event.getView().getTopInventory().getHolder()
                instanceof MenuHolder)) {
            return;
        }

        if (!(event.getWhoClicked() instanceof Player player)) {
            event.setCancelled(true);
            return;
        }

        if (!player.hasPermission("firstjoinitems.admin")) {
            event.setCancelled(true);
        }
    }

    @EventHandler
    public void onMenuClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder)) {
            return;
        }

        List<ItemStack> items = new ArrayList<>();

        for (ItemStack item : event.getInventory().getContents()) {
            if (item != null && item.getType() != Material.AIR) {
                items.add(item.clone());
            }
        }

        getConfig().set("starter-items", items);
        saveConfig();

        event.getPlayer().sendMessage(
                "§aStarter Items saved successfully!"
        );
    }

    private boolean isProtected(ItemStack item) {
        if (item == null || item.getType() == Material.AIR) {
            return false;
        }

        ItemMeta meta = item.getItemMeta();

        return meta != null && meta.getPersistentDataContainer()
                .has(protectedKey, PersistentDataType.BYTE);
    }

    private ItemStack markProtected(ItemStack original) {
        ItemStack item = original.clone();
        ItemMeta meta = item.getItemMeta();

        meta.getPersistentDataContainer().set(
                protectedKey, PersistentDataType.BYTE, (byte) 1
        );

        item.setItemMeta(meta);
        return item;
    }

    @EventHandler
    public void onFirstJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();
        UUID uuid = player.getUniqueId();

        Bukkit.getScheduler().runTask(this, () -> {
            String pendingPath = "pending." + uuid;

            List<?> pending = getConfig().getList(pendingPath);

            if (pending != null) {
                givePending(player, pending, pendingPath);
                return;
            }

            String deliveredPath = "delivered." + uuid;

            if (getConfig().getBoolean(deliveredPath)) {
                return;
            }

            List<?> starterItems = getConfig().getList("starter-items");

            List<ItemStack> leftovers = new ArrayList<>();

            if (starterItems != null) {
                for (Object object : starterItems) {
                    if (!(object instanceof ItemStack item)
                            || item.getType() == Material.AIR) {
                        continue;
                    }

                    ItemStack protectedItem = markProtected(item);

                    Map<Integer, ItemStack> result =
                            player.getInventory().addItem(protectedItem);

                    for (ItemStack remaining : result.values()) {
                        leftovers.add(remaining.clone());
                    }
                }
            }

            getConfig().set(deliveredPath, true);

            if (!leftovers.isEmpty()) {
                getConfig().set(pendingPath, leftovers);
                player.sendMessage(
                        "§eSome Starter Items are waiting for inventory space."
                );
            } else {
                player.sendMessage("§aWelcome! Your Starter Items are ready.");
            }

            saveConfig();
        });
    }

    private void givePending(Player player, List<?> pending,
                             String pendingPath) {

        List<ItemStack> leftovers = new ArrayList<>();

        for (Object object : pending) {
            if (!(object instanceof ItemStack item)) {
                continue;
            }

            Map<Integer, ItemStack> result =
                    player.getInventory().addItem(item.clone());

            for (ItemStack remaining : result.values()) {
                leftovers.add(remaining.clone());
            }
        }

        if (leftovers.isEmpty()) {
            getConfig().set(pendingPath, null);
            player.sendMessage("§aYour remaining Starter Items were delivered!");
        } else {
            getConfig().set(pendingPath, leftovers);
            player.sendMessage("§eFree some inventory space for remaining items.");
        }

        saveConfig();
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (isProtected(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage(
                    "§cYou cannot drop a Starter Item!"
            );
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        List<ItemStack> drops = event.getDrops();
        List<ItemStack> keep = event.getItemsToKeep();

        List<ItemStack> protectedItems = new ArrayList<>();

        for (ItemStack item : drops) {
            if (isProtected(item)) {
                protectedItems.add(item.clone());
            }
        }

        drops.removeIf(this::isProtected);

        for (ItemStack item : protectedItems) {
            keep.add(item);
        }
    }
}

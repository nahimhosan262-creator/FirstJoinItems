package com.firstjoinitems;

import org.bukkit.Bukkit;
import org.bukkit.Material;
import org.bukkit.NamespacedKey;
import org.bukkit.command.*;
import org.bukkit.entity.Player;
import org.bukkit.event.*;
import org.bukkit.event.entity.PlayerDeathEvent;
import org.bukkit.event.inventory.*;
import org.bukkit.event.player.*;
import org.bukkit.event.world.*;
import org.bukkit.inventory.*;
import org.bukkit.inventory.meta.ItemMeta;
import org.bukkit.persistence.PersistentDataType;
import org.bukkit.plugin.java.JavaPlugin;

import java.util.*;

public final class FirstJoinItems extends JavaPlugin
        implements Listener, TabCompleter {

    private NamespacedKey protectedKey;
    private static final String TITLE = "§8First Join Items";

    private static class MenuHolder implements InventoryHolder {
        Inventory inventory;
        boolean save;
        boolean cancel;

        @Override
        public Inventory getInventory() {
            return inventory;
        }
    }

    @Override
    public void onEnable() {
        protectedKey = new NamespacedKey(this, "starter_item");

        getConfig().addDefault("starter-items", new ArrayList<>());
        getConfig().options().copyDefaults(true);
        saveConfig();

        Objects.requireNonNull(getCommand("fi")).setExecutor(this);
        Objects.requireNonNull(getCommand("fi")).setTabCompleter(this);

        getServer().getPluginManager().registerEvents(this, this);
        getLogger().info("FirstJoinItems 1.1.0 enabled!");
    }

    private boolean isProtected(ItemStack item) {
        if (item == null || item.getType() == Material.AIR
                || !item.hasItemMeta()) return false;

        return item.getItemMeta().getPersistentDataContainer()
                .has(protectedKey, PersistentDataType.BYTE);
    }

    private ItemStack protect(ItemStack original) {
        ItemStack item = original.clone();
        ItemMeta meta = item.getItemMeta();

        meta.getPersistentDataContainer().set(
                protectedKey, PersistentDataType.BYTE, (byte) 1
        );

        item.setItemMeta(meta);
        return item;
    }

    private ItemStack button(Material material, String name) {
        ItemStack item = new ItemStack(material);
        ItemMeta meta = item.getItemMeta();
        meta.setDisplayName(name);
        item.setItemMeta(meta);
        return item;
    }

    private void openMenu(Player player) {
        MenuHolder holder = new MenuHolder();
        Inventory gui = Bukkit.createInventory(holder, 54, TITLE);
        holder.inventory = gui;

        List<?> saved = getConfig().getList("starter-items");

        if (saved != null) {
            int slot = 0;
            for (Object object : saved) {
                if (slot >= 45) break;
                if (object instanceof ItemStack item
                        && item.getType() != Material.AIR) {
                    gui.setItem(slot++, item.clone());
                }
            }
        }

        gui.setItem(45, button(Material.EMERALD_BLOCK, "§a§lSAVE ITEMS"));
        gui.setItem(49, button(Material.BOOK, "§ePut your Starter Items in the top slots"));
        gui.setItem(53, button(Material.REDSTONE_BLOCK, "§c§lCANCEL"));

        player.openInventory(gui);
    }

    private void saveMenu(Player player, MenuHolder holder) {
        List<ItemStack> items = new ArrayList<>();

        for (int i = 0; i < 45; i++) {
            ItemStack item = holder.inventory.getItem(i);

            if (item != null && item.getType() != Material.AIR) {
                items.add(item.clone());
            }
        }

        getConfig().set("starter-items", items);
        saveConfig();
        player.sendMessage("§aStarter Items saved!");
    }

    @EventHandler
    public void onMenuClick(InventoryClickEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof MenuHolder holder) {

            event.setCancelled(true);

            if (!(event.getWhoClicked() instanceof Player player)) return;

            int slot = event.getRawSlot();

            if (slot >= 0 && slot < 45) {
                if (event.getClickedInventory() == holder.inventory
                        && player.hasPermission("firstjoinitems.admin")) {
                    event.setCancelled(false);
                }
                return;
            }

            if (slot >= holder.inventory.getSize()) {
                event.setCancelled(event.isShiftClick());
                return;
            }

            if (event.getClickedInventory() != holder.inventory) return;

            if (slot == 45) {
                holder.save = true;
                player.closeInventory();
            } else if (slot == 53) {
                holder.cancel = true;
                player.closeInventory();
            }
            return;
        }

        if (!(event.getWhoClicked() instanceof Player player)) return;

        Inventory clicked = event.getClickedInventory();
        boolean topClicked = clicked != null
                && clicked != player.getInventory();

        if (topClicked && (isProtected(event.getCurrentItem())
                || isProtected(event.getCursor()))) {
            event.setCancelled(true);
            return;
        }

        if (event.isShiftClick() && isProtected(event.getCurrentItem())) {
            event.setCancelled(true);
            return;
        }

        if (topClicked && event.getClick() == ClickType.NUMBER_KEY) {
            ItemStack hotbar = player.getInventory()
                    .getItem(event.getHotbarButton());

            if (isProtected(hotbar) || isProtected(event.getCurrentItem())) {
                event.setCancelled(true);
            }
        }

        if (topClicked && event.getClick() == ClickType.DOUBLE_CLICK) {
            for (ItemStack item : player.getInventory().getContents()) {
                if (isProtected(item)) {
                    event.setCancelled(true);
                    break;
                }
            }
        }
    }

    @EventHandler
    public void onMenuDrag(InventoryDragEvent event) {
        if (event.getView().getTopInventory().getHolder()
                instanceof MenuHolder) {

            boolean allowed = true;

            for (int slot : event.getRawSlots()) {
                if (slot >= 45 || slot >= event.getView()
                        .getTopInventory().getSize()) {
                    allowed = false;
                    break;
                }
            }

            if (!allowed) event.setCancelled(true);
            return;
        }

        if (!isProtected(event.getOldCursor())) return;

        int topSize = event.getView().getTopInventory().getSize();

        for (int slot : event.getRawSlots()) {
            if (slot < topSize) {
                event.setCancelled(true);
                return;
            }
        }
    }

    @EventHandler
    public void onMenuClose(InventoryCloseEvent event) {
        if (!(event.getInventory().getHolder() instanceof MenuHolder holder)) {
            return;
        }

        if (!(event.getPlayer() instanceof Player player)) return;

        if (holder.save) {
            saveMenu(player, holder);
        } else if (holder.cancel) {
            player.sendMessage("§cChanges cancelled.");
        } else {
            player.sendMessage("§eMenu closed without saving.");
        }
    }

    private List<ItemStack> getStarterItems() {
        List<ItemStack> result = new ArrayList<>();
        List<?> saved = getConfig().getList("starter-items");

        if (saved != null) {
            for (Object object : saved) {
                if (object instanceof ItemStack item
                        && item.getType() != Material.AIR) {
                    result.add(item.clone());
                }
            }
        }

        return result;
    }

    private void giveItems(Player player, boolean markDelivered) {
        List<ItemStack> leftovers = new ArrayList<>();

        for (ItemStack item : getStarterItems()) {
            Map<Integer, ItemStack> remaining =
                    player.getInventory().addItem(protect(item));

            leftovers.addAll(remaining.values());
        }

        String uuid = player.getUniqueId().toString();

        if (markDelivered) {
            getConfig().set("delivered." + uuid, true);
        }

        if (leftovers.isEmpty()) {
            getConfig().set("pending." + uuid, null);
        } else {
            getConfig().set("pending." + uuid, leftovers);
            player.sendMessage("§eSome Starter Items are waiting for inventory space.");
        }

        saveConfig();
    }

    private void givePending(Player player) {
        String path = "pending." + player.getUniqueId();
        List<?> pending = getConfig().getList(path);

        if (pending == null) return;

        List<ItemStack> leftovers = new ArrayList<>();

        for (Object object : pending) {
            if (!(object instanceof ItemStack item)) continue;

            Map<Integer, ItemStack> remaining =
                    player.getInventory().addItem(item.clone());

            leftovers.addAll(remaining.values());
        }

        getConfig().set(path,
                leftovers.isEmpty() ? null : leftovers);
        saveConfig();

        if (leftovers.isEmpty()) {
            player.sendMessage("§aRemaining Starter Items delivered!");
        } else {
            player.sendMessage("§eMake inventory space for remaining Starter Items.");
        }
    }

    @EventHandler
    public void onJoin(PlayerJoinEvent event) {
        Player player = event.getPlayer();

        Bukkit.getScheduler().runTask(this, () -> {
            String uuid = player.getUniqueId().toString();

            if (getConfig().contains("pending." + uuid)) {
                givePending(player);
                return;
            }

            if (getConfig().getBoolean("delivered." + uuid)) return;

            giveItems(player, true);
            player.sendMessage("§aWelcome! Your Starter Items are ready.");
        });
    }

    @EventHandler
    public void onDrop(PlayerDropItemEvent event) {
        if (isProtected(event.getItemDrop().getItemStack())) {
            event.setCancelled(true);
            event.getPlayer().sendMessage("§cStarter Items cannot be dropped!");
        }
    }

    @EventHandler
    public void onDeath(PlayerDeathEvent event) {
        List<ItemStack> keep = event.getItemsToKeep();
        List<ItemStack> drops = event.getDrops();

        List<ItemStack> protectedItems = new ArrayList<>();

        for (ItemStack item : drops) {
            if (isProtected(item)) protectedItems.add(item.clone());
        }

        drops.removeIf(this::isProtected);
        keep.addAll(protectedItems);
    }

    @EventHandler
    public void onHopperMove(InventoryMoveItemEvent event) {
        if (isProtected(event.getItem())) event.setCancelled(true);
    }

    @EventHandler
    public void onHopperPickup(InventoryPickupItemEvent event) {
        if (isProtected(event.getItem().getItemStack())) {
            event.setCancelled(true);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command,
                             String label, String[] args) {

        if (args.length == 0 || args[0].equalsIgnoreCase("set")) {
            if (!(sender instanceof Player player)) {
                sender.sendMessage("Players only.");
                return true;
            }

            if (!player.hasPermission("firstjoinitems.admin")) {
                player.sendMessage("§cNo permission!");
                return true;
            }

            openMenu(player);
            return true;
        }

        if (!sender.hasPermission("firstjoinitems.admin")) {
            sender.sendMessage("§cNo permission!");
            return true;
        }

        switch (args[0].toLowerCase(Locale.ROOT)) {
            case "clear" -> {
                getConfig().set("starter-items", new ArrayList<>());
                saveConfig();
                sender.sendMessage("§aStarter Items cleared!");
            }

            case "reload" -> {
                reloadConfig();
                sender.sendMessage("§aConfiguration reloaded!");
            }

            case "give" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /fi give <player>");
                    return true;
                }

                Player target = Bukkit.getPlayerExact(args[1]);

                if (target == null) {
                    sender.sendMessage("§cPlayer is not online.");
                    return true;
                }

                giveItems(target, true);
                sender.sendMessage("§aStarter Items given to " + target.getName());
            }

            case "reset" -> {
                if (args.length < 2) {
                    sender.sendMessage("§cUsage: /fi reset <player>");
                    return true;
                }

                String uuid = null;
                Player target = Bukkit.getPlayerExact(args[1]);

                if (target != null) {
                    uuid = target.getUniqueId().toString();
                } else {
                    try {
                        uuid = Bukkit.getOfflinePlayer(args[1])
                                .getUniqueId().toString();
                    } catch (Exception ignored) {
                        sender.sendMessage("§cInvalid player.");
                        return true;
                    }
                }

                getConfig().set("delivered." + uuid, null);
                getConfig().set("pending." + uuid, null);
                saveConfig();

                sender.sendMessage("§aStarter Items reset for " + args[1]);
            }

            case "info" -> {
                sender.sendMessage("§6FirstJoinItems §e1.1.0");
                sender.sendMessage("§7Saved Items: §f" + getStarterItems().size());
            }

            case "help" -> {
                sender.sendMessage("§6--- FirstJoinItems Commands ---");
                sender.sendMessage("§e/fi §7- Open GUI");
                sender.sendMessage("§e/fi set §7- Open GUI");
                sender.sendMessage("§e/fi clear §7- Clear Items");
                sender.sendMessage("§e/fi give <player> §7- Give Items");
                sender.sendMessage("§e/fi reset <player> §7- Reset Player");
                sender.sendMessage("§e/fi reload §7- Reload Config");
                sender.sendMessage("§e/fi info §7- Plugin Info");
            }

            default -> sender.sendMessage("§cUnknown command. Use /fi help");
        }

        return true;
    }

    @Override
    public List<String> onTabComplete(CommandSender sender, Command command,
                                      String alias, String[] args) {
        if (!sender.hasPermission("firstjoinitems.admin")) {
            return Collections.emptyList();
        }

        if (args.length == 1) {
            return filter(List.of("set", "clear", "give",
                    "reset", "reload", "help", "info"), args[0]);
        }

        if (args.length == 2 && (args[0].equalsIgnoreCase("give")
                || args[0].equalsIgnoreCase("reset"))) {
            List<String> names = new ArrayList<>();

            for (Player player : Bukkit.getOnlinePlayers()) {
                names.add(player.getName());
            }

            return filter(names, args[1]);
        }

        return Collections.emptyList();
    }

    private List<String> filter(List<String> values, String input) {
        return values.stream()
                .filter(value -> value.toLowerCase(Locale.ROOT)
                        .startsWith(input.toLowerCase(Locale.ROOT)))
                .toList();
    }
}

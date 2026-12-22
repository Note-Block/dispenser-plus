package org.noteblock.dispenserplus;

import org.bukkit.GameMode;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.Particle;
import org.bukkit.Sound;
import org.bukkit.SoundCategory;
import org.bukkit.World;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.block.Dispenser;
import org.bukkit.block.data.Directional;
import org.bukkit.command.Command;
import org.bukkit.command.CommandSender;
import org.bukkit.entity.Animals;
import org.bukkit.entity.Entity;
import org.bukkit.entity.Player;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import io.papermc.paper.event.block.BlockPreDispenseEvent;
import org.bukkit.inventory.Inventory;
import org.bukkit.inventory.ItemStack;
import org.bukkit.plugin.java.JavaPlugin;
import org.bukkit.util.BoundingBox;

import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;

/**
 * DispenserPlus
 * - 发射器中使用无原版行为的工具时，瞬间破坏面前方块，掉落按玩家使用该工具处理
 * - 不消耗工具耐久
 * - 食物优先随机喂给面前一格内的玩家/动物；玩家按原版食用逻辑立即应用
 * - 动物只让前方格内随机一只进入繁殖状态；两只靠原版繁殖机制
 * - 原版发射器已有行为的物品完全交给原版
 * - 所有玩家可使用功能；reload 命令仅 OP
 */
public final class DispenserPlus extends JavaPlugin implements Listener {

    private boolean toolBreakEnabled;
    private boolean feedAnimalsEnabled;
    private boolean feedPlayersEnabled;
    private boolean dropExperience;

    private Method asNmsCopy;
    private Map<?, ?> dispenserRegistry;
    private boolean nmsReady;

    @Override
    public void onEnable() {
        saveDefaultConfig();
        loadSettings();
        initNms();
        getServer().getPluginManager().registerEvents(this, this);
        if (getCommand("dispenserplus") != null) {
            getCommand("dispenserplus").setExecutor(this);
        }
        getLogger().info("DispenserPlus 已启用 - enabled");
    }

    private void loadSettings() {
        toolBreakEnabled = getConfig().getBoolean("features.tool-break", true);
        feedAnimalsEnabled = getConfig().getBoolean("features.feed-animals", true);
        feedPlayersEnabled = getConfig().getBoolean("features.feed-players", true);
        dropExperience = getConfig().getBoolean("settings.drop-experience", true);
    }

    private void initNms() {
        try {
            Class<?> craftItemStack = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack");
            asNmsCopy = craftItemStack.getMethod("asNMSCopy", ItemStack.class);
            Field registryField = Class.forName("net.minecraft.world.level.block.DispenserBlock")
                    .getField("DISPENSER_REGISTRY");
            dispenserRegistry = (Map<?, ?>) registryField.get(null);
            nmsReady = true;
        } catch (Throwable throwable) {
            nmsReady = false;
            getLogger().warning("无法读取原版发射器行为表，自定义功能已禁用: " + throwable);
        }
    }

    @Override
    public boolean onCommand(CommandSender sender, Command command, String label, String[] args) {
        if (args.length == 1 && args[0].equalsIgnoreCase("reload")) {
            reloadConfig();
            loadSettings();
            sender.sendMessage("DispenserPlus 配置已重新加载");
            return true;
        }
        sender.sendMessage("用法: /" + label + " reload");
        return true;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPreDispense(BlockPreDispenseEvent event) {
        Block block = event.getBlock();
        if (block.getType() != Material.DISPENSER) {
            return;
        }
        if (!(block.getState(false) instanceof Dispenser dispenser)) {
            return;
        }
        ItemStack item = event.getItemStack();
        int slot = event.getSlot();
        if (item == null || item.getAmount() <= 0 || item.getType().isAir() || slot < 0) {
            return;
        }

        boolean vanilla = hasVanillaDispenserBehavior(item);

        // 存在原版发射器行为的物品，完全交给原版处理
        if (vanilla) {
            return;
        }

        if (toolBreakEnabled && isTool(item)) {
            if (tryBreakBlock(block, dispenser, item, slot)) {
                event.setCancelled(true);
            }
            return;
        }

        if (!feedAnimalsEnabled && !feedPlayersEnabled) {
            return;
        }
        if (tryFeed(dispenser, item, block, slot)) {
            event.setCancelled(true);
        }
    }

    private boolean hasVanillaDispenserBehavior(ItemStack item) {
        if (!nmsReady) {
            return true;
        }
        try {
            Object nmsStack = asNmsCopy.invoke(null, item);
            Object nmsItem = nmsStack.getClass().getMethod("getItem").invoke(nmsStack);
            return dispenserRegistry.containsKey(nmsItem);
        } catch (Throwable throwable) {
            return true;
        }
    }

    private static boolean isTool(ItemStack item) {
        String name = item.getType().name();
        return name.equals("SHEARS")
                || name.endsWith("_PICKAXE")
                || name.endsWith("_AXE")
                || name.endsWith("_SHOVEL")
                || name.endsWith("_HOE")
                || name.endsWith("_SWORD");
    }

    private static boolean isFood(ItemStack item) {
        if (item.getType().isEdible()) {
            return true;
        }
        return item.getItemMeta() != null && item.getItemMeta().hasFood();
    }

    private BlockFace getFacing(Block block) {
        return block.getBlockData() instanceof Directional directional ? directional.getFacing() : null;
    }

    private boolean tryBreakBlock(Block dispenserBlock, Dispenser dispenser, ItemStack tool, int slot) {
        BlockFace face = getFacing(dispenserBlock);
        if (face == null) {
            return false;
        }
        Block target = dispenserBlock.getRelative(face);
        if (target.getType().isAir() || target.isLiquid() || target.getType().getHardness() < 0.0f) {
            return false;
        }
        // 工具可以重复使用，不消耗耐久；breakNaturally 可能顺带给传入/事件物品加耐久损耗，
        // 所以保存原物品，破坏完成后恢复发射器中的原工具。
        ItemStack original = null;
        if (slot >= 0) {
            ItemStack existing = dispenser.getInventory().getItem(slot);
            if (existing != null) {
                original = existing.clone();
            }
        }
        boolean broken = target.breakNaturally(tool.clone(), true, dropExperience);
        if (slot >= 0 && original != null) {
            dispenser.getInventory().setItem(slot, original);
        }
        return broken;
    }

    private boolean tryFeed(Dispenser dispenser, ItemStack item, Block dispenserBlock, int slot) {
        BlockFace face = getFacing(dispenserBlock);
        if (face == null) {
            return false;
        }
        Block front = dispenserBlock.getRelative(face);
        BoundingBox area = new BoundingBox(
                front.getX(), front.getY(), front.getZ(),
                front.getX() + 1, front.getY() + 1, front.getZ() + 1);
        World world = dispenserBlock.getWorld();
        List<Entity> entities = new ArrayList<>(world.getNearbyEntities(area));
        if (entities.isEmpty()) {
            return false;
        }
        Collections.shuffle(entities);

        boolean edible = isFood(item);
        for (Entity entity : entities) {
            if (entity instanceof Player player) {
                if (!feedPlayersEnabled || !edible || !canFeedPlayer(player)) {
                    continue;
                }
                if (feedPlayer(player, item)) {
                    consumeOne(dispenser, slot);
                    return true;
                }
            } else if (entity instanceof Animals animals) {
                if (!feedAnimalsEnabled || !animals.isBreedItem(item)) {
                    continue;
                }
                if (feedAnimal(animals)) {
                    consumeOne(dispenser, slot);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean canFeedPlayer(Player player) {
        if (player.isDead() || !player.isOnline()) {
            return false;
        }
        GameMode gameMode = player.getGameMode();
        if (gameMode == GameMode.CREATIVE || gameMode == GameMode.SPECTATOR) {
            return false;
        }
        return player.getFoodLevel() < 20;
    }

    private boolean feedPlayer(Player player, ItemStack food) {
        if (!nmsReady) {
            return false;
        }
        try {
            Object nmsPlayer = player.getClass().getMethod("getHandle").invoke(player);
            Object nmsStack = asNmsCopy.invoke(null, food);
            Object level = nmsPlayer.getClass().getMethod("level").invoke(nmsPlayer);
            Class<?> levelClass = Class.forName("net.minecraft.world.level.Level");
            Class<?> livingClass = Class.forName("net.minecraft.world.entity.LivingEntity");
            Class<?> nmsItemStackClass = Class.forName("net.minecraft.world.item.ItemStack");
            Class<?> dataComponentTypeClass = Class.forName("net.minecraft.core.component.DataComponentType");
            Class<?> dataComponentsClass = Class.forName("net.minecraft.core.component.DataComponents");
            Method getComponent = nmsStack.getClass().getMethod("get", dataComponentTypeClass);
            Object consumableType = dataComponentsClass.getField("CONSUMABLE").get(null);
            Object consumable = getComponent.invoke(nmsStack, consumableType);
            if (consumable == null) {
                return false;
            }

            // 只执行 Consumable 的食物/效果处理，由插件自己处理碗/瓶子等剩余物，不让它进玩家背包
            Method onConsume = consumable.getClass().getMethod("onConsume",
                    levelClass, livingClass, nmsItemStackClass);
            onConsume.invoke(consumable, level, nmsPlayer, nmsStack);

            Object remainderType = dataComponentsClass.getField("USE_REMAINDER").get(null);
            Object useRemainder = getComponent.invoke(nmsStack, remainderType);
            if (useRemainder != null) {
                Object remainder = useRemainder.getClass().getMethod("convertInto").invoke(useRemainder);
                if (remainder != null) {
                    Class<?> craftItemStack = Class.forName("org.bukkit.craftbukkit.inventory.CraftItemStack");
                    Method asBukkitCopy = craftItemStack.getMethod("asBukkitCopy", nmsItemStackClass);
                    ItemStack bukkitRemainder = (ItemStack) asBukkitCopy.invoke(null, remainder);
                    if (bukkitRemainder != null && !bukkitRemainder.getType().isAir()) {
                        player.getWorld().dropItemNaturally(player.getLocation(), bukkitRemainder);
                    }
                }
            }
            return true;
        } catch (Throwable throwable) {
            return false;
        }
    }

    private boolean feedAnimal(Animals animals) {
        World world = animals.getWorld();
        Location location = animals.getLocation();
        if (!animals.isAdult()) {
            int age = animals.getAge();
            if (age >= 0) {
                return false;
            }
            int grow = Math.max(1, -age / 10);
            animals.setAge(Math.min(0, age + grow));
            world.spawnParticle(Particle.HAPPY_VILLAGER,
                    location.clone().add(0, 0.5, 0), 3, 0.3, 0.3, 0.3);
            world.playSound(location, Sound.ENTITY_GENERIC_EAT, SoundCategory.NEUTRAL, 0.8f, 1.0f);
            return true;
        }
        if (animals.isLoveMode() || !animals.canBreed()) {
            return false;
        }
        animals.setBreedCause(null);
        animals.setLoveModeTicks(600);
        world.spawnParticle(Particle.HEART,
                location.clone().add(0, 1.0, 0), 3, 0.3, 0.3, 0.3);
        world.playSound(location, Sound.ENTITY_GENERIC_EAT, SoundCategory.NEUTRAL, 0.8f, 1.0f);
        return true;
    }

    private static void consumeOne(Dispenser dispenser, int slot) {
        Inventory inventory = dispenser.getInventory();
        ItemStack stack = inventory.getItem(slot);
        if (stack == null) {
            return;
        }
        if (stack.getAmount() <= 1) {
            inventory.setItem(slot, null);
        } else {
            stack.setAmount(stack.getAmount() - 1);
            inventory.setItem(slot, stack);
        }
    }
}

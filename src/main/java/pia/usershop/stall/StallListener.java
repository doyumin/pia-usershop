package pia.usershop.stall;

import org.bukkit.Chunk;
import org.bukkit.GameMode;
import org.bukkit.block.Block;
import org.bukkit.block.BlockFace;
import org.bukkit.entity.LivingEntity;
import org.bukkit.entity.Player;
import org.bukkit.event.Event;
import org.bukkit.event.EventHandler;
import org.bukkit.event.EventPriority;
import org.bukkit.event.Listener;
import org.bukkit.event.block.Action;
import org.bukkit.event.block.BlockBreakEvent;
import org.bukkit.event.block.BlockBurnEvent;
import org.bukkit.event.block.BlockExplodeEvent;
import org.bukkit.event.block.BlockFromToEvent;
import org.bukkit.event.block.BlockPistonExtendEvent;
import org.bukkit.event.block.BlockPistonRetractEvent;
import org.bukkit.event.entity.EntityChangeBlockEvent;
import org.bukkit.event.entity.EntityExplodeEvent;
import org.bukkit.event.player.PlayerInteractEvent;
import org.bukkit.event.world.ChunkLoadEvent;
import org.bukkit.event.world.ChunkUnloadEvent;
import org.bukkit.inventory.EquipmentSlot;
import org.bukkit.inventory.ItemStack;
import org.bukkit.util.BoundingBox;
import pia.usershop.UserShopPlugin;
import pia.usershop.api.StallCreateEvent;
import pia.usershop.core.ShopException;
import pia.usershop.core.Stall;
import pia.usershop.core.StallKind;
import pia.usershop.hook.StallHook;
import pia.usershop.ui.Text;

import java.util.List;

/** 노점 블록 우클릭, 섬 노점 설치, 노점 블록 보호, 청크 로드 시 이름표. */
final class StallListener implements Listener {

    private final UserShopPlugin plugin;
    private final StallModule module;

    StallListener(UserShopPlugin plugin, StallModule module) {
        this.plugin = plugin;
        this.module = module;
    }

    // ================================================================ 우클릭

    @EventHandler(priority = EventPriority.HIGH)
    public void onInteract(PlayerInteractEvent event) {
        if (event.getAction() != Action.RIGHT_CLICK_BLOCK) {
            return;
        }
        Block clicked = event.getClickedBlock();
        if (clicked == null) {
            return;
        }
        Player player = event.getPlayer();
        ItemStack item = event.getItem();
        boolean permit = item != null && plugin.items().isPermit(item);
        Stall stall = permit ? null : module.stallAt(clicked);

        if (event.getHand() != EquipmentSlot.HAND) {
            // 보조손 중복 이벤트: 노점이나 개설권이면 막기만 한다
            if (permit || stall != null) {
                event.setUseInteractedBlock(Event.Result.DENY);
                event.setUseItemInHand(Event.Result.DENY);
            }
            return;
        }
        if (permit) {
            event.setCancelled(true);
            if (event.getBlockFace() == BlockFace.UP) {
                placeIslandStall(player, clicked);
            }
            return;
        }
        if (stall == null) {
            return;
        }
        event.setCancelled(true);
        if (stall.ownedBy(player.getUniqueId()) && player.isSneaking()) {
            // 주인이 쉬프트+우클릭: 손님에게 보이는 구매 화면을 미리 본다
            BuyMenu.open(plugin, player, stall);
            return;
        }
        module.open(player, stall);
    }

    private void placeIslandStall(Player player, Block ground) {
        Block target = ground.getRelative(BlockFace.UP);
        if (target.getY() >= target.getWorld().getMaxHeight() || target.getY() < target.getWorld().getMinHeight()) {
            Text.error(player, "이 높이에는 노점을 설치할 수 없습니다.");
            return;
        }
        if (!(target.isEmpty() || (target.isReplaceable() && !target.isLiquid()))) {
            Text.error(player, "노점을 설치할 자리가 막혀 있습니다.");
            return;
        }
        if (!target.getWorld().getNearbyEntities(BoundingBox.of(target), e -> e instanceof LivingEntity).isEmpty()) {
            Text.error(player, "누군가 서 있는 자리에는 설치할 수 없습니다.");
            return;
        }
        if (!plugin.playedEnough(player)) {
            Text.error(player, "노점을 열려면 누적 접속 시간이 " + plugin.settings().minPlaytimeMinutes()
                    + "분 이상이어야 합니다.");
            return;
        }
        StallHook hook = plugin.hooks().stalls();
        if (!hook.canPlaceStall(player, target)) {
            Text.error(player, "이곳에는 노점을 설치할 수 없습니다.");
            return;
        }
        StallCreateEvent event = new StallCreateEvent(player, target, StallKind.ISLAND);
        plugin.getServer().getPluginManager().callEvent(event);
        if (event.isCancelled()) {
            return;
        }
        try {
            Stall stall = plugin.service().createIslandStall(player.getUniqueId(), hook.stallGroup(target),
                    hook.stallLimit(player, target, plugin.service().rules().islandStallLimit()),
                    target.getWorld().getName(), target.getX(), target.getY(), target.getZ(),
                    player.getName() + "의 노점");
            target.setType(plugin.settings().stallBlock());
            consumePermit(player);
            module.created(stall);
            Text.ok(player, "노점을 설치했습니다. 노점을 우클릭해서 물건을 올려 보세요.");
        } catch (ShopException ex) {
            Text.error(player, ex.getMessage());
        }
    }

    private void consumePermit(Player player) {
        ItemStack hand = player.getInventory().getItemInMainHand();
        int left = hand.getAmount() - 1;
        player.getInventory().setItemInMainHand(left <= 0 ? ItemStack.empty() : hand.asQuantity(left));
    }

    // ================================================================ 보호

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onBreak(BlockBreakEvent event) {
        Stall stall = module.stallAt(event.getBlock());
        if (stall == null) {
            return;
        }
        event.setCancelled(true);
        Player player = event.getPlayer();
        if (stall.ownedBy(player.getUniqueId())) {
            Text.info(player, stall.kind() == StallKind.ISLAND
                    ? "노점은 부술 수 없습니다. 노점을 우클릭한 관리 화면에서 철거해 주세요."
                    : "광장 상가는 부술 수 없습니다.");
        } else if (player.getGameMode() != GameMode.CREATIVE) {
            Text.info(player, "노점은 부술 수 없습니다.");
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityExplode(EntityExplodeEvent event) {
        event.blockList().removeIf(module::isStall);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBlockExplode(BlockExplodeEvent event) {
        event.blockList().removeIf(module::isStall);
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonExtend(BlockPistonExtendEvent event) {
        if (anyStall(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onPistonRetract(BlockPistonRetractEvent event) {
        if (anyStall(event.getBlocks())) {
            event.setCancelled(true);
        }
    }

    private boolean anyStall(List<Block> blocks) {
        for (Block block : blocks) {
            if (module.isStall(block)) {
                return true;
            }
        }
        return false;
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onBurn(BlockBurnEvent event) {
        if (module.isStall(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onFlow(BlockFromToEvent event) {
        if (module.isStall(event.getToBlock())) {
            event.setCancelled(true);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST, ignoreCancelled = true)
    public void onEntityChange(EntityChangeBlockEvent event) {
        if (module.isStall(event.getBlock())) {
            event.setCancelled(true);
        }
    }

    // ================================================================ 청크

    @EventHandler
    public void onChunkLoad(ChunkLoadEvent event) {
        Chunk chunk = event.getChunk();
        // 청크 로드 도중에는 엔티티를 만들지 않고 다음 틱에 만든다
        plugin.getServer().getScheduler().runTask(plugin, () -> {
            if (chunk.isLoaded()) {
                module.chunkLoaded(chunk.getWorld(), chunk.getX(), chunk.getZ());
            }
        });
    }

    @EventHandler
    public void onChunkUnload(ChunkUnloadEvent event) {
        Chunk chunk = event.getChunk();
        module.chunkUnloaded(chunk.getWorld(), chunk.getX(), chunk.getZ());
    }
}

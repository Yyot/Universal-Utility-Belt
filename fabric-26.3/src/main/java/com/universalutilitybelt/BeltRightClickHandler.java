package com.universalutilitybelt;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.minecraft.server.level.ServerPlayer;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.animal.cow.MushroomCow;
import net.minecraft.world.entity.animal.sheep.Sheep;
import net.minecraft.world.entity.animal.golem.SnowGolem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ItemUseAnimation;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.BlockHitResult;

/**
 * Performs right-click actions with tools stored in the belt without moving
 * those tools into the player's hand. The actual belt stack is used on the
 * logical server, so durability and item components are written back in place.
 */
public final class BeltRightClickHandler {
    private record UseOptions(boolean beltEnabled, boolean toolUse, boolean shovelMode) {}
    private static final Map<UUID, UseOptions> USE_OPTIONS = new ConcurrentHashMap<>();
    private BeltRightClickHandler() {}

    private static final class BeltToolUseContext extends UseOnContext {
        private BeltToolUseContext(ServerPlayer player, InteractionHand hand, ItemStack tool, BlockHitResult hit) {
            super(player.level(), player, hand, tool, hit);
        }
    }

    public static void clearOptions(ServerPlayer player) { USE_OPTIONS.remove(player.getUUID()); }

    public static void setOptions(ServerPlayer player, boolean beltEnabled, boolean toolUse, boolean spyglass, boolean shovelMode) {
        USE_OPTIONS.put(player.getUUID(), new UseOptions(beltEnabled, toolUse, shovelMode));
    }

    private static UseOptions options(net.minecraft.world.entity.player.Player player) {
        return USE_OPTIONS.getOrDefault(player.getUUID(), new UseOptions(true, true, false));
    }

    private static boolean toolUseEnabled(net.minecraft.world.entity.player.Player player) {
        return options(player).beltEnabled() && options(player).toolUse();
    }

    private static boolean isHoeTarget(BlockState state, Level level, BlockHitResult hit) {
        return hit.getDirection() != Direction.DOWN
                && level.getBlockState(hit.getBlockPos().above()).isAir()
                && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.ROOTED_DIRT));
    }

    private static boolean isShovelTarget(BlockState state, Level level, BlockHitResult hit) {
        return hit.getDirection() != Direction.DOWN
                && level.getBlockState(hit.getBlockPos().above()).isAir()
                && (state.is(Blocks.GRASS_BLOCK) || state.is(Blocks.DIRT)
                || state.is(Blocks.COARSE_DIRT) || state.is(Blocks.PODZOL)
                || state.is(Blocks.MYCELIUM));
    }

    private static BeltInventory findBelt(net.minecraft.world.entity.player.Player player) {
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment != null) {
            TrinketInventory slot = attachment.getInventory("legs/belt");
            if (slot != null && slot.getContainerSize() > 0) {
                ItemStack equipped = slot.getItem(0);
                if (equipped.getItem() instanceof UtilityBeltItem)
                    return UtilityBeltItem.getInventory(equipped);
            }
        }
        for (int i = 0; i < player.getInventory().getContainerSize(); i++) {
            ItemStack stack = player.getInventory().getItem(i);
            if (stack.getItem() instanceof UtilityBeltItem)
                return UtilityBeltItem.getInventory(stack);
        }
        return null;
    }

    /** Keep vanilla-owned interactive blocks and menu-opening blocks out of belt tool use. */
    private static boolean isVanillaInteractionTarget(BlockState state, Level level, BlockHitResult hit) {
        var block = state.getBlock();
        return block instanceof net.minecraft.world.level.block.DoorBlock
                || block instanceof net.minecraft.world.level.block.TrapDoorBlock
                || block instanceof net.minecraft.world.level.block.FenceGateBlock
                || block instanceof net.minecraft.world.level.block.ButtonBlock
                || block instanceof net.minecraft.world.level.block.LeverBlock
                || state.getMenuProvider(level, hit.getBlockPos()) != null;
    }

    private static boolean isRelevantBlockTool(ItemStack stack, Level level, BlockHitResult hit, net.minecraft.world.entity.player.Player player) {
        BlockState state = level.getBlockState(hit.getBlockPos());
        if (stack.is(ItemTags.AXES))
            return state.is(BlockTags.LOGS) || state.is(BlockTags.MINEABLE_WITH_AXE);
        if (stack.is(Items.BRUSH))
            return state.getBlock() instanceof net.minecraft.world.level.block.BrushableBlock;
        if (options(player).shovelMode())
            return stack.is(ItemTags.SHOVELS) && isShovelTarget(state, level, hit);
        return stack.is(ItemTags.HOES) && isHoeTarget(state, level, hit);
    }

    private static int findBlockTool(BeltInventory belt, Level level, BlockHitResult hit, net.minecraft.world.entity.player.Player player) {
        if (belt == null) return -1;
        for (int i = 0; i < belt.getContainerSize(); i++)
            if (isRelevantBlockTool(belt.getItem(i), level, hit, player)) return i;
        return -1;
    }

    private static boolean isRightClickProjectile(ItemStack stack) {
        return stack.is(Items.EGG) || stack.is(Items.SNOWBALL)
                || stack.is(Items.ENDER_PEARL) || stack.is(Items.EXPERIENCE_BOTTLE)
                || stack.is(Items.SPLASH_POTION) || stack.is(Items.LINGERING_POTION);
    }

    private static boolean hasNativeRightClickAction(ItemStack stack) {
        return !stack.isEmpty() && (stack.getUseAnimation() != ItemUseAnimation.NONE
                || stack.getItem() instanceof net.minecraft.world.item.BucketItem
                || stack.is(Items.MILK_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET)
                || isRightClickProjectile(stack));
    }

    /**
     * Preserve vanilla placement only when the held BlockItem can actually
     * place on this click. A BlockItem that cannot be placed here (for example,
     * seeds aimed at ordinary dirt) must not block belt-tool fallback.
     */
    /** A held BlockItem owns right-click priority over automatic belt tools. */
    private static boolean shouldPreserveHeldBlockItem(net.minecraft.world.entity.player.Player player,
                                                           Level level, BlockHitResult hit, ItemStack heldStack) {
        return heldStack.getItem() instanceof BlockItem;
    }

    private static boolean isShearableTarget(Entity entity) {
        return entity instanceof Sheep || entity instanceof MushroomCow || entity instanceof SnowGolem;
    }

    private static int findShears(BeltInventory belt) {
        if (belt == null) return -1;
        for (int i = 0; i < belt.getContainerSize(); i++)
            if (belt.getItem(i).is(Items.SHEARS)) return i;
        return -1;
    }

    public static void register() {
        UseBlockCallback.EVENT.register((player, level, hand, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || player.isUsingItem()) return InteractionResult.PASS;
            BlockState state = level.getBlockState(hit.getBlockPos());
            boolean opensMenu = state.getMenuProvider(level, hit.getBlockPos()) != null;
            if (isVanillaInteractionTarget(state, level, hit)) {
                if (opensMenu && player instanceof ServerPlayer serverPlayer)
                    UniversalUtilityBelt.returnAutoReturnTools(serverPlayer);
                return InteractionResult.PASS;
            }
            if (!toolUseEnabled(player)) return InteractionResult.PASS;
            ItemStack heldStack = player.getItemInHand(hand);
            // Let vanilla own right-click actions from the held item: eating,
            // drinking, shield blocking, bow/crossbow use, and thrown items.
            // These checks run before the held item's own use callback starts.
            if (player.isUsingItem() || hasNativeRightClickAction(heldStack)) return InteractionResult.PASS;
            // If the player already holds a tool that matches this block action,
            // let vanilla handle it. Intercepting here would steal the click and
            // try to use a separate copy from the belt instead (breaking native
            // interactions such as hoe tilling).
            if (isRelevantBlockTool(heldStack, level, hit, player)) return InteractionResult.PASS;
            // A held BlockItem owns right-click priority, including crop/seed items.
            // Automatic belt tools must not pre-empt a placement attempt.
            if (shouldPreserveHeldBlockItem(player, level, hit, heldStack)) return InteractionResult.PASS;
            BeltInventory belt = findBelt(player);
            int slot = findBlockTool(belt, level, hit, player);
            if (slot < 0) return InteractionResult.PASS;

            // The client consumes this click only to ensure the matching server
            // callback receives it. All world changes happen on the server.
            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;

            ItemStack tool = belt.getItem(slot);
            // Hoe actions must be performed only after the client has borrowed
            // the hoe into the player's hand and replayed the original click.
            // Applying the belt stack here would till the block before the
            // visible tool swap, making the hoe appear in hand only afterward.
            if (tool.is(ItemTags.HOES)) return InteractionResult.PASS;
            InteractionResult result = tool.useOn(new BeltToolUseContext(serverPlayer, hand, tool, hit));
            if (result.consumesAction()) {
                belt.setItem(slot, tool.copy());
                serverPlayer.getInventory().setChanged();
                serverPlayer.containerMenu.broadcastChanges();
            }
            return result;
        });

        UseEntityCallback.EVENT.register((player, level, hand, entity, hit) -> {
            if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || !toolUseEnabled(player) || !isShearableTarget(entity))
                return InteractionResult.PASS;
            ItemStack heldStack = player.getItemInHand(hand);
            // Wheat and bowls have meaningful animal interactions even when the
            // animal cannot currently accept them. Never fall through to belt
            // shears after vanilla declines one of these interactions.
            ItemStack offhand = player.getOffhandItem();
            if (heldStack.is(Items.WHEAT) || heldStack.is(Items.BOWL)
                    || offhand.is(Items.WHEAT) || offhand.is(Items.BOWL)) return InteractionResult.PASS;
            // Preserve vanilla item use on entity targets too: food, buckets,
            // projectiles, shields, and other native actions always win.
            if (player.isUsingItem() || hasNativeRightClickAction(heldStack)) return InteractionResult.PASS;
            // Shears have no sustained use animation, so the generic native-use
            // check above does not recognize them. If the player is already
            // holding shears, preserve vanilla's entity interaction and do not
            // spend durability on a second pair stored in the belt.
            if (heldStack.is(Items.SHEARS) || player.getOffhandItem().is(Items.SHEARS))
                return InteractionResult.PASS;

            // Let the held item perform its own vanilla entity interaction first.
            // This protects items with no use animation (name tags, dyes, animal
            // food, leads, etc.) from being pre-empted by belt shears.
            if (player instanceof ServerPlayer serverPlayer && !heldStack.isEmpty()) {
                InteractionResult heldResult = heldStack.interactLivingEntity(
                        serverPlayer, (LivingEntity) entity, hand);
                if (heldResult.consumesAction()) return heldResult;
            }

            BeltInventory belt = findBelt(player);
            int slot = findShears(belt);
            if (slot < 0) return InteractionResult.PASS;

            if (!(player instanceof ServerPlayer serverPlayer)) return InteractionResult.PASS;
            ItemStack shears = belt.getItem(slot);
            InteractionResult result = shears.interactLivingEntity(serverPlayer, (LivingEntity) entity, hand);
            if (result.consumesAction()) {
                belt.setItem(slot, shears.copy());
                serverPlayer.getInventory().setChanged();
                serverPlayer.containerMenu.broadcastChanges();
            }
            return result;
        });
    }
}

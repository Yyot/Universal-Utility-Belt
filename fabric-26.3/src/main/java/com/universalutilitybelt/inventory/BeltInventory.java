package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemContainerContents;
import java.util.Objects;

/** A live 9-slot view over the CONTAINER component on its owning belt stack. */
public class BeltInventory extends SimpleContainer {
    public static final TagKey<Item> ALLOWED = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "allowed"));
    public static final TagKey<Item> DENIED = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath(UniversalUtilityBelt.MOD_ID, "denied"));
    private ItemStack owner;
    private Runnable updateCallback;
    private int slotCount;

    public BeltInventory() { super(UtilityBeltItem.SLOT_COUNT); this.owner = ItemStack.EMPTY; this.updateCallback = () -> {}; this.slotCount = UtilityBeltItem.SLOT_COUNT; }

    public BeltInventory(ItemStack owner) { this(owner, () -> {}); }

    public BeltInventory(ItemStack owner, Runnable updateCallback) {
        this();
        this.owner = Objects.requireNonNull(owner);
        this.updateCallback = Objects.requireNonNull(updateCallback);
        this.slotCount = UtilityBeltItem.getSlotCount(owner);
        ItemContainerContents contents = owner.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        contents.copyInto(this.getItems());
    }

    @Override public int getContainerSize() { return slotCount; }

    public ItemStack getOwnerStack() { return owner; }

    @Override public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= slotCount) return;
        super.setItem(slot, stack);
        if (owner != null && !owner.isEmpty() && !stack.isEmpty()
                && owner.getItem() instanceof UtilityBeltItem) {
            final int insertedSlot = slot;
            net.minecraft.world.item.component.CustomData.update(
                    net.minecraft.core.component.DataComponents.CUSTOM_DATA, owner,
                    tag -> tag.putInt(UtilityBeltItem.LAST_INSERTED_SLOT_KEY, insertedSlot));
        }
    }

    public ItemContainerContents toComponentContents() { return ItemContainerContents.fromItems(this.getItems()); }

    /** The menu remains valid only while its exact owner stack is in player storage. */
    public boolean isOwnerInInventory(net.minecraft.world.entity.player.Player player) {
        if (owner == null || owner.isEmpty()) return false;
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment != null) {
            TrinketInventory equipped = attachment.getInventory("legs/belt");
            if (equipped != null && equipped.getContainerSize() > 0 && equipped.getItem(0) == owner) return true;
        }
        // The player may pick the belt up while its menu is open. Keep the menu
        // attached to that exact stack while it is carried instead of closing
        // the menu and letting vanilla restore the belt to its former slot.
        if (player.containerMenu != null && player.containerMenu.getCarried() == owner) return true;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i) == owner) return true;
        }
        return false;
    }

    /**
     * Refresh this view from its owner without writing anything back. Other
     * server operations can update the belt ItemStack while a menu remains open;
     * the menu must not later commit an older snapshot over those changes.
     */
    public void refreshFromOwner() {
        if (owner == null || owner.isEmpty() || !(owner.getItem() instanceof UtilityBeltItem)) return;
        ItemContainerContents contents = owner.getOrDefault(
                net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        contents.copyInto(this.getItems());
    }

    @Override public void setChanged() {
        super.setChanged();
        if (owner != null && !owner.isEmpty() && owner.getItem() instanceof UtilityBeltItem) {
            owner.set(net.minecraft.core.component.DataComponents.CONTAINER, toComponentContents());
            updateCallback.run();
        }
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= slotCount) return false;
        if (stack.isEmpty()) return true;
        if (stack.getItem() instanceof UtilityBeltItem) return false;
        if (stack.is(DENIED)) return false;

        // Keep the datapack tag extensible, with explicit vanilla fallbacks for
        // the built-in tools and utility items players expect to store here.
        return stack.is(ALLOWED) || isVanillaUtilityItem(stack);
    }

    private static boolean isVanillaUtilityItem(ItemStack stack) {
        return stack.is(net.minecraft.world.item.Items.WOODEN_PICKAXE)
                || stack.is(net.minecraft.world.item.Items.STONE_PICKAXE)
                || stack.is(net.minecraft.world.item.Items.IRON_PICKAXE)
                || stack.is(net.minecraft.world.item.Items.GOLDEN_PICKAXE)
                || stack.is(net.minecraft.world.item.Items.DIAMOND_PICKAXE)
                || stack.is(net.minecraft.world.item.Items.NETHERITE_PICKAXE)
                || stack.is(net.minecraft.world.item.Items.COPPER_PICKAXE)
                || stack.is(net.minecraft.world.item.Items.WOODEN_AXE)
                || stack.is(net.minecraft.world.item.Items.STONE_AXE)
                || stack.is(net.minecraft.world.item.Items.IRON_AXE)
                || stack.is(net.minecraft.world.item.Items.GOLDEN_AXE)
                || stack.is(net.minecraft.world.item.Items.DIAMOND_AXE)
                || stack.is(net.minecraft.world.item.Items.NETHERITE_AXE)
                || stack.is(net.minecraft.world.item.Items.COPPER_AXE)
                || stack.is(net.minecraft.world.item.Items.WOODEN_SHOVEL)
                || stack.is(net.minecraft.world.item.Items.STONE_SHOVEL)
                || stack.is(net.minecraft.world.item.Items.IRON_SHOVEL)
                || stack.is(net.minecraft.world.item.Items.GOLDEN_SHOVEL)
                || stack.is(net.minecraft.world.item.Items.DIAMOND_SHOVEL)
                || stack.is(net.minecraft.world.item.Items.NETHERITE_SHOVEL)
                || stack.is(net.minecraft.world.item.Items.COPPER_SHOVEL)
                || stack.is(net.minecraft.world.item.Items.WOODEN_HOE)
                || stack.is(net.minecraft.world.item.Items.STONE_HOE)
                || stack.is(net.minecraft.world.item.Items.IRON_HOE)
                || stack.is(net.minecraft.world.item.Items.GOLDEN_HOE)
                || stack.is(net.minecraft.world.item.Items.DIAMOND_HOE)
                || stack.is(net.minecraft.world.item.Items.NETHERITE_HOE)
                || stack.is(net.minecraft.world.item.Items.COPPER_HOE)
                || stack.is(net.minecraft.world.item.Items.SHEARS)
                || stack.is(net.minecraft.world.item.Items.FLINT_AND_STEEL)
                || stack.is(net.minecraft.world.item.Items.BRUSH)
                || stack.is(net.minecraft.world.item.Items.SPYGLASS)
                || stack.is(net.minecraft.world.item.Items.CARROT_ON_A_STICK)
                || stack.is(net.minecraft.world.item.Items.WARPED_FUNGUS_ON_A_STICK)
                || UniversalUtilityBelt.isBucketStack(stack);
    }

    /** True when the belt can accept at least part of the supplied stack. */
    public boolean canAccept(ItemStack stack) {
        if (stack == null || stack.isEmpty() || !canPlaceItem(0, stack)) return false;
        for (int i = 0; i < getContainerSize(); i++) {
            ItemStack existing = getItem(i);
            if (existing.isEmpty()) return true;
            if (ItemStack.isSameItemSameComponents(existing, stack)
                    && existing.getCount() < Math.min(getMaxStackSize(), existing.getMaxStackSize())) return true;
        }
        return false;
    }

    @Override public int getMaxStackSize() { return 64; }
}

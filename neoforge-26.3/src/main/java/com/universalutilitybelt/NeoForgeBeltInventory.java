package com.universalutilitybelt;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Player;
import eu.pb4.trinkets.api.TrinketsApi;
import eu.pb4.trinkets.api.TrinketInventory;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemContainerContents;

public final class NeoForgeBeltInventory extends SimpleContainer {
    public static final int SIZE = 9;
    public static final String LAST_INSERTED_SLOT_KEY = "universalutilitybelt_last_inserted_slot";
    private final int slotCount;
    public static final TagKey<Item> ALLOWED = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("universalutilitybelt", "allowed"));
    public static final TagKey<Item> DENIED = TagKey.create(Registries.ITEM, Identifier.fromNamespaceAndPath("universalutilitybelt", "denied"));
    private final ItemStack owner;
    private final Runnable updateCallback;

    public NeoForgeBeltInventory(ItemStack owner) {
        this(owner, () -> {});
    }

    public NeoForgeBeltInventory(ItemStack owner, Player player) {
        this(owner, () -> {
            var attachment = TrinketsApi.getAttachment(player);
            if (attachment == null) return;
            TrinketInventory slot = attachment.getInventory("legs/belt");
            if (slot == null || slot.getContainerSize() <= 0) return;
            ItemStack current = slot.getItem(0);
            if (current == owner)
                slot.setItem(0, owner);
        });
    }

    private NeoForgeBeltInventory(ItemStack owner, Runnable updateCallback) {
        super(SIZE);
        this.owner = owner;
        this.updateCallback = updateCallback;
        this.slotCount = NeoForgeContent.NeoForgeUtilityBeltItem.getSlotCount(owner);
        owner.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.EMPTY).copyInto(getItems());
    }

    @Override public int getContainerSize() { return slotCount; }

    public ItemStack getOwnerStack() { return owner; }

    /** Keep the menu attached to the exact belt stack it opened with. */
    public boolean isOwnerInInventory(Player player) {
        if (owner.isEmpty()) return false;
        var attachment = TrinketsApi.getAttachment(player);
        if (attachment != null) {
            TrinketInventory slot = attachment.getInventory("legs/belt");
            if (slot != null && slot.getContainerSize() > 0 && slot.getItem(0) == owner) return true;
        }
        if (player.containerMenu != null && player.containerMenu.getCarried() == owner) return true;
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            if (inventory.getItem(i) == owner) return true;
        }
        return false;
    }

    public void refreshFromOwner() {
        if (!owner.isEmpty() && owner.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            owner.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.EMPTY)
                    .copyInto(getItems());
        }
    }

    @Override public void setItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= slotCount) return;
        super.setItem(slot, stack);
        if (!owner.isEmpty() && !stack.isEmpty()
                && owner.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            final int insertedSlot = slot;
            net.minecraft.world.item.component.CustomData.update(
                    net.minecraft.core.component.DataComponents.CUSTOM_DATA, owner,
                    tag -> tag.putInt(LAST_INSERTED_SLOT_KEY, insertedSlot));
        }
    }

    @Override public void setChanged() {
        super.setChanged();
        if (!owner.isEmpty() && owner.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            owner.set(net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.fromItems(getItems()));
            updateCallback.run();
        }
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (slot < 0 || slot >= slotCount) return false;
        if (stack.isEmpty()) return true;
        if (stack.getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem || stack.is(DENIED)) return false;
        if (stack.is(ALLOWED)) return true;
        return stack.is(Items.WOODEN_PICKAXE) || stack.is(Items.STONE_PICKAXE) || stack.is(Items.IRON_PICKAXE)
                || stack.is(Items.GOLDEN_PICKAXE) || stack.is(Items.DIAMOND_PICKAXE) || stack.is(Items.NETHERITE_PICKAXE)
                || stack.is(Items.COPPER_PICKAXE) || stack.is(Items.WOODEN_AXE) || stack.is(Items.STONE_AXE)
                || stack.is(Items.IRON_AXE) || stack.is(Items.GOLDEN_AXE) || stack.is(Items.DIAMOND_AXE)
                || stack.is(Items.NETHERITE_AXE) || stack.is(Items.COPPER_AXE) || stack.is(Items.WOODEN_SHOVEL)
                || stack.is(Items.STONE_SHOVEL) || stack.is(Items.IRON_SHOVEL) || stack.is(Items.GOLDEN_SHOVEL)
                || stack.is(Items.DIAMOND_SHOVEL) || stack.is(Items.NETHERITE_SHOVEL) || stack.is(Items.COPPER_SHOVEL)
                || stack.is(Items.WOODEN_HOE) || stack.is(Items.STONE_HOE) || stack.is(Items.IRON_HOE)
                || stack.is(Items.GOLDEN_HOE) || stack.is(Items.DIAMOND_HOE) || stack.is(Items.NETHERITE_HOE)
                || stack.is(Items.COPPER_HOE) || stack.is(Items.SHEARS) || stack.is(Items.FLINT_AND_STEEL)
                || stack.is(Items.BRUSH) || stack.is(Items.SPYGLASS) || stack.is(Items.CARROT_ON_A_STICK)
                || stack.is(Items.WARPED_FUNGUS_ON_A_STICK) || stack.getItem() instanceof net.minecraft.world.item.BucketItem
                || stack.is(Items.MILK_BUCKET) || stack.is(Items.POWDER_SNOW_BUCKET);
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

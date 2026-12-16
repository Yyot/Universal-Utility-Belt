package com.universalutilitybelt.inventory;

import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.item.UtilityBeltItem;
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

    public BeltInventory() { super(UtilityBeltItem.SLOT_COUNT); this.owner = ItemStack.EMPTY; this.updateCallback = () -> {}; }

    public BeltInventory(ItemStack owner) { this(owner, () -> {}); }

    public BeltInventory(ItemStack owner, Runnable updateCallback) {
        this();
        this.owner = Objects.requireNonNull(owner);
        this.updateCallback = Objects.requireNonNull(updateCallback);
        ItemContainerContents contents = owner.getOrDefault(net.minecraft.core.component.DataComponents.CONTAINER, ItemContainerContents.EMPTY);
        contents.copyInto(this.getItems());
    }

    public ItemContainerContents toComponentContents() { return ItemContainerContents.fromItems(this.getItems()); }

    @Override public void setChanged() {
        super.setChanged();
        if (owner != null && !owner.isEmpty() && owner.getItem() instanceof UtilityBeltItem) {
            owner.set(net.minecraft.core.component.DataComponents.CONTAINER, toComponentContents());
            updateCallback.run();
        }
    }

    @Override public boolean canPlaceItem(int slot, ItemStack stack) {
        if (stack.isEmpty()) return true;
        if (stack.getItem() instanceof UtilityBeltItem) return false;
        if (stack.is(DENIED)) return false;
        return stack.is(ALLOWED) || isUtilityItem(stack);
    }

    private static boolean isUtilityItem(ItemStack stack) {
        // The allow tag is the authoritative list. Modpacks can extend it for modded tools.
        return stack.is(ALLOWED);
    }

    @Override public int getMaxStackSize() { return 64; }
}

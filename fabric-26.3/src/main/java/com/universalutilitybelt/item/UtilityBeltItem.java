package com.universalutilitybelt.item;

import com.universalutilitybelt.inventory.BeltInventory;
import eu.pb4.trinkets.api.callback.TrinketCallback;
import eu.pb4.trinkets.api.TrinketSlotAccess;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import eu.pb4.trinkets.api.TrinketInventory;
import eu.pb4.trinkets.api.TrinketsApi;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;

import java.util.List;
import java.util.function.BiConsumer;

/** A data-driven Trinkets Updated item with no stat modifiers. */
public class UtilityBeltItem extends Item implements TrinketCallback {
    public static final int SLOT_COUNT = 9;
    public static final String LAST_INSERTED_SLOT_KEY = "universalutilitybelt_last_inserted_slot";
    private final int slotCount;

    public UtilityBeltItem(Properties properties) { this(properties, SLOT_COUNT); }
    public UtilityBeltItem(Properties properties, int slotCount) {
        super(properties);
        if (slotCount < 1 || slotCount > SLOT_COUNT) throw new IllegalArgumentException("Invalid belt capacity: " + slotCount);
        this.slotCount = slotCount;
    }
    public int getSlotCount() { return slotCount; }
    public static int getSlotCount(ItemStack stack) {
        return stack.getItem() instanceof UtilityBeltItem belt ? belt.getSlotCount() : SLOT_COUNT;
    }

    public static BeltInventory getInventory(ItemStack stack) { return new BeltInventory(stack); }

    public static void setInventory(ItemStack stack, BeltInventory inventory) {
        stack.set(net.minecraft.core.component.DataComponents.CONTAINER, inventory.toComponentContents());
    }

    /** Right-click equips the belt into the Trinkets legs/belt slot when it is available. */
    @Override
    public InteractionResult use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        if (!(player instanceof ServerPlayer serverPlayer)) {
            return InteractionResult.SUCCESS;
        }

        var attachment = TrinketsApi.getAttachment(serverPlayer);
        if (attachment == null) return InteractionResult.PASS;
        TrinketInventory beltInventory = attachment.getInventory("legs/belt");
        if (beltInventory == null || beltInventory.getContainerSize() == 0
                || !beltInventory.getItem(0).isEmpty()) {
            return InteractionResult.PASS;
        }

        ItemStack held = serverPlayer.getItemInHand(hand);
        if (held.isEmpty() || !(held.getItem() instanceof UtilityBeltItem)
                || !beltInventory.canPlaceItem(0, held)) {
            return InteractionResult.PASS;
        }

        ItemStack equipped = held.copy();
        equipped.setCount(1);
        beltInventory.setItem(0, equipped);
        held.shrink(1);
        serverPlayer.setItemInHand(hand, held.isEmpty() ? ItemStack.EMPTY : held);
        serverPlayer.getInventory().setChanged();
        serverPlayer.containerMenu.broadcastChanges();
        return InteractionResult.SUCCESS;
    }

    @Override
    public void forEachTrinketModifier(ItemStack stack, TrinketSlotAccess slot, LivingEntity entity, Identifier id,
                                       BiConsumer<Holder<Attribute>, AttributeModifier> consumer) {
        // The belt provides storage and tool selection, not attribute bonuses.
    }

    /** Persistent index of the pouch most recently changed by an insertion. */
    public static final String LAST_INSERTED_SLOT_KEY = "universalutilitybelt_last_inserted_slot";

    private static boolean isOwnBeltMenuSlot(ItemStack self, Slot slot, Player player) {
        if (!(player.containerMenu instanceof com.universalutilitybelt.inventory.BeltContainer menu)
                || self != menu.getBeltInventory().getOwnerStack()) return false;
        int menuSlot = player.containerMenu.slots.indexOf(slot);
        return menuSlot >= 0 && menuSlot < menu.getBeltInventory().getContainerSize();
    }

    /**
     * Native bundle-style belt interaction. The carried belt accepts items
     * from clicked slots and extracts one item into an empty clicked slot.
     */
    @Override
    public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction action, Player player) {
        if (!slot.isActive()) return false;
        if (isOwnBeltMenuSlot(self, slot, player)) return true;

        ItemStack source = slot.getItem();
        BeltInventory inventory = getInventory(self);

        if (source.isEmpty()) {
            if (action != ClickAction.SECONDARY) return false;
            int pouch = -1;
            var metadata = self.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
            if (metadata != null) {
                int remembered = metadata.copyTag().getInt(LAST_INSERTED_SLOT_KEY).orElse(-1);
                if (remembered >= 0 && remembered < inventory.getContainerSize()
                        && !inventory.getItem(remembered).isEmpty()) pouch = remembered;
            }
            if (pouch < 0) {
                for (int i = inventory.getContainerSize() - 1; i >= 0; i--) {
                    if (!inventory.getItem(i).isEmpty()) { pouch = i; break; }
                }
            }
            if (pouch < 0) return false;
            ItemStack stored = inventory.getItem(pouch);
            ItemStack extracted = stored.copyWithCount(1);
            if (!slot.mayPlace(extracted) || !slot.safeInsert(extracted, 1).isEmpty()) return true;
            ItemStack remaining = stored.copy();
            remaining.shrink(1);
            inventory.setItem(pouch, remaining.isEmpty() ? ItemStack.EMPTY : remaining);
            return true;
        }

        if (action != ClickAction.PRIMARY && action != ClickAction.SECONDARY) return false;
        if (source.getItem() instanceof UtilityBeltItem || !slot.mayPickup(player)) return false;

        // Never move a borrowed tool out of its working slot through this
        // generic handler; its dedicated loan-return path owns that stack.
        var custom = source.get(net.minecraft.core.component.DataComponents.CUSTOM_DATA);
        if (custom != null && !custom.copyTag().getString("universalutilitybelt_borrowed_id").orElse("").isEmpty()) {
            return true;
        }

        int remaining = action == ClickAction.PRIMARY ? source.getCount() : 1;
        int moved = 0;
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            ItemStack existing = inventory.getItem(i);
            if (existing.isEmpty() || !ItemStack.isSameItemSameComponents(existing, source)) continue;
            int room = Math.min(inventory.getMaxStackSize(), existing.getMaxStackSize()) - existing.getCount();
            int transfer = Math.min(Math.max(0, room), remaining);
            if (transfer > 0) {
                ItemStack updated = existing.copy();
                updated.grow(transfer);
                inventory.setItem(i, updated);
                moved += transfer;
                remaining -= transfer;
            }
        }
        for (int i = 0; i < inventory.getContainerSize() && remaining > 0; i++) {
            if (!inventory.getItem(i).isEmpty() || !inventory.canPlaceItem(i, source)) continue;
            int transfer = Math.min(remaining, Math.min(inventory.getMaxStackSize(), source.getMaxStackSize()));
            inventory.setItem(i, source.copyWithCount(transfer));
            moved += transfer;
            remaining -= transfer;
        }
        if (moved > 0) {
            source.shrink(moved);
            if (source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY);
            else slot.setChanged();
        }
        return moved > 0;
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, TooltipDisplay display, Consumer<Component> tooltip, TooltipFlag flag) {
        BeltInventory inventory = getInventory(stack);
        int count = 0;
        for (int i = 0; i < inventory.getContainerSize(); i++) if (!inventory.getItem(i).isEmpty()) count++;
        tooltip.accept(count == 0 ? Component.translatable("tooltip.universalutilitybelt.empty")
                : Component.translatable("tooltip.universalutilitybelt.contents", count));
    }
}

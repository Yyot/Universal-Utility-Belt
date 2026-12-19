package com.universalutilitybelt.item;

import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.UniversalUtilityBelt;
import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.level.Level;
import net.minecraft.world.item.Item;
import net.minecraft.world.inventory.ClickAction;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.TooltipDisplay;
import java.util.function.Consumer;


/** A utility belt whose core item behavior does not depend on an accessory API. */
public class UtilityBeltItem extends Item {
    public static final int SLOT_COUNT = 9;
    private final int slotCount;
    public UtilityBeltItem(Properties properties) { this(properties, SLOT_COUNT); }
    public UtilityBeltItem(Properties properties, int slotCount) {
        super(properties);
        if (slotCount < 1 || slotCount > SLOT_COUNT) throw new IllegalArgumentException("Invalid belt capacity: " + slotCount);
        this.slotCount = slotCount;
    }
    public int getSlotCount() { return slotCount; }
    public static int getSlotCount(ItemStack stack) { return stack.getItem() instanceof UtilityBeltItem belt ? belt.getSlotCount() : SLOT_COUNT; }

    public static BeltInventory getInventory(ItemStack stack) { return new BeltInventory(stack); }

    public static void setInventory(ItemStack stack, BeltInventory inventory) {
        stack.set(net.minecraft.core.component.DataComponents.CONTAINER, inventory.toComponentContents());
    }

    /** Right-click only equips or swaps the belt; it never opens the contents screen. */
    @Override
    public InteractionResult use(Level level, net.minecraft.world.entity.player.Player player, InteractionHand hand) {
        if (player instanceof ServerPlayer serverPlayer) {
            AccessoryCompat.tryEquipBelt(serverPlayer, hand,
                    stack -> stack.getItem() instanceof UtilityBeltItem);
        }
        // A missing/blocked accessory slot is a safe no-op. Opening the contents
        // screen here used to target a different belt stack and could duplicate
        // the visible inventory when equip validation failed.
        return InteractionResult.SUCCESS;
    }

    /**
     * Vanilla bundle-style extraction: secondary-clicking an empty menu slot
     * while this belt is carried moves one item from the newest occupied pouch
     * directly into that slot. The carried belt remains on the cursor.
     *
     * This hook is invoked by the normal container click transaction on both
     * logical sides, so the server validates and synchronizes the same operation
     * through vanilla menu state rather than a second, racing custom packet.
     */
    @Override
    public boolean overrideStackedOnOther(ItemStack self, Slot slot, ClickAction action, Player player) {
        if (action != ClickAction.SECONDARY || !slot.isActive() || !slot.getItem().isEmpty()) {
            return false;
        }

        BeltInventory inventory = getInventory(self);
        int pouchIndex = -1;
        for (int i = inventory.getContainerSize() - 1; i >= 0; i--) {
            if (!inventory.getItem(i).isEmpty()) {
                pouchIndex = i;
                break;
            }
        }
        if (pouchIndex < 0) return false;

        ItemStack stored = inventory.getItem(pouchIndex);
        ItemStack extracted = stored.copyWithCount(1);
        if (!slot.mayPlace(extracted)) return true;

        // Ask the target slot to accept exactly one item before changing the
        // belt component. A rejected slot consumes this right-click without
        // allowing vanilla to fall through and place/swap the belt itself.
        ItemStack remainder = slot.safeInsert(extracted, 1);
        if (!remainder.isEmpty()) return true;

        ItemStack remainingInPouch = stored.copy();
        remainingInPouch.shrink(1);
        inventory.setItem(pouchIndex, remainingInPouch.isEmpty() ? ItemStack.EMPTY : remainingInPouch);
        return true;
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

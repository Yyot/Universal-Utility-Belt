package com.universalutilitybelt.mixin;

import com.universalutilitybelt.inventory.BeltPouchMenuSlot;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.gui.screens.inventory.AbstractRecipeBookScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Keeps the equipped-belt slots in a compact leather rail beside the vanilla
 * inventory. Slot coordinates are changed through a @Mutable accessor because
 * vanilla Slot coordinates are final; the normal menu slots still own all
 * inventory, rendering, and click behavior.
 */
@Mixin(InventoryScreen.class)
public abstract class InventoryScreenBeltSlotsMixin {

    @org.spongepowered.asm.mixin.Unique private int universalutilitybelt$lastActiveSlotCount = -1;

    @Inject(method = "containerTick", at = @At("TAIL"), remap = false)
    private void universalutilitybelt$refreshSlotsWhenTierChanges(CallbackInfo ci) {
        Player player = Minecraft.getInstance().player;
        if (player == null || !(player.containerMenu instanceof net.minecraft.world.inventory.InventoryMenu menu)) return;

        int activeSlots = 0;
        for (Slot slot : menu.slots) {
            if (slot instanceof BeltPouchMenuSlot && slot.isActive()) activeSlots++;
        }

        var screen = (AbstractContainerScreenAccessor) this;
        boolean recipeBookOpen = ((AbstractRecipeBookScreenAccessor) (Object) this)
                .universalutilitybelt$recipeBookComponent().isVisible();

        // The vanilla recipe book opens to the left of the inventory. Keep the
        // leather rail on the free side, mirroring its slot column when open.
        int desiredSlotX = recipeBookOpen ? 176 : -20;
        boolean slotLayoutChanged = false;
        for (Slot slot : menu.slots) {
            if (!(slot instanceof BeltPouchMenuSlot beltPouch)) continue;
            int desiredSlotY = 18 + beltPouch.universalutilitybelt$getBeltIndex() * 18 - 15;
            SlotPositionAccessor position = (SlotPositionAccessor) (Object) slot;
            if (slot.x != desiredSlotX || slot.y != desiredSlotY) {
                position.universalutilitybelt$setX(desiredSlotX);
                position.universalutilitybelt$setY(desiredSlotY);
                slotLayoutChanged = true;
            }
        }
        if (slotLayoutChanged || activeSlots != this.universalutilitybelt$lastActiveSlotCount) {
            this.universalutilitybelt$lastActiveSlotCount = activeSlots;
            screen.universalutilitybelt$refreshSlotWidgets();
        }
    }


}

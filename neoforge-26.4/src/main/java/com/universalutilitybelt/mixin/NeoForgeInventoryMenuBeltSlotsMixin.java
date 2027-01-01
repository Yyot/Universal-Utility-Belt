package com.universalutilitybelt.mixin;

import com.universalutilitybelt.menu.NeoForgeBeltInventoryResolver;
import com.universalutilitybelt.menu.NeoForgeBeltPouchMenuSlot;
import com.universalutilitybelt.menu.NeoForgeEquippedBeltSlot;

import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeContent;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(net.minecraft.world.inventory.AbstractContainerMenu.class)
interface NeoForgeMenuAccess {
    @Accessor("slots") net.minecraft.core.NonNullList<Slot> universalutilitybelt$getSlots();
    @Invoker("addSlot") Slot universalutilitybelt$addSlot(Slot slot);
    @Invoker("moveItemStackTo") boolean universalutilitybelt$move(ItemStack stack,int start,int end,boolean reverse);
}

@Mixin(InventoryMenu.class)
public abstract class NeoForgeInventoryMenuBeltSlotsMixin {
    @Inject(method="<init>",at=@At("TAIL"))
    private void universalutilitybelt$addPouchSlots(Inventory inventory,boolean active,Player owner,CallbackInfo ci) {
        NeoForgeBeltInventoryResolver resolver = new NeoForgeBeltInventoryResolver(owner);
        for (int i=0;i<NeoForgeContent.NeoForgeUtilityBeltItem.SLOT_COUNT;i++)
            ((NeoForgeMenuAccess)this).universalutilitybelt$addSlot(new NeoForgeEquippedBeltSlot(resolver,i,-18,18+i*18));
    }

    @Inject(method="quickMoveStack",at=@At("HEAD"),cancellable=true,remap=false)
    private void universalutilitybelt$quickMoveFromPouch(Player player,int slotIndex,CallbackInfoReturnable<ItemStack> cir) {
        var slots=((NeoForgeMenuAccess)this).universalutilitybelt$getSlots();
        if(slotIndex<0||slotIndex>=slots.size()||!(slots.get(slotIndex) instanceof NeoForgeBeltPouchMenuSlot)) return;
        Slot slot=slots.get(slotIndex);
        if(!slot.isActive()||!slot.hasItem()||!slot.mayPickup(player)){cir.setReturnValue(ItemStack.EMPTY);return;}
        ItemStack source=slot.getItem(), original=source.copy(); int before=source.getCount();
        boolean moved=((NeoForgeMenuAccess)this).universalutilitybelt$move(source,9,46,false);
        if(!moved||source.getCount()==before){cir.setReturnValue(ItemStack.EMPTY);return;}
        if(source.isEmpty()) slot.setByPlayer(ItemStack.EMPTY); else slot.setChanged();
        slot.onTake(player,source); cir.setReturnValue(original);
    }

    @Inject(method="canTakeItemForPickAll",at=@At("HEAD"),cancellable=true,remap=false)
    private void universalutilitybelt$excludePouches(ItemStack carried,Slot target,CallbackInfoReturnable<Boolean> cir) {
        if(target instanceof NeoForgeBeltPouchMenuSlot) cir.setReturnValue(false);
    }
}

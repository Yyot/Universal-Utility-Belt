package com.universalutilitybelt.mixin;
import com.universalutilitybelt.menu.NeoForgeBeltPouchMenuSlot;
import com.universalutilitybelt.NeoForgeContent;
import com.universalutilitybelt.client.NeoForgeBeltScreenInputGuard;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(InventoryScreen.class)
public abstract class NeoForgeInventoryScreenBeltSlotsMixin {
 @Unique private int universalutilitybelt$active=-1;
 @Unique private boolean universalutilitybelt$book;
 @Unique private boolean universalutilitybelt$hasBookState;
 @Inject(method="containerTick",at=@At("TAIL"),remap=false)
 private void universalutilitybelt$position(CallbackInfo ci) {
  Player player=Minecraft.getInstance().player;
  if(player==null||!(player.containerMenu instanceof InventoryMenu menu))return;
  boolean book=((NeoForgeRecipeBookAccess)this).universalutilitybelt$recipeBook().isVisible();
  if(universalutilitybelt$hasBookState && book!=universalutilitybelt$book)
   NeoForgeBeltScreenInputGuard.armForLayoutTransition();
  universalutilitybelt$hasBookState=true;
  int count=0; boolean changed=false;
  boolean expanded=com.universalutilitybelt.client.NeoForgeBeltTooltipState.isExpanded(
          (InventoryScreen)(Object)this,((NeoForgeContainerScreenAccess)this).universalutilitybelt$getHoveredSlot());
  for(Slot slot:menu.slots) if(slot instanceof NeoForgeBeltPouchMenuSlot pouch) {
   if(slot.isActive())count++;
   int index=pouch.universalutilitybelt$getBeltIndex();
   int x=expanded?(book?180:-56):(book?180:-20),y=expanded?18+(index/3)*18:18+index*18-15;
   if(expanded)x+=(index%3)*18;
   NeoForgeSlotPositionAccess access=(NeoForgeSlotPositionAccess)slot;
   if(slot.x!=x||slot.y!=y){access.universalutilitybelt$setX(x);access.universalutilitybelt$setY(y);changed=true;}
  }
  if(changed||count!=universalutilitybelt$active||book!=universalutilitybelt$book) {
   universalutilitybelt$active=count;universalutilitybelt$book=book;
   ((NeoForgeContainerScreenAccess)this).universalutilitybelt$refreshWidgets();
  }
 }
 @Inject(method="extractRenderState",at=@At("HEAD"),remap=false)
 private void universalutilitybelt$rail(GuiGraphicsExtractor g,CallbackInfo ci) {
  Player p=Minecraft.getInstance().player;
  if(p==null||!(p.containerMenu instanceof InventoryMenu menu))return;
  int active=0;for(Slot s:menu.slots)if(s instanceof NeoForgeBeltPouchMenuSlot&&s.isActive())active++;
  if(active==0)return;
  var access=(NeoForgeContainerScreenAccess)this;
  boolean book=((NeoForgeRecipeBookAccess)this).universalutilitybelt$recipeBook().isVisible();
  boolean expanded=com.universalutilitybelt.client.NeoForgeBeltTooltipState.isExpanded(
          (InventoryScreen)(Object)this,access.universalutilitybelt$getHoveredSlot());
  int left=access.universalutilitybelt$left()+(expanded?(book?177:-59):(book?177:-23));
  int top=access.universalutilitybelt$top()+(expanded?14:-1);
  int right=left+(expanded?56:22),bottom=expanded?top+56:access.universalutilitybelt$top()+3+(active-1)*18+20;
  g.fill(left,top,right,bottom,0xFF21100B);g.fill(left+1,top+1,right-1,bottom-1,0xFF56301F);
  g.fill(left+2,top+2,right-2,bottom-2,0xFF805034);g.fill(left+3,top+3,left+4,bottom-3,0xFFB87943);
  g.fill(right-4,top+3,right-3,bottom-3,0xFF482719);
  if(expanded){g.fill(left+3,top+3,left+7,top+7,0xFFD99B45);g.fill(right-7,top+3,right-3,top+7,0xFFD99B45);g.fill(left+3,bottom-7,left+7,bottom-3,0xFFD99B45);g.fill(right-7,bottom-7,right-3,bottom-3,0xFFD99B45);}
  else {for(int y=top+8;y<bottom-7;y+=6){g.fill(left+5,y,left+6,y+2,0xFFE0AD70);g.fill(right-6,y,right-5,y+2,0xFFE0AD70);}g.fill(left+9,top+3,left+13,top+7,0xFFD99B45);g.fill(left+9,bottom-7,left+13,bottom-3,0xFFD99B45);}
 }
}

package com.universalutilitybelt.client.screen;

import com.mojang.blaze3d.platform.InputConstants;
import com.universalutilitybelt.client.BeltDebugLog;
import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.client.screen.BeltUpdaterScreen;
import com.universalutilitybelt.inventory.BeltInventory;
import com.universalutilitybelt.item.UtilityBeltItem;
import com.universalutilitybelt.compat.AccessoryCompat;
import net.minecraft.client.Minecraft;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.stream.Collectors;

/** Non-pausing developer diagnostics for the Fabric 26.3 target. */
public final class BeltDebugScreen extends Screen {
    private final Screen parent;
    public BeltDebugScreen(Screen parent) { super(Component.literal("Utility Belt Debug")); this.parent = parent; }
    public Screen parent() { return parent; }
    @Override public boolean isPauseScreen() { return false; }
    @Override public void onClose() { Minecraft.getInstance().gui.setScreen(parent); }
    private int left() { return (width - Math.min(850, Math.max(320, width - 24))) / 2; }
    private int top() { return (height - Math.min(520, Math.max(280, height - 24))) / 2; }
    private int panelWidth() { return Math.min(850, Math.max(320, width - 24)); }
    private int panelHeight() { return Math.min(520, Math.max(280, height - 24)); }
    private void line(GuiGraphicsExtractor g,String s,int x,int y,int max,int color) {
        while(!s.isEmpty()&&font.width(s)>max)s=s.substring(0,s.length()-1);
        g.text(font,Component.literal(s),x,y,color,true);
    }
    private static String describe(ItemStack s) { return s.isEmpty()?"empty":s.getHoverName().getString()+" x"+s.getCount(); }
    @Override public void extractRenderState(GuiGraphicsExtractor g) {
        super.extractRenderState(g);
        int l=left(),t=top(),w=panelWidth(),h=panelHeight(),x=l+12,max=w-24;
        g.fill(l,t,l+w,t+h,0xE8141110);g.fill(l,t,l+w,t+2,0xFFB87232);g.fill(l,t+h-2,l+w,t+h,0xFFB87232);
        line(g,"UTILITY BELT — DEVELOPER DEBUG (FABRIC 26.3)",x,t+10,max,0xFFFFC46B);
        line(g,"F8 / Esc: close   Ctrl+C: copy diagnostics   Click buttons below",x,t+26,max,0xFFCCCCCC);
        int bw=(max-15)/4,by=t+44;
        button(g,x,by,bw,"Copy Logs",0xFF424242);button(g,x+bw+5,by,bw,"Clear Logs",0xFF613B38);
        button(g,x+(bw+5)*2,by,bw,"Copy Server Log",0xFF315B42);button(g,x+(bw+5)*3,by,bw,"Updater",0xFF315B42);
        Minecraft c=Minecraft.getInstance();Runtime r=Runtime.getRuntime();
        line(g,"Minecraft "+net.minecraft.SharedConstants.getCurrentVersion().name()+" • "+c.getFps()+" FPS • Java memory "+
                ((r.totalMemory()-r.freeMemory())/(1024*1024))+" / "+(r.maxMemory()/(1024*1024))+" MB",x,t+76,max,0xFF9DD7FF);
        Player p=c.player;
        if(p==null)line(g,"No player is connected.",x,t+98,max,0xFFFF7777);
        else {
            ItemStack belt=AccessoryCompat.getEquippedBelt(p);
            if(belt.isEmpty())for(int i=0;i<p.getInventory().getContainerSize();i++)if(p.getInventory().getItem(i).getItem() instanceof UtilityBeltItem){belt=p.getInventory().getItem(i);break;}
            line(g,"Cursor: "+describe(p.containerMenu.getCarried())+" • Main hand: "+describe(p.getMainHandItem())+" • Hotbar "+(p.getInventory().getSelectedSlot()+1),x,t+98,max,0xFFFFFFFF);
            if(belt.isEmpty())line(g,"Belt: not found in equipment or player inventory.",x,t+116,max,0xFFFF7777);
            else { BeltInventory inv=UtilityBeltItem.getInventory(belt);line(g,"Belt: "+belt.getHoverName().getString()+" • Capacity "+inv.getContainerSize()+"/9 • Power "+(BeltClientConfig.beltEnabled()?"ON":"OFF"),x,t+116,max,0xFF8DFF9B);
                int cw=(max-12)/3;for(int i=0;i<9;i++){int col=i%3,row=i/3;boolean unlocked=i<inv.getContainerSize();ItemStack s=unlocked?inv.getItem(i):ItemStack.EMPTY;line(g,(i+1)+": "+(unlocked?describe(s):"LOCKED"),x+col*(cw+6),t+134+row*14,cw,!unlocked?0xFF777777:s.isEmpty()?0xFFAAAAAA:0xFFFFFFFF);}}
        }
        List<BeltDebugLog.Entry> entries=BeltDebugLog.snapshot();int logY=t+190;
        line(g,"LIVE BELT EVENT LOG • "+entries.size()+" entries",x,logY,max,0xFFFFC46B);
        int visible=Math.max(1,(t+h-22-(logY+17))/13),start=Math.max(0,entries.size()-visible);
        for(int i=entries.size()-1,row=0;i>=start;i--,row++){var e=entries.get(i);int color=switch(e.level()){case ERROR->0xFFFF7777;case WARNING->0xFFFFD45E;case SUCCESS->0xFF8DFF9B;case INFO->0xFFE6E6E6;};line(g,BeltDebugLog.format(e),x,logY+16+row*13,max,color);}
        if(entries.isEmpty())line(g,"No diagnostics yet. Open the radial selector or borrow/return a tool.",x,logY+16,max,0xFFAAAAAA);
    }
    private void button(GuiGraphicsExtractor g,int x,int y,int w,String label,int fill){g.fill(x,y,x+w,y+23,fill);g.fill(x,y,x+w,y+1,0xFFB87232);line(g,label,x+6,y+7,w-12,0xFFFFFFFF);}
    private void copyLogs(){String s=BeltDebugLog.snapshot().stream().map(BeltDebugLog::format).collect(Collectors.joining("\n"));Minecraft.getInstance().keyboardHandler.setClipboard(s.isBlank()?"No Universal Utility Belt diagnostics yet.":s);}
    private void copyServerLog(){try{Path p=FabricLoader.getInstance().getGameDir().resolve("logs/latest.log");if(!Files.isRegularFile(p))throw new IllegalStateException("logs/latest.log was not found.");Minecraft.getInstance().keyboardHandler.setClipboard(Files.readString(p));}catch(Exception e){BeltDebugLog.add(BeltDebugLog.Level.ERROR,"Debug",e.getMessage()==null?e.getClass().getSimpleName():e.getMessage());}}
    @Override public boolean mouseClicked(MouseButtonEvent e,boolean dbl){if(!e.isLeftMouse())return super.mouseClicked(e,dbl);int x=left()+12,y=top()+44,max=panelWidth()-24,gap=5,bw=(max-gap*3)/4,rx=(int)e.x()-x;if(e.y()<y||e.y()>=y+23)return super.mouseClicked(e,dbl);if(rx>=0&&rx<bw)copyLogs();else if(rx>=bw+gap&&rx<bw*2+gap)BeltDebugLog.clear();else if(rx>=(bw+gap)*2&&rx<bw*3+gap*2)copyServerLog();else if(rx>=(bw+gap)*3&&rx<=max)Minecraft.getInstance().gui.setScreen(new BeltUpdaterScreen(this));else return super.mouseClicked(e,dbl);return true;}
    @Override public boolean keyPressed(KeyEvent e){if(e.key()==InputConstants.KEY_ESCAPE||e.key()==InputConstants.KEY_F8){onClose();return true;}if(e.key()==InputConstants.KEY_C&&e.hasControlDown()){copyLogs();return true;}return super.keyPressed(e);}
}
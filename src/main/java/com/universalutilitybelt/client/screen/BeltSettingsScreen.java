package com.universalutilitybelt.client.screen;
import com.universalutilitybelt.client.BeltClientConfig;
import com.universalutilitybelt.network.SetAutoReturnPayload;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
public class BeltSettingsScreen extends Screen {
 private final Screen parent;
 private Button autoReturnButton;
 public BeltSettingsScreen(Screen parent) { super(Component.translatable("screen.universalutilitybelt.settings")); this.parent = parent; }
 private Component label() { return Component.translatable(BeltClientConfig.autoReturn ? "settings.universalutilitybelt.auto_return_on" : "settings.universalutilitybelt.auto_return_off"); }
 @Override protected void init() {
  int center = width / 2;
  autoReturnButton = addRenderableWidget(Button.builder(label(), b -> {
   BeltClientConfig.autoReturn = !BeltClientConfig.autoReturn; BeltClientConfig.save();
   if (Minecraft.getInstance().player != null) ClientPlayNetworking.send(new SetAutoReturnPayload(BeltClientConfig.autoReturn));
   autoReturnButton.setMessage(label());
  }).bounds(center - 100, height / 2 - 12, 200, 20).build());
  addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> Minecraft.getInstance().gui.setScreen(parent))
   .bounds(center - 100, height / 2 + 18, 200, 20).build());
 }
 @Override public void extractRenderState(GuiGraphicsExtractor g) {
  super.extractRenderState(g);
  Component hint = Component.translatable("settings.universalutilitybelt.inventory_first_hint");
  g.text(font, title, width / 2 - font.width(title) / 2, height / 2 - 55, 0xFFFFFFFF, true);
  g.text(font, hint, width / 2 - font.width(hint) / 2, height / 2 - 32, 0xFFCCCCCC, false);
 }
 @Override public boolean isPauseScreen() { return false; }
}
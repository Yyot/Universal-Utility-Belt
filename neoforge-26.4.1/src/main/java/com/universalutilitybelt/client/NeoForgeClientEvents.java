package com.universalutilitybelt.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.universalutilitybelt.NeoForgeContent;
import com.universalutilitybelt.NeoForgeBeltMenu;
import com.universalutilitybelt.NeoForgeBeltInventory;
import com.universalutilitybelt.NeoForgeSelectHotbarSlotPayload;
import net.minecraft.client.Minecraft;
import net.neoforged.neoforge.client.network.event.RegisterClientPayloadHandlersEvent;
import com.universalutilitybelt.NeoForgeNetwork;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.GuiPipeline;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.neoforged.neoforge.client.event.ScreenEvent;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.neoforged.neoforge.client.event.InputEvent;
import net.minecraft.resources.Identifier;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.registries.DependentDeferredRegister;

public final class NeoForgeClientEvents {
    private static KeyMapping OPEN_BELT, DEPOSIT_HELD, RADIAL_MENU, TOGGLE_POWER, RECOVER_BORROWED, OPEN_SETTINGS, OPEN_DEBUG;
    private static boolean powerEnabled = true;
    private static final DependentDeferredRegister.MenuScreen SCREENS =
            DependentDeferredRegister.createMenuScreens("universalutilitybelt");

    private NeoForgeClientEvents() {}

    public static void register(IEventBus modBus) {
        SCREENS.registerScreen(NeoForgeContent.BELT_MENU, NeoForgeBeltScreen::new);
        SCREENS.register(modBus);
        modBus.addListener(NeoForgeClientEvents::registerKeys);
        modBus.addListener(NeoForgeClientEvents::registerClientPayloads);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientTickEvents::clientTick);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onAttackInput);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onMouseButtonPre);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onInventoryScreenMouseClick);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onInventoryScreenInit);
        NeoForge.EVENT_BUS.addListener(NeoForgeClientEvents::onInventoryScreenRender);
    }

    private static void registerClientPayloads(RegisterClientPayloadHandlersEvent event) {
        event.register(NeoForgeSelectHotbarSlotPayload.TYPE, (payload, context) -> {
            if (Minecraft.getInstance().player != null && payload.slot() >= 0 && payload.slot() < 9)
                Minecraft.getInstance().player.getInventory().setSelectedSlot(payload.slot());
        });
        event.register(com.universalutilitybelt.NeoForgeRecoverCachedForPickResultPayload.TYPE, (payload, context) -> {
            Minecraft client = Minecraft.getInstance();
            if (client.player != null && client.gui.screen() == null) KeyMapping.click(client.options.keyPickItem.getKey());
        });
    }

    public static boolean openBeltKeyDown() { return OPEN_BELT != null && OPEN_BELT.consumeClick(); }
    public static boolean depositHeldKeyDown() { return DEPOSIT_HELD != null && DEPOSIT_HELD.consumeClick(); }
    public static boolean radialMenuKeyDown() { return RADIAL_MENU != null && RADIAL_MENU.consumeClick(); }
    public static boolean radialMenuMatches(KeyEvent event) { return RADIAL_MENU != null && RADIAL_MENU.matches(event); }
    public static boolean togglePowerKeyDown() { return TOGGLE_POWER != null && TOGGLE_POWER.consumeClick(); }
    public static boolean recoverBorrowedKeyDown() { return RECOVER_BORROWED != null && RECOVER_BORROWED.consumeClick(); }
    public static boolean openSettingsKeyDown() { return OPEN_SETTINGS != null && OPEN_SETTINGS.consumeClick(); }
    public static boolean openDebugKeyDown() { return OPEN_DEBUG != null && OPEN_DEBUG.consumeClick(); }
    public static void openSettings() { Minecraft.getInstance().gui.setScreen(new NeoForgeBeltSettingsScreen(null)); }
    public static boolean powerEnabled() { return NeoForgeClientConfig.beltEnabled(); }
    public static void setPowerEnabled(boolean enabled) { powerEnabled = enabled; NeoForgeClientConfig.setBeltEnabled(enabled); NeoForgeClientNetwork.setPowerEnabled(enabled); }
    public static void togglePower() { setPowerEnabled(!powerEnabled()); }


    private static boolean canDepositCursorItem() {
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return false;
        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(client.player);
        if (beltStack.isEmpty()) return false;
        return new NeoForgeBeltInventory(beltStack).canAccept(client.player.containerMenu.getCarried());
    }

    private static int beltButtonX(int screenWidth) { return (screenWidth - 176) / 2 + 77; }
    private static int beltButtonY(int screenHeight) { return (screenHeight - 166) / 2 + 42; }

    private static void onInventoryScreenInit(ScreenEvent.Init.Post event) {
        if (!(event.getScreen() instanceof InventoryScreen screen)) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || NeoForgeBeltMenu.findBeltStack(client.player).isEmpty()) return;
        int x = beltButtonX(screen.width);
        int y = beltButtonY(screen.height);
        event.addListener(Button.builder(Component.empty(), button -> {
                    if (canDepositCursorItem()) NeoForgeClientNetwork.depositCursorItem();
                    else NeoForgeClientNetwork.openBelt();
                })
                .bounds(x, y, 18, 18)
                .tooltip(Tooltip.create(Component.literal("Belt")))
                .build());
    }

    private static void onInventoryScreenRender(ScreenEvent.Render.Foreground event) {
        if (!(event.getScreen() instanceof InventoryScreen screen)) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || NeoForgeBeltMenu.findBeltStack(client.player).isEmpty()) return;
        Identifier sprite = Identifier.fromNamespaceAndPath("universalutilitybelt", "textures/item/utility_belt_sprite.png");
        event.getGuiGraphics().blit(GuiPipeline.TEXTURED, sprite, beltButtonX(screen.width) + 1,
                beltButtonY(screen.height) + 1, 0, 0, 16, 16, 16, 16, 16, 16);
        if (canDepositCursorItem()) {
            event.getGuiGraphics().text(client.font, Component.literal("+"),
                    beltButtonX(screen.width) + 12, beltButtonY(screen.height) + 1, 0xFFFF55, true);
        }

        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(client.player);
        if (beltStack.isEmpty()) return;
        NeoForgeBeltInventory belt = new NeoForgeBeltInventory(beltStack);
        int railX = (screen.width - 176) / 2 + 177;
        int railY = (screen.height - 166) / 2 + 3;
        for (int i = 0; i < belt.getContainerSize(); i++) {
            int x = railX, y = railY + i * 18;
            event.getGuiGraphics().fill(x, y, x + 18, y + 18, 0xFF241710);
            event.getGuiGraphics().fill(x + 1, y + 1, x + 17, y + 17, 0xFF765037);
            event.getGuiGraphics().fill(x + 2, y + 2, x + 16, y + 16, 0xFF3C2A20);
            ItemStack stack = belt.getItem(i);
            if (!stack.isEmpty()) {
                event.getGuiGraphics().item(stack, x + 1, y + 1);
                event.getGuiGraphics().itemDecorations(client.font, stack, x + 1, y + 1);
            }
        }
    }

    private static void onMouseButtonPre(InputEvent.MouseButton.Pre event) {
        if (event.getAction() != InputConstants.PRESS) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;

        if (event.getButton() != 2 || client.gui.screen() != null) return;
        event.setCanceled(true);
        NeoForgeClientNetwork.recoverCachedBeforePickBlock();
    }

    private static void onInventoryScreenMouseClick(ScreenEvent.MouseButtonPressed.Pre event) {
        if (!(event.getScreen() instanceof InventoryScreen screen) || event.getButton() == 2) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null) return;
        int mouseX = (int) event.getMouseX();
        int mouseY = (int) event.getMouseY();
        int railX = (screen.width - 176) / 2 + 177;
        int railY = (screen.height - 166) / 2 + 3;
        int beltSlot = (mouseX >= railX && mouseX < railX + 18)
                ? (mouseY - railY) / 18 : -1;
        ItemStack beltStack = NeoForgeBeltMenu.findBeltStack(client.player);
        if (beltSlot >= 0 && beltSlot < NeoForgeContent.NeoForgeUtilityBeltItem.getSlotCount(beltStack)
                && mouseY >= railY) {
            event.setCanceled(true);
            boolean shift = InputConstants.isKeyDown(client.getWindow().getWindow(), InputConstants.KEY_LSHIFT)
                    || InputConstants.isKeyDown(client.getWindow().getWindow(), InputConstants.KEY_RSHIFT);
            NeoForgeClientNetwork.clickInventoryBeltSlot(beltSlot, event.getButton(), shift);
            return;
        }
        if (client.player.isCreative()
                && client.player.containerMenu.getCarried().getItem() instanceof NeoForgeContent.NeoForgeUtilityBeltItem) {
            event.setCanceled(true);
        }
    }

    private static void onAttackInput(InputEvent.InteractionKeyMappingTriggered event) {
        if (!event.isAttack() || !NeoForgeClientConfig.protectGrowingCrops()) return;
        Minecraft client = Minecraft.getInstance();
        if (client.player == null || client.level == null || client.player.isSpectator()) return;
        if (!(client.hitResult instanceof BlockHitResult hit) || hit.getType() != HitResult.Type.BLOCK) return;
        if (isImmatureCrop(client.level.getBlockState(hit.getBlockPos()))) event.setCanceled(true);
    }

    private static boolean isImmatureCrop(BlockState state) {
        if (!state.is(BlockTags.CROPS)) return false;
        for (var property : state.getProperties()) {
            if (property instanceof IntegerProperty age && "age".equals(age.getName())) {
                int currentAge = state.getValue(age);
                int maxAge = age.getPossibleValues().stream().mapToInt(Integer::intValue).max().orElse(currentAge);
                return currentAge < maxAge;
            }
        }
        return false;
    }

    private static void registerKeys(RegisterKeyMappingsEvent event) {
        KeyMapping.Category category = KeyMapping.Category.register(
                Identifier.fromNamespaceAndPath("universalutilitybelt", "controls"));
        OPEN_BELT = new KeyMapping("key.universalutilitybelt.open_belt", InputConstants.KEY_B, category);
        DEPOSIT_HELD = new KeyMapping("key.universalutilitybelt.deposit_held", InputConstants.KEY_G, category);
        RADIAL_MENU = new KeyMapping("key.universalutilitybelt.radial_menu", InputConstants.KEY_R, category);
        TOGGLE_POWER = new KeyMapping("key.universalutilitybelt.toggle_enabled", InputConstants.KEY_H, category);
        RECOVER_BORROWED = new KeyMapping("key.universalutilitybelt.recover_cached", InputConstants.KEY_V, category);
        OPEN_SETTINGS = new KeyMapping("key.universalutilitybelt.open_settings", InputConstants.KEY_K, category);
        OPEN_DEBUG = new KeyMapping("key.universalutilitybelt.debug_window", InputConstants.KEY_F8, category);
        event.register(OPEN_BELT);
        event.register(DEPOSIT_HELD);
        event.register(RADIAL_MENU);
        event.register(TOGGLE_POWER);
        event.register(RECOVER_BORROWED);
        event.register(OPEN_SETTINGS);
        event.register(OPEN_DEBUG);
    }
}

package com.universalutilitybelt.client;

import java.util.Locale;
import java.util.function.BooleanSupplier;
import java.util.function.IntConsumer;
import java.util.function.IntFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.StringWidget;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

public final class CombatSettingsScreen extends Screen {
    private final Screen parent;

    public CombatSettingsScreen(Screen parent) {
        super(Component.literal("\u2620 Combat Settings"));
        this.parent = parent;
    }

    @Override
    protected void init() {
        CombatSettings.load();
        int x = width / 2 - 100;
        Component heading = title.copy().withStyle(style -> style.withColor(0xFFAA00));
        addRenderableWidget(new StringWidget(width / 2 - font.width(heading) / 2, 16,
                font.width(heading), 10, heading, font));
        toggle(x, 40, "Combat Protection", () -> CombatSettings.protection,
                () -> CombatSettings.protection = !CombatSettings.protection);
        toggle(x, 64, "Nearby Mob Check", () -> CombatSettings.threatCheck,
                () -> CombatSettings.threatCheck = !CombatSettings.threatCheck);
        toggle(x, 88, "Sneak Override", () -> CombatSettings.sneakOverride,
                () -> CombatSettings.sneakOverride = !CombatSettings.sneakOverride);
        slider(x, 112, 1, 20, CombatSettings.holdTicks, v -> CombatSettings.holdTicks = v,
                v -> seconds(v), "Hold Delay");
        slider(x, 136, 0, 200, CombatSettings.lockTicks, v -> CombatSettings.lockTicks = v,
                v -> seconds(v), "Combat Lock");
        slider(x, 160, 1, 16, CombatSettings.threatRadius, v -> CombatSettings.threatRadius = v,
                v -> v + " blocks", "Mob Radius");
        addRenderableWidget(Button.builder(Component.translatable("gui.done"), b -> onClose())
                .bounds(x, 190, 200, 20).build());
    }

    private static String seconds(int ticks) {
        return String.format(Locale.ROOT, "%.2fs", ticks / 20.0);
    }

    private static Component value(String name, String text) {
        return Component.literal(name + ": ")
                .append(Component.literal(text).withStyle(style -> style.withColor(0xFFFF55)));
    }

    private static Component state(String name, boolean on) {
        return Component.literal(name + ": ").append(Component.literal(on ? "ON" : "OFF")
                .withStyle(style -> style.withColor(on ? 0x55FF55 : 0xFF5555)));
    }

    private void toggle(int x, int y, String name, BooleanSupplier value, Runnable flip) {
        addRenderableWidget(Button.builder(state(name, value.getAsBoolean()), b -> {
            flip.run();
            b.setMessage(state(name, value.getAsBoolean()));
        }).bounds(x, y, 200, 20).tooltip(tip(name)).build());
    }

    private void slider(int x, int y, int min, int max, int start, IntConsumer set, IntFunction<String> label, String name) {
        var slider = addRenderableWidget(new AbstractSliderButton(x, y, 200, 20,
                value(name, label.apply(start)), (start - min) / (double) (max - min)) {
            private int current() { return min + (int) Math.round(value * (max - min)); }
            @Override protected void updateMessage() { setMessage(value(name, label.apply(current()))); }
            @Override protected void applyValue() {
                set.accept(current());
            }
        });
        slider.setTooltip(tip(name));
    }

    private static Tooltip tip(String name) {
        return Tooltip.create(Component.literal(switch (name) {
            case "Combat Protection" -> "Stops automatic tool switching from interrupting a fight.";
            case "Nearby Mob Check" -> "With a weapon out, no tool switching while a hostile mob is in sight and in range.";
            case "Sneak Override" -> "Sneak while mining to get the tool anyway.";
            case "Hold Delay" -> "How long to mine a block with a weapon out before switching.";
            case "Combat Lock" -> "How long after a hit the belt waits. Holding on a block ends it early.";
            default -> "How close a hostile mob must be for Nearby Mob Check.";
        }));
    }

    @Override
    public void removed() {
        CombatSettings.save();
        super.removed();
    }

    @Override
    public void onClose() {
        Minecraft.getInstance().gui.setScreen(parent);
    }
}


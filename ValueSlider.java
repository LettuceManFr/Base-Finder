package com.lettuce.basefinder;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import java.util.function.IntConsumer;

final class ValueSlider extends AbstractSliderButton {
    private final String name;
    private final int min, max;
    private final IntConsumer set;

    ValueSlider(int x, int y, String name, int min, int max, int current, IntConsumer set) {
        super(x, y, 96, 20, Component.empty(), (double) (Math.clamp(current, min, max) - min) / (max - min));
        this.name = name;
        this.min = min;
        this.max = max;
        this.set = set;
        updateMessage();
    }

    private int number() {
        return min + (int) Math.round(value * (max - min));
    }

    @Override
    protected void updateMessage() {
        setMessage(Component.literal(name + ": " + number()));
    }

    @Override
    protected void applyValue() {
        set.accept(number());
    }
}

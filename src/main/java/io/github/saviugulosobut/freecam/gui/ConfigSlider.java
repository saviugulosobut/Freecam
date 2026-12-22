package io.github.saviugulosobut.freecam.gui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;

import java.util.function.DoubleConsumer;

final class ConfigSlider extends AbstractSliderButton {
    private final String label;
    private final double min;
    private final double max;
    private final double step;
    private final DoubleConsumer setter;

    ConfigSlider(int x, int y, int width, String label, double min, double max, double step,
                 double current, DoubleConsumer setter) {
        super(x, y, width, 20, Component.empty(), Math.max(0, Math.min(1, (current - min) / (max - min))));
        this.label = label;
        this.min = min;
        this.max = max;
        this.step = step;
        this.setter = setter;
        updateMessage();
    }

    private double actual() {
        double raw = min + value * (max - min);
        return Math.max(min, Math.min(max, Math.round(raw / step) * step));
    }

    @Override
    protected void updateMessage() {
        String format = step >= 1 ? "%s: %.0f" : step >= 0.1 ? "%s: %.1f" : "%s: %.2f";
        setMessage(Component.literal(String.format(format, label, actual())));
    }

    @Override
    protected void applyValue() {
        setter.accept(actual());
    }
}

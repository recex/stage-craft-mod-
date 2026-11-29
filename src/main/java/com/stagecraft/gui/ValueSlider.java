package com.stagecraft.gui;

import net.minecraft.client.gui.components.AbstractSliderButton;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;

import java.util.function.Consumer;
import java.util.function.Function;

/** Slider genérico: mapeia [0,1] para [min,max] e avisa a cada mudança. */
public class ValueSlider extends AbstractSliderButton {
    private final String label;
    private final float min, max;
    private final Function<Float, String> fmt;
    private final Consumer<Float> onChange;
    private final Runnable onRelease;

    public ValueSlider(int x, int y, int w, int h, String label, float min, float max, float value,
                       Function<Float, String> fmt, Consumer<Float> onChange, Runnable onRelease) {
        super(x, y, w, h, Component.empty(), Mth.clamp((value - min) / (max - min), 0F, 1F));
        this.label = label;
        this.min = min;
        this.max = max;
        this.fmt = fmt;
        this.onChange = onChange;
        this.onRelease = onRelease;
        updateMessage();
    }

    private float real() {
        return min + (float) value * (max - min);
    }

    @Override
    protected void updateMessage() {
        if (fmt == null) return; // chamado pelo construtor da superclasse em algumas versões
        setMessage(Component.literal(label + ": " + fmt.apply(real())));
    }

    @Override
    protected void applyValue() {
        onChange.accept(real());
    }

    @Override
    public void onRelease(double mouseX, double mouseY) {
        super.onRelease(mouseX, mouseY);
        if (onRelease != null) onRelease.run();
    }
}

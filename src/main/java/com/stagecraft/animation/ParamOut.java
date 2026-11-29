package com.stagecraft.animation;

import com.stagecraft.controller.Param;

/** Destino de uma amostra de animação. "amount" (0..1) é o quanto o valor substitui o valor base (fades). */
@FunctionalInterface
public interface ParamOut {
    void set(Param param, float value, float amount);
}

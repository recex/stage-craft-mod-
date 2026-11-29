package com.stagecraft.timeline;

import com.stagecraft.animation.EffectConfig;
import net.minecraft.core.BlockPos;

import java.util.LinkedHashSet;

/** Uma camada a rodar: uma animação (pelo nome) ou um efeito, nos fixtures indicados (ordem = índice). */
public final class LayerSpec {
    public static final int ANIM = 0, EFFECT = 1;

    public int kind = ANIM;
    public String anim = "";
    public EffectConfig effect;
    public float speed = 1F;
    /** true: o tempo da camada corre em BATIDAS (segue o BPM); duração/velocidade passam a ser em batidas/ciclos por batida. */
    public boolean sync = false;
    public final LinkedHashSet<BlockPos> positions = new LinkedHashSet<>();

    public String label() {
        return kind == ANIM ? "Anim " + anim : "Efx " + (effect == null ? "?" : effect.type.label());
    }
}

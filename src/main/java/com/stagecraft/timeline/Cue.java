package com.stagecraft.timeline;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Um cue: estado gravado de fixtures (a que se faz fade em "fade" s) e camadas (animações/efeitos)
 * que passam a rodar. follow >= 0 dispara o próximo cue sozinho depois desse tempo.
 */
public final class Cue {
    public String name;
    public float fade = 0F;
    public float follow = -1F;
    /** true: "follow" é contado em batidas (4 batidas = 1 compasso) em vez de segundos. */
    public boolean followSync = false;
    public boolean keep = false; // mantém as camadas do cue anterior rodando
    public final List<LayerSpec> layers = new ArrayList<>();
    public final Map<BlockPos, CompoundTag> states = new LinkedHashMap<>();

    public Cue(String name) { this.name = name; }
}

package com.stagecraft.rendering;

import net.minecraft.client.renderer.ShaderInstance;

/** Guarda os shaders GLSL carregados pelo jogo. */
public final class ModShaders {
    private static ShaderInstance beam;
    private static ShaderInstance pool;

    public static ShaderInstance getBeam() { return beam; }
    public static ShaderInstance getPool() { return pool; }
    static void setBeam(ShaderInstance s) { beam = s; }
    static void setPool(ShaderInstance s) { pool = s; }

    private ModShaders() {}
}

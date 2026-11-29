package com.stagecraft.lighting;

/**
 * Estágio de saída global (Grand Master + Blackout). Só escala a saída visual/DMX;
 * não altera os valores gravados nos fixtures. O cliente recebe os valores do servidor.
 */
public final class MasterOutput {
    public static volatile float grandMaster = 1F;
    public static volatile boolean blackout = false;

    private MasterOutput() {}

    public static float factor() {
        return blackout ? 0F : grandMaster;
    }
}

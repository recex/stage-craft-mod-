package com.stagecraft.rendering;

import java.util.Arrays;

/**
 * Limite global de feixes por frame. Cada fixture com feixe registra sua distância; no início do frame seguinte o corte vira
 * a distância do N-ésimo mais próximo do frame anterior, então os mais próximos têm prioridade (com 1 frame de atraso, imperceptível).
 */
final class BeamBudget {
    private static double[] cur = new double[256];
    private static int curN = 0;
    private static double cutoffSq = Double.MAX_VALUE;

    private BeamBudget() {}

    static void beginFrame(int maxBeams) {
        if (curN > maxBeams) {
            double[] copy = Arrays.copyOf(cur, curN);
            Arrays.sort(copy);
            cutoffSq = copy[maxBeams - 1];
        } else {
            cutoffSq = Double.MAX_VALUE;
        }
        curN = 0;
    }

    /** Registra o fixture neste frame e diz se ainda cabe no orçamento. */
    static boolean allow(double distSq) {
        if (curN == cur.length) cur = Arrays.copyOf(cur, curN * 2);
        cur[curN++] = distSq;
        return distSq <= cutoffSq;
    }
}

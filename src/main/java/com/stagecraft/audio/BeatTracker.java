package com.stagecraft.audio;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Estima o BPM a partir de batidas marcadas (tap tempo, comandos de redstone ou note blocks de bumbo).
 * Usa a mediana dos últimos intervalos (robusta a uma batida fora do tempo) e "dobra" o resultado
 * para a faixa 40-240 BPM. Uma pausa maior que 2 s recomeça a contagem.
 */
public final class BeatTracker {
    private static final int KEEP = 9;           // últimas 9 batidas = 8 intervalos
    private static final double GAP = 2.0D;      // s sem batida => recomeça

    private final List<Double> times = new ArrayList<>();

    public void reset() {
        times.clear();
    }

    /** Registra uma batida no instante "seconds". Retorna o BPM estimado, ou null se ainda não há intervalo. */
    public Double add(double seconds) {
        if (!times.isEmpty() && seconds - times.get(times.size() - 1) > GAP) times.clear();
        if (!times.isEmpty() && seconds <= times.get(times.size() - 1)) return null; // tempo não avançou
        times.add(seconds);
        while (times.size() > KEEP) times.remove(0);
        if (times.size() < 2) return null;
        List<Double> iv = new ArrayList<>();
        for (int i = 1; i < times.size(); i++) iv.add(times.get(i) - times.get(i - 1));
        Collections.sort(iv);
        double median = iv.size() % 2 == 1 ? iv.get(iv.size() / 2) : (iv.get(iv.size() / 2 - 1) + iv.get(iv.size() / 2)) / 2D;
        return fold(60D / median);
    }

    /** Leva o BPM para a faixa 40..240 dobrando/dividindo por 2. */
    public static double fold(double bpm) {
        while (bpm > 240D) bpm /= 2D;
        while (bpm < 40D) bpm *= 2D;
        return bpm;
    }
}

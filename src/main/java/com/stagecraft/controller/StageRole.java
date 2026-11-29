package com.stagecraft.controller;

/**
 * Papéis de quem usa a mesa em multiplayer (cada um inclui os anteriores):
 * OPERATOR  = opera o show (programmer, executores, Grand Master, prévias, presets, BPM);
 * DESIGNER  = também edita o show (animações, cues, grupos, patch, cores, presets, shows salvos, gerador);
 * ADMIN     = também edita o palco (editor 3D, projetos).
 * Operadores do servidor (nível 2+) são sempre ADMIN.
 */
public enum StageRole {
    NONE("Sem acesso"), OPERATOR("Operador"), DESIGNER("Designer"), ADMIN("Administrador");

    private final String label;

    StageRole(String label) { this.label = label; }

    public String label() { return label; }

    public boolean atLeast(StageRole other) { return ordinal() >= other.ordinal(); }

    public static StageRole byOrdinal(int i) {
        StageRole[] v = values();
        return i >= 0 && i < v.length ? v[i] : NONE;
    }

    public static StageRole parse(String s) {
        return switch (s.toLowerCase(java.util.Locale.ROOT)) {
            case "operator", "operador" -> OPERATOR;
            case "designer" -> DESIGNER;
            case "admin", "administrador" -> ADMIN;
            default -> NONE;
        };
    }
}

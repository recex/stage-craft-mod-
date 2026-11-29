package com.stagecraft.gui;

import com.stagecraft.ai.LightStyle;
import com.stagecraft.controller.StageRole;
import com.stagecraft.networking.ControlPacket;
import com.stagecraft.networking.StageNetwork;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.Random;

/** Gerador automático de espetáculos por estilo. Cria dados editáveis; não inicia nada sozinho. */
final class AiTab extends ConsoleTab {
    private LightStyle style = LightStyle.EDM;
    private int seed = new Random().nextInt(1 << 24);
    private int exec = -1; // -1 = primeiro executor livre

    AiTab(ConsoleScreen s) { super(s); }

    @Override
    void build() {
        int half = (s.cw - 4) / 2;
        s.btn("<  estilo", s.cx, s.cy + 14, half, () -> { style = style.prev(); s.rebuild(); });
        s.btn("estilo  >", s.cx + half + 4, s.cy + 14, half, () -> { style = style.next(); s.rebuild(); });
        int w3 = (s.cw - 8) / 3, y = s.cy + 36;
        s.btn("Nova semente", s.cx, y, w3, () -> { seed = new Random().nextInt(1 << 24); s.rebuild(); });
        s.btn(exec < 0 ? "Exec: auto" : "Exec: " + (exec + 1), s.cx + w3 + 4, y, w3, () -> { exec = exec >= 7 ? -1 : exec + 1; s.rebuild(); });
        s.btn("Gerar show", s.cx + 2 * (w3 + 4), y, w3, () -> {
            if (ClientStageState.role < StageRole.DESIGNER.ordinal()) { s.setStatus("É preciso ser Designer ou Admin para gerar."); return; }
            if (ConsoleScreen.data().fixtures.isEmpty()) { s.setStatus("Coloque fixtures no palco primeiro."); return; }
            StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.GENERATE, exec, style.ordinal(), "", seed, 0F, 0F,
                    new ArrayList<>(ConsoleScreen.selection())));
            s.setStatus("Pedido enviado; a resposta aparece no chat.");
        });
    }

    @Override
    void render(GuiGraphics g, int mx, int my) {
        int n = ConsoleScreen.selection().isEmpty() ? ConsoleScreen.data().fixtures.size() : ConsoleScreen.selection().size();
        int y = s.cy + 4;
        g.drawString(s.font(), "GERADOR DE SHOW — " + style.label() + "  (" + Math.round(style.bpm) + " BPM)", s.cx, y, ConsoleScreen.ACCENT, false);
        y = s.cy + 62;
        String[] lines = {
                "Fixtures usados: " + n + (ConsoleScreen.selection().isEmpty() ? " (todos; selecione para limitar)" : " (a seleção)"),
                "Semente: " + seed + "  (mesma semente = mesmo show)",
                "Gera: cue list com seções (intro, build, drop...), cores,",
                "movimentos, estados, efeitos sincronizados ao BPM e animações.",
                "Tudo vira dados normais: edite nas abas Time, Efx e Cues.",
                "Nada inicia sozinho: você aperta GO e o controle manual",
                "continua livre o tempo todo (Stop, Release, Blackout...).",
                "É um gerador por regras, não um modelo de IA."};
        for (String l : lines) {
            g.drawString(s.font(), s.font().plainSubstrByWidth(l, s.cw), s.cx, y, ConsoleScreen.DIM, false);
            y += 11;
        }
    }
}

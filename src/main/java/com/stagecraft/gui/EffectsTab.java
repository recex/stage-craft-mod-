package com.stagecraft.gui;

import com.stagecraft.animation.Animation;
import com.stagecraft.animation.EffectConfig;
import com.stagecraft.animation.EffectType;
import com.stagecraft.networking.ControlPacket;
import com.stagecraft.networking.StageNetwork;
import com.stagecraft.timeline.LayerSpec;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Efeitos predefinidos (rodar na seleção, anexar a um cue, virar animação) e o relógio de ritmo:
 * BPM manual, tap tempo e fonte de batida (note blocks de bumbo). "Sync" faz as camadas seguirem o BPM.
 */
final class EffectsTab extends ConsoleTab {
    private EffectConfig cfg = new EffectConfig(EffectType.CIRCLE);
    private float lastBpmSent = -1F, curBpm = 120F;

    EffectsTab(ConsoleScreen s) { super(s); }

    private void setType(EffectType t) {
        cfg = new EffectConfig(t);
        s.rebuild();
    }

    private void sendBpm(float v) {
        StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.BPM, 0, 0, "", v, 0F, 0F, List.of()));
        lastBpmSent = v;
    }

    @Override
    void build() {
        int half = (s.cw - 4) / 2;
        s.btn("<  tipo", s.cx, s.cy + 14, half, () -> setType(cfg.type.prev()));
        s.btn("tipo  >", s.cx + half + 4, s.cy + 14, half, () -> setType(cfg.type.next()));
        s.slider(s.cx, s.cy + 36, s.cw, s.syncMode() ? "Velocidade (ciclos/batida)" : "Velocidade (ciclos/s)", 0.05F, 4F, cfg.speed, EffectsTab::f2, v -> cfg.speed = v, null);
        s.slider(s.cx, s.cy + 58, s.cw, "Tamanho", 0F, 1F, cfg.size, EffectsTab::f2, v -> cfg.size = v, null);
        s.slider(s.cx, s.cy + 80, s.cw, "Spread (defasagem entre fixtures)", 0F, 1F, cfg.spread, EffectsTab::f2, v -> cfg.spread = v, null);

        s.btn("Rodar na seleção", s.cx, s.cy + 106, half, () -> {
            if (ConsoleScreen.selection().isEmpty()) { s.setStatus("Selecione fixtures."); return; }
            StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.PLAY_EFFECT, 0,
                    cfg.type.ordinal() | (s.syncMode() ? 0x100 : 0), "", cfg.speed, cfg.size, cfg.spread,
                    new ArrayList<>(ConsoleScreen.selection())));
        });
        s.btn("Parar prévia", s.cx + half + 4, s.cy + 106, half, () ->
                StageNetwork.CHANNEL.sendToServer(ControlPacket.simple(ControlPacket.STOP_PREVIEW, 0)));
        s.btn("Anexar ao cue", s.cx, s.cy + 128, half, () -> {
            LayerSpec ls = new LayerSpec();
            ls.kind = LayerSpec.EFFECT;
            ls.effect = cfg.copy();
            ls.sync = s.syncMode();
            ls.positions.addAll(ConsoleScreen.selection());
            s.cues().attach(ls);
        });
        s.btn("Virar animação", s.cx + half + 4, s.cy + 128, half, () -> {
            String base = cfg.type.label();
            String name = base;
            int i = 2;
            while (ConsoleScreen.data().show.findAnimation(name) != null) name = base + " " + i++;
            Animation a = cfg.bake(name);
            ConsoleScreen.data().show.animations.add(a);
            s.sendShow();
            s.setStatus("Criada a animação \"" + name + "\" (veja a aba Time).");
        });

        // ritmo: BPM, tap, fonte de batida e modo sync
        int y = s.cy + 174, free = s.cw - 12;
        int sw = (int) (free * 0.36F), tw = (int) (free * 0.14F), fw = (int) (free * 0.26F), yw = free - sw - tw - fw;
        curBpm = ClientStageState.bpm;
        s.slider(s.cx, y, sw, "BPM", 40F, 240F, curBpm, v -> String.format(Locale.ROOT, "%.0f", v), v -> {
            curBpm = v;
            if (Math.abs(v - lastBpmSent) >= 2F) sendBpm(v);
        }, () -> sendBpm(curBpm));
        s.btn("TAP", s.cx + sw + 4, y, tw, () -> StageNetwork.CHANNEL.sendToServer(ControlPacket.simple(ControlPacket.TAP, 0)));
        s.btn(ClientStageState.beatSource == 1 ? "Fonte:Notes" : "Fonte:Manual", s.cx + sw + tw + 8, y, fw, () -> {
            int next = ClientStageState.beatSource == 1 ? 0 : 1;
            ClientStageState.beatSource = next;
            StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.BEAT_SOURCE, 0, next, "", 0F, 0F, 0F, List.of()));
            s.rebuild();
        });
        s.btn("Sync:" + (s.syncMode() ? "SIM" : "NÃO"), s.cx + sw + tw + fw + 12, y, yw, () -> { s.toggleSync(); s.rebuild(); });
    }

    private static String f2(Float v) { return String.format(Locale.ROOT, "%.2f", v); }

    @Override
    void render(GuiGraphics g, int mx, int my) {
        g.drawString(s.font(), "EFEITO: " + cfg.type.label() + "  (" + (cfg.type.ordinal() + 1) + "/" + EffectType.values().length + ")",
                s.cx, s.cy + 4, ConsoleScreen.ACCENT, false);
        g.drawString(s.font(), "Movimento: em torno do pan/tilt atual. Cor/dimmer: valores absolutos.",
                s.cx, s.cy + 152, ConsoleScreen.DIM, false);
        g.drawString(s.font(), s.syncMode() ? "Sync ligado: efeitos/animações novos seguem o BPM (duração em batidas)."
                : "Sync desligado: tempos em segundos. Ligue para seguir o BPM.", s.cx, s.cy + 163, ConsoleScreen.DIM, false);

        // indicador de batida (fase estimada a partir da última batida marcada no servidor)
        var lvl = Minecraft.getInstance().level;
        if (lvl != null) {
            double beats = (lvl.getGameTime() - ClientStageState.beatAnchor) / 20D * ClientStageState.bpm / 60D;
            boolean on = beats - Math.floor(beats) < 0.18D;
            g.fill(s.cx + s.cw - 8, s.cy + 4, s.cx + s.cw, s.cy + 12, on ? ConsoleScreen.ACCENT : 0xFF1F232C);
        }
    }
}

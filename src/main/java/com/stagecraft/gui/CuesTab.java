package com.stagecraft.gui;

import com.stagecraft.equipment.FixtureBlockEntity;
import com.stagecraft.lighting.MasterOutput;
import com.stagecraft.networking.ControlPacket;
import com.stagecraft.networking.StageNetwork;
import com.stagecraft.timeline.Cue;
import com.stagecraft.timeline.CueList;
import com.stagecraft.timeline.LayerSpec;
import com.stagecraft.timeline.ShowData;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;

import java.util.List;
import java.util.Locale;

/**
 * Cue lists e playbacks: 8 executores (GO, Voltar, Pausa, Stop, Release, Flash, nível), Grand Master,
 * Blackout e edição de cues (gravar do estado atual da seleção, fade, follow, camadas anexadas).
 */
final class CuesTab extends ConsoleTab {
    private static final int LIST_Y = 164, ROWS = 3;

    private int execIdx = 0, selList = -1, selCue = -1, scroll = 0;
    private float curLevel = 1F, curGm = 1F, sentLevel = -1F, sentGm = -1F;

    CuesTab(ConsoleScreen s) { super(s); }

    private ShowData show() { return ConsoleScreen.data().show; }

    private CueList list() {
        List<CueList> l = show().cueLists;
        if (l.isEmpty()) { selList = -1; return null; }
        selList = Mth.clamp(selList, 0, l.size() - 1);
        return l.get(selList);
    }

    private Cue cue() {
        CueList l = list();
        if (l == null || l.cues.isEmpty() || selCue < 0) return null;
        selCue = Math.min(selCue, l.cues.size() - 1);
        return l.cues.get(selCue);
    }

    private void selectExec(int i) {
        execIdx = Mth.clamp(i, 0, ShowData.EXECUTORS - 1);
        String assigned = show().executors[execIdx];
        for (int k = 0; k < show().cueLists.size(); k++) if (show().cueLists.get(k).name.equals(assigned)) selList = k;
        curLevel = ClientStageState.execLevel[execIdx];
        selCue = -1;
        scroll = 0;
        s.rebuild();
    }

    private void selectList(int i) {
        selList = Mth.clamp(i, 0, Math.max(0, show().cueLists.size() - 1));
        selCue = -1;
        scroll = 0;
        s.rebuild();
    }

    private String uniqueList(String base) {
        String cand = base;
        int i = 2;
        boolean clash;
        do {
            clash = false;
            for (CueList l : show().cueLists) if (l.name.equals(cand)) { clash = true; cand = base + " " + i++; break; }
        } while (clash);
        return cand;
    }

    private static CompoundTag stateOf(BlockPos p) {
        Level lvl = Minecraft.getInstance().level;
        if (lvl != null && lvl.getBlockEntity(p) instanceof FixtureBlockEntity fe) {
            CompoundTag t = new CompoundTag();
            fe.getState().save(t);
            return t;
        }
        return null;
    }

    private void captureInto(Cue c) {
        c.states.clear();
        for (BlockPos p : ConsoleScreen.selection()) {
            CompoundTag t = stateOf(p);
            if (t != null) c.states.put(p, t);
        }
    }

    /** Chamado pelas abas Time/Efx: anexa uma camada ao cue selecionado. */
    boolean attach(LayerSpec ls) {
        Cue c = cue();
        if (c == null) { s.setStatus("Selecione um cue na aba Cues."); return false; }
        if (ls.positions.isEmpty()) { s.setStatus("Selecione fixtures para anexar."); return false; }
        if (c.layers.size() >= 8) { s.setStatus("Máximo de 8 camadas por cue."); return false; }
        c.layers.add(ls);
        s.sendShow();
        s.setStatus("Anexado ao cue \"" + c.name + "\".");
        return true;
    }

    private void send(int op) {
        StageNetwork.CHANNEL.sendToServer(ControlPacket.simple(op, execIdx));
    }

    private void sendLevel(float v) {
        StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.LEVEL, execIdx, 0, "", v, 0F, 0F, List.of()));
        sentLevel = v;
    }

    private void sendGm(float v) {
        StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.GRAND, 0, 0, "", v, 0F, 0F, List.of()));
        sentGm = v;
    }

    // ------------------------------------------------------------------ widgets
    @Override
    void build() {
        int w5 = (s.cw - 16) / 5, y = s.cy + 14;
        s.btn("E<", s.cx, y, w5, () -> selectExec(execIdx - 1));
        s.btn("E>", s.cx + (w5 + 4), y, w5, () -> selectExec(execIdx + 1));
        s.btn("L<", s.cx + 2 * (w5 + 4), y, w5, () -> selectList(selList - 1));
        s.btn("L>", s.cx + 3 * (w5 + 4), y, w5, () -> selectList(selList + 1));
        s.btn("Atrib.", s.cx + 4 * (w5 + 4), y, w5, () -> {
            CueList l = list();
            if (l == null) { s.setStatus("Crie uma lista primeiro."); return; }
            show().executors[execIdx] = show().executors[execIdx].equals(l.name) ? "" : l.name; // atribui / remove
            s.sendShow();
            s.rebuild();
        });

        int w3 = (s.cw - 8) / 3, y2 = s.cy + 34;
        s.btn("Nova lista", s.cx, y2, w3, () -> {
            CueList l = new CueList(uniqueList(s.name().isBlank() ? "Lista " + (show().cueLists.size() + 1) : s.name().trim()));
            if (show().cueLists.size() >= 16) { s.setStatus("Máximo de 16 listas."); return; }
            show().cueLists.add(l);
            s.sendShow();
            selectList(show().cueLists.size() - 1);
        });
        s.btn("Excl. lista", s.cx + w3 + 4, y2, w3, () -> {
            CueList l = list();
            if (l == null) return;
            for (int i = 0; i < ShowData.EXECUTORS; i++) if (show().executors[i].equals(l.name)) show().executors[i] = "";
            show().cueLists.remove(l);
            s.sendShow();
            selectList(selList);
        });
        s.btn("Loop: " + (list() != null && list().loop ? "SIM" : "NÃO"), s.cx + 2 * (w3 + 4), y2, w3, () -> {
            CueList l = list();
            if (l == null) return;
            l.loop = !l.loop;
            s.sendShow();
            s.rebuild();
        });

        s.box(s.cx, s.cy + 54, s.cw, s.name(), 32, s::setName);

        int w6 = (s.cw - 20) / 6, y4 = s.cy + 74;
        String[] names = {"GO", "Back", "Pausa", "Stop", "Rel.", ClientStageState.execFlash[execIdx] ? "Flash*" : "Flash"};
        int[] ops = {ControlPacket.GO, ControlPacket.BACK, ControlPacket.PAUSE, ControlPacket.STOP, ControlPacket.RELEASE, ControlPacket.FLASH};
        for (int i = 0; i < 6; i++) {
            int op = ops[i];
            s.btn(names[i], s.cx + i * (w6 + 4), y4, w6, () -> {
                if (op == ControlPacket.FLASH) {
                    boolean on = !ClientStageState.execFlash[execIdx];
                    StageNetwork.CHANNEL.sendToServer(new ControlPacket(op, execIdx, on ? 1 : 0, "", 0F, 0F, 0F, List.of()));
                } else {
                    send(op);
                }
            });
        }

        int sw = (int) ((s.cw - 8) * 0.38F), y5 = s.cy + 94;
        curLevel = ClientStageState.execLevel[execIdx];
        curGm = ClientStageState.data.grandMaster;
        s.slider(s.cx, y5, sw, "Nível", 0F, 1F, curLevel, CuesTab::pct, v -> {
            curLevel = v;
            if (Math.abs(v - sentLevel) >= 0.03F) sendLevel(v);
        }, () -> sendLevel(curLevel));
        s.slider(s.cx + sw + 4, y5, sw, "Master", 0F, 1F, curGm, CuesTab::pct, v -> {
            curGm = v;
            if (Math.abs(v - sentGm) >= 0.03F) sendGm(v);
        }, () -> sendGm(curGm));
        s.btn("BO:" + (ConsoleScreen.data().blackout ? "ON" : "off"), s.cx + 2 * (sw + 4), y5,
                Math.max(30, s.cw - 2 * (sw + 4)), () -> {
                    boolean bo = !ConsoleScreen.data().blackout;
                    ConsoleScreen.data().blackout = bo;
                    MasterOutput.blackout = bo;
                    StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.BLACKOUT, 0, bo ? 1 : 0, "", 0F, 0F, 0F, List.of()));
                    s.rebuild();
                });

        int w4 = (s.cw - 16) / 5, y6 = s.cy + 114;
        Cue sel = cue();
        s.btn("Gravar", s.cx, y6, w4, () -> {
            CueList l = list();
            if (l == null) { s.setStatus("Crie/escolha uma lista."); return; }
            if (ConsoleScreen.selection().isEmpty()) { s.setStatus("Selecione fixtures para gravar."); return; }
            if (l.cues.size() >= 128) { s.setStatus("Máximo de 128 cues."); return; }
            Cue c = new Cue(s.name().isBlank() ? "Cue " + (l.cues.size() + 1) : s.name().trim());
            captureInto(c);
            int at = selCue >= 0 && selCue < l.cues.size() ? selCue + 1 : l.cues.size();
            l.cues.add(at, c);
            selCue = at;
            s.sendShow();
            s.rebuild();
        });
        s.btn("Atual.", s.cx + (w4 + 4), y6, w4, () -> {
            Cue c = cue();
            if (c == null) { s.setStatus("Selecione um cue."); return; }
            captureInto(c);
            s.sendShow();
        });
        s.btn("Excl.cue", s.cx + 2 * (w4 + 4), y6, w4, () -> {
            CueList l = list();
            Cue c = cue();
            if (l == null || c == null) return;
            l.cues.remove(c);
            selCue = Math.min(selCue, l.cues.size() - 1);
            s.sendShow();
            s.rebuild();
        });
        s.btn("Keep: " + (sel != null && sel.keep ? "S" : "N"), s.cx + 3 * (w4 + 4), y6, w4, () -> {
            Cue c = cue();
            if (c == null) return;
            c.keep = !c.keep;
            s.sendShow();
            s.rebuild();
        });

        s.btn("Fol:" + (sel != null && sel.followSync ? "Bat" : "Seg"), s.cx + 4 * (w4 + 4), y6, w4, () -> {
            Cue c = cue();
            if (c == null) return;
            c.followSync = !c.followSync; // follow em batidas (compassos) ou em segundos
            s.sendShow();
            s.rebuild();
        });

        if (sel != null) {
            int hw = (s.cw - 4) / 2, y7 = s.cy + 134;
            Runnable done = s::sendShow;
            s.slider(s.cx, y7, hw, "Fade", 0F, 30F, sel.fade, v -> String.format(Locale.ROOT, "%.1fs", v), v -> sel.fade = v, done);
            s.slider(s.cx + hw + 4, y7, hw, "Follow", -1F, 30F, sel.follow,
                    v -> v < 0F ? "manual" : String.format(Locale.ROOT, sel.followSync ? "%.1f bat" : "%.1fs", v), v -> sel.follow = v < 0F ? -1F : v, done);
        }
    }

    private static String pct(Float v) { return Math.round(v * 100F) + "%"; }

    // ------------------------------------------------------------------ desenho
    @Override
    void render(GuiGraphics g, int mx, int my) {
        String assigned = show().executors[execIdx];
        int st = ClientStageState.execState[execIdx];
        int cur = ClientStageState.execCue[execIdx];
        g.drawString(s.font(), s.font().plainSubstrByWidth("EXEC " + (execIdx + 1) + " • " + (assigned.isEmpty() ? "(sem lista)" : assigned)
                + " • " + (st == 1 ? "RODANDO" : (st == 2 ? "PAUSADO" : "parado")) + (cur >= 0 ? " • cue " + (cur + 1) : ""), s.cw),
                s.cx, s.cy + 4, st == 1 ? ConsoleScreen.ACCENT : ConsoleScreen.TEXT, false);

        CueList l = list();
        g.drawString(s.font(), l == null ? "Nenhuma lista. Digite um nome e use \"Nova lista\"."
                        : "Lista " + (selList + 1) + "/" + show().cueLists.size() + ": " + l.name + " (" + l.cues.size() + " cues)"
                        + (l.name.equals(assigned) ? " [atribuída]" : ""),
                s.cx, s.cy + 154, ConsoleScreen.DIM, false);
        if (l == null) return;

        scroll = Mth.clamp(scroll, 0, Math.max(0, l.cues.size() - ROWS));
        for (int r = 0; r < ROWS; r++) {
            int idx = scroll + r;
            if (idx >= l.cues.size()) break;
            Cue c = l.cues.get(idx);
            int y = s.cy + LIST_Y + r * 11;
            if (idx == selCue) g.fill(s.cx, y, s.cx + s.cw, y + 11, ConsoleScreen.SEL);
            String line = String.format(Locale.ROOT, "%s%02d %s  f%.1f %s  L%d S%d", idx == cur && st != 0 ? ">" : " ", idx + 1,
                    c.name, c.fade, c.follow < 0F ? "man" : String.format(Locale.ROOT, c.followSync ? "w%.1fb" : "w%.1f", c.follow), c.layers.size(), c.states.size());
            g.drawString(s.font(), s.font().plainSubstrByWidth(line, s.cw - 4), s.cx + 2, y + 2,
                    idx == selCue ? ConsoleScreen.TEXT : ConsoleScreen.DIM, false);
        }
    }

    @Override
    boolean mouseClicked(double mx, double my, int btn) {
        CueList l = list();
        if (l == null || mx < s.cx || mx >= s.cx + s.cw || my < s.cy + LIST_Y || my >= s.cy + LIST_Y + ROWS * 11) return false;
        int idx = scroll + (int) ((my - s.cy - LIST_Y) / 11);
        if (idx < l.cues.size()) {
            selCue = idx;
            s.rebuild();
        }
        return true;
    }

    @Override
    boolean mouseScrolled(double mx, double my, double delta) {
        CueList l = list();
        if (l == null || my < s.cy + LIST_Y || my >= s.cy + LIST_Y + ROWS * 11) return false;
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, l.cues.size() - ROWS));
        return true;
    }
}

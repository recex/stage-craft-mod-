package com.stagecraft.gui;

import com.stagecraft.animation.Animation;
import com.stagecraft.animation.Interp;
import com.stagecraft.animation.Keyframe;
import com.stagecraft.animation.Track;
import com.stagecraft.controller.Param;
import com.stagecraft.networking.ControlPacket;
import com.stagecraft.networking.StageNetwork;
import com.stagecraft.timeline.LayerSpec;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.core.BlockPos;
import net.minecraft.util.Mth;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Editor de timeline: animações por keyframes. Cada trilha é um mini-gráfico (x = tempo, y = valor).
 * Clique vazio = novo keyframe · arrastar = mover · botão direito = excluir · "Curva" troca a interpolação.
 */
final class TimelineTab extends ConsoleTab {
    private static final Param[] NEW_PARAMS = {Param.PAN, Param.TILT, Param.DIMMER, Param.RED, Param.GREEN, Param.BLUE,
            Param.ZOOM, Param.FOCUS, Param.FROST, Param.IRIS, Param.STROBE, Param.GOBO, Param.GOBO_SPIN, Param.PRISM,
            Param.SPEED};
    private static final int ROW_H = 14, VISIBLE = 3, LABEL_W = 38;

    private int selAnim = -1, selTrack = -1, newParam = 0, scroll = 0;
    private Keyframe selKey, dragKey;
    private boolean dragging, previewing;
    private long previewStart;

    TimelineTab(ConsoleScreen s) { super(s); }

    private List<Animation> anims() { return ConsoleScreen.data().show.animations; }

    private Animation anim() {
        List<Animation> l = anims();
        if (l.isEmpty()) { selAnim = -1; return null; }
        selAnim = Mth.clamp(selAnim, 0, l.size() - 1);
        return l.get(selAnim);
    }

    private Track track() {
        Animation a = anim();
        return a == null || selTrack < 0 || selTrack >= a.tracks.size() ? null : a.tracks.get(selTrack);
    }

    private String unique(String base) {
        String n = base.isBlank() ? "Anim" : base.trim();
        String cand = n;
        int i = 2;
        while (ConsoleScreen.data().show.findAnimation(cand) != null) cand = n + " " + i++;
        return cand;
    }

    private void select(int i) {
        selAnim = i;
        selTrack = -1;
        selKey = null;
        scroll = 0;
        previewing = false;
        s.rebuild();
    }

    // ------------------------------------------------------------------ widgets
    @Override
    void build() {
        int bw = (s.cw - 16) / 5, y = s.cy + 14;
        s.btn("<", s.cx, y, bw, () -> select(Math.max(0, selAnim - 1)));
        s.btn(">", s.cx + (bw + 4), y, bw, () -> select(Math.min(anims().size() - 1, selAnim + 1)));
        s.btn("Nova", s.cx + 2 * (bw + 4), y, bw, () -> {
            Animation a = new Animation(unique(s.name().isBlank() ? "Anim " + (anims().size() + 1) : s.name()));
            anims().add(a);
            s.sendShow();
            select(anims().size() - 1);
        });
        s.btn("Dupl.", s.cx + 3 * (bw + 4), y, bw, () -> {
            Animation a = anim();
            if (a == null) return;
            Animation c = a.copy();
            c.name = unique(a.name + " copia");
            anims().add(c);
            s.sendShow();
            select(anims().size() - 1);
        });
        s.btn("Excl.", s.cx + 4 * (bw + 4), y, bw, () -> {
            if (anim() == null) return;
            anims().remove(selAnim);
            s.sendShow();
            select(Math.min(selAnim, anims().size() - 1));
        });

        Animation a = anim();
        if (a == null) return;
        int w3 = (s.cw - 8) / 3, y1 = s.cy + 34, y2 = s.cy + 54;
        Runnable done = s::sendShow;
        s.slider(s.cx, y1, w3, "Dur", 0.5F, 60F, a.duration, TimelineTab::f1, v -> { a.duration = v; a.clamp(); }, done);
        s.slider(s.cx + w3 + 4, y1, w3, "Vel", 0.1F, 8F, a.speed, TimelineTab::f1, v -> a.speed = v, done);
        s.slider(s.cx + 2 * (w3 + 4), y1, w3, "Spr", 0F, 1F, a.spread, TimelineTab::f1, v -> a.spread = v, done);
        s.slider(s.cx, y2, w3, "FIn", 0F, 20F, a.fadeIn, TimelineTab::f1, v -> a.fadeIn = v, done);
        s.slider(s.cx + w3 + 4, y2, w3, "FOut", 0F, 20F, a.fadeOut, TimelineTab::f1, v -> a.fadeOut = v, done);
        s.slider(s.cx + 2 * (w3 + 4), y2, w3, "Delay", 0F, 20F, a.delay, TimelineTab::f1, v -> a.delay = v, done);

        s.btn("Loop: " + (a.loop ? "SIM" : "NÃO"), s.cx, s.cy + 74, w3, () -> { a.loop = !a.loop; s.sendShow(); s.rebuild(); });
        s.btn("Copiar", s.cx + w3 + 4, s.cy + 74, w3, () -> { ClientStageState.clipboard = a.copy(); s.setStatus("Animação copiada."); });
        s.btn("Colar", s.cx + 2 * (w3 + 4), s.cy + 74, w3, () -> {
            if (ClientStageState.clipboard == null) { s.setStatus("Nada copiado."); return; }
            Animation c = ClientStageState.clipboard.copy();
            c.name = unique(c.name);
            anims().add(c);
            s.sendShow();
            select(anims().size() - 1);
        });

        s.btn("Prévia", s.cx, s.cy + 94, w3, () -> {
            if (ConsoleScreen.selection().isEmpty()) { s.setStatus("Selecione fixtures para a prévia."); return; }
            StageNetwork.CHANNEL.sendToServer(new ControlPacket(ControlPacket.PLAY_ANIM, 0, s.syncMode() ? 1 : 0, a.name, 1F, 0F, 0F,
                    new ArrayList<>(ConsoleScreen.selection())));
            previewing = true;
            previewStart = System.currentTimeMillis();
        });
        s.btn("Parar", s.cx + w3 + 4, s.cy + 94, w3, () -> {
            StageNetwork.CHANNEL.sendToServer(ControlPacket.simple(ControlPacket.STOP_PREVIEW, 0));
            previewing = false;
        });
        s.btn("Anexar cue", s.cx + 2 * (w3 + 4), s.cy + 94, w3, () -> {
            LayerSpec ls = new LayerSpec();
            ls.kind = LayerSpec.ANIM;
            ls.anim = a.name;
            ls.sync = s.syncMode();
            ls.positions.addAll(ConsoleScreen.selection());
            s.cues().attach(ls);
        });

        int w4 = (s.cw - 12) / 4, y3 = s.cy + 114;
        s.btn("P: " + NEW_PARAMS[newParam].label(), s.cx, y3, w4, () -> { newParam = (newParam + 1) % NEW_PARAMS.length; s.rebuild(); });
        s.btn("+Trk", s.cx + (w4 + 4), y3, w4, () -> {
            Param p = NEW_PARAMS[newParam];
            if (a.track(p) != null) { s.setStatus("Já existe trilha de " + p.label() + "."); return; }
            if (a.tracks.size() >= 16) { s.setStatus("Máximo de 16 trilhas."); return; }
            Track t = new Track(p);
            t.add(0F, p.def(), Interp.SMOOTH);
            t.add(a.duration, p.def(), Interp.SMOOTH);
            a.tracks.add(t);
            selTrack = a.tracks.size() - 1;
            selKey = null;
            scroll = Math.max(0, a.tracks.size() - VISIBLE);
            s.sendShow();
        });
        s.btn("-Trk", s.cx + 2 * (w4 + 4), y3, w4, () -> {
            if (track() == null) return;
            a.tracks.remove(selTrack);
            selTrack = -1;
            selKey = null;
            scroll = 0;
            s.sendShow();
        });
        s.btn("Curva: " + (selKey == null ? "-" : selKey.curve.label()), s.cx + 3 * (w4 + 4), y3, w4, () -> {
            if (selKey == null) { s.setStatus("Selecione um keyframe."); return; }
            selKey.curve = selKey.curve.next();
            s.sendShow();
            s.rebuild();
        });
    }

    private static String f1(Float v) { return String.format(Locale.ROOT, "%.1f", v); }

    // ------------------------------------------------------------------ geometria da timeline
    private int tlx() { return s.cx + LABEL_W + 4; }
    private int tlw() { return Math.max(40, s.cw - LABEL_W - 4); }
    private int rowY(int vis) { return s.cy + 144 + vis * ROW_H; }

    private float timeAt(double mx, Animation a) {
        float t = (float) ((mx - tlx()) / tlw()) * a.duration;
        return Mth.clamp(Math.round(t * 20F) / 20F, 0F, a.duration);
    }

    private float valueAt(double my, int vis, Param p) {
        float n = 1F - (float) ((my - rowY(vis) - 1) / (ROW_H - 3));
        float v = p.min() + Mth.clamp(n, 0F, 1F) * (p.max() - p.min());
        return switch (p) {
            case GOBO, PRISM, RED, GREEN, BLUE -> Math.round(v);
            default -> v;
        };
    }

    private int px(float time, Animation a) { return tlx() + Math.round(time / a.duration * tlw()); }

    private int py(float value, Param p, int vis) {
        float n = (value - p.min()) / (p.max() - p.min());
        return rowY(vis) + (ROW_H - 3) - Math.round(Mth.clamp(n, 0F, 1F) * (ROW_H - 4));
    }

    // ------------------------------------------------------------------ desenho
    @Override
    void render(GuiGraphics g, int mx, int my) {
        Animation a = anim();
        g.drawString(s.font(), a == null ? "TIMELINE — crie uma animação (Nova)" : "ANIMAÇÃO " + (selAnim + 1) + "/" + anims().size() + ": " + a.name,
                s.cx, s.cy + 4, ConsoleScreen.ACCENT, false);
        if (a == null) return;

        // régua
        int ry = s.cy + 134;
        g.fill(tlx(), ry, tlx() + tlw(), ry + 9, 0xFF11141A);
        float step = a.duration <= 8F ? 1F : (a.duration <= 30F ? 5F : 10F);
        for (float t = 0F; t <= a.duration + 0.001F; t += step) {
            int x = px(t, a);
            g.fill(x, ry + 5, x + 1, ry + 9, ConsoleScreen.DIM);
            g.drawString(s.font(), String.format(Locale.ROOT, "%.0f", t), x + 2, ry, ConsoleScreen.DIM, false);
        }

        scroll = Mth.clamp(scroll, 0, Math.max(0, a.tracks.size() - VISIBLE));
        for (int v = 0; v < VISIBLE; v++) {
            int ti = scroll + v;
            int y = rowY(v);
            g.fill(s.cx, y, tlx() + tlw(), y + ROW_H - 1, (v & 1) == 0 ? 0xFF1B1F27 : 0xFF161A21);
            if (ti >= a.tracks.size()) continue;
            Track tr = a.tracks.get(ti);
            if (ti == selTrack) g.fill(s.cx, y, s.cx + LABEL_W, y + ROW_H - 1, ConsoleScreen.SEL);
            g.drawString(s.font(), s.font().plainSubstrByWidth(tr.param.label(), LABEL_W - 2), s.cx + 2, y + 3,
                    ti == selTrack ? ConsoleScreen.TEXT : ConsoleScreen.DIM, false);
            for (int x = 0; x < tlw(); x += 2) { // curva
                float val = tr.valueAt((float) x / tlw() * a.duration);
                if (!Float.isNaN(val)) g.fill(tlx() + x, py(val, tr.param, v), tlx() + x + 1, py(val, tr.param, v) + 1, ConsoleScreen.ACCENT);
            }
            for (Keyframe k : tr.keys) { // keyframes
                int kx = px(k.time, a), ky = py(k.value, tr.param, v);
                g.fill(kx - 2, ky - 2, kx + 3, ky + 3, k == selKey ? 0xFFFFFFFF : 0xFFFFB347);
            }
        }
        if (previewing) { // cabeça de reprodução estimada no cliente
            float t = (System.currentTimeMillis() - previewStart) / 1000F * a.speed - a.delay;
            if (t >= 0F) {
                t = a.loop ? t - a.duration * (float) Math.floor(t / a.duration) : Math.min(t, a.duration);
                int x = px(t, a);
                g.fill(x, ry, x + 1, rowY(VISIBLE) - 1, 0xFFFF5A5F);
            }
        }
        if (selKey != null && track() != null) {
            g.drawString(s.font(), String.format(Locale.ROOT, "kf %.2fs = %s", selKey.time, track().param.format(selKey.value)),
                    s.cx, rowY(VISIBLE) + 1, ConsoleScreen.DIM, false);
        }
    }

    // ------------------------------------------------------------------ mouse
    private int rowAt(double my) {
        for (int v = 0; v < VISIBLE; v++) if (my >= rowY(v) && my < rowY(v) + ROW_H - 1) return v;
        return -1;
    }

    @Override
    boolean mouseClicked(double mx, double my, int btn) {
        Animation a = anim();
        int v = rowAt(my);
        if (a == null || v < 0 || mx < s.cx || mx >= tlx() + tlw()) return false;
        int ti = scroll + v;
        if (ti >= a.tracks.size()) return true;
        Track tr = a.tracks.get(ti);
        if (mx < tlx()) { selTrack = ti; selKey = null; s.rebuild(); return true; }
        selTrack = ti;
        for (Keyframe k : tr.keys) { // acerta um keyframe existente?
            if (Math.abs(px(k.time, a) - mx) <= 4 && Math.abs(py(k.value, tr.param, v) - my) <= 6) {
                if (btn == 1) {
                    tr.keys.remove(k);
                    selKey = null;
                    s.sendShow();
                } else {
                    selKey = k;
                    dragKey = k;
                    dragging = true;
                }
                s.rebuild();
                return true;
            }
        }
        if (btn == 0) { // novo keyframe
            selKey = tr.add(timeAt(mx, a), valueAt(my, v, tr.param), Interp.SMOOTH);
            dragKey = selKey;
            dragging = true;
            s.rebuild();
        }
        return true;
    }

    @Override
    boolean mouseDragged(double mx, double my, int btn) {
        Animation a = anim();
        Track tr = track();
        if (!dragging || dragKey == null || a == null || tr == null) return false;
        dragKey.time = timeAt(mx, a);
        int vis = selTrack - scroll;
        if (vis >= 0 && vis < VISIBLE) dragKey.value = valueAt(my, vis, tr.param);
        tr.sort();
        return true;
    }

    @Override
    boolean mouseReleased(double mx, double my, int btn) {
        if (!dragging) return false;
        dragging = false;
        dragKey = null;
        s.sendShow();
        s.rebuild();
        return true;
    }

    @Override
    boolean mouseScrolled(double mx, double my, double delta) {
        Animation a = anim();
        if (a == null || rowAt(my) < 0) return false;
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, Math.max(0, a.tracks.size() - VISIBLE));
        return true;
    }
}

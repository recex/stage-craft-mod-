package com.stagecraft.gui;

import com.stagecraft.controller.Param;
import com.stagecraft.animation.Animation;
import com.stagecraft.controller.StageData;
import com.stagecraft.lighting.MasterOutput;
import com.stagecraft.networking.StatusPacket;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;

import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;

/** Cópia local (só leitura/edição otimista) dos dados da mesa + seleção e programmer do operador. */
public final class ClientStageState {
    public static StageData data = new StageData();
    public static final Set<BlockPos> selection = new LinkedHashSet<>();
    /** Valores atuais dos sliders do programmer. */
    public static final Map<Param, Float> programmer = new EnumMap<>(Param.class);
    public static int monitorUniverse = -1;
    public static byte[] monitor = new byte[512];
    /** Estado dos 8 executores + prévia (índice 8), vindo do servidor. */
    public static final int[] execState = new int[StatusPacket.N];
    public static final int[] execCue = new int[StatusPacket.N];
    public static final float[] execLevel = new float[StatusPacket.N];
    public static final boolean[] execFlash = new boolean[StatusPacket.N];
    /** Área de transferência de animações (copiar/colar). */
    public static Animation clipboard;
    /** Papel do jogador (0 sem acesso .. 3 admin), BPM e fonte de batida, vindos do servidor. */
    public static int role = 0;
    public static float bpm = 120F;
    public static int beatSource = 0;
    public static long beatAnchor = 0L;

    static {
        for (Param p : Param.values()) programmer.put(p, p.def());
        java.util.Arrays.fill(execCue, -1);
        java.util.Arrays.fill(execLevel, 1F);
    }

    private ClientStageState() {}

    public static void setData(CompoundTag tag) {
        data = StageData.load(tag);
        selection.removeIf(p -> !data.fixtures.containsKey(p));
        MasterOutput.grandMaster = data.grandMaster;
        MasterOutput.blackout = data.blackout;
    }

    public static void setStatus(StatusPacket m) {
        MasterOutput.grandMaster = m.grandMaster();
        MasterOutput.blackout = m.blackout();
        data.grandMaster = m.grandMaster();
        data.blackout = m.blackout();
        bpm = m.bpm();
        beatSource = m.beatSource();
        beatAnchor = m.beatAnchor();
        for (int i = 0; i < StatusPacket.N; i++) {
            execState[i] = m.state()[i];
            execCue[i] = m.cue()[i];
            execLevel[i] = m.level()[i];
            execFlash[i] = m.flash()[i];
        }
    }

    public static void setMonitor(int universe, byte[] values) {
        if (values.length == 512) {
            monitorUniverse = universe;
            monitor = values;
        }
    }
}

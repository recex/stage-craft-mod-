package com.stagecraft.ai;

import com.stagecraft.controller.StageData;
import com.stagecraft.controller.StageOps;
import com.stagecraft.equipment.FixtureType;
import com.stagecraft.timeline.ShowData;
import com.stagecraft.timeline.ShowEngine;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Gera um espetáculo para os fixtures indicados e o junta ao show (animações + cue list + executor).
 * Não inicia nada: o operador aperta GO quando quiser e pode editar tudo depois.
 */
public final class AiOps {
    private AiOps() {}

    /** @return mensagem para o jogador. exec fora de 0..7 = primeiro executor livre. */
    public static String generate(ServerLevel level, LightStyle style, int exec, long seed, List<BlockPos> targets) {
        StageData d = StageData.get(level);
        Set<BlockPos> want = targets.isEmpty() ? null : new HashSet<>(targets);
        List<BlockPos> order = new ArrayList<>(d.fixtures.keySet());
        order.sort(Comparator.<BlockPos>comparingInt(BlockPos::getY).thenComparingInt(BlockPos::getX).thenComparingInt(BlockPos::getZ));
        List<ShowGenerator.Fixture> fx = new ArrayList<>();
        for (BlockPos p : order) {
            if (want != null && !want.contains(p)) continue;
            FixtureType t = FixtureType.fromId(d.fixtures.get(p));
            if (t != null && level.hasChunkAt(p)) fx.add(new ShowGenerator.Fixture(p, t));
            if (fx.size() >= 512) break;
        }
        if (fx.isEmpty()) return "Nenhum fixture carregado para gerar o show.";

        ShowGenerator.Result r = ShowGenerator.generate(style, fx, seed);
        String listName = r.cueList().name;
        // limites do show (iguais aos validados na leitura)
        long keptAnims = d.show.animations.stream().filter(a -> r.animations().stream().noneMatch(n -> n.name.equals(a.name))).count();
        boolean replacesList = d.show.findCueList(listName) != null;
        if (keptAnims + r.animations().size() > 64) return "Limite de 64 animações: exclua algumas antes.";
        if (!replacesList && d.show.cueLists.size() >= 16) return "Limite de 16 cue lists: exclua uma antes.";

        d.show.animations.removeIf(a -> r.animations().stream().anyMatch(n -> n.name.equals(a.name)));
        d.show.animations.addAll(r.animations());
        d.show.cueLists.removeIf(c -> c.name.equals(listName));
        d.show.cueLists.add(r.cueList());
        int ex = exec;
        if (ex < 0 || ex >= ShowData.EXECUTORS) {
            ex = 0;
            for (int i = 0; i < ShowData.EXECUTORS; i++) {
                if (d.show.executors[i].isEmpty()) { ex = i; break; }
            }
        }
        d.show.executors[ex] = listName;
        d.bpm = r.bpm();
        d.setDirty();
        StageOps.sync(level);
        ShowEngine.broadcastStatus(level);
        return "Gerado \"" + listName + "\": " + r.cueList().cues.size() + " cues, " + r.animations().size()
                + " animações, " + fx.size() + " fixtures, " + Math.round(r.bpm()) + " BPM. Atribuído ao executor " + (ex + 1)
                + ". Aperte GO quando quiser; tudo é editável.";
    }
}

package com.stagecraft.lighting;

import com.stagecraft.equipment.SmokeMachineBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Densidade de fumaça/haze no ar (só cliente). As máquinas ligadas se registram;
 * a densidade num ponto soma a contribuição de cada máquina com queda linear até RADIUS.
 * Os feixes usam isso para ficar mais visíveis na névoa.
 */
public final class FogField {
    private static final double RADIUS = 14D;
    private static final Map<BlockPos, Float> ACTIVE = new ConcurrentHashMap<>();

    private FogField() {}

    public static void register(BlockPos pos, float strength) {
        ACTIVE.put(pos.immutable(), strength);
    }

    public static void unregister(BlockPos pos) {
        ACTIVE.remove(pos);
    }

    public static float density(Level level, Vec3 p) {
        float total = 0F;
        Iterator<Map.Entry<BlockPos, Float>> it = ACTIVE.entrySet().iterator();
        while (it.hasNext()) {
            Map.Entry<BlockPos, Float> e = it.next();
            BlockState st = level.getBlockState(e.getKey());
            if (!(st.getBlock() instanceof SmokeMachineBlock) || !st.getValue(SmokeMachineBlock.ACTIVE)) {
                it.remove(); // desligada, removida ou chunk descarregado
                continue;
            }
            double dist = Math.sqrt(e.getKey().distToCenterSqr(p.x, p.y, p.z));
            if (dist < RADIUS) total += e.getValue() * (1F - (float) (dist / RADIUS));
        }
        return Math.min(1F, total);
    }
}

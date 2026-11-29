package com.stagecraft.lighting;

import com.stagecraft.equipment.FixtureBlock;
import com.stagecraft.equipment.StageStructureBlock;
import com.stagecraft.equipment.TrussBlock;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Traça o raio do feixe pelo mundo (passo de 0,2 bloco + refinamento por bisseção).
 * O feixe pára em superfícies sólidas; fixtures, trusses e estruturas abertas são transparentes.
 */
public final class BeamTracer {
    private static final double STEP = 0.2D;

    /** distance = comprimento do feixe; pos/normal só fazem sentido se hit = true. */
    public record Hit(float distance, boolean hit, Vec3 pos, Vec3 normal, Vec3 dir) {}

    private BeamTracer() {}

    public static Hit trace(Level level, BlockPos self, Vec3 origin, Vec3 dir, double maxLen) {
        double lastFree = 0D;
        BlockPos lastCell = BlockPos.containing(origin);
        for (double t = STEP; t <= maxLen + 1.0E-6D; t += STEP) {
            Vec3 p = origin.add(dir.scale(t));
            BlockPos cell = BlockPos.containing(p);
            if (!cell.equals(self) && blocks(level, cell, p)) {
                double lo = lastFree, hi = t;
                for (int i = 0; i < 6; i++) {
                    double mid = (lo + hi) * 0.5D;
                    Vec3 mp = origin.add(dir.scale(mid));
                    BlockPos mc = BlockPos.containing(mp);
                    if (!mc.equals(self) && blocks(level, mc, mp)) hi = mid; else lo = mid;
                }
                Vec3 hp = origin.add(dir.scale(hi));
                return new Hit((float) hi, true, hp, normal(lastCell, BlockPos.containing(hp), dir), dir);
            }
            lastFree = t;
            lastCell = cell;
        }
        return new Hit((float) maxLen, false, origin.add(dir.scale(maxLen)), dir.scale(-1D), dir);
    }

    private static boolean blocks(Level level, BlockPos cell, Vec3 p) {
        BlockState st = level.getBlockState(cell);
        if (st.isAir()) return false;
        Block b = st.getBlock();
        if (b instanceof FixtureBlock || b instanceof TrussBlock
                || (b instanceof StageStructureBlock s && s.passesBeam())) return false;
        VoxelShape shape = st.getCollisionShape(level, cell);
        if (shape.isEmpty()) return false;
        Vec3 local = new Vec3(p.x - cell.getX(), p.y - cell.getY(), p.z - cell.getZ());
        for (AABB bb : shape.toAabbs()) {
            if (bb.contains(local)) return true;
        }
        return false;
    }

    /** Normal da superfície atingida: eixo da face de entrada entre a última célula livre e a atingida. */
    private static Vec3 normal(BlockPos from, BlockPos to, Vec3 dir) {
        int dx = from.getX() - to.getX(), dy = from.getY() - to.getY(), dz = from.getZ() - to.getZ();
        if (dx == 0 && dy == 0 && dz == 0) { // blocos parciais (ex.: plataforma): topo se o feixe desce
            return new Vec3(0D, dir.y < 0D ? 1D : -1D, 0D);
        }
        double ax = dx != 0 ? Math.abs(dir.x) : -1D;
        double ay = dy != 0 ? Math.abs(dir.y) : -1D;
        double az = dz != 0 ? Math.abs(dir.z) : -1D;
        if (ay >= ax && ay >= az) return new Vec3(0D, Integer.signum(dy), 0D);
        if (ax >= az) return new Vec3(Integer.signum(dx), 0D, 0D);
        return new Vec3(0D, 0D, Integer.signum(dz));
    }
}

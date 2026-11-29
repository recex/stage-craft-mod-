package com.stagecraft.lighting;

import com.stagecraft.equipment.FixtureType;

/**
 * Quantos raios um fixture emite e para onde, em relação ao eixo da cabeça.
 * Cada raio: gira "az" em torno do eixo Y local e depois inclina "off" em torno de Z local.
 * Prisma = facetas ao redor do eixo; laser = leque.
 */
public final class RayPattern {
    public static final float PRISM_ANGLE = 8F;

    public final int count;
    public final float[] az;
    public final float[] off;

    private RayPattern(int n) {
        count = n;
        az = new float[n];
        off = new float[n];
    }

    public static RayPattern of(FixtureType type, FixtureState s) {
        if (type.style() == FixtureType.BeamStyle.LASER) {
            int n = 5;
            RayPattern p = new RayPattern(n);
            for (int i = 0; i < n; i++) p.off[i] = (i - (n - 1) / 2F) * (s.zoom / (n - 1));
            return p;
        }
        int n = s.prism > 0 ? s.prism : 1;
        RayPattern p = new RayPattern(n);
        if (s.prism > 0) {
            for (int i = 0; i < n; i++) {
                p.az[i] = 360F * i / n;
                p.off[i] = PRISM_ANGLE;
            }
        }
        return p;
    }
}

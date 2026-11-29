package com.stagecraft.equipment;

import net.minecraft.world.level.block.RotatedPillarBlock;

/**
 * Truss quadrado. O eixo vem da face clicada (como um tronco); trechos de eixos
 * diferentes se encontram nos cantos e formam uma estrutura contínua.
 * Fixtures clicados na face de baixo ficam pendurados nele.
 */
public class TrussBlock extends RotatedPillarBlock {
    public TrussBlock(Properties props) {
        super(props);
    }
}

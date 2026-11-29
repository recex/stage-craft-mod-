package com.stagecraft.configuration;

/** Predefinições gráficas: ajustam de uma vez qualidade e limites dos feixes, poças, halo e partículas. */
public enum GraphicsPreset {
    //      nome      seg lay comp. máx  poças  halo   LOD  dist.máx partíc.
    LOW("Baixo",       8, 1, 10, 16, false, false, 24, 48, 0.3D),
    MEDIUM("Médio",   12, 2, 14, 32, true,  false, 32, 64, 0.6D),
    HIGH("Alto",      16, 3, 14, 64, true,  true,  48, 96, 1.0D),
    ULTRA("Ultra",    24, 4, 24, 128, true, true,  64, 128, 1.0D);

    private final String label;
    final int segments, layers, maxBeams, lodDistance, maxDistance;
    final double length, particles;
    final boolean pools, halo;

    GraphicsPreset(String label, int segments, int layers, double length, int maxBeams, boolean pools, boolean halo,
                   int lodDistance, int maxDistance, double particles) {
        this.label = label; this.segments = segments; this.layers = layers; this.length = length; this.maxBeams = maxBeams;
        this.pools = pools; this.halo = halo; this.lodDistance = lodDistance; this.maxDistance = maxDistance; this.particles = particles;
    }

    public String label() { return label; }

    public GraphicsPreset next() {
        GraphicsPreset[] v = values();
        return v[(ordinal() + 1) % v.length];
    }

    /** Grava os valores da predefinição no config do cliente e salva o arquivo. */
    public void apply() {
        StageCraftConfig.Client c = StageCraftConfig.CLIENT;
        c.preset.set(this);
        c.beamSegments.set(segments);
        c.beamLayers.set(layers);
        c.beamLength.set(length);
        c.maxBeams.set(maxBeams);
        c.lightPools.set(pools);
        c.lensHalo.set(halo);
        c.lodDistance.set(lodDistance);
        c.maxDistance.set(maxDistance);
        c.particleScale.set(particles);
        StageCraftConfig.CLIENT_SPEC.save();
    }
}

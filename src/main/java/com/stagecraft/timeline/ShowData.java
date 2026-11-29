package com.stagecraft.timeline;

import com.stagecraft.animation.Animation;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Um show completo: animações, cue lists e a atribuição dos 8 executores (com seus níveis). */
public final class ShowData {
    public static final int EXECUTORS = 8;

    public final List<Animation> animations = new ArrayList<>();
    public final List<CueList> cueLists = new ArrayList<>();
    public final String[] executors = new String[EXECUTORS];
    public final float[] levels = new float[EXECUTORS];

    public ShowData() {
        Arrays.fill(executors, "");
        Arrays.fill(levels, 1F);
    }

    public Animation findAnimation(String name) {
        for (Animation a : animations) if (a.name.equals(name)) return a;
        return null;
    }

    public CueList findCueList(String name) {
        if (name == null || name.isEmpty()) return null;
        for (CueList c : cueLists) if (c.name.equals(name)) return c;
        return null;
    }
}

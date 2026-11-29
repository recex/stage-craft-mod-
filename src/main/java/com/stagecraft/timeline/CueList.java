package com.stagecraft.timeline;

import java.util.ArrayList;
import java.util.List;

/** Sequência de cues. Com loop, depois do último cue o GO volta ao primeiro. */
public final class CueList {
    public String name;
    public boolean loop = false;
    public final List<Cue> cues = new ArrayList<>();

    public CueList(String name) { this.name = name; }
}

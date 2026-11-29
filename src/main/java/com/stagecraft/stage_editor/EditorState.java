package com.stagecraft.stage_editor;

import net.minecraft.core.BlockPos;

import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/** Estado do editor no cliente: seleção, bloco sob o cursor, local de colagem e passo da grade. */
public final class EditorState {
    public static final Set<BlockPos> selection = new LinkedHashSet<>();
    public static BlockPos hover, cursor;
    public static String message = "";
    /** Passo de movimento (em blocos). Blocos só existem na grade de 1 bloco; o passo move vários de uma vez. */
    public static int step = 1;

    private EditorState() {}

    /** O servidor devolve a nova seleção: os blocos movidos continuam selecionados. */
    public static void applyResult(List<BlockPos> sel, String msg) {
        selection.clear();
        selection.addAll(sel);
        if (!msg.isEmpty()) message = msg;
    }
}

package com.qtutils.client.record;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.state.BlockState;

import java.util.HashMap;
import java.util.Map;
import java.util.StringJoiner;

/**
 * Counts the blocks around the player that can be seen from some side, to find out what an area is
 * built from.
 */
final class BlockSurvey {

    //How far it looks, in blocks
    private static final int REACH = 20;
    private static final int REACH_UP = 12;

    private BlockSurvey() {
    }

    /**
     * Counts the visible blocks around a place.
     *
     * @param level  the world
     * @param center the middle
     * @return each block's name and count, the most common first
     */
    static String around(ClientLevel level, BlockPos center) {
        Map<String, Integer> counts = new HashMap<>();
        BlockPos.MutableBlockPos side = new BlockPos.MutableBlockPos();
        for (BlockPos pos : BlockPos.betweenClosed(center.offset(-REACH, -REACH_UP, -REACH),
                center.offset(REACH, REACH_UP, REACH))) {
            BlockState state = level.getBlockState(pos);
            if (state.isAir() || !isOpen(level, pos, side)) continue;
            counts.merge(BuiltInRegistries.BLOCK.getKey(state.getBlock()).getPath(), 1, Integer::sum);
        }
        StringJoiner out = new StringJoiner(" ");
        counts.entrySet().stream().sorted(Map.Entry.<String, Integer>comparingByValue().reversed())
                .forEach(entry -> out.add(entry.getKey() + "=" + entry.getValue()));
        return out.toString();
    }

    //Whether a neighbor lets the block be seen
    private static boolean isOpen(ClientLevel level, BlockPos pos, BlockPos.MutableBlockPos side) {
        for (Direction direction : Direction.values()) {
            if (!level.getBlockState(side.setWithOffset(pos, direction)).canOcclude()) return true;
        }
        return false;
    }
}

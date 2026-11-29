package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import java.util.Arrays;
import java.util.HashSet;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Block;
import org.apache.commons.lang3.ArrayUtils;

public class SearchChunkForBlockTask extends SearchChunksExploreTask {
   private final HashSet<Block> _toSearchFor = new HashSet<>();

   public SearchChunkForBlockTask(Block... blocks) {
      this._toSearchFor.addAll(Arrays.asList(blocks));
   }

   @Override
   protected boolean isChunkWithinSearchSpace(AltoClef mod, ChunkPos pos) {
      return mod.getChunkTracker()
         .scanChunk(pos, (Predicate<BlockPos>)block -> this._toSearchFor.contains(mod.getWorld().getBlockState(block).getBlock()));
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof SearchChunkForBlockTask blockTask
         ? Arrays.equals(blockTask._toSearchFor.toArray(Block[]::new), this._toSearchFor.toArray(Block[]::new))
         : false;
   }

   @Override
   protected String toDebugString() {
      return "Searching chunk for blocks " + ArrayUtils.toString(this._toSearchFor.toArray(Block[]::new));
   }
}

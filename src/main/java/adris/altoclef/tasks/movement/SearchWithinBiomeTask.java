package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.world.WorldVer;
import adris.altoclef.tasksystem.Task;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.biome.Biome;

public class SearchWithinBiomeTask extends SearchChunksExploreTask {
   private final ResourceKey<Biome> _toSearch;

   public SearchWithinBiomeTask(ResourceKey<Biome> toSearch) {
      this._toSearch = toSearch;
   }

   @Override
   protected boolean isChunkWithinSearchSpace(AltoClef mod, ChunkPos pos) {
      return WorldVer.isBiomeAtPos(mod.getWorld(), this._toSearch, pos.getWorldPosition().offset(1, 1, 1));
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof SearchWithinBiomeTask task ? task._toSearch == this._toSearch : false;
   }

   @Override
   protected String toDebugString() {
      return "Searching for+within biome: " + this._toSearch;
   }
}

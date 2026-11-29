package adris.altoclef.trackers;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.events.ChunkLoadEvent;
import adris.altoclef.eventbus.events.ChunkUnloadEvent;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.EmptyLevelChunk;

public class SimpleChunkTracker {
   private final AltoClef mod;
   private final Set<ChunkPos> loaded = new HashSet<>();

   public SimpleChunkTracker(AltoClef mod) {
      this.mod = mod;
      EventBus.subscribe(ChunkLoadEvent.class, evt -> this.onLoad(evt.chunk.getPos()));
      EventBus.subscribe(ChunkUnloadEvent.class, evt -> this.onUnload(evt.chunkPos));
   }

   private void onLoad(ChunkPos pos) {
      this.loaded.add(pos);
   }

   private void onUnload(ChunkPos pos) {
      this.loaded.remove(pos);
   }

   public boolean isChunkLoaded(ChunkPos pos) {
      return !(this.mod.getWorld().getChunk(pos.x(), pos.z()) instanceof EmptyLevelChunk);
   }

   public boolean isChunkLoaded(BlockPos pos) {
      return this.isChunkLoaded(new ChunkPos(pos.getX() >> 4, pos.getZ() >> 4));
   }

   public List<ChunkPos> getLoadedChunks() {
      List<ChunkPos> result = new ArrayList<>(this.loaded);
      return result.stream().filter(this::isChunkLoaded).distinct().collect(Collectors.toList());
   }

   public boolean scanChunk(ChunkPos chunk, Predicate<BlockPos> onBlockStop) {
      if (!this.isChunkLoaded(chunk)) {
         return false;
      }

      int bottomY = this.mod.getWorld().getMinY();
      int topY = this.mod.getWorld().getMaxY();

      for (int xx = chunk.getMinBlockX(); xx <= chunk.getMaxBlockX(); xx++) {
         for (int yy = bottomY; yy < topY; yy++) {
            for (int zz = chunk.getMinBlockZ(); zz <= chunk.getMaxBlockZ(); zz++) {
               if (onBlockStop.test(new BlockPos(xx, yy, zz))) {
                  return true;
               }
            }
         }
      }

      return false;
   }

   public void scanChunk(ChunkPos chunk, Consumer<BlockPos> onBlock) {
      this.scanChunk(chunk, block -> {
         onBlock.accept(block);
         return false;
      });
   }

   public void reset(AltoClef mod) {
      Debug.logInternal("CHUNKS RESET");
      this.loaded.clear();
   }
}

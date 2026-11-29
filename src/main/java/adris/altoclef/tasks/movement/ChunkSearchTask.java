package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.Subscription;
import adris.altoclef.eventbus.events.ChunkLoadEvent;
import adris.altoclef.tasksystem.Task;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;

abstract class ChunkSearchTask extends Task {
   private final BlockPos _startPoint;
   private final Object _searchMutex = new Object();
   private final Set<ChunkPos> _consideredAlready = new HashSet<>();
   private final Set<ChunkPos> _searchedAlready = new HashSet<>();
   private final ArrayList<ChunkPos> _searchLater = new ArrayList<>();
   private final ArrayList<ChunkPos> _justLoaded = new ArrayList<>();
   private boolean _first = true;
   private boolean _finished = false;
   private Subscription<ChunkLoadEvent> _onChunkLoad;

   public ChunkSearchTask(BlockPos startPoint) {
      this._startPoint = startPoint;
   }

   public ChunkSearchTask(ChunkPos chunkPos) {
      this(chunkPos.getWorldPosition().offset(1, 1, 1));
   }

   public Set<ChunkPos> getSearchedChunks() {
      return this._searchedAlready;
   }

   public boolean finished() {
      return this._finished;
   }

   @Override
   protected void onStart() {
      if (this._first) {
         this._finished = false;
         this._first = false;
         ChunkPos startPos = AltoClef.getInstance().getWorld().getChunk(this._startPoint).getPos();
         synchronized (this._searchMutex) {
            this.searchChunkOrQueueSearch(AltoClef.getInstance(), startPos);
         }
      }

      this._onChunkLoad = EventBus.subscribe(ChunkLoadEvent.class, evt -> {
         LevelChunk chunk = evt.chunk;
         if (chunk != null) {
            synchronized (this._searchMutex) {
               if (!this._searchedAlready.contains(chunk.getPos())) {
                  this._justLoaded.add(chunk.getPos());
               }
            }
         }
      });
   }

   @Override
   protected Task onTick() {
      synchronized (this._searchMutex) {
         if (!this._justLoaded.isEmpty()) {
            for (ChunkPos justLoaded : this._justLoaded) {
               if (this._searchLater.contains(justLoaded) && this.trySearchChunk(AltoClef.getInstance(), justLoaded)) {
                  this._searchLater.remove(justLoaded);
               }
            }
         }

         this._justLoaded.clear();
      }

      ChunkPos closest = this.getBestChunk(AltoClef.getInstance(), this._searchLater);
      if (closest == null) {
         this._finished = true;
         Debug.logWarning("Failed to find any chunks to go to. If we finish, that means we scanned all possible chunks.");
         return null;
      } else {
         return new GetToChunkTask(closest);
      }
   }

   protected ChunkPos getBestChunk(AltoClef mod, List<ChunkPos> chunks) {
      double lowestScore = Double.POSITIVE_INFINITY;
      ChunkPos bestChunk = null;
      if (!chunks.isEmpty()) {
         for (ChunkPos toSearch : chunks) {
            double cx = (toSearch.getMinBlockX() + toSearch.getMaxBlockX() + 1) / 2.0;
            double cz = (toSearch.getMinBlockZ() + toSearch.getMaxBlockZ() + 1) / 2.0;
            double px = mod.getPlayer().getX();
            double pz = mod.getPlayer().getZ();
            double distanceSq = (cx - px) * (cx - px) + (cz - pz) * (cz - pz);
            double distanceToCenterSq = new Vec3(this._startPoint.getX() - cx, 0.0, this._startPoint.getZ() - cz).lengthSqr();
            double score = distanceSq + distanceToCenterSq * 0.8;
            if (score < lowestScore) {
               lowestScore = score;
               bestChunk = toSearch;
            }
         }
      }

      return bestChunk;
   }

   @Override
   protected void onStop(Task interruptTask) {
      EventBus.unsubscribe(this._onChunkLoad);
   }

   @Override
   public boolean isFinished() {
      return this._searchLater.size() == 0;
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof ChunkSearchTask task) {
         return !task._startPoint.equals(this._startPoint) ? false : this.isChunkSearchEqual(task);
      } else {
         return false;
      }
   }

   private void searchChunkOrQueueSearch(AltoClef mod, ChunkPos pos) {
      if (!this._consideredAlready.contains(pos)) {
         this._consideredAlready.add(pos);
         if (!this.trySearchChunk(mod, pos) && !this._searchedAlready.contains(pos)) {
            this._searchLater.add(pos);
         }
      }
   }

   private boolean trySearchChunk(AltoClef mod, ChunkPos pos) {
      if (this._searchedAlready.contains(pos)) {
         return true;
      }

      if (mod.getChunkTracker().isChunkLoaded(pos)) {
         this._searchedAlready.add(pos);
         if (this.isChunkPartOfSearchSpace(mod, pos)) {
            this.searchChunkOrQueueSearch(mod, new ChunkPos(pos.x() + 1, pos.z()));
            this.searchChunkOrQueueSearch(mod, new ChunkPos(pos.x() - 1, pos.z()));
            this.searchChunkOrQueueSearch(mod, new ChunkPos(pos.x(), pos.z() + 1));
            this.searchChunkOrQueueSearch(mod, new ChunkPos(pos.x(), pos.z() - 1));
         }

         return true;
      } else {
         return false;
      }
   }

   protected abstract boolean isChunkPartOfSearchSpace(AltoClef var1, ChunkPos var2);

   protected abstract boolean isChunkSearchEqual(ChunkSearchTask var1);
}

package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.Subscription;
import adris.altoclef.eventbus.events.ChunkLoadEvent;
import adris.altoclef.tasksystem.Task;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.world.level.ChunkPos;

public abstract class SearchChunksExploreTask extends Task {
   private final Object searcherMutex = new Object();
   private final Set<ChunkPos> alreadyExplored = new HashSet<>();
   private ChunkSearchTask searcher;
   private Subscription<ChunkLoadEvent> _chunkLoadedSubscription;

   protected ChunkPos getBestChunkOverride(AltoClef mod, List<ChunkPos> chunks) {
      return null;
   }

   @Override
   protected void onStart() {
      this._chunkLoadedSubscription = EventBus.subscribe(ChunkLoadEvent.class, evt -> this.onChunkLoad(evt.chunk.getPos()));
      this.resetSearch();
   }

   @Override
   protected Task onTick() {
      synchronized (this.searcherMutex) {
         if (this.searcher == null) {
            this.setDebugState("Exploring/Searching for valid chunk");
            return this.getWanderTask();
         }

         if (this.searcher.isActive() && this.searcher.isFinished()) {
            Debug.logWarning("Target object search failed.");
            this.alreadyExplored.addAll(this.searcher.getSearchedChunks());
            this.searcher = null;
         } else if (this.searcher.finished()) {
            this.setDebugState("Searching for target object...");
            Debug.logMessage("Search finished.");
            this.alreadyExplored.addAll(this.searcher.getSearchedChunks());
            this.searcher = null;
         }

         this.setDebugState("Searching within chunks...");
         return this.searcher;
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
      EventBus.unsubscribe(this._chunkLoadedSubscription);
   }

   private void onChunkLoad(ChunkPos pos) {
      if (this.searcher == null) {
         if (this.isActive()) {
            if (this.isChunkWithinSearchSpace(AltoClef.getInstance(), pos)) {
               synchronized (this.searcherMutex) {
                  if (!this.alreadyExplored.contains(pos)) {
                     Debug.logMessage("New searcher: " + pos);
                     this.searcher = new SearchChunksExploreTask.SearchSubTask(pos);
                  }
               }
            }
         }
      }
   }

   protected Task getWanderTask() {
      return new TimeoutWanderTask(true);
   }

   protected abstract boolean isChunkWithinSearchSpace(AltoClef var1, ChunkPos var2);

   public boolean failedSearch() {
      return this.searcher == null;
   }

   public void resetSearch() {
      this.searcher = null;
      this.alreadyExplored.clear();

      for (ChunkPos start : AltoClef.getInstance().getChunkTracker().getLoadedChunks()) {
         this.onChunkLoad(start);
      }
   }

   class SearchSubTask extends ChunkSearchTask {
      public SearchSubTask(ChunkPos start) {
         super(start);
      }

      @Override
      protected boolean isChunkPartOfSearchSpace(AltoClef mod, ChunkPos pos) {
         return SearchChunksExploreTask.this.isChunkWithinSearchSpace(mod, pos);
      }

      @Override
      public ChunkPos getBestChunk(AltoClef mod, List<ChunkPos> chunks) {
         ChunkPos override = SearchChunksExploreTask.this.getBestChunkOverride(mod, chunks);
         return override != null ? override : super.getBestChunk(mod, chunks);
      }

      @Override
      protected boolean isChunkSearchEqual(ChunkSearchTask other) {
         return other == this;
      }

      @Override
      protected String toDebugString() {
         return "Searching chunks...";
      }
   }
}

package adris.altoclef.trackers;

import adris.altoclef.AltoClef;
import java.util.ArrayList;

public class TrackerManager {
   private final ArrayList<Tracker> _trackers = new ArrayList<>();
   private final AltoClef _mod;
   private boolean _wasInGame = false;

   public TrackerManager(AltoClef mod) {
      this._mod = mod;
   }

   public void tick() {
      boolean inGame = AltoClef.inGame();
      if (!inGame && this._wasInGame) {
         for (Tracker tracker : this._trackers) {
            tracker.reset();
         }

         this._mod.getChunkTracker().reset(this._mod);
         this._mod.getMiscBlockTracker().reset();
      }

      this._wasInGame = inGame;

      for (Tracker tracker : this._trackers) {
         tracker.setDirty();
      }
   }

   public void addTracker(Tracker tracker) {
      tracker.mod = this._mod;
      this._trackers.add(tracker);
   }
}

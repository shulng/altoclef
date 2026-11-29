package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasksystem.Task;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

public class FollowPlayerTask extends Task {
   private final String _playerName;

   public FollowPlayerTask(String playerName) {
      this._playerName = playerName;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      Optional<Vec3> lastPos = mod.getEntityTracker().getPlayerMostRecentPosition(this._playerName);
      if (lastPos.isEmpty()) {
         this.setDebugState("No player found/detected. Doing nothing until player loads into render distance.");
         return null;
      } else {
         Vec3 target = lastPos.get();
         if (target.closerThan(mod.getPlayer().position(), 1.0) && !mod.getEntityTracker().isPlayerLoaded(this._playerName)) {
            mod.logWarning("Failed to get to player \"" + this._playerName + "\". We moved to where we last saw them but now have no idea where they are.");
            this.stop();
            return null;
         } else {
            Optional<Player> player = mod.getEntityTracker().getPlayerEntity(this._playerName);
            return player.isEmpty()
               ? new GetToBlockTask(new BlockPos((int)target.x, (int)target.y, (int)target.z), false)
               : new GetToEntityTask((Entity)player.get(), 2.0);
         }
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof FollowPlayerTask task ? task._playerName.equals(this._playerName) : false;
   }

   @Override
   protected String toDebugString() {
      return "Going to player " + this._playerName;
   }
}

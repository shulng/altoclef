package adris.altoclef.tasksystem;

import adris.altoclef.AltoClef;
import net.minecraft.client.player.LocalPlayer;

public interface ITaskRequiresGrounded extends ITaskCanForce {
   @Override
   default boolean shouldForce(Task interruptingCandidate) {
      if (interruptingCandidate instanceof ITaskOverridesGrounded) {
         return false;
      }

      LocalPlayer player = AltoClef.getInstance().getPlayer();
      return !player.onGround() && !player.isSwimming() && !player.isInWater() && !player.onClimbable();
   }
}

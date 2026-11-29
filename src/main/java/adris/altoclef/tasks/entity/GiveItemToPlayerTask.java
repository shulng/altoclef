package adris.altoclef.tasks.entity;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.commandsystem.GotoTarget;
import adris.altoclef.tasks.movement.FollowPlayerTask;
import adris.altoclef.tasks.movement.GetToBlockTask;
import adris.altoclef.tasks.squashed.CataloguedResourceTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.slots.Slot;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.phys.Vec3;

public class GiveItemToPlayerTask extends Task {
   private final String playerName;
   private final ItemTarget[] targets;
   private final CataloguedResourceTask resourceTask;
   private final List<ItemTarget> throwTarget = new ArrayList<>();
   private Vec3 targetPos;
   private boolean droppingItems;
   private boolean atGoal;
   private GotoTarget cords = null;
   private Task throwTask;

   public GiveItemToPlayerTask(String player, ItemTarget... targets) {
      this.playerName = player;
      this.targets = targets;
      this.resourceTask = TaskCatalogue.getSquashedItemTask(targets);
   }

   public GiveItemToPlayerTask(String player, GotoTarget gotocords, ItemTarget... targets) {
      this.playerName = player;
      this.targets = targets;
      this.cords = gotocords;
      this.resourceTask = TaskCatalogue.getSquashedItemTask(targets);
   }

   @Override
   protected void onStart() {
      this.droppingItems = false;
      this.atGoal = false;
      this.throwTarget.clear();
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (this.throwTask != null && this.throwTask.isActive() && !this.throwTask.isFinished()) {
         this.setDebugState("Throwing items");
         return this.throwTask;
      }

      if (this.cords == null) {
         Optional<Vec3> lastPos = mod.getEntityTracker().getPlayerMostRecentPosition(this.playerName);
         if (lastPos.isEmpty()) {
            this.setDebugState("No player found/detected. Doing nothing until player loads into render distance.");
            return null;
         }

         this.targetPos = lastPos.get().add(0.0, 1.0, 0.0);
      }

      if (!StorageHelper.itemTargetsMet(mod, this.targets)) {
         this.setDebugState("Collecting resources...");
         return this.resourceTask;
      }

      if (this.cords != null) {
         if (!this.atGoal) {
            this.atGoal = true;
            return new GetToBlockTask(new BlockPos(this.cords.getX(), this.cords.getY(), this.cords.getZ()), this.cords.getDimension());
         }

         Optional<Vec3> lastPos = mod.getEntityTracker().getPlayerMostRecentPosition(this.playerName);
         if (lastPos.isEmpty()) {
            this.setDebugState("No player found/detected. Doing nothing until player loads into render distance.");
            return null;
         }

         this.targetPos = lastPos.get().add(0.0, 2.0, 0.0);
      }

      if (this.droppingItems) {
         for (ItemTarget target : this.throwTarget) {
            if (target.getTargetCount() > 0) {
               Optional<Slot> maybeSlot = mod.getItemStorage().getSlotsWithItemPlayerInventory(false, target.getMatches()).stream().findFirst();
               if (!maybeSlot.isEmpty()) {
                  Slot slot = maybeSlot.get();
                  this.setDebugState("Throwing items");
                  LookHelper.lookAt(mod, this.targetPos);
                  mod.getSlotHandler().clickSlot(slot, 1, ContainerInput.THROW);
               }
            }
         }

         mod.log("Finished giving items.");
         this.stop();
         return null;
      } else {
         if (this.targetPos.closerThan(mod.getPlayer().position(), 4.0)) {
            if (!mod.getEntityTracker().isPlayerLoaded(this.playerName)) {
               mod.logWarning("Failed to get to player \"" + this.playerName + "\". We moved to where we last saw them but now have no idea where they are.");
               this.stop();
               return null;
            }

            this.droppingItems = true;
            this.throwTarget.addAll(Arrays.asList(this.targets));
         }

         this.setDebugState("Going to player...");
         return new FollowPlayerTask(this.playerName);
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof GiveItemToPlayerTask task) {
         return !task.playerName.equals(this.playerName) ? false : Arrays.equals(task.targets, this.targets);
      } else {
         return false;
      }
   }

   @Override
   protected String toDebugString() {
      return "Giving items to " + this.playerName;
   }
}

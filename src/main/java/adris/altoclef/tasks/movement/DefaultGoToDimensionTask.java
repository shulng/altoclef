package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.tasks.construction.compound.ConstructNetherPortalBucketTask;
import adris.altoclef.tasks.construction.compound.ConstructNetherPortalObsidianTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.helpers.WorldHelper;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.Blocks;

public class DefaultGoToDimensionTask extends Task {
   private final Dimension _target;
   private final Task _cachedNetherBucketConstructionTask = new ConstructNetherPortalBucketTask();

   public DefaultGoToDimensionTask(Dimension target) {
      this._target = target;
   }

   @Override
   protected void onStart() {
   }

   @Override
   protected Task onTick() {
      if (WorldHelper.getCurrentDimension() == this._target) {
         return null;
      }

      label25:
      switch (this._target) {
         case NETHER:
            switch (WorldHelper.getCurrentDimension()) {
               case END:
                  return this.goToOverworldFromEndTask();
               case OVERWORLD:
                  return this.goToNetherFromOverworldTask();
               default:
                  break label25;
            }
         case END:
            switch (WorldHelper.getCurrentDimension()) {
               case NETHER:
                  return this.goToOverworldFromNetherTask();
               case OVERWORLD:
                  return this.goToEndTask();
               default:
                  break label25;
            }
         case OVERWORLD:
            switch (WorldHelper.getCurrentDimension()) {
               case NETHER:
                  return this.goToOverworldFromNetherTask();
               case END:
                  return this.goToOverworldFromEndTask();
            }
      }

      this.setDebugState(WorldHelper.getCurrentDimension() + " -> " + this._target + " is NOT IMPLEMENTED YET!");
      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof DefaultGoToDimensionTask task ? task._target == this._target : false;
   }

   @Override
   protected String toDebugString() {
      return "Going to dimension: " + this._target + " (default version)";
   }

   @Override
   public boolean isFinished() {
      return WorldHelper.getCurrentDimension() == this._target;
   }

   private Task goToOverworldFromNetherTask() {
      AltoClef mod = AltoClef.getInstance();
      if (this.netherPortalIsClose(mod)) {
         this.setDebugState("Going to nether portal");
         return new EnterNetherPortalTask(Dimension.NETHER);
      } else {
         Optional<BlockPos> closest = mod.getMiscBlockTracker().getLastUsedNetherPortal(Dimension.NETHER);
         if (closest.isPresent()) {
            this.setDebugState("Going to last nether portal pos");
            return new GetToBlockTask(closest.get());
         } else {
            this.setDebugState("Constructing nether portal with obsidian");
            return new ConstructNetherPortalObsidianTask();
         }
      }
   }

   private Task goToOverworldFromEndTask() {
      this.setDebugState("TODO: Go to center portal (at 0,0). If it doesn't exist, kill ender dragon lol");
      return null;
   }

   private Task goToNetherFromOverworldTask() {
      AltoClef mod = AltoClef.getInstance();
      if (this.netherPortalIsClose(mod)) {
         this.setDebugState("Going to nether portal");
         return new EnterNetherPortalTask(Dimension.NETHER);
      }

      return switch (mod.getModSettings().getOverworldToNetherBehaviour()) {
         case BUILD_PORTAL_VANILLA -> this._cachedNetherBucketConstructionTask;
         case GO_TO_HOME_BASE -> new GetToBlockTask(mod.getModSettings().getHomeBasePosition());
      };
   }

   private Task goToEndTask() {
      this.setDebugState("TODO: Get to End, Same as BeatMinecraft");
      return null;
   }

   private boolean netherPortalIsClose(AltoClef mod) {
      if (!mod.getBlockScanner().anyFound(Blocks.NETHER_PORTAL)) {
         return false;
      }

      Optional<BlockPos> closest = mod.getBlockScanner().getNearestBlock(Blocks.NETHER_PORTAL);
      return closest.isPresent() && closest.get().closerToCenterThan(mod.getPlayer().position(), 2000.0);
   }

   public enum OVERWORLD_TO_NETHER_BEHAVIOUR {
      BUILD_PORTAL_VANILLA,
      GO_TO_HOME_BASE;
   }
}

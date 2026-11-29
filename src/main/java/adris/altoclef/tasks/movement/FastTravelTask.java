package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.tasks.construction.compound.ConstructNetherPortalObsidianTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.Dimension;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.time.TimerGame;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.DeathScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import org.apache.commons.lang3.NotImplementedException;

public class FastTravelTask extends Task {
   private static final double IN_NETHER_CLOSE_ENOUGH_THRESHOLD = 15.0;
   private final boolean collectPortalMaterialsIfAbsent;
   private final BlockPos target;
   private final Integer threshold;
   private final TimerGame _attemptToMoveToIdealNetherCoordinateTimeout = new TimerGame(15.0);
   private boolean _forceOverworldWalking;
   private Task _goToOverworldTask;

   public FastTravelTask(BlockPos overworldTarget, Integer threshold, boolean collectPortalMaterialsIfAbsent) {
      this.target = overworldTarget;
      this.threshold = null;
      this.collectPortalMaterialsIfAbsent = collectPortalMaterialsIfAbsent;
   }

   public FastTravelTask(BlockPos overworldTarget, boolean collectPortalMaterialsIfAbsent) {
      this(overworldTarget, null, collectPortalMaterialsIfAbsent);
   }

   @Override
   protected void onStart() {
      BlockPos netherTarget = new BlockPos(this.target.getX() / 8, this.target.getY(), this.target.getZ() / 8);
      this._goToOverworldTask = new EnterNetherPortalTask(
         new ConstructNetherPortalObsidianTask(), Dimension.OVERWORLD, checkPos -> WorldHelper.inRangeXZ(checkPos, netherTarget, 7.0)
      );
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      BlockPos netherTarget = new BlockPos(this.target.getX() / 8, this.target.getY(), this.target.getZ() / 8);
      boolean canBuildPortal = mod.getItemStorage().hasItem(Items.DIAMOND_PICKAXE) || mod.getItemStorage().getItemCount(Items.OBSIDIAN) >= 10;
      boolean canLightPortal = mod.getItemStorage().hasItem(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE);
      if (Minecraft.getInstance().gui.screen() instanceof DeathScreen) {
         this._forceOverworldWalking = false;
      }

      switch (WorldHelper.getCurrentDimension()) {
         case OVERWORLD:
            this._attemptToMoveToIdealNetherCoordinateTimeout.reset();
            if (!this._forceOverworldWalking && !WorldHelper.inRangeXZ(mod.getPlayer(), this.target, this.getOverworldThreshold(mod))) {
               if (!canBuildPortal || !canLightPortal) {
                  if (!this.collectPortalMaterialsIfAbsent) {
                     this.setDebugState("Walking: We don't have portal building materials");
                     return new GetToBlockTask(this.target);
                  }

                  this.setDebugState("Collecting portal building materials");
                  if (!canBuildPortal) {
                     return TaskCatalogue.getItemTask(Items.DIAMOND_PICKAXE, 1);
                  }

                  if (!canLightPortal) {
                     return TaskCatalogue.getItemTask(Items.FLINT_AND_STEEL, 1);
                  }
               }

               return new DefaultGoToDimensionTask(Dimension.NETHER);
            } else {
               this._forceOverworldWalking = true;
               this.setDebugState("Walking: We're close enough to our target");
               if (mod.getBlockScanner().anyFound(Blocks.END_PORTAL_FRAME)) {
                  this.setDebugState("Walking to portal");
                  return new GetToBlockTask(mod.getBlockScanner().getNearestBlock(Blocks.END_PORTAL_FRAME).get());
               } else {
                  return new GetToBlockTask(this.target);
               }
            }
         case NETHER:
            if (!this._forceOverworldWalking) {
               Optional<BlockPos> portalEntrance = mod.getMiscBlockTracker().getLastUsedNetherPortal(Dimension.NETHER);
               if (portalEntrance.isPresent() && !portalEntrance.get().closerToCenterThan(mod.getPlayer().position(), 3.0)) {
                  this._forceOverworldWalking = true;
               }
            }

            if (this._goToOverworldTask.isActive() && !this._goToOverworldTask.isFinished()) {
               this.setDebugState("Going back to overworld");
               return this._goToOverworldTask;
            } else if (mod.getItemStorage().getItemCount(Items.OBSIDIAN) < 10) {
               this.setDebugState("Making sure we can build our portal");
               return TaskCatalogue.getItemTask(Items.OBSIDIAN, 10);
            } else if (!canLightPortal && mod.getEntityTracker().itemDropped(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE)) {
               this.setDebugState("Making sure we can light our portal");
               return new PickupDroppedItemTask(new ItemTarget(Items.FLINT_AND_STEEL, Items.FIRE_CHARGE), true);
            } else {
               if (!WorldHelper.inRangeXZ(mod.getPlayer(), netherTarget, 15.0)
                  || !mod.getClientBaritone().getPathingBehavior().isSafeToCancel()
                  || (mod.getPlayer().getBlockX() != netherTarget.getX() || mod.getPlayer().getBlockZ() != netherTarget.getZ())
                     && !this._attemptToMoveToIdealNetherCoordinateTimeout.elapsed()) {
                  this._attemptToMoveToIdealNetherCoordinateTimeout.reset();
                  this.setDebugState("Traveling to ideal coordinates");
                  return new GetToXZTask(netherTarget.getX(), netherTarget.getZ());
               }

               return this._goToOverworldTask;
            }
         case END:
            this.setDebugState("Why are you running this here?");
            return new DefaultGoToDimensionTask(Dimension.OVERWORLD);
         default:
            throw new NotImplementedException("Unimplemented dimension: " + WorldHelper.getCurrentDimension());
      }
   }

   private int getOverworldThreshold(AltoClef mod) {
      int threshold;
      if (this.threshold == null) {
         threshold = mod.getModSettings().getNetherFastTravelWalkingRange();
      } else {
         threshold = this.threshold;
      }

      threshold = Math.max(152, threshold);
      return Math.max(128, threshold);
   }

   @Override
   protected void onStop(Task interruptTask) {
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof FastTravelTask task)
         ? false
         : task.target.equals(this.target)
            && task.collectPortalMaterialsIfAbsent == this.collectPortalMaterialsIfAbsent
            && Objects.equals(task.threshold, this.threshold);
   }

   @Override
   protected String toDebugString() {
      return "Fast travelling to " + this.target.toShortString();
   }
}

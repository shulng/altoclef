package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.tasks.entity.KillEntitiesTask;
import adris.altoclef.tasksystem.ITaskRequiresGrounded;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import adris.altoclef.util.slots.Slot;
import adris.altoclef.util.time.TimerGame;
import baritone.api.utils.input.Input;
import java.util.Optional;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.phys.Vec3;

public class TimeoutWanderTask extends Task implements ITaskRequiresGrounded {
   private final MovementProgressChecker stuckCheck = new MovementProgressChecker();
   private final float distanceToWander;
   private final MovementProgressChecker progressChecker = new MovementProgressChecker();
   private final boolean increaseRange;
   private final TimerGame timer = new TimerGame(60.0);
   Block[] annoyingBlocks = new Block[]{
      Blocks.VINE,
      Blocks.NETHER_SPROUTS,
      Blocks.CAVE_VINES,
      Blocks.CAVE_VINES_PLANT,
      Blocks.TWISTING_VINES,
      Blocks.TWISTING_VINES_PLANT,
      Blocks.WEEPING_VINES_PLANT,
      Blocks.LADDER,
      Blocks.BIG_DRIPLEAF,
      Blocks.BIG_DRIPLEAF_STEM,
      Blocks.SMALL_DRIPLEAF,
      Blocks.TALL_GRASS,
      Blocks.SHORT_GRASS,
      Blocks.SWEET_BERRY_BUSH
   };
   private Vec3 origin;
   private boolean _forceExplore;
   private Task _unstuckTask = null;
   private int failCounter;
   private double _wanderDistanceExtension;

   public TimeoutWanderTask(float distanceToWander, boolean increaseRange) {
      this.distanceToWander = distanceToWander;
      this.increaseRange = increaseRange;
      this._forceExplore = false;
   }

   public TimeoutWanderTask(float distanceToWander) {
      this(distanceToWander, false);
   }

   public TimeoutWanderTask() {
      this(Float.POSITIVE_INFINITY, false);
   }

   public TimeoutWanderTask(boolean forceExplore) {
      this();
      this._forceExplore = forceExplore;
   }

   private static BlockPos[] generateSides(BlockPos pos) {
      return new BlockPos[]{
         pos.offset(1, 0, 0), pos.offset(-1, 0, 0), pos.offset(0, 0, 1), pos.offset(0, 0, -1), pos.offset(1, 0, -1), pos.offset(1, 0, 1), pos.offset(-1, 0, -1), pos.offset(-1, 0, 1)
      };
   }

   private boolean isAnnoying(AltoClef mod, BlockPos pos) {
      Block[] var3 = this.annoyingBlocks;
      int var4 = var3.length;
      byte var5 = 0;
      if (var5 >= var4) {
         return false;
      }

      Block AnnoyingBlocks = var3[var5];
      return mod.getWorld().getBlockState(pos).getBlock() == AnnoyingBlocks
         || mod.getWorld().getBlockState(pos).getBlock() instanceof DoorBlock
         || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceBlock
         || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceGateBlock
         || mod.getWorld().getBlockState(pos).getBlock() instanceof FlowerBlock;
   }

   public void resetWander() {
      this._wanderDistanceExtension = 0.0;
   }

   private BlockPos stuckInBlock(AltoClef mod) {
      BlockPos p = mod.getPlayer().blockPosition();
      if (this.isAnnoying(mod, p)) {
         return p;
      }

      if (this.isAnnoying(mod, p.above())) {
         return p.above();
      }

      BlockPos[] toCheck = generateSides(p);

      for (BlockPos check : toCheck) {
         if (this.isAnnoying(mod, check)) {
            return check;
         }
      }

      BlockPos[] toCheckHigh = generateSides(p.above());

      for (BlockPos check : toCheckHigh) {
         if (this.isAnnoying(mod, check)) {
            return check;
         }
      }

      return null;
   }

   private Task getFenceUnstuckTask() {
      return new SafeRandomShimmyTask();
   }

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      this.timer.reset();
      mod.getClientBaritone().getPathingBehavior().forceCancel();
      this.origin = mod.getPlayer().position();
      this.progressChecker.reset();
      this.stuckCheck.reset();
      this.failCounter = 0;
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (!cursorStack.isEmpty()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         moveTo.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         }

         Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
         garbage.ifPresent(slot -> mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP));
         mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
      } else {
         StorageHelper.closeScreen();
      }
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getClientBaritone().getPathingBehavior().isPathing()) {
         this.progressChecker.reset();
      }

      if (WorldHelper.isInNetherPortal()) {
         if (!mod.getClientBaritone().getPathingBehavior().isPathing()) {
            this.setDebugState("Getting out from nether portal");
            mod.getInputControls().hold(Input.SNEAK);
            mod.getInputControls().hold(Input.MOVE_FORWARD);
            return null;
         }

         mod.getInputControls().release(Input.SNEAK);
         mod.getInputControls().release(Input.MOVE_BACK);
         mod.getInputControls().release(Input.MOVE_FORWARD);
      } else if (mod.getClientBaritone().getPathingBehavior().isPathing()) {
         mod.getInputControls().release(Input.SNEAK);
         mod.getInputControls().release(Input.MOVE_BACK);
         mod.getInputControls().release(Input.MOVE_FORWARD);
      }

      if (this._unstuckTask != null && this._unstuckTask.isActive() && !this._unstuckTask.isFinished() && this.stuckInBlock(mod) != null) {
         this.setDebugState("Getting unstuck from block.");
         this.stuckCheck.reset();
         mod.getClientBaritone().getCustomGoalProcess().onLostControl();
         mod.getClientBaritone().getExploreProcess().onLostControl();
         return this._unstuckTask;
      }

      if (!this.progressChecker.check(mod) || !this.stuckCheck.check(mod)) {
         for (Entity CloseEntities : mod.getEntityTracker().getCloseEntities()) {
            if (CloseEntities instanceof Mob && CloseEntities.position().closerThan(mod.getPlayer().position(), 1.0)) {
               this.setDebugState("Killing annoying entity.");
               return new KillEntitiesTask(CloseEntities.getClass());
            }
         }

         BlockPos blockStuck = this.stuckInBlock(mod);
         if (blockStuck != null) {
            this.failCounter++;
            this._unstuckTask = this.getFenceUnstuckTask();
            return this._unstuckTask;
         }

         this.stuckCheck.reset();
      }

      this.setDebugState("Exploring.");
      switch (WorldHelper.getCurrentDimension()) {
         case END:
            if (this.timer.getDuration() >= 30.0) {
               this.timer.reset();
            }
            break;
         case OVERWORLD:
         case NETHER:
            if (this.timer.getDuration() >= 30.0) {
            }

            if (this.timer.elapsed()) {
               this.timer.reset();
            }
      }

      if (!mod.getClientBaritone().getExploreProcess().isActive()) {
         mod.getClientBaritone().getExploreProcess().explore((int)this.origin.x(), (int)this.origin.z());
      }

      if (!this.progressChecker.check(mod)) {
         this.progressChecker.reset();
         if (!this._forceExplore) {
            this.failCounter++;
            Debug.logMessage("Failed exploring.");
         }
      }

      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef.getInstance().getClientBaritone().getPathingBehavior().forceCancel();
      if (this.isFinished() && this.increaseRange) {
         this._wanderDistanceExtension = this._wanderDistanceExtension + this.distanceToWander;
         Debug.logMessage("Increased wander range");
      }
   }

   @Override
   public boolean isFinished() {
      if (Float.isInfinite(this.distanceToWander)) {
         return false;
      } else if (this.failCounter > 10) {
         return true;
      } else {
         LocalPlayer player = AltoClef.getInstance().getPlayer();
         if (player != null && player.position() != null && (player.onGround() || player.isInWater())) {
            double sqDist = player.position().distanceToSqr(this.origin);
            double toWander = this.distanceToWander + this._wanderDistanceExtension;
            return sqDist > toWander * toWander;
         } else {
            return false;
         }
      }
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof TimeoutWanderTask task) {
         return !Float.isInfinite(task.distanceToWander) && !Float.isInfinite(this.distanceToWander)
            ? Math.abs(task.distanceToWander - this.distanceToWander) < 0.5F
            : Float.isInfinite(task.distanceToWander) == Float.isInfinite(this.distanceToWander);
      } else {
         return false;
      }
   }

   @Override
   protected String toDebugString() {
      return "Wander for " + (this.distanceToWander + this._wanderDistanceExtension) + " blocks";
   }
}

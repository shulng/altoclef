package adris.altoclef.tasks.construction;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.tasks.movement.RunAwayFromPositionTask;
import adris.altoclef.tasks.movement.SafeRandomShimmyTask;
import adris.altoclef.tasksystem.ITaskRequiresGrounded;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import adris.altoclef.util.slots.Slot;
import adris.altoclef.util.time.TimerGame;
import baritone.api.pathing.goals.Goal;
import baritone.api.pathing.goals.GoalBlock;
import baritone.api.pathing.goals.GoalNear;
import baritone.api.utils.Rotation;
import baritone.api.utils.input.Input;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.illager.Pillager;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerBlock;
import net.minecraft.world.level.block.state.BlockState;

public class DestroyBlockTask extends Task implements ITaskRequiresGrounded {
   private final MovementProgressChecker stuckCheck = new MovementProgressChecker();
   private final MovementProgressChecker _moveChecker = new MovementProgressChecker(8.0, 0.1, 3.0, 0.001, 1);
   private final TimerGame shimmyTimer = new TimerGame(5.0);
   private final BlockPos pos;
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
   private Task unstuckTask = null;
   private boolean isMining;
   private boolean abandoned;

   public DestroyBlockTask(BlockPos pos) {
      this.pos = pos;
   }

   private static BlockPos[] generateSides(BlockPos pos) {
      int x = pos.getX();
      int y = pos.getY();
      int z = pos.getZ();
      Debug.logInternal("x = " + x);
      Debug.logInternal("y = " + y);
      Debug.logInternal("z = " + z);
      return new BlockPos[]{
         new BlockPos(x + 1, y, z),
         new BlockPos(x - 1, y, z),
         new BlockPos(x, y, z + 1),
         new BlockPos(x, y, z - 1),
         new BlockPos(x + 1, y, z - 1),
         new BlockPos(x + 1, y, z + 1),
         new BlockPos(x - 1, y, z - 1),
         new BlockPos(x - 1, y, z + 1)
      };
   }

   private boolean isAnnoying(AltoClef mod, BlockPos pos) {
      for (Block annoyingBlock : this.annoyingBlocks) {
         boolean isAnnoying = mod.getWorld().getBlockState(pos).getBlock() == annoyingBlock
            || mod.getWorld().getBlockState(pos).getBlock() instanceof DoorBlock
            || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceBlock
            || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceGateBlock
            || mod.getWorld().getBlockState(pos).getBlock() instanceof FlowerBlock;
         if (isAnnoying) {
            Debug.logInternal("Block at position " + pos + " is annoying.");
            return true;
         }
      }

      Debug.logInternal("Block at position " + pos + " is not annoying.");
      return false;
   }

   private BlockPos stuckInBlock(AltoClef mod) {
      BlockPos playerPos = mod.getPlayer().blockPosition();
      BlockPos[] toCheck = generateSides(playerPos);
      BlockPos[] toCheckHigh = generateSides(playerPos.above());
      if (this.isAnnoying(mod, playerPos)) {
         Debug.logInternal("Player position is annoying: " + playerPos);
         return playerPos;
      }

      if (this.isAnnoying(mod, playerPos.above())) {
         Debug.logInternal("Player position (up) is annoying: " + playerPos.above());
         return playerPos.above();
      }

      for (BlockPos check : toCheck) {
         if (this.isAnnoying(mod, check)) {
            Debug.logInternal("Block position is annoying: " + check);
            return check;
         }
      }

      for (BlockPos check : toCheckHigh) {
         if (this.isAnnoying(mod, check)) {
            Debug.logInternal("Block position (up) is annoying: " + check);
            return check;
         }
      }

      Debug.logInternal("No annoying block positions found.");
      return null;
   }

   private Task getFenceUnstuckTask() {
      Debug.logInternal("Entering getFenceUnstuckTask");
      Task task = this.createSafeRandomShimmyTask();
      Debug.logInternal("Exiting getFenceUnstuckTask");
      return task;
   }

   private Task createSafeRandomShimmyTask() {
      Task task = new SafeRandomShimmyTask();
      Debug.logInternal("Created SafeRandomShimmyTask: " + task);
      return task;
   }

   @Override
   protected void onStart() {
      AltoClef mod = AltoClef.getInstance();
      mod.getClientBaritone().getPathingBehavior().forceCancel();
      this._moveChecker.reset();
      this.stuckCheck.reset();
      this.shimmyTimer.reset();
      this.abandoned = false;
      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      Debug.logInternal("Cursor stack: " + cursorStack);
      if (!cursorStack.isEmpty()) {
         Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
         Debug.logInternal("Move to slot: " + moveTo);
         moveTo.ifPresent(slot -> {
            mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP);
            Debug.logInternal("Clicked slot: " + slot);
         });
         if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
            mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
            Debug.logInternal("Clicked undefined slot");
         }

         Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
         Debug.logInternal("Garbage slot: " + garbage);
         garbage.ifPresent(slot -> {
            mod.getSlotHandler().clickSlot(slot, 0, ContainerInput.PICKUP);
            Debug.logInternal("Clicked slot: " + slot);
         });
         mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
         Debug.logInternal("Clicked undefined slot");
      } else {
         StorageHelper.closeScreen();
         Debug.logInternal("Closed screen");
      }
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (this.abandoned) {
         return null;
      }

      if (mod.getWorld().getBlockState(this.pos).getBlock() == Blocks.WOOL.white()) {
         for (Entity entity : mod.getWorld().entitiesForRendering()) {
            if (entity instanceof Pillager && this.pos.closerToCenterThan(entity.position(), 144.0)) {
               Debug.logMessage("Blacklisting pillager wool.");
               mod.getBlockScanner().requestBlockUnreachable(this.pos, 0);
            }
         }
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

      if (this.unstuckTask != null && this.unstuckTask.isActive() && !this.unstuckTask.isFinished()) {
         BlockPos stuckBlock = this.stuckInBlock(mod);
         if (stuckBlock != null) {
            if (this.shimmyTimer.elapsed()) {
               this.abandonTarget(mod, "could not escape annoying block");
               return null;
            }

            this.setDebugState("Getting unstuck from block.");
            this.stuckCheck.reset();
            mod.getClientBaritone().getCustomGoalProcess().onLostControl();
            mod.getClientBaritone().getExploreProcess().onLostControl();
            return this.unstuckTask;
         }
      }

      boolean moveProgress = this._moveChecker.check(mod, this.pos);
      boolean notStuck = this.stuckCheck.check(mod, this.pos);
      if (!moveProgress || !notStuck) {
         BlockPos blockStuck = this.stuckInBlock(mod);
         if (blockStuck != null) {
            this.unstuckTask = this.getFenceUnstuckTask();
            this.shimmyTimer.reset();
            return this.unstuckTask;
         }

         this.stuckCheck.reset();
         if (!moveProgress) {
            this.abandonTarget(mod, "movement or target mining progress timed out");
            return null;
         }
      }

      if (!WorldHelper.isSolidBlock(this.pos.above())
         && mod.getPlayer().position().y > this.pos.getY()
         && this.pos.closerToCenterThan(mod.getPlayer().onGround() ? mod.getPlayer().position() : mod.getPlayer().position().add(0.0, -1.0, 0.0), 0.89)
         && WorldHelper.dangerousToBreakIfRightAbove(this.pos)) {
         this.setDebugState("It's dangerous to break as we're right above it, moving away and trying again.");
         return new RunAwayFromPositionTask(3.0, this.pos.getY(), this.pos);
      }

      Optional<Rotation> reach = LookHelper.getReach(this.pos);
      if (reach.isPresent()
         && (mod.getPlayer().isInWater() || mod.getPlayer().onGround())
         && !mod.getFoodChain().needsToEat()
         && !WorldHelper.isInNetherPortal()
         && mod.getClientBaritone().getPathingBehavior().isSafeToCancel()) {
         this.setDebugState("Block in range, mining...");
         this.stuckCheck.reset();
         this.isMining = true;
         mod.getInputControls().release(Input.SNEAK);
         mod.getInputControls().release(Input.MOVE_BACK);
         mod.getInputControls().release(Input.MOVE_FORWARD);
         mod.getClientBaritone().getCustomGoalProcess().onLostControl();
         mod.getClientBaritone().getBuilderProcess().onLostControl();
         if (!LookHelper.isLookingAt(mod, reach.get())) {
            LookHelper.lookAt(reach.get());
         }

         mod.getClientBaritone().getInputOverrideHandler().setInputForceState(Input.CLICK_LEFT, true);
      } else {
         this.setDebugState("Getting to block...");
         mod.getInputControls().release(Input.CLICK_LEFT);
         this.isMining = false;

         boolean isCloseToMoveBack = this.pos.closerToCenterThan(mod.getPlayer().position(), 2.0);
         if (isCloseToMoveBack) {
            if (!mod.getClientBaritone().getPathingBehavior().isPathing() && !mod.getPlayer().isInWater() && !mod.getFoodChain().needsToEat()) {
               mod.getInputControls().hold(Input.MOVE_BACK);
               mod.getInputControls().hold(Input.SNEAK);
            } else {
               mod.getInputControls().release(Input.MOVE_BACK);
               mod.getInputControls().release(Input.SNEAK);
            }
         }

         if (!mod.getClientBaritone().getCustomGoalProcess().isActive()) {
            mod.getClientBaritone().getBuilderProcess().onLostControl();
            mod.getClientBaritone()
               .getCustomGoalProcess()
               .setGoalAndPath(
                  (Goal)(mod.getWorld().getBlockState(this.pos.above()).getBlock() == Blocks.SNOW ? new GoalBlock(this.pos) : new GoalNear(this.pos, 1))
               );
         }
      }

      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef mod = AltoClef.getInstance();
      mod.getClientBaritone().getPathingBehavior().forceCancel();
      if (AltoClef.inGame()) {
         mod.getClientBaritone().getInputOverrideHandler().setInputForceState(Input.CLICK_LEFT, false);
         mod.getInputControls().release(Input.CLICK_LEFT);
         mod.getInputControls().release(Input.SNEAK);
         mod.getInputControls().release(Input.MOVE_BACK);
         mod.getInputControls().release(Input.MOVE_FORWARD);
         Debug.logInternal("onStop method called");
         Debug.logInternal("Baritone pathing cancelled");
         if (!AltoClef.inGame()) {
            Debug.logInternal("Not in game");
         }

         Debug.logInternal("Left click input force state set to false");
         Debug.logInternal("Released sneak input control");
         Debug.logInternal("Released move back input control");
         Debug.logInternal("Released move forward input control");
      }
   }

   @Override
   public boolean isFinished() {
      BlockState blockState = AltoClef.getInstance().getWorld().getBlockState(this.pos);
      boolean isAir = blockState.isAir();
      Debug.logInternal("Block at position " + this.pos + " is air: " + isAir);
      return this.abandoned || isAir;
   }

   private void abandonTarget(AltoClef mod, String reason) {
      if (this.abandoned) {
         return;
      }

      this.abandoned = true;
      Debug.logMessage("Giving up on block at " + this.pos.toShortString() + " (" + reason + "). Marking it unreachable.");
      mod.getClientBaritone().getPathingBehavior().forceCancel();
      mod.getClientBaritone().getInputOverrideHandler().setInputForceState(Input.CLICK_LEFT, false);
      mod.getInputControls().release(Input.CLICK_LEFT);
      mod.getBlockScanner().requestBlockUnreachable(this.pos, 0);
   }

   @Override
   protected boolean isEqual(Task other) {
      boolean isSame = false;
      if (other instanceof DestroyBlockTask destroyBlockTask && destroyBlockTask.pos.equals(this.pos)) {
         isSame = true;
      }

      Debug.logInternal("isEqual result: " + isSame);
      return isSame;
   }

   @Override
   protected String toDebugString() {
      return "Destroy block at " + this.pos.toShortString();
   }
}

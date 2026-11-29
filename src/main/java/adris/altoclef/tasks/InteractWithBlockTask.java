package adris.altoclef.tasks;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.TaskCatalogue;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.tasks.movement.SafeRandomShimmyTask;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.ItemTarget;
import adris.altoclef.util.baritone.GoalAnd;
import adris.altoclef.util.baritone.GoalBlockSide;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import adris.altoclef.util.slots.Slot;
import adris.altoclef.util.time.TimerGame;
import baritone.api.pathing.goals.Goal;
import baritone.api.pathing.goals.GoalNear;
import baritone.api.pathing.goals.GoalTwoBlocks;
import baritone.api.process.ICustomGoalProcess;
import baritone.api.utils.Rotation;
import baritone.api.utils.input.Input;
import java.util.Objects;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerBlock;

public class InteractWithBlockTask extends Task {
   private final MovementProgressChecker moveChecker = new MovementProgressChecker();
   private final MovementProgressChecker stuckCheck = new MovementProgressChecker();
   private final ItemTarget toUse;
   private final Direction direction;
   private final BlockPos target;
   private final boolean walkInto;
   private final Vec3i interactOffset;
   private final Input interactInput;
   private final boolean shiftClick;
   private final TimerGame clickTimer = new TimerGame(5.0);
   private final TimeoutWanderTask wanderTask = new TimeoutWanderTask(5.0F, true);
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
   private InteractWithBlockTask.ClickResponse cachedClickStatus = InteractWithBlockTask.ClickResponse.CANT_REACH;
   private int waitingForClickTicks = 0;

   public InteractWithBlockTask(
      ItemTarget toUse, Direction direction, BlockPos target, Input interactInput, boolean walkInto, Vec3i interactOffset, boolean shiftClick
   ) {
      this.toUse = toUse;
      this.direction = direction;
      this.target = target;
      this.interactInput = interactInput;
      this.walkInto = walkInto;
      this.interactOffset = interactOffset;
      this.shiftClick = shiftClick;
   }

   public InteractWithBlockTask(ItemTarget toUse, Direction direction, BlockPos target, Input interactInput, boolean walkInto, boolean shiftClick) {
      this(toUse, direction, target, interactInput, walkInto, Vec3i.ZERO, shiftClick);
   }

   public InteractWithBlockTask(ItemTarget toUse, Direction direction, BlockPos target, boolean walkInto) {
      this(toUse, direction, target, Input.CLICK_RIGHT, walkInto, true);
   }

   public InteractWithBlockTask(ItemTarget toUse, BlockPos target, boolean walkInto, Vec3i interactOffset) {
      this(toUse, null, target, Input.CLICK_RIGHT, walkInto, interactOffset, true);
   }

   public InteractWithBlockTask(ItemTarget toUse, BlockPos target, boolean walkInto) {
      this(toUse, target, walkInto, Vec3i.ZERO);
   }

   public InteractWithBlockTask(ItemTarget toUse, BlockPos target) {
      this(toUse, target, false);
   }

   public InteractWithBlockTask(
      Item toUse, Direction direction, BlockPos target, Input interactInput, boolean walkInto, Vec3i interactOffset, boolean shiftClick
   ) {
      this(new ItemTarget(toUse, 1), direction, target, interactInput, walkInto, interactOffset, shiftClick);
   }

   public InteractWithBlockTask(Item toUse, Direction direction, BlockPos target, Input interactInput, boolean walkInto, boolean shiftClick) {
      this(new ItemTarget(toUse, 1), direction, target, interactInput, walkInto, shiftClick);
   }

   public InteractWithBlockTask(Item toUse, Direction direction, BlockPos target, boolean walkInto) {
      this(new ItemTarget(toUse, 1), direction, target, walkInto);
   }

   public InteractWithBlockTask(Item toUse, Direction direction, BlockPos target) {
      this(new ItemTarget(toUse, 1), direction, target, Input.CLICK_RIGHT, false, false);
   }

   public InteractWithBlockTask(Item toUse, BlockPos target, boolean walkInto, Vec3i interactOffset) {
      this(new ItemTarget(toUse, 1), target, walkInto, interactOffset);
   }

   public InteractWithBlockTask(Item toUse, Direction direction, BlockPos target, Vec3i interactOffset) {
      this(new ItemTarget(toUse, 1), direction, target, Input.CLICK_RIGHT, false, interactOffset, false);
   }

   public InteractWithBlockTask(Item toUse, BlockPos target, Vec3i interactOffset) {
      this(new ItemTarget(toUse, 1), null, target, Input.CLICK_RIGHT, false, interactOffset, false);
   }

   public InteractWithBlockTask(Item toUse, BlockPos target, boolean walkInto) {
      this(new ItemTarget(toUse, 1), target, walkInto);
   }

   public InteractWithBlockTask(Item toUse, BlockPos target) {
      this(new ItemTarget(toUse, 1), target);
   }

   public InteractWithBlockTask(BlockPos target, boolean shiftClick) {
      this(ItemTarget.EMPTY, null, target, Input.CLICK_RIGHT, false, shiftClick);
   }

   public InteractWithBlockTask(BlockPos target) {
      this(ItemTarget.EMPTY, null, target, Input.CLICK_RIGHT, false, false);
   }

   private static BlockPos[] generateSides(BlockPos pos) {
      return new BlockPos[]{
         pos.offset(1, 0, 0), pos.offset(-1, 0, 0), pos.offset(0, 0, 1), pos.offset(0, 0, -1), pos.offset(1, 0, -1), pos.offset(1, 0, 1), pos.offset(-1, 0, -1), pos.offset(-1, 0, 1)
      };
   }

   private static Goal createGoalForInteract(BlockPos target, int reachDistance, Direction interactSide, Vec3i interactOffset, boolean walkInto) {
      boolean sideMatters = interactSide != null;
      if (sideMatters) {
         Vec3i offs = interactSide.getStep();
         if (offs.getY() == -1) {
            offs = offs.below();
         }

         target = target.offset(offs);
      }

      if (walkInto) {
         return new GoalTwoBlocks(target);
      } else if (sideMatters) {
         Goal sideGoal = new GoalBlockSide(target, interactSide, 1.0);
         return new GoalAnd(sideGoal, new GoalNear(target.offset(interactOffset), reachDistance));
      } else {
         return new GoalTwoBlocks(target.above());
      }
   }

   private boolean isAnnoying(AltoClef mod, BlockPos pos) {
      if (this.annoyingBlocks != null) {
         Block[] var3 = this.annoyingBlocks;
         int var4 = var3.length;
         byte var5 = 0;
         if (var5 < var4) {
            Block AnnoyingBlocks = var3[var5];
            return mod.getWorld().getBlockState(pos).getBlock() == AnnoyingBlocks
               || mod.getWorld().getBlockState(pos).getBlock() instanceof DoorBlock
               || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceBlock
               || mod.getWorld().getBlockState(pos).getBlock() instanceof FenceGateBlock
               || mod.getWorld().getBlockState(pos).getBlock() instanceof FlowerBlock;
         }
      }

      return false;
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
      AltoClef.getInstance().getClientBaritone().getPathingBehavior().forceCancel();
      this.moveChecker.reset();
      this.stuckCheck.reset();
      this.wanderTask.resetWander();
      this.clickTimer.reset();
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getClientBaritone().getPathingBehavior().isPathing()) {
         this.moveChecker.reset();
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

      if (this.unstuckTask != null && this.unstuckTask.isActive() && !this.unstuckTask.isFinished() && this.stuckInBlock(mod) != null) {
         this.setDebugState("Getting unstuck from block.");
         this.stuckCheck.reset();
         mod.getClientBaritone().getCustomGoalProcess().onLostControl();
         mod.getClientBaritone().getExploreProcess().onLostControl();
         return this.unstuckTask;
      }

      if (!this.moveChecker.check(mod) || !this.stuckCheck.check(mod)) {
         BlockPos blockStuck = this.stuckInBlock(mod);
         if (blockStuck != null) {
            this.unstuckTask = this.getFenceUnstuckTask();
            return this.unstuckTask;
         }

         this.stuckCheck.reset();
      }

      this.cachedClickStatus = InteractWithBlockTask.ClickResponse.CANT_REACH;
      if (!ItemTarget.nullOrEmpty(this.toUse) && !StorageHelper.itemTargetsMet(mod, this.toUse)) {
         this.moveChecker.reset();
         this.clickTimer.reset();
         return TaskCatalogue.getItemTask(this.toUse);
      }

      if (this.wanderTask.isActive() && !this.wanderTask.isFinished()) {
         this.moveChecker.reset();
         this.clickTimer.reset();
         return this.wanderTask;
      }

      if (!this.moveChecker.check(mod)) {
         Debug.logMessage("Failed, blacklisting and wandering.");
         mod.getBlockScanner().requestBlockUnreachable(this.target);
         return this.wanderTask;
      }

      int reachDistance = 0;
      Goal moveGoal = createGoalForInteract(this.target, reachDistance, this.direction, this.interactOffset, this.walkInto);
      ICustomGoalProcess proc = mod.getClientBaritone().getCustomGoalProcess();
      this.cachedClickStatus = this.rightClick(mod);
      switch ((InteractWithBlockTask.ClickResponse)Objects.requireNonNull(this.cachedClickStatus)) {
         case CANT_REACH:
            this.setDebugState("Getting to our goal");
            if (!proc.isActive()) {
               proc.setGoalAndPath(moveGoal);
            }

            this.clickTimer.reset();
            break;
         case WAIT_FOR_CLICK:
            this.setDebugState("Waiting for click");
            if (proc.isActive()) {
               proc.onLostControl();
            }

            this.clickTimer.reset();
            this.waitingForClickTicks++;
            if (this.waitingForClickTicks % 25 == 0 && this.shiftClick) {
               mod.getInputControls().hold(Input.SNEAK);
               mod.log("trying to press shift");
            }

            if (this.waitingForClickTicks > 200) {
               mod.log("trying to wander");
               this.waitingForClickTicks = 0;
               return this.wanderTask;
            }
            break;
         case CLICK_ATTEMPTED:
            this.setDebugState("Clicking.");
            if (proc.isActive()) {
               proc.onLostControl();
            }

            if (this.clickTimer.elapsed()) {
               this.clickTimer.reset();
               return this.wanderTask;
            }
      }

      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef mod = AltoClef.getInstance();
      mod.getClientBaritone().getPathingBehavior().forceCancel();
      mod.getInputControls().release(Input.SNEAK);
   }

   @Override
   public boolean isFinished() {
      return false;
   }

   @Override
   protected boolean isEqual(Task other) {
      if (other instanceof InteractWithBlockTask task) {
         if (task.direction == null != (this.direction == null)) {
            return false;
         } else if (task.direction != null && !task.direction.equals(this.direction)) {
            return false;
         } else if (task.toUse == null != (this.toUse == null)) {
            return false;
         } else if (task.toUse != null && !task.toUse.equals(this.toUse)) {
            return false;
         } else if (!task.target.equals(this.target)) {
            return false;
         } else {
            return !task.interactInput.equals(this.interactInput) ? false : task.walkInto == this.walkInto;
         }
      } else {
         return false;
      }
   }

   @Override
   protected String toDebugString() {
      return "Interact using " + this.toUse + " at " + this.target + " dir " + this.direction;
   }

   public InteractWithBlockTask.ClickResponse getClickStatus() {
      return this.cachedClickStatus;
   }

   private InteractWithBlockTask.ClickResponse rightClick(AltoClef mod) {
      if (!mod.getExtraBaritoneSettings().isInteractionPaused() && !mod.getFoodChain().needsToEat() && !mod.getPlayer().isBlocking()) {
         if (!StorageHelper.isPlayerInventoryOpen()) {
            ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
            if (!cursorStack.isEmpty()) {
               Optional<Slot> moveTo = mod.getItemStorage().getSlotThatCanFitInPlayerInventory(cursorStack, false);
               if (moveTo.isPresent()) {
                  mod.getSlotHandler().clickSlot(moveTo.get(), 0, ContainerInput.PICKUP);
                  return InteractWithBlockTask.ClickResponse.WAIT_FOR_CLICK;
               }

               if (ItemHelper.canThrowAwayStack(mod, cursorStack)) {
                  mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
                  return InteractWithBlockTask.ClickResponse.WAIT_FOR_CLICK;
               }

               Optional<Slot> garbage = StorageHelper.getGarbageSlot(mod);
               if (garbage.isPresent()) {
                  mod.getSlotHandler().clickSlot(garbage.get(), 0, ContainerInput.PICKUP);
                  return InteractWithBlockTask.ClickResponse.WAIT_FOR_CLICK;
               }

               mod.getSlotHandler().clickSlot(Slot.UNDEFINED, 0, ContainerInput.PICKUP);
               return InteractWithBlockTask.ClickResponse.WAIT_FOR_CLICK;
            }

            StorageHelper.closeScreen();
         }

         Optional<Rotation> reachable = this.getCurrentReach();
         if (reachable.isPresent()) {
            if (LookHelper.isLookingAt(mod, this.target)) {
               if (this.toUse != null) {
                  mod.getSlotHandler().forceEquipItem(this.toUse, false);
               } else {
                  mod.getSlotHandler().forceDeequipRightClickableItem();
               }

               mod.getInputControls().tryPress(this.interactInput);
               if (mod.getInputControls().isHeldDown(this.interactInput)) {
                  if (this.shiftClick) {
                     mod.getInputControls().hold(Input.SNEAK);
                  }

                  return InteractWithBlockTask.ClickResponse.CLICK_ATTEMPTED;
               }
            } else {
               LookHelper.lookAt(reachable.get());
            }

            return InteractWithBlockTask.ClickResponse.WAIT_FOR_CLICK;
         } else {
            if (this.shiftClick) {
               mod.getInputControls().release(Input.SNEAK);
            }

            return InteractWithBlockTask.ClickResponse.CANT_REACH;
         }
      } else {
         return InteractWithBlockTask.ClickResponse.WAIT_FOR_CLICK;
      }
   }

   public Optional<Rotation> getCurrentReach() {
      return LookHelper.getReach(this.target, this.direction);
   }

   public enum ClickResponse {
      CANT_REACH,
      WAIT_FOR_CLICK,
      CLICK_ATTEMPTED;
   }
}

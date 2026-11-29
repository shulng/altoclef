package adris.altoclef.tasks.movement;

import adris.altoclef.AltoClef;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.tasksystem.ITaskRequiresGrounded;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.baritone.GoalFollowEntity;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import baritone.api.utils.input.Input;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.FlowerBlock;

public class GetToEntityTask extends Task implements ITaskRequiresGrounded {
   private final MovementProgressChecker stuckCheck = new MovementProgressChecker();
   private final MovementProgressChecker _progress = new MovementProgressChecker();
   private final TimeoutWanderTask _wanderTask = new TimeoutWanderTask(5.0F);
   private final Entity _entity;
   private final double _closeEnoughDistance;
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
   private Task _unstuckTask = null;

   public GetToEntityTask(Entity entity, double closeEnoughDistance) {
      this._entity = entity;
      this._closeEnoughDistance = closeEnoughDistance;
   }

   public GetToEntityTask(Entity entity) {
      this(entity, 1.0);
   }

   private static BlockPos[] generateSides(BlockPos pos) {
      return new BlockPos[]{
         pos.offset(1, 0, 0), pos.offset(-1, 0, 0), pos.offset(0, 0, 1), pos.offset(0, 0, -1), pos.offset(1, 0, -1), pos.offset(1, 0, 1), pos.offset(-1, 0, -1), pos.offset(-1, 0, 1)
      };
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
      this._progress.reset();
      this.stuckCheck.reset();
      this._wanderTask.resetWander();
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getClientBaritone().getPathingBehavior().isPathing()) {
         this._progress.reset();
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

      if (!this._progress.check(mod) || !this.stuckCheck.check(mod)) {
         BlockPos blockStuck = this.stuckInBlock(mod);
         if (blockStuck != null) {
            this._unstuckTask = this.getFenceUnstuckTask();
            return this._unstuckTask;
         }

         this.stuckCheck.reset();
      }

      if (this._wanderTask.isActive() && !this._wanderTask.isFinished()) {
         this._progress.reset();
         this.setDebugState("Failed to get to target, wandering for a bit.");
         return this._wanderTask;
      }

      if (!mod.getClientBaritone().getCustomGoalProcess().isActive()) {
         mod.getClientBaritone().getCustomGoalProcess().setGoalAndPath(new GoalFollowEntity(this._entity, this._closeEnoughDistance));
      }

      if (mod.getPlayer().closerThan(this._entity, this._closeEnoughDistance)) {
         this._progress.reset();
      }

      if (!this._progress.check(mod)) {
         return this._wanderTask;
      }

      this.setDebugState("Going to entity");
      return null;
   }

   @Override
   protected void onStop(Task interruptTask) {
      AltoClef.getInstance().getClientBaritone().getPathingBehavior().forceCancel();
   }

   @Override
   protected boolean isEqual(Task other) {
      return !(other instanceof GetToEntityTask task)
         ? false
         : task._entity.equals(this._entity) && Math.abs(task._closeEnoughDistance - this._closeEnoughDistance) < 0.1;
   }

   @Override
   protected String toDebugString() {
      return "Approach entity " + this._entity.getType().getDescriptionId();
   }
}

package adris.altoclef.tasks.construction;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.Subscription;
import adris.altoclef.eventbus.events.BlockPlaceEvent;
import adris.altoclef.multiversion.blockpos.BlockPosVer;
import adris.altoclef.tasks.movement.TimeoutWanderTask;
import adris.altoclef.tasksystem.Task;
import adris.altoclef.util.helpers.ItemHelper;
import adris.altoclef.util.helpers.LookHelper;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.progresscheck.MovementProgressChecker;
import adris.altoclef.util.time.TimerGame;
import baritone.api.utils.IPlayerContext;
import baritone.api.utils.input.Input;
import baritone.pathing.movement.MovementHelper;
import java.util.Arrays;
import java.util.function.Predicate;
import net.minecraft.client.Minecraft;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.SwingAnimation;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.HitResult.Type;
import org.apache.commons.lang3.ArrayUtils;

public class PlaceBlockNearbyTask extends Task {
   private final Block[] toPlace;
   private final MovementProgressChecker progressChecker = new MovementProgressChecker();
   private final TimeoutWanderTask wander = new TimeoutWanderTask(5.0F);
   private final TimerGame _randomlookTimer = new TimerGame(0.25);
   private final Predicate<BlockPos> _canPlaceHere;
   private BlockPos justPlaced;
   private BlockPos tryPlace;
   private Subscription<BlockPlaceEvent> _onBlockPlaced;

   public PlaceBlockNearbyTask(Predicate<BlockPos> canPlaceHere, Block... toPlace) {
      this.toPlace = toPlace;
      this._canPlaceHere = canPlaceHere;
   }

   public PlaceBlockNearbyTask(Block... toPlace) {
      this(blockPos -> true, toPlace);
   }

   @Override
   protected void onStart() {
      this.progressChecker.reset();
      AltoClef.getInstance().getClientBaritone().getInputOverrideHandler().setInputForceState(Input.CLICK_RIGHT, false);
      this._onBlockPlaced = EventBus.subscribe(BlockPlaceEvent.class, evt -> {
         if (ArrayUtils.contains(this.toPlace, evt.blockState.getBlock())) {
            this.stopPlacing();
         }
      });
   }

   @Override
   protected Task onTick() {
      AltoClef mod = AltoClef.getInstance();
      if (mod.getClientBaritone().getPathingBehavior().isPathing()) {
         this.progressChecker.reset();
      }

      ItemStack cursorStack = StorageHelper.getItemStackInCursorSlot();
      if (cursorStack.isEmpty()) {
         StorageHelper.closeScreen();
      }

      BlockPos current = this.getCurrentlyLookingBlockPlace(mod);
      if (current != null && this._canPlaceHere.test(current)) {
         this.setDebugState("Placing since we can...");
         if (mod.getSlotHandler().forceEquipItem(ItemHelper.blocksToItems(this.toPlace)) && this.place(mod, current)) {
            return null;
         }
      }

      if (this.wander.isActive() && !this.wander.isFinished()) {
         this.setDebugState("Wandering, will try to place again later.");
         this.progressChecker.reset();
         return this.wander;
      }

      if (!this.progressChecker.check(mod)) {
         Debug.logMessage("Failed placing, wandering and trying again.");
         LookHelper.randomOrientation();
         if (this.tryPlace != null) {
            mod.getBlockScanner().requestBlockUnreachable(this.tryPlace);
            this.tryPlace = null;
         }

         return this.wander;
      } else {
         if (this.tryPlace == null || !WorldHelper.canReach(this.tryPlace)) {
            this.tryPlace = this.locateClosePlacePos(mod);
         }

         if (this.tryPlace != null) {
            this.setDebugState("Trying to place at " + this.tryPlace);
            this.justPlaced = this.tryPlace;
            return new PlaceBlockTask(this.tryPlace, this.toPlace);
         }

         if (this._randomlookTimer.elapsed()) {
            this._randomlookTimer.reset();
            LookHelper.randomOrientation();
         }

         this.setDebugState("Wandering until we randomly place or find a good place spot.");
         return new TimeoutWanderTask();
      }
   }

   @Override
   protected void onStop(Task interruptTask) {
      this.stopPlacing();
      EventBus.unsubscribe(this._onBlockPlaced);
   }

   @Override
   protected boolean isEqual(Task other) {
      return other instanceof PlaceBlockNearbyTask task ? Arrays.equals(task.toPlace, this.toPlace) : false;
   }

   @Override
   protected String toDebugString() {
      return "Place " + Arrays.toString(this.toPlace) + " nearby";
   }

   @Override
   public boolean isFinished() {
      return this.justPlaced != null && ArrayUtils.contains(this.toPlace, AltoClef.getInstance().getWorld().getBlockState(this.justPlaced).getBlock());
   }

   public BlockPos getPlaced() {
      return this.justPlaced;
   }

   private BlockPos getCurrentlyLookingBlockPlace(AltoClef mod) {
      if (Minecraft.getInstance().hitResult instanceof BlockHitResult bhit) {
         BlockPos bpos = bhit.getBlockPos();
         IPlayerContext ctx = mod.getClientBaritone().getPlayerContext();
         if (MovementHelper.canPlaceAgainst(ctx, bpos)) {
            BlockPos placePos = bhit.getBlockPos().offset(bhit.getDirection().getStep());
            if (WorldHelper.isInsidePlayer(placePos)) {
               return null;
            }

            if (WorldHelper.canPlace(placePos)) {
               return placePos;
            }
         }
      }

      return null;
   }

   private boolean blockEquipped() {
      return StorageHelper.isEquipped(ItemHelper.blocksToItems(this.toPlace));
   }

   private boolean place(AltoClef mod, BlockPos targetPlace) {
      if (!mod.getExtraBaritoneSettings().isInteractionPaused() && this.blockEquipped()) {
         mod.getInputControls().hold(Input.SNEAK);
         HitResult mouseOver = Minecraft.getInstance().hitResult;
         if (mouseOver != null && mouseOver.getType() == Type.BLOCK) {
            InteractionHand hand = InteractionHand.MAIN_HAND;
            assert Minecraft.getInstance().gameMode != null;
            if (Minecraft.getInstance().gameMode.useItemOn(mod.getPlayer(), hand, (BlockHitResult)mouseOver) == InteractionResult.SUCCESS
               && mod.getPlayer().isCrouching()) {
               mod.getPlayer().swing(hand, SwingAnimation.DEFAULT, false);
               this.justPlaced = targetPlace;
               Debug.logMessage("PRESSED");
               return true;
            } else {
               return true;
            }
         } else {
            return false;
         }
      } else {
         return false;
      }
   }

   private void stopPlacing() {
      AltoClef.getInstance().getInputControls().release(Input.SNEAK);
      AltoClef.getInstance().getClientBaritone().getBuilderProcess().onLostControl();
   }

   private BlockPos locateClosePlacePos(AltoClef mod) {
      int range = 7;
      BlockPos best = null;
      double smallestScore = Double.POSITIVE_INFINITY;
      BlockPos start = mod.getPlayer().blockPosition().offset(-range, -range, -range);
      BlockPos end = mod.getPlayer().blockPosition().offset(range, range, range);

      for (BlockPos blockPos : WorldHelper.scanRegion(start, end)) {
         boolean solid = WorldHelper.isSolidBlock(blockPos);
         boolean inside = WorldHelper.isInsidePlayer(blockPos);
         if ((!solid || WorldHelper.canBreak(blockPos))
            && this._canPlaceHere.test(blockPos)
            && WorldHelper.canReach(blockPos)
            && WorldHelper.canPlace(blockPos)) {
            boolean hasBelow = WorldHelper.isSolidBlock(blockPos.below());
            double distSq = BlockPosVer.getSquaredDistance(blockPos, mod.getPlayer().position());
            double score = distSq + (solid ? 4 : 0) + (hasBelow ? 0 : 10) + (inside ? 3 : 0);
            if (score < smallestScore) {
               best = blockPos;
               smallestScore = score;
            }
         }
      }

      return best;
   }
}

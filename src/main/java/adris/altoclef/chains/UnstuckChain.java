package adris.altoclef.chains;

import adris.altoclef.AltoClef;
import adris.altoclef.Debug;
import adris.altoclef.multiversion.entity.PlayerVer;
import adris.altoclef.multiversion.versionedfields.Blocks;
import adris.altoclef.tasks.construction.DestroyBlockTask;
import adris.altoclef.tasks.movement.GetOutOfWaterTask;
import adris.altoclef.tasks.movement.SafeRandomShimmyTask;
import adris.altoclef.tasksystem.TaskRunner;
import adris.altoclef.util.helpers.StorageHelper;
import adris.altoclef.util.helpers.WorldHelper;
import adris.altoclef.util.time.TimerGame;
import baritone.api.utils.input.Input;
import java.util.LinkedList;
import java.util.Optional;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.EndPortalFrameBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

public class UnstuckChain extends SingleTaskChain {
   private final LinkedList<Vec3> posHistory = new LinkedList<>();
   private boolean isProbablyStuck = false;
   private int eatingTicks = 0;
   private boolean interruptedEating = false;
   private TimerGame shimmyTaskTimer = new TimerGame(5.0);
   private boolean startedShimmying = false;

   public UnstuckChain(TaskRunner runner) {
      super(runner);
   }

   private void checkStuckInWater() {
      if (this.posHistory.size() >= 100) {
         ClientLevel world = AltoClef.getInstance().getWorld();
         LocalPlayer player = AltoClef.getInstance().getPlayer();
         if (world.getBlockState(player.getBlockPosBelowThatAffectsMyMovement()).getBlock().equals(Blocks.WATER)
            || world.getBlockState(player.getBlockPosBelowThatAffectsMyMovement().below()).getBlock().equals(Blocks.WATER)) {
            if (player.onGround()) {
               this.posHistory.clear();
            } else if (player.getAirSupply() >= player.getMaxAirSupply()) {
               Vec3 pos1 = this.posHistory.get(0);

               for (int i = 1; i < 100; i++) {
                  Vec3 pos2 = this.posHistory.get(i);
                  if (Math.abs(pos1.x() - pos2.x()) > 0.75 || Math.abs(pos1.z() - pos2.z()) > 0.75) {
                     return;
                  }
               }

               this.posHistory.clear();
               this.setTask(new GetOutOfWaterTask());
            }
         }
      }
   }

   private void checkStuckInPowderedSnow() {
      AltoClef mod = AltoClef.getInstance();
      Player player = mod.getPlayer();
      ClientLevel world = mod.getWorld();
      if (PlayerVer.inPowderedSnow(player)) {
         this.isProbablyStuck = true;
         BlockPos destroyPos = null;
         Optional<BlockPos> nearest = mod.getBlockScanner().getNearestBlock(Blocks.POWDER_SNOW);
         if (nearest.isPresent()) {
            destroyPos = nearest.get();
         }

         BlockPos headPos = WorldHelper.toBlockPos(player.getEyePosition()).below();
         if (world.getBlockState(headPos).getBlock() == Blocks.POWDER_SNOW) {
            destroyPos = headPos;
         } else if (world.getBlockState(player.blockPosition()).getBlock() == Blocks.POWDER_SNOW) {
            destroyPos = player.blockPosition();
         }

         if (destroyPos != null) {
            this.setTask(new DestroyBlockTask(destroyPos));
         }
      }
   }

   private void checkStuckOnEndPortalFrame(AltoClef mod) {
      BlockState state = mod.getWorld().getBlockState(mod.getPlayer().getBlockPosBelowThatAffectsMyMovement());
      if (state.getBlock() == Blocks.END_PORTAL_FRAME && !(Boolean)state.getValue(EndPortalFrameBlock.HAS_EYE) && !mod.getFoodChain().isTryingToEat()) {
         this.isProbablyStuck = true;
         mod.getInputControls().tryPress(Input.MOVE_FORWARD);
      }
   }

   private void checkEatingGlitch() {
      FoodChain foodChain = AltoClef.getInstance().getFoodChain();
      if (this.interruptedEating) {
         foodChain.shouldStop(false);
         this.interruptedEating = false;
      }

      if (foodChain.isTryingToEat()) {
         this.eatingTicks++;
      } else {
         this.eatingTicks = 0;
      }

      if (this.eatingTicks > 140) {
         Debug.logMessage("the bot is probably stuck trying to eat... resetting action");
         foodChain.shouldStop(true);
         this.eatingTicks = 0;
         this.interruptedEating = true;
         this.isProbablyStuck = true;
      }
   }

   @Override
   public float getPriority() {
      if (this.mainTask instanceof GetOutOfWaterTask && this.mainTask.isActive()) {
         return 55.0F;
      }

      this.isProbablyStuck = false;
      AltoClef mod = AltoClef.getInstance();
      if (!AltoClef.inGame() || Minecraft.getInstance().isPaused() || !mod.getUserTaskChain().isActive()) {
         return Float.NEGATIVE_INFINITY;
      }

      if (!StorageHelper.isBlastFurnaceOpen() && !StorageHelper.isSmokerOpen() && !StorageHelper.isChestOpen() && !StorageHelper.isBigCraftingOpen()) {
         Player player = mod.getPlayer();
         this.posHistory.addFirst(player.position());
         if (this.posHistory.size() > 500) {
            this.posHistory.removeLast();
         }

         this.checkStuckInWater();
         this.checkStuckInPowderedSnow();
         this.checkEatingGlitch();
         this.checkStuckOnEndPortalFrame(mod);
         if (this.isProbablyStuck) {
            return 55.0F;
         } else if (this.startedShimmying && !this.shimmyTaskTimer.elapsed()) {
            this.setTask(new SafeRandomShimmyTask());
            return 55.0F;
         } else {
            this.startedShimmying = false;
            return Float.NEGATIVE_INFINITY;
         }
      } else {
         return Float.NEGATIVE_INFINITY;
      }
   }

   @Override
   public boolean isActive() {
      return true;
   }

   @Override
   protected void onTaskFinish(AltoClef mod) {
   }

   @Override
   public String getName() {
      return "Unstuck Chain";
   }
}

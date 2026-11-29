package adris.altoclef.control;

import adris.altoclef.AltoClef;
import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.events.BlockBreakingCancelEvent;
import adris.altoclef.eventbus.events.BlockBreakingEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.component.SwingAnimation;

public class PlayerExtraController {
   private final AltoClef mod;
   private BlockPos blockBreakPos;
   private double blockBreakProgress;

   public PlayerExtraController(AltoClef mod) {
      this.mod = mod;
      EventBus.subscribe(BlockBreakingEvent.class, evt -> this.onBlockBreak(evt.blockPos, evt.progress));
      EventBus.subscribe(BlockBreakingCancelEvent.class, evt -> this.onBlockStopBreaking());
   }

   private void onBlockBreak(BlockPos pos, double progress) {
      this.blockBreakPos = pos;
      this.blockBreakProgress = progress;
   }

   private void onBlockStopBreaking() {
      this.blockBreakPos = null;
      this.blockBreakProgress = 0.0;
   }

   public BlockPos getBreakingBlockPos() {
      return this.blockBreakPos;
   }

   public boolean isBreakingBlock() {
      return this.blockBreakPos != null;
   }

   public double getBreakingBlockProgress() {
      return this.blockBreakProgress;
   }

   public boolean inRange(Entity entity) {
      return entity.closerThan(this.mod.getPlayer(), this.mod.getModSettings().getEntityReachRange());
   }

   public void attack(Entity entity) {
      if (this.inRange(entity)) {
         this.mod.getController().attack(this.mod.getPlayer(), entity);
         this.mod.getPlayer().swing(InteractionHand.MAIN_HAND, SwingAnimation.DEFAULT, false);
      }
   }
}

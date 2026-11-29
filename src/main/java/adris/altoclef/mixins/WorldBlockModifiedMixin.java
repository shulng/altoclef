package adris.altoclef.mixins;

import adris.altoclef.eventbus.EventBus;
import adris.altoclef.eventbus.events.BlockPlaceEvent;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Level.class)
public class WorldBlockModifiedMixin {
   @Unique
   private BlockState altoclef$previousBlock;

   @Unique
   private boolean hasBlock(Level world, BlockState state, BlockPos pos) {
      return !state.isAir() && state.isRedstoneConductor(world, pos);
   }

   @Inject(method = "setBlock", at = @At("HEAD"))
   private void beforeBlockChange(BlockPos pos, BlockState newBlock, int flags, int recursion, CallbackInfoReturnable<Boolean> cir) {
      Level world = (Level)(Object)this;
      this.altoclef$previousBlock = world.getBlockState(pos);
   }

   @Inject(method = "setBlock", at = @At("RETURN"))
   private void afterBlockChange(BlockPos pos, BlockState newBlock, int flags, int recursion, CallbackInfoReturnable<Boolean> cir) {
      Level world = (Level)(Object)this;
      BlockState previousBlock = this.altoclef$previousBlock;
      this.altoclef$previousBlock = null;
      if (previousBlock != null && cir.getReturnValue() && !this.hasBlock(world, previousBlock, pos) && this.hasBlock(world, newBlock, pos)) {
         EventBus.publish(new BlockPlaceEvent(pos, newBlock));
      }
   }
}

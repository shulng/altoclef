package adris.altoclef.multiversion;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.state.BlockState;

public class BlockStateVer {
   private static boolean isSolid(BlockState state) {
      return state.isSolid();
   }

   private static boolean isReplaceable(BlockState state) {
      return state.canBeReplaced();
   }

   private static float getHardness(BlockState state) {
      return state.getDestroySpeed(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
   }
}

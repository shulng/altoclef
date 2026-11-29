package adris.altoclef.multiversion.blockpos;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Position;
import net.minecraft.core.Vec3i;
import net.minecraft.util.Mth;

public class BlockPosVer {
   public static BlockPos ofFloored(Position pos) {
      return new BlockPos(Mth.floor(pos.x()), Mth.floor(pos.y()), Mth.floor(pos.z()));
   }

   public static double getSquaredDistance(BlockPos pos, Position obj) {
      return pos.distToCenterSqr(obj);
   }

   private static Vec3i north(Vec3i blockPos) {
      return blockPos.north();
   }

   private static Vec3i north(Vec3i blockPos, int amount) {
      return blockPos.north(amount);
   }

   private static Vec3i east(Vec3i blockPos) {
      return blockPos.east();
   }

   private static Vec3i east(Vec3i blockPos, int amount) {
      return blockPos.east(amount);
   }

   private static Vec3i west(Vec3i blockPos) {
      return blockPos.west();
   }

   private static Vec3i west(Vec3i blockPos, int amount) {
      return blockPos.west(amount);
   }

   private static Vec3i south(Vec3i blockPos) {
      return blockPos.south();
   }

   private static Vec3i south(Vec3i blockPos, int amount) {
      return blockPos.south(amount);
   }

   private static Vec3i add(Vec3i blockPos, int x, int y, int z) {
      return blockPos.offset(x, y, z);
   }
}

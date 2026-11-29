package adris.altoclef.multiversion.box;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class BoxVer {
   public AABB of(Vec3 center, double x, double y, double z) {
      return AABB.ofSize(center, x, y, z);
   }
}

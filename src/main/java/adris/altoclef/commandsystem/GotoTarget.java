package adris.altoclef.commandsystem;

import adris.altoclef.util.Dimension;

public class GotoTarget {
   private final int x;
   private final int y;
   private final int z;
   private final Dimension dimension;
   private final GotoTarget.GotoTargetCoordType type;

   public GotoTarget(int x, int y, int z, Dimension dimension, GotoTarget.GotoTargetCoordType type) {
      this.x = x;
      this.y = y;
      this.z = z;
      this.dimension = dimension;
      this.type = type;
   }

   public int getX() {
      return this.x;
   }

   public int getY() {
      return this.y;
   }

   public int getZ() {
      return this.z;
   }

   public Dimension getDimension() {
      return this.dimension;
   }

   public boolean hasDimension() {
      return this.dimension != null;
   }

   public GotoTarget.GotoTargetCoordType getType() {
      return this.type;
   }

   public enum GotoTargetCoordType {
      XYZ,
      XZ,
      Y,
      NONE;
   }
}

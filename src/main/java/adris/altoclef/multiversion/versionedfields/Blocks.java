package adris.altoclef.multiversion.versionedfields;

import net.minecraft.world.level.block.Block;

public abstract class Blocks extends net.minecraft.world.level.block.Blocks {
   public static final Block UNSUPPORTED = VersionedFieldHelper.createUnsafeUnsupportedBlock();
}

package adris.altoclef.multiversion.versionedfields;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.animal.squid.GlowSquid;
import net.minecraft.world.entity.monster.warden.Warden;

public class Entities {
   public static final Class<? extends Entity> UNSUPPORTED = VersionedFieldHelper.getUnsupportedEntityClass();
   public static final Class<? extends Entity> WARDEN = Warden.class;
   public static final Class<? extends Entity> GLOW_SQUID = GlowSquid.class;
}

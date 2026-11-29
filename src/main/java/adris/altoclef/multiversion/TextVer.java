package adris.altoclef.multiversion;

import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;

public class TextVer {
   public static MutableComponent empty() {
      return Component.empty();
   }

   public static MutableComponent literal(String str) {
      return Component.literal(str);
   }
}

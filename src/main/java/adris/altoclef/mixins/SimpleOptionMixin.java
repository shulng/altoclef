package adris.altoclef.mixins;

import net.minecraft.client.Minecraft;
import net.minecraft.client.OptionInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(OptionInstance.class)
public class SimpleOptionMixin<T> {
   @Shadow
   T value;

   @Inject(method = "set", at = @At("HEAD"), cancellable = true)
   public void inject(T value, CallbackInfo ci) {
      if (Minecraft.getInstance() != null && Minecraft.getInstance().options != null) {
         if ((Object)this == Minecraft.getInstance().options.gamma()) {
            this.value = value;
            ci.cancel();
         }
      }
   }
}

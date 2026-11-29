package wrock.mixin;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.Level;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import wrock.core.WrockClient;
import wrock.module.render.TimeChanger;
import wrock.module.render.WeatherChanger;

/**
 * Target: {@code Level.getDayTime()}, {@code getRainLevel(float)}, {@code getThunderLevel(float)}
 * (verified in 1.21.11; the environment-attribute timelines and sky/weather renderers read these).
 * HEAD, cancellable, for the <em>client</em> level only: the integrated server's levels share this
 * class and are never affected.
 */
@Mixin(Level.class)
public abstract class LevelTimeWeatherMixin {
    @Inject(method = "getDayTime", at = @At("HEAD"), cancellable = true)
    private void wrock$time(CallbackInfoReturnable<Long> cir) {
        if ((Object) this instanceof ClientLevel && WrockClient.isReady()) {
            long t = WrockClient.get().modules().get(TimeChanger.class).dayTime();
            if (t >= 0) {
                cir.setReturnValue(t);
            }
        }
    }

    @Inject(method = "getRainLevel", at = @At("HEAD"), cancellable = true)
    private void wrock$rain(float pt, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientLevel && WrockClient.isReady()) {
            float r = WrockClient.get().modules().get(WeatherChanger.class).rain();
            if (!Float.isNaN(r)) {
                cir.setReturnValue(r);
            }
        }
    }

    @Inject(method = "getThunderLevel", at = @At("HEAD"), cancellable = true)
    private void wrock$thunder(float pt, CallbackInfoReturnable<Float> cir) {
        if ((Object) this instanceof ClientLevel && WrockClient.isReady()) {
            float t = WrockClient.get().modules().get(WeatherChanger.class).thunder();
            if (!Float.isNaN(t)) {
                cir.setReturnValue(t);
            }
        }
    }
}

package wrock.mixin;

import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.input.MouseButtonInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import wrock.core.WrockClient;
import wrock.event.events.MouseEvent;

/**
 * Target: {@code MouseHandler.onButton(long window, MouseButtonInfo, int action)} (verified in
 * the 1.21.11 sources).
 * Injection: HEAD, cancellable.
 * Why: posts {@link MouseEvent} so modules see clicks first and
 * can consume them.
 */
@Mixin(MouseHandler.class)
public abstract class MouseHandlerMixin {
    /**
     * {@code onScroll(long, double, double)} HEAD, cancellable: while zoomed the wheel adjusts the
     * zoom instead of the hotbar (only with no screen open).
     */
    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void wrock$zoomScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        if (WrockClient.isReady() && Minecraft.getInstance().screen == null
                && WrockClient.get().modules().get(wrock.module.render.Zoom.class).onScroll(vertical)) {
            ci.cancel();
        }
    }

    /** {@code turnPlayer(double)}: the sensitivity option read, scaled down while zoomed. */
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "turnPlayer",
            at = @At(value = "INVOKE", target = "Ljava/lang/Double;doubleValue()D", ordinal = 0))
    private double wrock$zoomSensitivity(double original) {
        return WrockClient.isReady() ? original * WrockClient.get().modules().get(wrock.module.render.Zoom.class).sensitivityFactor() : original;
    }

    @Inject(method = "onButton", at = @At("HEAD"), cancellable = true)
    private void wrock$onButton(long window, MouseButtonInfo info, int action, CallbackInfo ci) {
        if (window != Minecraft.getInstance().getWindow().handle() || !WrockClient.isReady()) {
            return;
        }
        if (WrockClient.get().bus().post(MouseEvent.of(info.button(), action, info.modifiers())).isCancelled()) {
            ci.cancel();
        }
    }

    /**
     * {@code handleAccumulatedMovement()} TAIL (once per frame, after the mouse turned the camera):
     * applies this frame's share of a client-side aim turn (see {@code CameraSmoother}).
     */
    @Inject(method = "handleAccumulatedMovement", at = @At("TAIL"))
    private void wrock$cameraFrame(CallbackInfo ci) {
        if (WrockClient.isReady() && Minecraft.getInstance().screen == null) {
            WrockClient.get().onCameraFrame();
        }
    }
}

package dev.visitorping.mixin;

import com.mojang.blaze3d.platform.InputConstants;
import dev.visitorping.ShownItemPreview;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.input.MouseButtonEvent;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(ChatScreen.class)
abstract class ChatPinControlsMixin {
    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void visitorping$renderControls(GuiGraphicsExtractor graphics, int x, int y, float delta, CallbackInfo ci) {
        ShownItemPreview.INSTANCE.renderInChat(graphics, x, y);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void visitorping$dismissPin(MouseButtonEvent event, boolean doubleClick,
                                       CallbackInfoReturnable<Boolean> cir) {
        if (event.button() == InputConstants.MOUSE_BUTTON_LEFT && ShownItemPreview.INSTANCE.closeAt(event.x(), event.y())) {
            cir.setReturnValue(true);
        }
    }
}

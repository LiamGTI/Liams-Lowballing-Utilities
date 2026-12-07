package dev.visitorping.mixin;

import dev.visitorping.ShownItemPreview;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(AbstractContainerScreen.class)
abstract class AuctionPinMixin {
    @Shadow protected int leftPos;
    @Shadow @Final protected int imageWidth;

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void visitorping$drawAuctionPin(GuiGraphicsExtractor graphics, int x, int y, float delta, CallbackInfo ci) {
        ShownItemPreview.INSTANCE.renderInAuction(graphics, ((Screen) (Object) this).getTitle(), leftPos, imageWidth);
    }
}

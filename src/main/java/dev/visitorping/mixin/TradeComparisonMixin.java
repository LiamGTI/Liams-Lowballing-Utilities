package dev.visitorping.mixin;

import dev.visitorping.TradeComparison;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(AbstractContainerScreen.class)
abstract class TradeComparisonMixin {
    @Shadow protected Slot hoveredSlot;
    @Shadow protected int leftPos;
    @Shadow protected int topPos;
    @Shadow @Final protected int imageWidth;
    @Shadow @Final protected int imageHeight;
    @Shadow public abstract AbstractContainerMenu getMenu();

    @Inject(method = "extractRenderState", at = @At("TAIL"))
    private void visitorping$compareOffer(GuiGraphicsExtractor graphics, int x, int y, float delta, CallbackInfo ci) {
        TradeComparison.INSTANCE.render(graphics, ((Screen) (Object) this).getTitle(),
            getMenu(), hoveredSlot, x, y, leftPos, topPos, imageWidth, imageHeight);
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void visitorping$tradeKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (TradeComparison.INSTANCE.keyPressed(getMenu(), event)) cir.setReturnValue(true);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void visitorping$tradeMouse(MouseButtonEvent event, boolean doubleClick, CallbackInfoReturnable<Boolean> cir) {
        if (TradeComparison.INSTANCE.mousePressed(getMenu(), event)) cir.setReturnValue(true);
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void visitorping$clearOffer(CallbackInfo ci) {
        TradeComparison.INSTANCE.close(getMenu());
    }
}

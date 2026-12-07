package dev.visitorping.mixin;

import dev.visitorping.ShownItemPreview;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipComponent;
import net.minecraft.client.gui.screens.inventory.tooltip.ClientTooltipPositioner;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.List;

@Mixin(GuiGraphicsExtractor.class)
abstract class ChatTooltipCaptureMixin {
    @Unique
    private HoverEvent visitorping$captureHover;
    @Unique
    private ItemStack visitorping$renderedItem = ItemStack.EMPTY;
    @Unique
    private boolean visitorping$captured;

    @Inject(method = "componentHoverEffect", at = @At("HEAD"))
    private void visitorping$identifyHover(Font font, Style style, int x, int y, CallbackInfo ci) {
        visitorping$captureHover = ShownItemPreview.INSTANCE.shownItemHover(style);
    }

    @Inject(method = "setTooltipForNextFrame(Lnet/minecraft/client/gui/Font;Lnet/minecraft/world/item/ItemStack;II)V",
        at = @At("HEAD"))
    private void visitorping$rememberStack(Font font, ItemStack item, int x, int y, CallbackInfo ci) {
        if (visitorping$captureHover != null) {
            visitorping$renderedItem = item;
        }
    }

    @Inject(method = "tooltip", at = @At("TAIL"))
    private void visitorping$captureTooltip(Font font, List<ClientTooltipComponent> contents, int x, int y,
                                           ClientTooltipPositioner positioner, Identifier style, CallbackInfo ci) {
        if (visitorping$captureHover != null) {
            HoverEvent hover = visitorping$captureHover;
            visitorping$captureHover = null;
            ShownItemPreview.INSTANCE.capture(font, contents, style, hover, visitorping$renderedItem);
            visitorping$captured = true;
        }
    }

    @Inject(method = "extractDeferredElements", at = @At("RETURN"))
    private void visitorping$finishFrame(int x, int y, float delta, CallbackInfo ci) {
        if (!visitorping$captured) {
            ShownItemPreview.INSTANCE.endHover();
        }
        visitorping$captured = false;
        visitorping$captureHover = null;
        visitorping$renderedItem = ItemStack.EMPTY;
    }
}

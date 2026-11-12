package com.glider.blossompricermod.mixin;

import com.glider.blossompricermod.BPricer;
import com.glider.blossompricermod.PriceFetcher;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.CustomData;
import org.jetbrains.annotations.Nullable;
import org.slf4j.Logger;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(ItemStack.class)
public abstract class TooltipMixin {

    @Shadow
    @Final
    private static Logger LOGGER;

    @Inject(method = "getTooltipLines", at = @At("RETURN"))
    private void insertCustomLore(
            Item.TooltipContext context,
            @Nullable Player player,
            TooltipFlag flag,
            CallbackInfoReturnable<List<Component>> cir
    ) {
        ItemStack stack = (ItemStack) (Object) this;
        List<Component> tooltip = cir.getReturnValue();

        if (stack.isEmpty()) {
            return;
        }

        CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
        if (customData != null) {
            if (customData.copyTag().contains("PublicBukkitValues")) {
                if (customData.copyTag().getCompoundOrEmpty("PublicBukkitValues").contains("executableitems:ei-id")) {
                    Component customLoreLine = Component.literal("Latest Price for " + BPricer.server + " : $" + PriceFetcher.getPriceStringFormatted(stack.getDisplayName().getString())).withStyle(ChatFormatting.ITALIC).withStyle(ChatFormatting.YELLOW);
                    tooltip.add(customLoreLine);
                }
            }
        }
        }
}
package com.glider.blossompricermod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.component.CustomData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;


public class BPricer implements ClientModInitializer {
	public static final String MOD_ID = "blossompricermod";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static String server = "";
	private static int counter = 0;

	public void SyncPrices(Minecraft client) {
		assert client.player != null;
		Inventory inventory = client.player.getInventory();
		List<ItemStack> items = new ArrayList<ItemStack>();
		for (int i = 0; i < inventory.getContainerSize(); i++) {
			ItemStack stack = inventory.getItem(i);
			if (!stack.isEmpty()) {
				items.add(stack);
			}
		}

		try {
			PriceFetcher.fetchManyPrices(items);
		} catch (IOException | InterruptedException e) {
			;
		}
	}

	@Override
	public void onInitializeClient() {

		System.setOut(new PrintStream(System.out) {
			@Override
			public void print(String s) {
				LOGGER.info(s);
			}
		});

		System.setErr(new PrintStream(System.err) {
			@Override
			public void print(String s) {
				LOGGER.error(s);
			}
		});

		SyncPrices(Minecraft.getInstance());

		ItemTooltipCallback.EVENT.register((stack, context, type, lines) -> {
			CustomData customData = stack.get(DataComponents.CUSTOM_DATA);
			if (customData != null) {
				if (customData.copyTag().contains("executableitems:ei-id")) {
					Component customLoreLine = Component.literal("Latest Price for " + server + " : $" + PriceFetcher.getPriceStringFormatted(stack.getDisplayName().getString())).withStyle(ChatFormatting.BOLD).withStyle(ChatFormatting.LIGHT_PURPLE);
					lines.add(customLoreLine);
				}
			}
		});

		ClientTickEvents.END_CLIENT_TICK.register((client) -> {
			if (counter >= 600) {
				counter = 0;
				SyncPrices(client);
            } else {
				counter += 1;
			}

		});
	}
}

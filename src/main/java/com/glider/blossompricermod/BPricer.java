package com.glider.blossompricermod;
import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.fabricmc.fabric.api.client.screen.v1.ScreenEvents;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.ContainerScreen;
import net.minecraft.client.gui.screens.inventory.ShulkerBoxScreen;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;

import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ShulkerBoxMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.MinecartItem;
import net.minecraft.world.item.component.CustomData;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static com.glider.blossompricermod.BSuiteConnector.retrieveServer;
import static com.glider.blossompricermod.PriceFetcher.fetchCrateIds;


public class BPricer implements ClientModInitializer {
	public static final String MOD_ID = "blossompricermod";

	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);
	public static String server = "";
	private static int counter = 0;
	private static boolean firstrun = true;

	public static String MOD_VERSION;

	public void SyncPrices(Minecraft client) {
		LOGGER.info("[BlossomPricerMod] Syncing");
		if (Objects.equals(server, "Tulip") || Objects.equals(server, "Cherry") || Objects.equals(server, "Lotus") || Objects.equals(server, "Spirit")) {
			Inventory inventory = client.player.getInventory();
			List<ItemStack> items = new ArrayList<ItemStack>();
			for (int i = 0; i < inventory.getContainerSize(); i++) {
				ItemStack stack = inventory.getItem(i);
				if (!stack.isEmpty()) {
					items.add(stack);
				}
			}
			if (client.screen != null) {
				if (client.screen instanceof ContainerScreen containerScreen) {
					ChestMenu handler = containerScreen.getMenu();

					for (int i = 0; i < handler.slots.size(); i++) {
						ItemStack stack = handler.getSlot(i).getItem();
						if (!stack.isEmpty()) {
							items.add(stack);
						}
					}
				}
				if (client.screen instanceof ShulkerBoxScreen shulkerBoxScreen) {
					ShulkerBoxMenu handler = shulkerBoxScreen.getMenu();

					for (int i = 0; i < handler.slots.size(); i++) {
						ItemStack stack = handler.getSlot(i).getItem();
						if (!stack.isEmpty()) {
							items.add(stack);
						}
					}
				}
			}

			try {
				PriceFetcher.fetchManyPrices(items);
			} catch (IOException | InterruptedException e) {
				;
			}
		}
	}

	public void SyncPricesAsync(Minecraft client) {
		CompletableFuture.runAsync(() -> {
			SyncPrices(client);
		}).exceptionally(throwable -> {
			throwable.printStackTrace();
			return null;
		});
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


		MOD_VERSION = FabricLoader.getInstance()
				.getModContainer(MOD_ID)
				.map(container -> container.getMetadata().getVersion().getFriendlyString())
				.orElse("Unknown");

		ScreenEvents.AFTER_INIT.register((client, screen, scaledWidth, scaledHeight) -> {
			if (screen instanceof ContainerScreen handledScreen) {
				SyncPricesAsync(client);
			}
			if (screen instanceof ShulkerBoxScreen shulkerBoxScreen) {
				SyncPricesAsync(client);
			}
		});


		ClientTickEvents.END_CLIENT_TICK.register((client) -> {
			if (firstrun && !Objects.equals(server, "")) {
                try {
                    fetchCrateIds();
                } catch (IOException e) {
                    ;
                } catch (InterruptedException e) {
                    ;
                }
                retrieveServer();
				SyncPricesAsync(client);
				firstrun = false;
			}
			if (counter >= 300) {
				counter = 0;
				retrieveServer();
				SyncPricesAsync(client);
            } else {
				counter += 1;
			}

		});
	}
}

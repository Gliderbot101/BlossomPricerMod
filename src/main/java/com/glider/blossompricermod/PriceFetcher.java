package com.glider.blossompricermod;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.world.item.ItemStack;

import java.io.IOException;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Objects;

import static com.glider.blossompricermod.BPricer.server;

public class PriceFetcher {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    public static HashMap<String, String> PRICE_CACHE = new HashMap<String, String>();

    public static void fetchManyPrices(List<ItemStack> items) throws IOException, InterruptedException {
        if (!Objects.equals(server, "")) {

            List<ItemStack> processedItems = new ArrayList<>();
            for (ItemStack item : items) {
                if (!PRICE_CACHE.containsKey(item.getDisplayName().getString())) {
                    processedItems.add(item);
                }
            }


            String requestString = "https://bc.pichuhat.dev/api/mod/itemset/" + server.toLowerCase();
            for (ItemStack item : processedItems) {
                String name = item.getDisplayName().getString();
                String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8);

                requestString = requestString + "?item=" + encoded + "&";
            }

            requestString = requestString.substring(0, requestString.length() - 1);

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(requestString))
                        .GET()
                        .build();
                HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

                int statusCode = response.statusCode();
                if (statusCode >= 200 && statusCode < 300) {
                    JsonObject jsonResponse = JsonParser.parseString(response.body()).getAsJsonObject();
                    if (!jsonResponse.isEmpty()) {
                        for (String key : jsonResponse.keySet()) {
                            String value = jsonResponse.get(key).getAsString();
                            PRICE_CACHE.put(key, value);
                        }
                    }
                } else {
                    System.out.println("[BlossomPricerMod] Failed to read data. Status: " + statusCode + " Body: " + response.body());
            }
        }
    }

    public static String getPriceStringFormatted(String itemname) {
        return PRICE_CACHE.getOrDefault(itemname, "Unknown");
    }
}

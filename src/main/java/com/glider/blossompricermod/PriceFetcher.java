package com.glider.blossompricermod;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.ItemLore;

import java.io.IOException;
import java.net.URI;
import java.net.URLDecoder;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.*;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;
import java.util.stream.Stream;

import static com.glider.blossompricermod.BPricer.*;
import static com.google.gson.JsonParser.parseString;
import static java.util.Map.entry;

public class PriceFetcher {
    private static final HttpClient CLIENT = HttpClient.newHttpClient();
    public static ConcurrentHashMap<String, String> CRATE_IDS = new ConcurrentHashMap<String, String>();
    public static ConcurrentHashMap<String, String> NAME_MAP = new ConcurrentHashMap<String, String>();
    public static long LAST_ERROR = 0;
    public static long LAST_ERROR_C = 0;

    public static long LAST_REQUEST = 0;

    public static Set<ItemStack> REQUEST_QUEUE = Collections.newSetFromMap(new ConcurrentHashMap<>());
    public static Set<ItemStack> IN_PROGRESS = Collections.newSetFromMap(new ConcurrentHashMap<>());;

    public static boolean FETCHING_HOVER = false;

    public static ConcurrentHashMap<String, String> PRICE_CACHE_CHERRY = new ConcurrentHashMap<String, String>();
    public static ConcurrentHashMap<String, String> PRICE_CACHE_LOTUS = new ConcurrentHashMap<String, String>();
    public static ConcurrentHashMap<String, String> PRICE_CACHE_SPIRIT = new ConcurrentHashMap<String, String>();
    public static ConcurrentHashMap<String, String> PRICE_CACHE_TULIP = new ConcurrentHashMap<String, String>();


    public static void fetchCrateIds() throws IOException, InterruptedException {
        if (LAST_ERROR_C == 0 || Instant.now().getEpochSecond() - LAST_ERROR_C > 60*2) {
        if (!Objects.equals(server, "")) {
            if (CRATE_IDS.isEmpty()) {
                String requestString = "https://bc.pichuhat.dev/api/cratelist";

                HttpRequest request = HttpRequest.newBuilder()
                        .uri(URI.create(requestString))
                        .header("User-Agent", "BlossomPricerClient/" + MOD_VERSION + " (+bc.pichuhat.dev)")
                        .GET()
                        .build();
                HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

                int statusCode = response.statusCode();
                if (statusCode >= 200 && statusCode < 300) {
                    JsonObject jsonResponse = parseString(response.body()).getAsJsonObject();
                    if (!jsonResponse.isEmpty()) {
                        JsonArray result = jsonResponse.get("result").getAsJsonArray();
                        for (JsonElement jsonElement : result) {
                            JsonObject obj = jsonElement.getAsJsonObject();
                            CRATE_IDS.put(obj.get("CrateName").getAsString().toLowerCase(), obj.get("id").getAsString())
                            ;
                        }

                    }
                } else {
                    LAST_ERROR_C = Instant.now().getEpochSecond();
                    assert Minecraft.getInstance().player != null;
                    Minecraft.getInstance().player.sendSystemMessage(Component.literal("Failed to send request to BlossomPricer server, retrying in 2mins").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                    System.out.println("[BlossomPricerMod] Failed to read data. Status: " + statusCode + " Body: " + response.body());
                }
            }
        }
        }
    }

    public static String getItemNameFormatted(ItemStack item) throws IOException, InterruptedException {
        if (CRATE_IDS.isEmpty()) {
            fetchCrateIds();
        }

        String name = item.getDisplayName().getString().replace("§", "").replace("[", "").replace("]", "");
        if (NAME_MAP.containsKey(name)) {
            return NAME_MAP.get(name);
        }
        ItemLore loreComponent = item.get(DataComponents.LORE);
        if (loreComponent != null) {
            List<Component> lines = loreComponent.lines();
            Optional<Component> rarityLineO = lines.stream().filter(ele -> ele.getString().replace("§", "").replace("[", "").replace("]", "").toLowerCase().contains("rarity")).findFirst();
            if (rarityLineO.isPresent()) {
                String rarityLine = rarityLineO.get().getString().toLowerCase();
                int raritypos = lines.stream().map(ele -> ele.getString().replace("§", "").replace("[", "").replace("]", "").toLowerCase()).toList().indexOf(rarityLine);
                if (raritypos > 0) {
                    int cratepos = raritypos - 1;
                    String crateLine = lines.get(cratepos).getString().replace("§", "").replace("[", "").replace("]", "").toLowerCase();
                    String match = "";
                    for (String s : CRATE_IDS.keySet()) {
                        if (crateLine.toLowerCase().contains(s.toLowerCase())) {
                            match = CRATE_IDS.get(s);
                        }
                    }

                    name = name + " " + match;
                }
            }
        }
        String encoded = URLEncoder.encode(name, StandardCharsets.UTF_8);

        NAME_MAP.put(item.getDisplayName().getString().replace("§", "").replace("[", "").replace("]", ""), encoded);

        return encoded;
    }

    public static void fetchManyPrices(List<ItemStack> items) throws IOException, InterruptedException {
        if (!Objects.equals(server, "")) {
            if (LAST_ERROR == 0 || Instant.now().getEpochSecond() - LAST_ERROR > 60*2) {
                if (LAST_REQUEST == 0 || Instant.now().getEpochSecond() - LAST_REQUEST > 5) {
                    if (!REQUEST_QUEUE.isEmpty()) {
                        items.addAll(REQUEST_QUEUE);
                        items = items.stream().distinct().toList();
                        REQUEST_QUEUE.clear();
                    }


                    ConcurrentHashMap<String, String> PRICE_CACHE = getPriceCache();


                    List<ItemStack> processedItems = new ArrayList<>();
                for (ItemStack item : items) {
                    String key = URLDecoder.decode(getItemNameFormatted(item), StandardCharsets.UTF_8).replaceAll("\\d", "").trim();
                    if (!PRICE_CACHE.containsKey(key)) {
                        processedItems.add(item);
                    }
                }
                if (!processedItems.isEmpty()) {
                    String serverID = "0";
                    if (Objects.equals(server, "Cherry")) {
                        serverID = "0";
                    }
                    if (Objects.equals(server, "Spirit")) {
                        serverID = "1";
                    }
                    if (Objects.equals(server, "Lotus")) {
                        serverID = "2";
                    }
                    if (Objects.equals(server, "Tulip")) {
                        serverID = "3";
                    }

                    String requestString = "https://bc.pichuhat.dev/api/mod/itemset/" + serverID + "?";
                    for (ItemStack item : processedItems) {
                        String iname = getItemNameFormatted(item);
                        if (!iname.trim().isEmpty()) {
                            requestString = requestString + "item=" + getItemNameFormatted(item) + "&";
                        }
                    }
                    if (requestString.endsWith("?")) {
                        return;
                    }
                    requestString = requestString.substring(0, requestString.length() - 1);
                    LOGGER.info("Making request to: {}", requestString);

                    HttpRequest request = HttpRequest.newBuilder()
                            .uri(URI.create(requestString))
                            .header("User-Agent", "BlossomPricerClient/" + MOD_VERSION + " (+bc.pichuhat.dev)")
                            .GET()
                            .build();
                    HttpResponse<String> response = CLIENT.send(request, HttpResponse.BodyHandlers.ofString());

                    int statusCode = response.statusCode();

                    if (statusCode == 400) {
                        JsonObject j = JsonParser.parseString(response.body()).getAsJsonObject();
                        if (!j.isEmpty()) {
                            if (Objects.equals(j.get("message").getAsString(), "No items")) {
                                System.out.println("[BlossomPricerMod] Failed to read data. Status: " + statusCode + " Body: " + response.body());
                                return;
                            }
                        }
                    }

                    if (statusCode >= 200 && statusCode < 300) {
                        JsonObject jsonResponse = parseString(response.body()).getAsJsonObject();
                        if (!jsonResponse.isEmpty()) {
                            for (String key : jsonResponse.keySet()) {
                                try {
                                    String value = jsonResponse.get(key).getAsString();
                                    PRICE_CACHE.put(key.replaceAll("\\d", "").trim(), value);
                                } catch (Exception _) {
                                    if (!PRICE_CACHE.containsKey(key)) {
                                        PRICE_CACHE.put(key.replaceAll("\\d", "").trim(), "UNMATCHED");
                                    }
                                }
                            }
                            LAST_REQUEST = Instant.now().getEpochSecond();
                            setPriceCache(PRICE_CACHE);
                        } else {
                            for (ItemStack i : processedItems) {
                                String key = URLDecoder.decode(getItemNameFormatted(i), StandardCharsets.UTF_8).replaceAll("\\d", "").trim();
                                if (!PRICE_CACHE.containsKey(key)) {
                                    PRICE_CACHE.put(key.replaceAll("\\d", "").trim(), "UNMATCHED");
                                }
                            }
                            setPriceCache(PRICE_CACHE);
                        }
                    } else {
                        for (ItemStack i : processedItems) {
                            String key = URLDecoder.decode(getItemNameFormatted(i), StandardCharsets.UTF_8).replaceAll("\\d", "").trim();
                            if (!PRICE_CACHE.containsKey(key)) {
                                PRICE_CACHE.put(key.replaceAll("\\d", "").trim(), "UNMATCHED");
                            }
                        }
                        setPriceCache(PRICE_CACHE);
                        assert Minecraft.getInstance().player != null;
                        Minecraft.getInstance().player.sendSystemMessage(Component.literal("Failed to send request to BlossomPricer server, retrying in 2mins").withStyle(ChatFormatting.RED).withStyle(ChatFormatting.BOLD));
                        System.out.println("[BlossomPricerMod] Failed to read data. Status: " + statusCode + " Body: " + response.body());
                        LAST_ERROR = Instant.now().getEpochSecond();
                    }
                }
                } else {
                    REQUEST_QUEUE.addAll(items);
                }
            }
        }
    }

    public static ConcurrentHashMap<String, String> getPriceCache() {
        ConcurrentHashMap<String, String> PRICE_CACHE = new ConcurrentHashMap<>();

        if (Objects.equals(server, "Cherry")) {
           PRICE_CACHE = PRICE_CACHE_CHERRY;
        }
        if (Objects.equals(server, "Spirit")) {
            PRICE_CACHE = PRICE_CACHE_SPIRIT;
        }
        if (Objects.equals(server, "Lotus")) {
            PRICE_CACHE = PRICE_CACHE_LOTUS;
        }
        if (Objects.equals(server, "Tulip")) {
            PRICE_CACHE = PRICE_CACHE_TULIP;
        }
        return PRICE_CACHE;
    }

    public static boolean isInQueue(String itemname) {
        return REQUEST_QUEUE.stream().anyMatch(e -> e.getDisplayName().getString().replace("§", "").replace("[", "").replace("]", "").equals(itemname));
    }

    public static boolean isBeingFetched(String itemname) {
        return IN_PROGRESS.stream().anyMatch(e -> e.getDisplayName().getString().replace("§", "").replace("[", "").replace("]", "").equals(itemname));
    }

    public static void setPriceCache(ConcurrentHashMap<String, String>  priceCache) {
        if (Objects.equals(server, "Cherry")) {
            PRICE_CACHE_CHERRY = priceCache;
        }
        if (Objects.equals(server, "Spirit")) {
            PRICE_CACHE_SPIRIT = priceCache;
        }
        if (Objects.equals(server, "Lotus")) {
            PRICE_CACHE_LOTUS = priceCache;
        }
        if (Objects.equals(server, "Tulip")) {
            PRICE_CACHE_TULIP = priceCache;
        }
    }

    public static String getPriceStringFormatted(String itemname) {
        if (isBeingFetched(itemname)) {
            return "Fetching...";
        }
        if (isInQueue(itemname)) {
            return "Processing...";
        }
        ConcurrentHashMap<String, String> PRICE_CACHE = getPriceCache();
        String res =  PRICE_CACHE.getOrDefault(itemname.replaceAll("\\d", "").trim(), "Unknown");
        if (res.contains("UNMATCHED")) {
            return "Unknown";
        }
        return res;
    }
}

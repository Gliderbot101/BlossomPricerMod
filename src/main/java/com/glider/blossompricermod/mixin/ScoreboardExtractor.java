package com.glider.blossompricermod.mixin;

import com.glider.blossompricermod.BPricer;
import com.glider.blossompricermod.PriceFetcher;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.network.chat.Component;
import net.minecraft.world.scores.Objective;
import net.minecraft.world.scores.PlayerScoreEntry;
import net.minecraft.world.scores.PlayerTeam;
import net.minecraft.world.scores.Scoreboard;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.Collection;
import java.util.Objects;
import java.util.concurrent.atomic.AtomicInteger;

@Mixin(Gui.class)
public class ScoreboardExtractor {

    @Unique
    private static final AtomicInteger callCounter = new AtomicInteger(0);

    @Unique
    public String removeFormattingRegex(String input) {
        if (input == null) return null;
        return input.replaceAll("(?i)\\u00A7[0-9A-FK-OR]", "");
    }

    @Inject(method = "displayScoreboardSidebar", at = @At("HEAD"))
    private void onRenderScoreboardSidebar(GuiGraphicsExtractor guiGraphics, Objective objective, CallbackInfo ci) {
        if (callCounter.incrementAndGet() >= 200) {
            callCounter.set(0);
            if (objective == null) return;

            Scoreboard scoreboard = objective.getScoreboard();
            Collection<PlayerScoreEntry> scores = scoreboard.listPlayerScores(objective);

            for (PlayerScoreEntry score : scores) {
                String ownerName = score.owner();
                int scoreValue = score.value();

                Component fullLineText;
                PlayerTeam team = scoreboard.getPlayersTeam(ownerName);

                if (team != null) {
                    fullLineText = team.getPlayerPrefix().copy()
                            .append(team.getFormattedName(Component.literal(ownerName)))
                            .append(team.getPlayerSuffix());
                } else {
                    fullLineText = Component.literal(ownerName);
                }

                String plainText = removeFormattingRegex(fullLineText.getString());
                int mid = plainText.length() / 2;
                plainText = plainText.substring(0, mid);


                if (plainText.toLowerCase().startsWith("sᴇʀᴠᴇʀ")) {
                    boolean cherry = plainText.contains("Cherry");
                    boolean lotus = plainText.contains("Lotus");
                    boolean spirit = plainText.contains("Spirit");
                    boolean tulip = plainText.contains("Tulip");

                    String server = "";

                    if (cherry) {
                        server = "Cherry";
                    }

                    if (lotus) {
                        server = "Lotus";
                    }


                    if (spirit) {
                        server = "Spirit";
                    }

                    if (tulip) {
                        server = "Tulip";
                    }
                    if (!Objects.equals(BPricer.server, server)) {
                        PriceFetcher.PRICE_CACHE.clear();
                    }
                    BPricer.server = server;
                }

            }
        }
    }
}
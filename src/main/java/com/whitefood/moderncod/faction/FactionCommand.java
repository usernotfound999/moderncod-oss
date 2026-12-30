package com.whitefood.moderncod.faction;

import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import com.mojang.brigadier.builder.RequiredArgumentBuilder;
import com.whitefood.moderncod.faction.domain.*;
import java.util.Arrays;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.network.chat.Component;

public final class FactionCommand {
   private FactionCommand() {}

   public static LiteralArgumentBuilder<CommandSourceStack> branch() {
      return Commands.literal("faction").requires(source -> source.hasPermission(2))
         .then(Commands.literal("list").executes(ctx -> list(ctx.getSource())))
         .then(Commands.literal("set").then(player().then(Commands.argument("faction", StringArgumentType.word())
            .suggests((ctx, builder) -> SharedSuggestionProvider.suggest(Arrays.stream(FactionId.values()).map(f -> f.id), builder))
            .executes(ctx -> {
               FactionId target;
               try {
                  target = FactionId.parse(StringArgumentType.getString(ctx, "faction"));
               } catch (IllegalArgumentException e) {
                  ctx.getSource().sendFailure(Component.translatable("commands.moderncod.faction.invalid"));
                  return 0;
               }
               return change(ctx.getSource(), StringArgumentType.getString(ctx, "player"), FactionAssignmentMode.FORCED, target);
            }))))
         .then(Commands.literal("remove").then(player().executes(ctx ->
            change(ctx.getSource(), StringArgumentType.getString(ctx, "player"), FactionAssignmentMode.SUSPENDED, null))))
         .then(Commands.literal("auto").then(player().executes(ctx ->
            change(ctx.getSource(), StringArgumentType.getString(ctx, "player"), FactionAssignmentMode.AUTO, null))));
   }

   private static RequiredArgumentBuilder<CommandSourceStack, String> player() {
      return Commands.argument("player", StringArgumentType.word()).suggests((ctx, builder) ->
         SharedSuggestionProvider.suggest(FactionManager.get(ctx.getSource().getServer()).records().stream()
            .map(FactionRecord::name), builder));
   }

   private static int list(CommandSourceStack source) {
      var manager = FactionManager.get(source.getServer());
      source.sendSuccess(() -> Component.translatable("commands.moderncod.faction.counts",
         manager.onlineCount(FactionId.SPECIAL_OPERATIONS), manager.onlineCount(FactionId.TACTICAL_CORE), manager.capacity()), false);
      manager.records().stream().sorted(Comparator.comparing(FactionRecord::name, String.CASE_INSENSITIVE_ORDER))
         .forEach(record -> source.sendSuccess(() -> Component.translatable("commands.moderncod.faction.entry",
            record.name(), record.uuid().toString(), describe(record, manager.online(record.uuid()))), false));
      return 1;
   }

   private static FactionRecord resolve(FactionManager manager, String input) {
      try {
         return manager.record(UUID.fromString(input));
      } catch (IllegalArgumentException ignored) {
         // Last known names may collide after a name change. Require a UUID when ambiguous.
         var matches = manager.records().stream().filter(r -> r.name().equalsIgnoreCase(input)).limit(2).toList();
         return matches.size() == 1 ? matches.getFirst() : null;
      }
   }

   private static int change(CommandSourceStack source, String input, FactionAssignmentMode mode, FactionId target) {
      var manager = FactionManager.get(source.getServer());
      FactionRecord old = resolve(manager, input);
      if (old == null) {
         source.sendFailure(Component.translatable("commands.moderncod.faction.unknown", input));
         return 0;
      }
      var result = manager.manage(old.uuid(), mode, target);
      if (result != FactionAssignmentEngine.Result.CHANGED) {
         source.sendFailure(result == FactionAssignmentEngine.Result.FULL
            ? Component.translatable("commands.moderncod.faction.full", Component.translatable(target.translationKey))
            : Component.translatable("commands.moderncod.faction.unchanged", old.name()));
         return 0;
      }
      boolean online = manager.online(old.uuid());
      FactionRecord updated = manager.record(old.uuid());
      source.sendSuccess(() -> Component.translatable("commands.moderncod.faction.changed",
         old.name(), describe(old, online), describe(updated, online)), true);
      return 1;
   }

   private static Component describe(FactionRecord record, boolean online) {
      Component faction = record.savedFaction() == null ? Component.translatable("faction.moderncod.unassigned")
         : Component.translatable(record.savedFaction().translationKey);
      Component status = online ? Component.translatable(record.state().translationKey)
         : Component.translatable("commands.moderncod.faction.offline");
      Component mode = switch (record.mode()) {
         case AUTO -> Component.translatable("commands.moderncod.faction.auto");
         case FORCED -> Component.translatable("commands.moderncod.faction.forced");
         case SUSPENDED -> Component.translatable("faction.moderncod.suspended");
      };
      return Component.translatable("commands.moderncod.faction.description", faction, status, mode);
   }
}

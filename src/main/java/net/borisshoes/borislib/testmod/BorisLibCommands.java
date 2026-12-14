package net.borisshoes.borislib.testmod;

import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.suggestion.Suggestions;
import com.mojang.brigadier.suggestion.SuggestionsBuilder;
import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.callbacks.ItemReturnTimerCallback;
import net.borisshoes.borislib.conditions.*;
import net.borisshoes.borislib.sequences.CameraKeyframe;
import net.borisshoes.borislib.sequences.CameraPath;
import net.borisshoes.borislib.sequences.CutsceneSequence;
import net.borisshoes.borislib.sequences.IFrameSequence;
import net.borisshoes.borislib.sequences.InterpolationType;
import net.borisshoes.borislib.sequences.RespawnGhostSequence;
import net.borisshoes.borislib.sequences.SequenceManager;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.datastorage.DefaultPlayerData;
import net.borisshoes.borislib.gui.GuiHelper;
import net.borisshoes.borislib.timers.GenericTimer;
import net.borisshoes.borislib.timers.RepeatTimer;
import net.borisshoes.borislib.utils.AlgoUtils;
import net.borisshoes.borislib.utils.MathUtils;
import net.borisshoes.borislib.utils.MinecraftUtils;
import net.borisshoes.borislib.utils.ParticleEffectUtils;
import net.borisshoes.borislib.utils.TextUtils;
import net.fabricmc.fabric.api.permission.v1.PermissionPredicates;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.DimensionArgument;
import net.minecraft.commands.arguments.ParticleArgument;
import net.minecraft.commands.arguments.selector.EntitySelector;
import net.minecraft.commands.suggestions.SuggestionContext;
import net.minecraft.commands.suggestions.SuggestionProviders;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.resources.Identifier;
import net.minecraft.server.commands.AttributeCommand;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;
import org.w3c.dom.Text;

import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

import static net.borisshoes.borislib.BorisLib.*;
import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;
import static net.minecraft.commands.arguments.BooleanArgument.bool;
import static net.minecraft.commands.arguments.BooleanArgument.getBool;
import static net.minecraft.commands.arguments.EntityArgument.entity;
import static net.minecraft.commands.arguments.EntityArgument.getEntity;
import static net.minecraft.commands.arguments.FloatArgument.floatArg;
import static net.minecraft.commands.arguments.FloatArgument.getFloat;
import static net.minecraft.commands.arguments.IdentifierArgument.getId;
import static net.minecraft.commands.arguments.IdentifierArgument.id;
import static net.minecraft.commands.arguments.IntegerArgument.getInteger;
import static net.minecraft.commands.arguments.IntegerArgument.integer;
import static net.minecraft.commands.arguments.StringArgument.*;
import static net.minecraft.commands.arguments.item.ItemArgument.getItem;
import static net.minecraft.commands.arguments.item.ItemArgument.item;

public class BorisLibCommands {
   public static void register(CommandDispatcher<CommandSourceStack> dispatcher, CommandBuildContext access, Commands.CommandSelection env){
      dispatcher.register(literal("borislib")
            .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "borislib"), PermissionLevel.ALL))
            .executes(BorisLibCommands::getVersion)
            .then(literal("player")
                  .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "player"), PermissionLevel.GAMEMASTERS))
                  .then(argument("player", string()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> MinecraftUtils.getPlayerSuggestions(ctx, builder)))
                        .executes(context -> BorisLibCommands.playerInfo(context, getString(context, "player")))))
            .then(literal("condition")
                  .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition"), PermissionLevel.GAMEMASTERS))
                  .then(literal("add")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition.add"), PermissionLevel.GAMEMASTERS))
                        .then(argument("entity", entity())
                              .then(argument("condition", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestConditions(ctx, builder)))
                                    .then(argument("value", string())
                                          .then(argument("duration", integer(ConditionInstance.INFINITE_DURATION))
                                                .then(argument("operation", string()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestOperations(ctx, builder)))
                                                      .then(argument("particles", bool())
                                                            .then(argument("stacking", bool())
                                                                  .then(argument("persistent", bool())
                                                                        .then(argument("inflictedBy", entity())
                                                                              .then(argument("identifier", id())
                                                                                    .executes(BorisLibCommands::conditionAddFullWithInflicter)
                                                                                    .then(argument("name", greedyString())
                                                                                          .executes(BorisLibCommands::conditionAddFullWithInflicter))))
                                                                        .then(argument("identifier", id())
                                                                              .executes(BorisLibCommands::conditionAddFull)
                                                                              .then(argument("name", greedyString())
                                                                                    .executes(BorisLibCommands::conditionAddFull))))))
                                                      .then(argument("identifier", id())
                                                            .executes(BorisLibCommands::conditionAddShort)
                                                            .then(argument("name", greedyString())
                                                                  .executes(BorisLibCommands::conditionAddShort)))))))))
                  .then(literal("remove")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition.remove"), PermissionLevel.GAMEMASTERS))
                        .then(argument("entity", entity())
                              .then(argument("condition", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestConditions(ctx, builder)))
                                    .then(argument("identifier", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestInstanceIds(ctx, builder)))
                                          .executes(BorisLibCommands::conditionRemove)))))
                  .then(literal("clear")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition.clear"), PermissionLevel.GAMEMASTERS))
                        .then(argument("entity", entity())
                              .then(argument("condition", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestConditions(ctx, builder)))
                                    .executes(BorisLibCommands::conditionClear))))
                  .then(literal("get")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition.get"), PermissionLevel.GAMEMASTERS))
                        .then(argument("entity", entity())
                              .then(argument("condition", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestConditions(ctx, builder)))
                                    .executes(BorisLibCommands::conditionGet))))
                  .then(literal("getInstance")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition.getinstance"), PermissionLevel.GAMEMASTERS))
                        .then(argument("entity", entity())
                              .then(argument("condition", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestConditions(ctx, builder)))
                                    .then(argument("identifier", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestInstanceIds(ctx, builder)))
                                          .executes(BorisLibCommands::conditionGetInstance)))))
                  .then(literal("getInstances")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition.getinstances"), PermissionLevel.GAMEMASTERS))
                        .then(argument("entity", entity())
                              .then(argument("condition", id()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestConditions(ctx, builder)))
                                    .executes(BorisLibCommands::conditionGetInstances))))
                  .then(literal("prune")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "condition.prune"), PermissionLevel.GAMEMASTERS))
                        .then(argument("days", integer(1))
                              .executes(BorisLibCommands::conditionPrune))))
            .then(literal("testmod").requires(PermissionPredicates.custom(permissions -> permissions.checkPermission(Identifier.fromNamespaceAndPath(MOD_ID, "testmod"), PermissionLevel.GAMEMASTERS)
                        && BorisLib.CONFIG != null && BorisLib.CONFIG.getBoolean(BorisLib.TESTMOD_FEATURES_ENABLED), false))
                  .then(literal("worldcallback")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.worldcallback"), PermissionLevel.GAMEMASTERS))
                        .then(argument("ticks", integer(0))
                              .executes(context -> BorisLibCommands.worldCallback(context, getInteger(context, "ticks")))))
                  .then(literal("servercallback")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.servercallback"), PermissionLevel.GAMEMASTERS))
                        .then(argument("ticks", integer(0))
                              .executes(context -> BorisLibCommands.serverCallback(context, getInteger(context, "ticks")))))
                  .then(literal("pagedgui")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.pagedgui"), PermissionLevel.GAMEMASTERS))
                        .executes(BorisLibCommands::pagedGui))
                  .then(literal("particlestress")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.particlestress"), PermissionLevel.GAMEMASTERS))
                        .executes(BorisLibCommands::particleStress))
                  .then(literal("particledensity")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.particledensity"), PermissionLevel.GAMEMASTERS))
                        .then(argument("particle_type", ParticleArgument.particle())
                              .then(argument("radius", floatArg(0.1f))
                                    .then(argument("count", integer(1))
                                          .then(argument("duration", integer(1))
                                                .executes(context -> BorisLibCommands.particleDensity(context, ParticleArgument.getParticle(context, "particle_type"), getFloat(context, "radius"), getInteger(context, "count"), getInteger(context, "duration"))))))))
                  .then(literal("returnitem")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.returnitem"), PermissionLevel.GAMEMASTERS))
                        .then(argument("item", item())
                              .then(argument("count", integer(1))
                                    .then(argument("delay", integer(0))
                                          .then(argument("slot", integer(-1))
                                                .executes(context -> BorisLibCommands.returnItem(context, getItem(context, "item").createItemStack(getInteger(context, "count")), getInteger(context, "delay"), getInteger(context, "slot"))))))))
                  .then(literal("returnitem")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.returnitem"), PermissionLevel.GAMEMASTERS))
                        .then(argument("item", item())
                              .then(argument("count", integer(1))
                                    .executes(context -> BorisLibCommands.returnItem2(context, getItem(context, "item").createItemStack(getInteger(context, "count")))))))
                  .then(literal("energybar")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.energybar"), PermissionLevel.GAMEMASTERS))
                        .then(argument("prefix", word())
                              .then(argument("suffix", word())
                                    .executes(context -> BorisLibCommands.energyBar(context, getString(context, "prefix"), getString(context, "suffix"))))))
                  .then(literal("marker")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.marker"), PermissionLevel.GAMEMASTERS))
                        .then(literal("place")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.marker.place"), PermissionLevel.GAMEMASTERS))
                              .then(argument("name", word())
                                    .executes(context -> BorisLibCommands.placeMarker(context, getString(context, "name")))))
                        .then(literal("remove")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.marker.remove"), PermissionLevel.GAMEMASTERS))
                              .then(argument("name", word())
                                    .executes(context -> BorisLibCommands.removeMarker(context, getString(context, "name")))))
                        .then(literal("list")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.marker.list"), PermissionLevel.GAMEMASTERS))
                              .executes(BorisLibCommands::listMarkers)))
                  .then(literal("timestamp")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.timestamp"), PermissionLevel.GAMEMASTERS))
                        .then(literal("mark")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.timestamp.mark"), PermissionLevel.GAMEMASTERS))
                              .executes(BorisLibCommands::setTimestamp))
                        .then(literal("read")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.timestamp.read"), PermissionLevel.GAMEMASTERS))
                              .executes(BorisLibCommands::readTimestamp)))
                  .then(literal("sequence")
                        .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.sequence"), PermissionLevel.GAMEMASTERS))
                        .then(literal("cancel")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.sequence.cancel"), PermissionLevel.GAMEMASTERS))
                              .executes(BorisLibCommands::sequenceCancel))
                        .then(literal("cutscene")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.sequence.cutscene"), PermissionLevel.GAMEMASTERS))
                              .then(argument("mannequin", bool())
                                    .then(argument("interpolation", word()).suggests(SuggestionProviders.serverOnly((server, ctx, builder) -> BorisLibCommands.suggestInterpTypes(ctx, builder)))
                                          .then(argument("duration", integer(20, 1200))
                                                .executes(context -> BorisLibCommands.sequenceCutscene(
                                                      context,
                                                      getBool(context, "mannequin"),
                                                      getString(context, "interpolation"),
                                                      getInteger(context, "duration"),
                                                      null))
                                                .then(argument("dimension", DimensionArgument.dimension())
                                                      .executes(context -> BorisLibCommands.sequenceCutscene(
                                                            context,
                                                            getBool(context, "mannequin"),
                                                            getString(context, "interpolation"),
                                                            getInteger(context, "duration"),
                                                            DimensionArgument.getDimension(context, "dimension"))))))))
                        .then(literal("iframe")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.sequence.iframe"), PermissionLevel.GAMEMASTERS))
                              .then(argument("immune", bool())
                                    .then(argument("freeze", bool())
                                          .then(argument("path", bool())
                                                .then(argument("lockCamera", bool())
                                                      .then(argument("duration", integer(10, 1200))
                                                            .executes(context -> BorisLibCommands.sequenceIFrame(
                                                                  context,
                                                                  getBool(context, "immune"),
                                                                  getBool(context, "freeze"),
                                                                  getBool(context, "path"),
                                                                  getBool(context, "lockCamera"),
                                                                   getInteger(context, "duration")))))))))
                        .then(literal("ghost")
                              .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "testmod.sequence.ghost"), PermissionLevel.GAMEMASTERS))
                              .then(argument("anchor", bool())
                                    .then(argument("range", floatArg(1f))
                                          .then(argument("duration", integer(20, 6000))
                                                .executes(context -> BorisLibCommands.sequenceGhost(
                                                      context,
                                                      getBool(context, "anchor"),
                                                      getFloat(context, "range"),
                                                      getInteger(context, "duration"))))))))
            )
            .then(literal("reload")
                  .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "reload"), PermissionLevel.GAMEMASTERS))
                  .executes(BorisLibCommands::reloadConfig))
      );
      
      dispatcher.register(BorisLib.CONFIG.generateCommand("borislib", "config"));

      dispatcher.register(literal("conditions")
            .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "conditions"), PermissionLevel.ALL))
            .executes(BorisLibCommands::conditionsGui)
            .then(literal("list")
                  .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "conditions.list"), PermissionLevel.ALL))
                  .executes(BorisLibCommands::conditionsList))
            .then(literal("bars")
                  .requires(PermissionPredicates.require(Identifier.fromNamespaceAndPath(MOD_ID, "conditions.bars"), PermissionLevel.ALL))
                  .executes(BorisLibCommands::conditionsBars)));
   }

   private static int conditionsGui(CommandContext<CommandSourceStack> context){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      new ConditionGui(context.getSource().getPlayer()).open();
      return 1;
   }

   private static int conditionsList(CommandContext<CommandSourceStack> context){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      ServerPlayer player = context.getSource().getPlayer();
      List<Component> lines = ConditionDisplay.listLines(player, ConditionDisplay.showsIcons(player));
      if(lines.isEmpty()){
         context.getSource().sendSuccess(() -> Component.translatable("command.borislib.conditions.list.none").withColor(TextColor.GRAY), false);
         return 0;
      }
      context.getSource().sendSuccess(() -> Component.translatable("command.borislib.conditions.list.header").withColor(TextColor.GOLD), false);
      for(Component line : lines){
         context.getSource().sendSuccess(() -> line, false);
      }
      return lines.size();
   }

   private static int conditionsBars(CommandContext<CommandSourceStack> context){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      ServerPlayer player = context.getSource().getPlayer();
      boolean enabled = !ConditionBossBars.isEnabled(player);
      ConditionBossBars.setEnabled(player, enabled);
      context.getSource().sendSuccess(() -> Component.translatable(enabled ? "command.borislib.conditions.bars.enabled" : "command.borislib.conditions.bars.disabled").withColor(enabled ? TextColor.GREEN : TextColor.YELLOW), false);
      return enabled ? 1 : 0;
   }
   
   private static int readTimestamp(CommandContext<CommandSourceStack> context){
      GlobalTimestamp timestamp = DataAccess.getGlobal(GlobalTimestamp.KEY);
      context.getSource().sendSuccess(() -> Component.translatable("testmod.borislib.timestamp_read", timestamp.timestamp), false);
      return 1;
   }
   
   private static int setTimestamp(CommandContext<CommandSourceStack> context){
      GlobalTimestamp timestamp = DataAccess.getGlobal(GlobalTimestamp.KEY);
      timestamp.timestamp = System.currentTimeMillis();
      context.getSource().sendSuccess(() -> Component.translatable("testmod.borislib.timestamp_set", timestamp.timestamp), false);
      return 1;
   }
   
   private static int listMarkers(CommandContext<CommandSourceStack> context){
      for(ServerLevel world : context.getSource().getServer().getAllLevels()){
         WorldMarker.MarkerList markers = DataAccess.getWorld(world.dimension(), WorldMarker.KEY);
         context.getSource().sendSuccess(() -> Component.literal(world.dimension().toString() + ": "), false);
         for(WorldMarker marker : markers){
            context.getSource().sendSuccess(() -> Component.literal(" - " + marker.id + ": " + marker.pos.toShortString()), false);
         }
      }
      return 0;
   }
   
   private static int removeMarker(CommandContext<CommandSourceStack> context, String name){
      ServerLevel world = context.getSource().getLevel();
      WorldMarker.MarkerList markers = DataAccess.getWorld(world.dimension(), WorldMarker.KEY);
      int sizeBefore = markers.size();
      markers.removeIf(m -> m.id.equals(name));
      boolean removed = markers.size() < sizeBefore;
      if(removed){
         context.getSource().sendSuccess(() -> Component.translatable("testmod.borislib.marker_remove_some"), false);
         return 1;
      }else{
         context.getSource().sendSuccess(() -> Component.translatable("testmod.borislib.marker_remove_none"), false);
         return 0;
      }
   }
   
   private static int placeMarker(CommandContext<CommandSourceStack> context, String name){
      if(context.getSource().isPlayer()){
         ServerLevel world = context.getSource().getLevel();
         WorldMarker.MarkerList markers = DataAccess.getWorld(world.dimension(), WorldMarker.KEY);
         WorldMarker m = new WorldMarker();
         m.pos = BlockPos.containing(context.getSource().getPosition());
         m.id = name;
         markers.add(m);
         context.getSource().sendSuccess(() -> Component.translatable("testmod.borislib.marker_set", name), false);
      }else{
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      return 1;
   }
   
   private static int pagedGui(CommandContext<CommandSourceStack> context){
      if(context.getSource().isPlayer()){
         TestGui testGui = new TestGui(context.getSource().getPlayer());
         GuiHelper.outlineGUI(testGui, 0x1155dd, Component.literal("Test Border Text"));
         testGui.buildPage();
         testGui.open();
      }else{
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      return 1;
   }
   
   private static int particleStress(CommandContext<CommandSourceStack> context){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      ServerPlayer player = context.getSource().getPlayer();
      ServerLevel world = context.getSource().getLevel();
      int durationTicks = 200; // 10 seconds
      
      // ~10,000 particles per tick breakdown:
      // 3 spheres (2000 + 1500 + 1000 = 4500)
      // 6 circles at different heights (500 each = 3000)
      // 5 lightning bolts per tick (~ 500 each = 2500)
      // Total: ~10,000
      
      BorisLib.addTickTimerCallback(world, new RepeatTimer(1, durationTicks, () -> {
         if(player.isRemoved()) return;
         Vec3 center = player.position().add(0, 1, 0);
         int tick = world.getServer().getTickCount();
         double t = tick * 0.05; // Slow rotation
         
         // Large outer sphere - red dust, 2000 points, rotating
         ParticleEffectUtils.sphere(world, null, center, new DustParticleOptions(0xff2200, 1.5f), 8, 2000, 1, 0, 0, t);
         
         // Medium sphere - cyan dust, 1500 points, counter-rotating
         ParticleEffectUtils.sphere(world, null, center, new DustParticleOptions(0x00ccff, 1.0f), 5, 1500, 1, 0, 0, -t * 1.5);
         
         // Inner sphere - gold dust, 1000 points, fast rotation
         ParticleEffectUtils.sphere(world, null, center, new DustParticleOptions(0xffcc00, 0.8f), 3, 1000, 1, 0, 0, t * 3);
         
         // 6 circles at different heights, each 500 points, rotating at different speeds
         for(int i = 0; i < 6; i++){
            double height = -2.5 + i;
            double radius = 6 + 2 * Math.sin(t + i);
            int color = switch(i % 3){
               case 0 -> 0xff00ff;
               case 1 -> 0x00ff88;
               default -> 0x8800ff;
            };
            Vec3 ringCenter = center.add(0, height, 0);
            ParticleEffectUtils.circle(world, null, ringCenter, new DustParticleOptions(color, 1.2f), radius, 500, 1, 0, 0, t * (1 + i * 0.3));
         }
         
         // 5 lightning bolts radiating outward from center, regenerated every 10 ticks
         if(tick % 10 == 0){
            for(int i = 0; i < 5; i++){
               double angle = (Math.PI * 2 / 5) * i + t;
               Vec3 end = center.add(Math.cos(angle) * 12, 3 * Math.sin(t + i), Math.sin(angle) * 12);
               ParticleEffectUtils.animatedLightningBolt(world, center, end, 8, 1.5, new DustParticleOptions(0xffffff, 2.0f), 4, 1, 0.05, 0, true, 1, 10);
            }
         }
      }, world));
      
      context.getSource().sendSuccess(() -> Component.translatable("testmod.borislib.particlestress_started").withColor(TextColor.GREEN), true);
      return 1;
   }
   
   private static int particleDensity(CommandContext<CommandSourceStack> context, ParticleOptions particleType, float radius, int count, int duration){
      ServerLevel world = context.getSource().getLevel();
      Vec3 center = context.getSource().getPosition();
      
      BorisLib.addTickTimerCallback(world, new RepeatTimer(1, duration, () -> {
         for(int i = 0; i < count; i++){
            Vec3 point = MathUtils.randomSpherePoint(center, radius);
            world.sendParticles(particleType, point.x, point.y, point.z, 1, 0, 0, 0, 0);
         }
      }, world));
      
      context.getSource().sendSuccess(() -> Component.translatable("testmod.borislib.particledensity_started", count, radius, duration).withColor(TextColor.GREEN), true);
      return 1;
   }
   
   private static int returnItem(CommandContext<CommandSourceStack> context, ItemStack stack, int delay, int prefSlot){
      if(context.getSource().isPlayer()){
         BorisLib.addTickTimerCallback(new ItemReturnTimerCallback(stack, context.getSource().getPlayer(), delay, prefSlot));
      }else{
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      return 1;
   }
   
   private static int returnItem2(CommandContext<CommandSourceStack> context, ItemStack stack){
      if(context.getSource().isPlayer()){
         MinecraftUtils.returnItems(new SimpleContainer(stack), context.getSource().getPlayer());
      }else{
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      return 1;
   }
   
   private static int energyBar(CommandContext<CommandSourceStack> ctx, String prefix, String suffix){
      if(ctx.getSource().isPlayer()){
         for(int i = 0; i <= 100; i++){
            double finalI = i;
            BorisLib.addTickTimerCallback(ctx.getSource().getLevel(), new GenericTimer(i * 4, () -> {
               TextUtils.energyBar(ctx.getSource().getPlayer(), finalI / 100.0, Component.literal(prefix).withColor(TextColor.RED), Component.literal(suffix).withColor(TextColor.AQUA), (style -> style.withColor(TextColor.YELLOW)));
            }));
         }
      }else{
         ctx.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      return 1;
   }
   
   private static int getVersion(CommandContext<CommandSourceStack> context){
      context.getSource().sendSuccess(() -> Component.literal("BorisLib " + FabricLoader.getInstance().getModContainer(MOD_ID).get().getMetadata().getVersion().getFriendlyString()), false);
      return 1;
   }
   
   private static int playerInfo(CommandContext<CommandSourceStack> context, String playerArg){
      UUID uuid = AlgoUtils.getUUID(playerArg);
      
      if(uuid.toString().equals(BLANK_UUID)){
         // Check online players first
         ServerPlayer onlinePlayer = context.getSource().getServer().getPlayerList().getPlayerByName(playerArg);
         if(onlinePlayer != null){
            uuid = onlinePlayer.getUUID();
         }else{
            // Look through our stored player data for a matching username
            Map<UUID, DefaultPlayerData> allPlayerData = DataAccess.allPlayerDataFor(BorisLib.PLAYER_DATA_KEY);
            for(Map.Entry<UUID, DefaultPlayerData> entry : allPlayerData.entrySet()){
               DefaultPlayerData data = entry.getValue();
               if(playerArg.equalsIgnoreCase(data.getUsername()) || data.getKnownUsernames().stream().anyMatch(name -> name.equalsIgnoreCase(playerArg))){
                  uuid = entry.getKey();
                  break;
               }
            }
         }
      }
      
      if(uuid.toString().equals(BLANK_UUID)){
         context.getSource().sendFailure(Component.literal("Could not find player: " + playerArg));
         return 0;
      }
      
      try{
         DefaultPlayerData data = DataAccess.getPlayer(uuid, BorisLib.PLAYER_DATA_KEY);
         context.getSource().sendSuccess(() -> Component.literal("=== DefaultPlayerData ===").withColor(TextColor.GOLD), false);
         
         final UUID finalUuid = uuid;
         context.getSource().sendSuccess(() -> Component.literal("UUID: ").withColor(TextColor.GRAY)
               .append(Component.literal(finalUuid.toString()).withColor(TextColor.WHITE)), false);
         
         context.getSource().sendSuccess(() -> Component.literal("Username: ").withColor(TextColor.GRAY)
               .append(Component.literal(data.getUsername() != null ? data.getUsername() : "(none)").withColor(TextColor.WHITE)), false);
         
         context.getSource().sendSuccess(() -> Component.literal("Known Usernames: ").withColor(TextColor.GRAY)
               .append(Component.literal(data.getKnownUsernames().isEmpty() ? "(none)" : String.join(", ", data.getKnownUsernames())).withColor(TextColor.WHITE)), false);
         
         context.getSource().sendSuccess(() -> Component.literal("Has Profile Data: ").withColor(TextColor.GRAY)
               .append(Component.literal(data.getResolvableProfile() != null ? "Yes" : "No").withColor(data.getResolvableProfile() != null ? TextColor.GREEN : TextColor.RED)), false);
         
         if(data.getResolvableProfile() != null){
            // Show the player face if we have profile data
            context.getSource().sendSuccess(() -> Component.literal("Player Face: ").withColor(TextColor.GRAY)
                  .append(data.getFaceTextComponent().copy().withColor(TextColor.WHITE)), false);
         }
         
         return 1;
      }catch(Exception e){
         context.getSource().sendFailure(Component.literal("Error retrieving player data: " + e.getMessage()));
         BorisLib.LOGGER.error("Error in playerInfo command: {}", e.getMessage());
         return 0;
      }
   }
   
   private static int worldCallback(CommandContext<CommandSourceStack> ctx, int ticks){
      BorisLib.addTickTimerCallback(ctx.getSource().getLevel(), new RepeatTimer(1, ticks, () -> {
         ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("testmod.borislib.worldcallback"), false);
         double theta = (Math.PI / ticks) * (ctx.getSource().getServer().getTickCount() % ticks);
         ParticleEffectUtils.sphere(ctx.getSource().getLevel(), null, ctx.getSource().getPosition(), new DustParticleOptions(0xff0000, 1), 5, 200, 1, 0, 0, theta);
      }, ctx.getSource().getLevel()));
      BorisLib.addTickTimerCallback(ctx.getSource().getLevel(), new GenericTimer(ticks + 1, () -> {
         ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("testmod.borislib.worldcallbackfinish"), false);
         ParticleEffectUtils.sphere(ctx.getSource().getLevel(), null, ctx.getSource().getPosition(), new DustParticleOptions(0x00ff00, 1), 3, 100, 1, 0, 0, 0);
      }));
      return 0;
   }
   
   private static int serverCallback(CommandContext<CommandSourceStack> ctx, int ticks){
      BorisLib.addTickTimerCallback(new RepeatTimer(1, ticks, () -> {
         ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("testmod.borislib.servercallback"), false);
         double theta = (Math.PI / ticks) * (ctx.getSource().getServer().getTickCount() % ticks);
         ParticleEffectUtils.sphere(ctx.getSource().getLevel(), null, ctx.getSource().getPosition(), new DustParticleOptions(0xff0000, 1), 5, 200, 1, 0, 0, theta);
      }, null));
      BorisLib.addTickTimerCallback(new GenericTimer(ticks + 1, () -> {
         ctx.getSource().getServer().getPlayerList().broadcastSystemMessage(Component.translatable("testmod.borislib.servercallbackfinish"), false);
         ParticleEffectUtils.sphere(ctx.getSource().getLevel(), null, ctx.getSource().getPosition(), new DustParticleOptions(0x00ff00, 1), 3, 100, 1, 0, 0, 0);
      }));
      return 0;
   }
   
   private static CompletableFuture<Suggestions> suggestConditions(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      for(Identifier id : BorisLib.CONDITIONS.keySet()){
         String full = id.toString();
         String path = id.getPath();
         if(full.toLowerCase(Locale.ROOT).startsWith(start) || path.toLowerCase(Locale.ROOT).startsWith(start)){
            builder.suggest(full);
         }
      }
      return builder.buildFuture();
   }
   
   private static CompletableFuture<Suggestions> suggestOperations(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      for(AttributeModifier.Operation op : AttributeModifier.Operation.values()){
         String s = op.name().toLowerCase(Locale.ROOT);
         if(s.startsWith(start)) builder.suggest(s);
      }
      return builder.buildFuture();
   }
   
   private static CompletableFuture<Suggestions> suggestInstanceIds(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      try{
         // Suggestions run with a SuggestionContext, so the selector is resolved as the typing player would run it
         if(!(context.getSource().entity() instanceof ServerPlayer player)) return builder.buildFuture();
         Entity target = context.getArgument("entity", EntitySelector.class).findSingleEntity(player.createCommandSourceStack());
         Identifier condId = getId(context, "condition");
         Holder<Condition> holder = resolveCondition(condId);
         if(holder != null && target instanceof LivingEntity){
            String start = builder.getRemaining().toLowerCase(Locale.ROOT);
            for(ConditionInstance inst : Conditions.getConditionInstancesOf(target.getUUID(), holder)){
               String s = inst.getId().toString();
               if(s.toLowerCase(Locale.ROOT).startsWith(start)) builder.suggest(s);
            }
         }
      }catch(Exception ignored){
      }
      return builder.buildFuture();
   }
   
   private static Holder<Condition> resolveCondition(Identifier id){
      if(id == null) return null;
      return BorisLib.CONDITIONS.get(id).map(ref -> (Holder<Condition>) ref).orElse(null);
   }
   
   private static Holder<Condition> resolveCondition(String condStr){
      return resolveCondition(Identifier.tryParse(condStr));
   }
   
   // Brigadier's float argument cannot parse infinity, so condition values are read from a string
   private static float parseConditionValue(String valueStr) throws NumberFormatException{
      String normalized = valueStr.trim().toLowerCase(Locale.ROOT);
      if(normalized.startsWith("+")) normalized = normalized.substring(1);
      if(normalized.equals("inf") || normalized.equals("infinity") || normalized.equals("\u221e")) return Float.POSITIVE_INFINITY;
      return Float.parseFloat(normalized);
   }

   private static String formatConditionValue(float value){
      return value == Float.POSITIVE_INFINITY ? "\u221e" : String.valueOf(value);
   }

   private static String optionalName(CommandContext<CommandSourceStack> context){
      try{
         return getString(context, "name");
      }catch(IllegalArgumentException e){
         return null;
      }
   }

   private static String describeParticles(ConditionInstance inst){
      if(inst.getParticles().isEmpty()) return "default";
      return inst.getParticles().get().isNone() ? "none" : "custom";
   }

   private static AttributeModifier.Operation resolveOperation(String opStr){
      try{
         return AttributeModifier.Operation.valueOf(opStr.toUpperCase(Locale.ROOT));
      }catch(IllegalArgumentException e){
         return null;
      }
   }
   
   private static int conditionAddFullWithInflicter(CommandContext<CommandSourceStack> context){
      try{
         Entity inflicter = getEntity(context, "inflictedBy");
         return conditionAdd(context, getBool(context, "particles"), getBool(context, "stacking"), getBool(context, "persistent"), inflicter);
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int conditionAddFull(CommandContext<CommandSourceStack> context){
      try{
         return conditionAdd(context, getBool(context, "particles"), getBool(context, "stacking"), getBool(context, "persistent"), null);
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int conditionAddShort(CommandContext<CommandSourceStack> context){
      try{
         return conditionAdd(context, true, true, false, null);
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int conditionAdd(CommandContext<CommandSourceStack> context, boolean particles, boolean stacking, boolean persistent, Entity inflicter) throws Exception{
      Entity target = getEntity(context, "entity");
      if(!(target instanceof LivingEntity living)){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.not_living_entity"));
         return 0;
      }
      Holder<Condition> holder = resolveCondition(getId(context, "condition"));
      if(holder == null){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.unknown_condition", getId(context, "condition").toString()));
         return 0;
      }
      float value;
      try{
         value = parseConditionValue(getString(context, "value"));
      }catch(NumberFormatException e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.invalid_value", getString(context, "value")));
         return 0;
      }
      int duration = getInteger(context, "duration");
      AttributeModifier.Operation operation = resolveOperation(getString(context, "operation"));
      if(operation == null){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.unknown_operation", getString(context, "operation")));
         return 0;
      }
      Identifier id = getId(context, "identifier");
      UUID inflictedByUuid = inflicter != null ? inflicter.getUUID() : null;
      
      ConditionInstance instance = new ConditionInstance(holder, id, duration, value, stacking, particles, persistent, operation, inflictedByUuid);
      // The name is optional, and shows as literal text unless it is a known translation key
      String name = optionalName(context);
      if(name != null) instance = instance.withName(Component.translatable(name));
      Conditions.AddResult result = Conditions.addCondition(context.getSource().getServer(), living, instance);
      if(result == Conditions.AddResult.REJECTED){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.add.rejected", holder.value().getName(), target.getDisplayName()));
         return 0;
      }
      boolean replaced = result == Conditions.AddResult.REPLACED;
      String shownValue = formatConditionValue(value);
      
      String detailKey;
      Object[] detailArgs;
      if(inflicter != null){
         detailKey = "command.borislib.condition.add.details_full_inflicter";
         detailArgs = new Object[]{id.toString(), shownValue, duration, operation.name(), particles, stacking, persistent, inflicter.getDisplayName()};
      }else if(persistent || !particles || !stacking){
         detailKey = "command.borislib.condition.add.details_full";
         detailArgs = new Object[]{id.toString(), shownValue, duration, operation.name(), particles, stacking, persistent};
      }else{
         detailKey = "command.borislib.condition.add.details_short";
         detailArgs = new Object[]{id.toString(), shownValue, duration, operation.name()};
      }
      
      context.getSource().sendSuccess(() -> Component.translatable(replaced ? "command.borislib.condition.add.replaced" : "command.borislib.condition.add.added",
            holder.value().getName().withColor(TextColor.GREEN),
            target.getDisplayName(),
            Component.translatable(detailKey, detailArgs).withColor(TextColor.GRAY)), true);
      return 1;
   }
   
   private static int conditionRemove(CommandContext<CommandSourceStack> context){
      try{
         Entity target = getEntity(context, "entity");
         if(!(target instanceof LivingEntity living)){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.not_living_entity"));
            return 0;
         }
         Holder<Condition> holder = resolveCondition(getId(context, "condition"));
         if(holder == null){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.unknown_condition", getId(context, "condition").toString()));
            return 0;
         }
         Identifier id = getId(context, "identifier");
         boolean removed = Conditions.removeCondition(context.getSource().getServer(), living, holder, id);
         if(removed){
            context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.remove.success",
                  holder.value().getName().withColor(TextColor.GREEN),
                  Component.literal("[" + id + "]").withColor(TextColor.GRAY),
                  target.getDisplayName()), true);
         }else{
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.remove.not_found",
                  holder.value().getName(), id.toString(), target.getDisplayName()));
         }
         return removed ? 1 : 0;
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int conditionPrune(CommandContext<CommandSourceStack> context){
      int days = getInteger(context, "days");
      int pruned = Conditions.pruneRecords(context.getSource().getServer(), days);
      context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.prune.success", pruned, days), true);
      return pruned;
   }
   
   private static int conditionClear(CommandContext<CommandSourceStack> context){
      try{
         Entity target = getEntity(context, "entity");
         if(!(target instanceof LivingEntity living)){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.not_living_entity"));
            return 0;
         }
         Holder<Condition> holder = resolveCondition(getId(context, "condition"));
         if(holder == null){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.unknown_condition", getId(context, "condition").toString()));
            return 0;
         }
         int removed = Conditions.removeConditions(context.getSource().getServer(), living, holder);
         if(removed > 0){
            context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.clear.success",
                  holder.value().getName().withColor(TextColor.GREEN),
                  target.getDisplayName()), true);
         }else{
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.clear.not_found",
                  holder.value().getName(), target.getDisplayName()));
         }
         return removed;
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int conditionGet(CommandContext<CommandSourceStack> context){
      try{
         Entity target = getEntity(context, "entity");
         if(!(target instanceof LivingEntity living)){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.not_living_entity"));
            return 0;
         }
         Holder<Condition> holder = resolveCondition(getId(context, "condition"));
         if(holder == null){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.unknown_condition", getId(context, "condition").toString()));
            return 0;
         }
         PrevailingCondition stats = Conditions.getPrevailingCondition(living, holder);
         if(!stats.isActive()){
            context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.get.not_active",
                  holder.value().getName().withColor(TextColor.GREEN),
                  target.getDisplayName(),
                  Component.translatable("command.borislib.condition.get.inactive").withColor(TextColor.GRAY)), false);
         }else{
            context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.get.active",
                  holder.value().getNameWithValue(stats.value()).withColor(TextColor.GREEN),
                  target.getDisplayName(),
                  Component.translatable("command.borislib.condition.get.stats", formatConditionValue(stats.value()), stats.fromStacking()).withColor(TextColor.YELLOW)), false);
         }
         return 1;
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int conditionGetInstance(CommandContext<CommandSourceStack> context){
      try{
         Entity target = getEntity(context, "entity");
         Holder<Condition> holder = resolveCondition(getId(context, "condition"));
         if(holder == null){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.unknown_condition", getId(context, "condition").toString()));
            return 0;
         }
         Identifier id = getId(context, "identifier");
         ConditionInstance inst = Conditions.getConditionInstance(target.getUUID(), holder, id);
         if(inst == null){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.get_instance.not_found",
                  holder.value().getName(), id.toString(), target.getDisplayName()));
            return 0;
         }else{
            context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.get_instance.success",
                  holder.value().getName().withColor(TextColor.GREEN),
                  Component.literal("[" + id + "]").withColor(TextColor.GRAY),
                  target.getDisplayName(),
                  Component.translatable("command.borislib.condition.get_instance.details", formatConditionValue(inst.getValue()), inst.getDuration(), inst.getTimer(), inst.getOperation().name(), inst.isStacking(), describeParticles(inst), inst.isPersistent(), inst.getInflictedBy() != null ? inst.getInflictedBy().toString() : "none").withColor(TextColor.YELLOW)), false);
            return 1;
         }
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int conditionGetInstances(CommandContext<CommandSourceStack> context){
      try{
         Entity target = getEntity(context, "entity");
         Holder<Condition> holder = resolveCondition(getId(context, "condition"));
         if(holder == null){
            context.getSource().sendFailure(Component.translatable("command.borislib.condition.unknown_condition", getId(context, "condition").toString()));
            return 0;
         }
         List<ConditionInstance> instances = Conditions.getConditionInstancesOf(target.getUUID(), holder);
         if(instances.isEmpty()){
            context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.get_instances.none",
                  holder.value().getName().withColor(TextColor.GREEN),
                  target.getDisplayName()), false);
         }else{
            context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.get_instances.header",
                  holder.value().getName().withColor(TextColor.GREEN),
                  target.getDisplayName(),
                  Component.literal(String.valueOf(instances.size())).withColor(TextColor.GRAY)), false);
            for(ConditionInstance inst : instances){
               context.getSource().sendSuccess(() -> Component.translatable("command.borislib.condition.get_instances.entry",
                     Component.literal(inst.getId().toString()).withColor(TextColor.AQUA),
                     Component.translatable("command.borislib.condition.get_instance.details", formatConditionValue(inst.getValue()), inst.getDuration(), inst.getTimer(), inst.getOperation().name(), inst.isStacking(), describeParticles(inst), inst.isPersistent(), inst.getInflictedBy() != null ? inst.getInflictedBy().toString() : "none").withColor(TextColor.GRAY)), false);
            }
         }
         return instances.size();
      }catch(Exception e){
         context.getSource().sendFailure(Component.translatable("command.borislib.condition.error", e.getMessage()));
         return 0;
      }
   }
   
   private static int reloadConfig(CommandContext<CommandSourceStack> context){
      if(BorisLib.CONFIG != null){
         BorisLib.CONFIG.read();
         BorisLib.CONFIG.save();
      }
      context.getSource().sendSuccess(() -> Component.translatable("command.borislib.reload.success").withColor(TextColor.GREEN), true);
      return 1;
   }
   
   // ═══════════════════════ sequence testmod suggest helpers ═════════════════════
   
   private static CompletableFuture<Suggestions> suggestInterpTypes(CommandContext<? extends SuggestionContext> context, SuggestionsBuilder builder){
      String start = builder.getRemaining().toLowerCase(Locale.ROOT);
      for(InterpolationType type : InterpolationType.values()){
         String s = type.name();
         if(s.toLowerCase(Locale.ROOT).startsWith(start)) builder.suggest(s);
      }
      return builder.buildFuture();
   }
   
   // ═══════════════════════════ sequence testmod handlers ═══════════════════════
   
   /** Cancel any active sequence on the calling player and restore their state. */
   private static int sequenceCancel(CommandContext<CommandSourceStack> context){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      ServerPlayer player = context.getSource().getPlayer();
      if(!SequenceManager.isInSequence(player.getUUID())){
         context.getSource().sendSuccess(() -> Component.literal("No active sequence to cancel.").withColor(TextColor.YELLOW), false);
         return 0;
      }
      SequenceManager.cancel(player);
      context.getSource().sendSuccess(() -> Component.literal("Sequence cancelled and state restored.").withColor(TextColor.GREEN), false);
      return 1;
   }
   
   /**
    * Starts a cinematic cutscene that sweeps the camera in a full circle around the player.
    *
    * <p>The player is always put into spectator mode (they become the camera).
    * When {@code mannequin=true}, an ArmorStand carrying the player's current equipment
    * is spawned at the player's original position as a visual body stand-in.
    *
    * <p>The camera orbits at a radius of 7 blocks, with a height that undulates via
    * {@code sin(2 * angle)} so the sweep rises and dips twice per revolution.
    * The camera always faces inward toward the player's torso.
    *
    * @param targetLevel dimension the camera path plays out in, or {@code null} to use the
    *                     player's current dimension. The orbit is centered on the player's
    *                     current coordinates regardless of dimension.
    */
   private static int sequenceCutscene(CommandContext<CommandSourceStack> context, boolean spawnMannequin, String interpStr, int durationTicks, ServerLevel targetLevel){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      ServerPlayer player = context.getSource().getPlayer();
      
      InterpolationType interp;
      try{
         interp = InterpolationType.valueOf(interpStr.toUpperCase(Locale.ROOT));
      }catch(IllegalArgumentException e){
         context.getSource().sendFailure(Component.literal("Unknown interpolation '" + interpStr + "'. Valid values: LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT, CUBIC, STEP"));
         return 0;
      }
      
      // Focus point: player torso (eye-height minus a bit so the camera aims at the body center).
      Vec3 focus = player.position().add(0, 1.0, 0);
      double radius = 7.0;
      
      // 9 keyframes spaced evenly around a full 360° circle (i=0 and i=8 share the start angle,
      // creating a clean closed loop).  Height undulates with sin(2*angle) to add visual interest.
      CameraPath.Builder pathBuilder = CameraPath.builder();
      int segments = 8;
      for(int i = 0; i <= segments; i++){
         double t       = (double) i / segments;
         double angle   = 2.0 * Math.PI * t;
         double camX    = focus.x + radius * Math.cos(angle);
         double camZ    = focus.z + radius * Math.sin(angle);
         double camY    = focus.y + 3.0 + 2.0 * Math.sin(angle * 2.0); // undulating height
         
         // Yaw: face inward toward the focus point.
         double dx = focus.x - camX;
         double dz = focus.z - camZ;
         float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
         
         // Pitch: tilt down to keep focus in frame (positive = look down in MC).
         double horizDist = Math.sqrt(dx * dx + dz * dz);
         float pitch = (float) Math.toDegrees(Math.atan2(camY - focus.y, horizDist));
         
         CameraKeyframe.Builder kf = CameraKeyframe.at(t).pos(camX, camY, camZ).rot(yaw, pitch);
         if(i > 0) kf.interp(interp);
         pathBuilder.add(kf.build());
      }
      
      CutsceneSequence sequence = new CutsceneSequence(player.getUUID(), pathBuilder.build(), durationTicks, spawnMannequin,
            targetLevel != null ? targetLevel.dimension() : null);
      boolean started = SequenceManager.start(player, sequence);

      if(started){
         final String mannequinDesc = spawnMannequin ? "mannequin stand-in" : "no body (pure spectator)";
         final InterpolationType finalInterp = interp;
         final String dimensionDesc = targetLevel != null ? (", dimension: " + targetLevel.dimension().identifier()) : "";
         context.getSource().sendSuccess(() -> Component.literal(
               "[Cutscene] Started — " + mannequinDesc + ", interp: " + finalInterp.name() + ", " + durationTicks + " ticks" + dimensionDesc
         ).withColor(TextColor.GREEN), false);
         return 1;
      }else{
         context.getSource().sendFailure(Component.literal("Failed to start cutscene sequence."));
         return 0;
      }
   }
   
   /**
    * Starts an IFrame (invincibility-frame) sequence.
    *
    * <p>When {@code path=true} AND {@code freeze=true}, the player is driven along a
    * sample "forward leap" arc — up 4 blocks, forward 6 blocks — to mimic a dash or
    * burrow ability. When {@code path=false}, the player is pinned at their current position.
    * When {@code freeze=false}, the player can move freely (path is ignored in this case).
    * When {@code lockCamera=true}, the path's yaw/pitch values drive the camera rotation
    * (look is locked). When {@code lockCamera=false} (default), the player has free-look
    * and position syncs use relative rotation to avoid jitter.
    */
   private static int sequenceIFrame(CommandContext<CommandSourceStack> context, boolean immune, boolean freeze, boolean hasPath, boolean lockCamera, int durationTicks){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      ServerPlayer player = context.getSource().getPlayer();
      
      CameraPath movementPath = null;
      if(hasPath && freeze){
         // Build a forward-leap arc: up 4 blocks at peak, landing 6 blocks ahead.
         Vec3 start = player.position();
         double yawRad = Math.toRadians(player.getYRot());
         double fwdX = -Math.sin(yawRad); // MC: forward direction from yaw
         double fwdZ =  Math.cos(yawRad);
         
         movementPath = CameraPath.builder()
               .add(CameraKeyframe.at(0.00).pos(start.x,             start.y,       start.z            ).rot(0, 0).build())
               .add(CameraKeyframe.at(0.35).pos(start.x + fwdX*2,   start.y + 4.0, start.z + fwdZ*2   ).rot(0, 0).interp(InterpolationType.EASE_IN).build())
               .add(CameraKeyframe.at(0.60).pos(start.x + fwdX*4.5, start.y + 1.5, start.z + fwdZ*4.5 ).rot(0, 0).interp(InterpolationType.LINEAR).build())
               .add(CameraKeyframe.at(1.00).pos(start.x + fwdX*6,   start.y,       start.z + fwdZ*6   ).rot(0, 0).interp(InterpolationType.EASE_OUT).build())
               .build();
      }
      
      IFrameSequence sequence = new IFrameSequence(player.getUUID(), durationTicks, immune, freeze, lockCamera, movementPath);
      boolean started = SequenceManager.start(player, sequence);
      
      if(started){
         final String desc = (immune ? "immune" : "vulnerable")
               + ", " + (freeze ? "position frozen" : "free movement")
               + (hasPath && freeze ? " + leap path" : hasPath ? " (path ignored — freeze=false)" : "")
               + (lockCamera && hasPath && freeze ? ", camera locked" : ", free-look");
         context.getSource().sendSuccess(() -> Component.literal("[IFrame] Started — " + desc + ", " + durationTicks + " ticks").withColor(TextColor.GREEN), false);
         return 1;
      }else{
         context.getSource().sendFailure(Component.literal("Failed to start iframe sequence."));
         return 0;
      }
   }
   
   /**
    * Starts a RespawnGhost spectator sequence.
    *
    * <p>When {@code anchor=true} the ghost is tethered near the player's current position
    * with the given max {@code range} in blocks. When {@code anchor=false} the ghost can
    * fly freely anywhere in the world.
    *
    * <p>Note: start this sequence AFTER a respawn event if you want the snapshot restore
    * to return the player to their respawn point (not their pre-ghost position).
    */
   private static int sequenceGhost(CommandContext<CommandSourceStack> context, boolean anchor, float range, int durationTicks){
      if(!context.getSource().isPlayer()){
         context.getSource().sendFailure(Component.translatable("text.borislib.must_be_executed_by_player"));
         return -1;
      }
      ServerPlayer player = context.getSource().getPlayer();
      
      Vec3 anchorPos = anchor ? player.position() : null;
      double maxRange = anchor ? range : -1.0;
      
      RespawnGhostSequence sequence = new RespawnGhostSequence(player.getUUID(), durationTicks, anchorPos, maxRange);
      boolean started = SequenceManager.start(player, sequence);
      
      if(started){
         String anchorDesc = anchor
               ? "anchored at current position, range " + range + " blocks"
               : "free roam (no anchor)";
         context.getSource().sendSuccess(() -> Component.literal("[Ghost] Started — " + anchorDesc + ", " + durationTicks + " ticks").withColor(TextColor.GREEN), false);
         return 1;
      }else{
         context.getSource().sendFailure(Component.literal("Failed to start ghost sequence."));
         return 0;
      }
   }
}

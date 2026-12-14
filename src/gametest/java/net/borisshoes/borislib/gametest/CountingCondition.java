package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.conditions.Condition;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.effect.MobEffectCategory;
import net.minecraft.world.entity.LivingEntity;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Neutral linear test condition that records every hook it receives, per entity, so tests running side by side
 * never see each other's calls.
 */
public class CountingCondition extends Condition {

   private static final Map<UUID, List<String>> EVENTS = new ConcurrentHashMap<>();
   private static final Map<UUID, Integer> TICKS = new ConcurrentHashMap<>();

   public CountingCondition(Identifier id){
      super(id, MobEffectCategory.NEUTRAL);
   }

   /**
    * @param entity the entity
    * @return the hooks fired on the entity so far, in order, as {@code activate:v}, {@code change:old->new} or
    *         {@code deactivate:v}
    */
   public static List<String> events(LivingEntity entity){
      return EVENTS.getOrDefault(entity.getUUID(), List.of());
   }

   /**
    * @param entity the entity
    * @return how many times {@link #onTick} fired on the entity
    */
   public static int ticks(LivingEntity entity){
      return TICKS.getOrDefault(entity.getUUID(), 0);
   }

   private static void record(LivingEntity entity, String event){
      EVENTS.computeIfAbsent(entity.getUUID(), uuid -> new ArrayList<>()).add(event);
   }

   @Override
   public void onTick(MinecraftServer server, LivingEntity entity, float value){
      TICKS.merge(entity.getUUID(), 1, Integer::sum);
   }

   @Override
   public void onActivate(MinecraftServer server, LivingEntity entity, float value){
      record(entity, "activate:" + value);
   }

   @Override
   public void onChange(MinecraftServer server, LivingEntity entity, float oldValue, float newValue){
      record(entity, "change:" + oldValue + "->" + newValue);
   }

   @Override
   public void onDeactivate(MinecraftServer server, LivingEntity entity, float lastValue){
      record(entity, "deactivate:" + lastValue);
   }
}

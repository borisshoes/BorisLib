package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.conditions.Condition;
import net.borisshoes.borislib.datastorage.DataKey;
import net.borisshoes.borislib.datastorage.DataRegistry;
import net.fabricmc.api.ModInitializer;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;

/**
 * Entrypoint of the gametest mod: registers the condition and data keys the tests use.
 */
public class BorisLibGameTests implements ModInitializer {

   public static final String MOD_ID = "borislib-test";

   public static final Holder<Condition> COUNTING = BorisLib.registerCondition(new CountingCondition(id("counting")));

   public static final DataKey<CounterData> GLOBAL_COUNTER = DataRegistry.register(DataKey.ofGlobal(id("counter"), CounterData::new));
   public static final DataKey<CounterData> WORLD_COUNTER = DataRegistry.register(DataKey.ofWorld(id("counter"), world -> new CounterData()));
   public static final DataKey<CounterData> PLAYER_COUNTER = DataRegistry.register(DataKey.ofPlayer(id("counter"), uuid -> new CounterData()));

   @Override
   public void onInitialize(){
      // The fields above register everything when the class loads
   }

   public static Identifier id(String path){
      return Identifier.fromNamespaceAndPath(MOD_ID, path);
   }
}

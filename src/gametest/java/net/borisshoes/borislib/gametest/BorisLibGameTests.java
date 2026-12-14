package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.conditions.Condition;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.datastorage.DataKey;
import net.borisshoes.borislib.datastorage.DataRegistry;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerLifecycleEvents;
import net.minecraft.core.Holder;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.resources.Identifier;

/**
 * Entrypoint of the gametest mod: registers the condition and data keys the tests use and makes BorisLib usable on
 * the headless gametest server.
 */
public class BorisLibGameTests implements ModInitializer {

   public static final String MOD_ID = "borislib-test";

   public static final Holder<Condition> COUNTING = BorisLib.registerCondition(new CountingCondition(id("counting")));

   public static final DataKey<CounterData> GLOBAL_COUNTER = DataRegistry.register(DataKey.ofGlobal(id("counter"), CounterData::new));
   public static final DataKey<CounterData> WORLD_COUNTER = DataRegistry.register(DataKey.ofWorld(id("counter"), world -> new CounterData()));
   public static final DataKey<CounterData> PLAYER_COUNTER = DataRegistry.register(DataKey.ofPlayer(id("counter"), uuid -> new CounterData()));

   @Override
   public void onInitialize(){
      // BorisLib only learns about the server from its dedicated and integrated server mixins, and the gametest server
      // is neither. Do here what DedicatedServerMixin does, before SERVER_STARTED needs it.
      ServerLifecycleEvents.SERVER_STARTING.register(server -> {
         if(server instanceof GameTestServer && BorisLib.SERVER == null){
            BorisLib.SERVER = server;
            DataAccess.onServerStarted(server);
         }
      });
   }

   public static Identifier id(String path){
      return Identifier.fromNamespaceAndPath(MOD_ID, path);
   }
}

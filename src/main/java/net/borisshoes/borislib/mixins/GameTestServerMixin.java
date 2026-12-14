package net.borisshoes.borislib.mixins;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.datastorage.DataAccess;
import net.minecraft.gametest.framework.GameTestServer;
import net.minecraft.server.MinecraftServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(GameTestServer.class)
public class GameTestServerMixin {

   // Same moment as DedicatedServerMixin: without it a gametest server (ours or a dependent mod's) crashes on start
   // because BorisLib.SERVER is never set
   @Inject(method = "initServer", at = @At(value = "INVOKE", target = "Lnet/minecraft/gametest/framework/GameTestServer;setPlayerList(Lnet/minecraft/server/players/PlayerList;)V"))
   private void borislib$initializeServer(CallbackInfoReturnable<Boolean> cir){
      MinecraftServer server = (MinecraftServer) (Object) this;
      BorisLib.SERVER = server;
      DataAccess.onServerStarted(server);
   }
}

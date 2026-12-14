package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.datastorage.DataAccess;
import net.borisshoes.borislib.sequences.IFrameSequence;
import net.borisshoes.borislib.sequences.PlayerSequence;
import net.borisshoes.borislib.sequences.PlayerSnapshot;
import net.borisshoes.borislib.sequences.SequenceManager;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.GameType;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

public class SequenceGameTests {

   /** Sequence that only records the hooks it receives. */
   private static class RecordingSequence extends PlayerSequence {
      private final int duration;
      private final boolean failOnStart;
      final List<String> events = new ArrayList<>();

      RecordingSequence(UUID playerUUID, int duration, boolean failOnStart){
         super(playerUUID);
         this.duration = duration;
         this.failOnStart = failOnStart;
      }

      @Override
      public void onStart(ServerPlayer player){
         events.add("start");
         if(failOnStart){
            player.setGameMode(GameType.SPECTATOR);
            throw new IllegalStateException("Intentional test failure in onStart, ignore");
         }
      }

      @Override
      public void onTick(ServerPlayer player, int tick){
         events.add("tick:" + tick);
      }

      @Override
      public void onEnd(ServerPlayer player, boolean cancelled){
         events.add("end:" + cancelled);
      }

      @Override
      public int getDurationTicks(){
         return duration;
      }
   }

   // The only mock player that is in the player list with a connection, which sequences need
   @SuppressWarnings("removal")
   private static ServerPlayer survivalPlayer(GameTestHelper helper){
      ServerPlayer player = helper.makeMockServerPlayerInLevel();
      player.setGameMode(GameType.SURVIVAL);
      return player;
   }

   private static PlayerSnapshot snapshot(ServerPlayer player){
      return DataAccess.getPlayer(player.getUUID(), PlayerSnapshot.KEY);
   }

   private static void assertRestored(GameTestHelper helper, ServerPlayer player){
      helper.assertTrue(!SequenceManager.isInSequence(player.getUUID()), "player no longer in a sequence");
      helper.assertTrue(!player.isPermanentlyInvulnerable(), "invulnerability restored");
      helper.assertValueEqual(player.gameMode.getGameModeForPlayer(), GameType.SURVIVAL, "game mode restored");
      helper.assertTrue(!snapshot(player).isActive(), "snapshot cleared");
   }

   @GameTest(maxTicks = 40)
   public void iFrameSequenceGrantsImmunityAndPinsThePlayer(GameTestHelper helper){
      ServerPlayer player = survivalPlayer(helper);
      Vec3 start = player.position();

      helper.assertTrue(SequenceManager.start(player, new IFrameSequence(player.getUUID(), 6, true, true, null)), "sequence started");
      helper.assertTrue(SequenceManager.isInSequence(player.getUUID(), IFrameSequence.class), "player in an i-frame sequence");
      helper.assertTrue(player.isPermanentlyInvulnerable(), "player invulnerable during the sequence");
      helper.assertTrue(snapshot(player).isActive(), "snapshot taken");
      helper.assertValueEqual(snapshot(player).getSequenceType(), "IFrameSequence", "snapshot sequence type");

      player.setPos(start.add(5.0, 0.0, 0.0));
      helper.runAfterDelay(2, () -> helper.assertTrue(player.position().distanceTo(start) < 1.0e-6, "position pinned during the sequence, got " + player.position()));
      helper.succeedWhen(() -> {
         assertRestored(helper, player);
         helper.assertTrue(player.position().distanceTo(start) < 1.0e-6, "player left at the pinned position, got " + player.position());
      });
   }

   @GameTest(maxTicks = 40)
   public void cancelEndsAnIndefiniteSequenceAndRestores(GameTestHelper helper){
      ServerPlayer player = survivalPlayer(helper);
      helper.assertTrue(SequenceManager.start(player, new IFrameSequence(player.getUUID(), -1, true, false, null)), "sequence started");

      helper.runAfterDelay(5, () -> {
         helper.assertTrue(SequenceManager.isInSequence(player.getUUID()), "indefinite sequence still running");
         helper.assertTrue(player.isPermanentlyInvulnerable(), "player still invulnerable");
         SequenceManager.cancel(player);
         assertRestored(helper, player);
         helper.succeed();
      });
   }

   @GameTest(maxTicks = 40)
   public void hurtCooldownIsNotRestoredAsPermanentInvulnerability(GameTestHelper helper){
      ServerPlayer player = survivalPlayer(helper);
      // Just hit: isInvulnerable() is true for the cooldown, but the player is not permanently invulnerable
      player.setInvulnerableTime(20);
      helper.assertTrue(player.isInvulnerable(), "hurt cooldown counts as invulnerable");
      helper.assertTrue(SequenceManager.start(player, new RecordingSequence(player.getUUID(), -1, false)), "sequence started");
      helper.assertTrue(!snapshot(player).wasInvulnerable(), "snapshot records only permanent invulnerability");

      helper.runAfterDelay(2, () -> {
         SequenceManager.cancel(player);
         assertRestored(helper, player);
         helper.succeed();
      });
   }

   @GameTest(maxTicks = 40)
   public void hooksRunInOrderUntilTheDurationEnds(GameTestHelper helper){
      ServerPlayer player = survivalPlayer(helper);
      RecordingSequence sequence = new RecordingSequence(player.getUUID(), 3, false);
      helper.assertTrue(SequenceManager.start(player, sequence), "sequence started");
      helper.assertTrue(SequenceManager.getActiveSequence(player.getUUID()) == sequence, "active sequence");

      helper.succeedWhen(() -> {
         helper.assertValueEqual(sequence.events, List.of("start", "tick:0", "tick:1", "tick:2", "end:false"), "hook order");
         helper.assertValueEqual(sequence.getTicksElapsed(), 3, "ticks elapsed");
         assertRestored(helper, player);
      });
   }

   @GameTest
   public void startingASecondSequenceCancelsTheFirst(GameTestHelper helper){
      ServerPlayer player = survivalPlayer(helper);
      RecordingSequence first = new RecordingSequence(player.getUUID(), -1, false);
      RecordingSequence second = new RecordingSequence(player.getUUID(), -1, false);

      SequenceManager.start(player, first);
      SequenceManager.start(player, second);
      helper.assertValueEqual(first.events, List.of("start", "end:true"), "first sequence hooks");
      helper.assertTrue(SequenceManager.getActiveSequence(player.getUUID()) == second, "second sequence active");
      helper.assertTrue(snapshot(player).isActive(), "snapshot kept for the second sequence");

      SequenceManager.cancel(player);
      helper.assertValueEqual(second.events, List.of("start", "end:true"), "second sequence hooks");
      assertRestored(helper, player);
      helper.succeed();
   }

   @GameTest
   public void failingOnStartRestoresThePlayer(GameTestHelper helper){
      ServerPlayer player = survivalPlayer(helper);

      helper.assertTrue(!SequenceManager.start(player, new RecordingSequence(player.getUUID(), 10, true)), "start reports failure");
      assertRestored(helper, player);
      helper.succeed();
   }
}

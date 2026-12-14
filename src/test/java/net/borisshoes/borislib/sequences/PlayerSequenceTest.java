package net.borisshoes.borislib.sequences;

import net.minecraft.server.level.ServerPlayer;
import org.junit.jupiter.api.Test;

import java.util.UUID;

import static org.junit.jupiter.api.Assertions.*;

class PlayerSequenceTest {
   private static final UUID PLAYER = UUID.fromString("12345678-1234-4234-8234-123456789abc");

   private static PlayerSequence sequence(int duration){
      return new PlayerSequence(PLAYER) {
         @Override
         public void onStart(ServerPlayer player){
         }

         @Override
         public void onTick(ServerPlayer player, int tick){
         }

         @Override
         public void onEnd(ServerPlayer player, boolean cancelled){
         }

         @Override
         public int getDurationTicks(){
            return duration;
         }
      };
   }

   @Test
   void startsAtTickZero(){
      PlayerSequence sequence = sequence(40);
      assertEquals(PLAYER, sequence.getPlayerUUID());
      assertEquals(0, sequence.getTicksElapsed());
      assertEquals(40, sequence.getDurationTicks());
   }

   @Test
   void incrementTickCounts(){
      PlayerSequence sequence = sequence(-1);
      for(int i = 0; i < 100; i++){
         sequence.incrementTick();
      }
      assertEquals(100, sequence.getTicksElapsed());
      // Nothing caps the counter at the duration; SequenceManager ends the sequence
      assertEquals(-1, sequence.getDurationTicks());
   }

   @Test
   void blocksNothingByDefault(){
      PlayerSequence sequence = sequence(20);
      assertFalse(sequence.blocksMovement());
      assertFalse(sequence.blocksLook());
      assertFalse(sequence.restrictsSpectatorAbuse());
   }

   @Test
   void sequencesAreIndependent(){
      PlayerSequence first = sequence(20);
      PlayerSequence second = sequence(20);
      first.incrementTick();
      assertEquals(1, first.getTicksElapsed());
      assertEquals(0, second.getTicksElapsed());
   }
}

package net.borisshoes.borislib.timers;

import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class TickTimerCallbackTest {

   private static class CountingTimer extends TickTimerCallback {
      int fired;

      CountingTimer(int time, ItemStack item){
         super(time, item, null);
      }

      @Override
      public void onTimer(){
         fired++;
      }

      ItemStack getItem(){
         return item;
      }
   }

   @BeforeAll
   static void bootstrap(){
      // ItemStack needs the item registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   /** Drives a timer the way BorisLib's tick callbacks do and returns the tick on which it fired. */
   private static int ticksUntilFired(TickTimerCallback timer){
      for(int tick = 1; tick <= 1000; tick++){
         if(timer.decreaseTimer() > 0) continue;
         timer.onTimer();
         return tick;
      }
      return -1;
   }

   @Test
   void startsWithTheGivenTime(){
      assertEquals(40, new CountingTimer(40, null).getTimer());
      assertEquals(0, new CountingTimer(0, null).getTimer());
   }

   @Test
   void decreaseTimerReturnsTheValueBeforeDecrementing(){
      CountingTimer timer = new CountingTimer(2, null);
      assertEquals(2, timer.decreaseTimer());
      assertEquals(1, timer.getTimer());
      assertEquals(1, timer.decreaseTimer());
      assertEquals(0, timer.decreaseTimer());
      // Keeps counting below zero
      assertEquals(-1, timer.decreaseTimer());
      assertEquals(-2, timer.getTimer());
   }

   @Test
   void firesOnTheTickAfterItsTimeRunsOut(){
      assertEquals(1, ticksUntilFired(new CountingTimer(0, null)));
      assertEquals(2, ticksUntilFired(new CountingTimer(1, null)));
      assertEquals(21, ticksUntilFired(new CountingTimer(20, null)));
      // A negative time fires straight away
      assertEquals(1, ticksUntilFired(new CountingTimer(-5, null)));
   }

   @Test
   void setTimerRestartsTheCountdown(){
      CountingTimer timer = new CountingTimer(5, null);
      timer.decreaseTimer();
      timer.decreaseTimer();
      timer.setTimer(10);
      assertEquals(10, timer.getTimer());
      assertEquals(11, ticksUntilFired(timer));
      assertEquals(1, timer.fired);
   }

   @Test
   void carriesItemAndPlayer(){
      // EMPTY is the only stack that can exist without a server binding item components
      ItemStack stack = ItemStack.EMPTY;
      CountingTimer timer = new CountingTimer(5, stack);
      assertSame(stack, timer.getItem());
      assertNull(timer.getPlayer());
   }
}

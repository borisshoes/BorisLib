package net.borisshoes.borislib.timers;

import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class GenericTimerTest {

   @Test
   void runsTheTaskWhenFired(){
      AtomicInteger runs = new AtomicInteger();
      GenericTimer timer = new GenericTimer(40, runs::incrementAndGet);
      assertEquals(0, runs.get());
      timer.onTimer();
      assertEquals(1, runs.get());
   }

   @Test
   void eachFireRunsTheTaskAgain(){
      // Firing once is the driver's job; the timer itself does not guard against repeats
      AtomicInteger runs = new AtomicInteger();
      GenericTimer timer = new GenericTimer(0, runs::incrementAndGet);
      timer.onTimer();
      timer.onTimer();
      assertEquals(2, runs.get());
   }

   @Test
   void countsDownFromTheGivenDelay(){
      AtomicInteger runs = new AtomicInteger();
      GenericTimer timer = new GenericTimer(3, runs::incrementAndGet);
      assertEquals(3, timer.getTimer());
      int ticks = 0;
      while(timer.decreaseTimer() > 0){
         ticks++;
      }
      assertEquals(3, ticks);
      assertEquals(0, runs.get());
   }

   @Test
   void hasNoPlayer(){
      assertNull(new GenericTimer(1, () -> {}).getPlayer());
   }

   @Test
   void taskExceptionsPropagate(){
      GenericTimer timer = new GenericTimer(0, () -> {
         throw new IllegalStateException("boom");
      });
      assertThrows(IllegalStateException.class, timer::onTimer);
   }
}

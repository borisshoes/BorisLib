package net.borisshoes.borislib.timers;

import net.borisshoes.borislib.BorisLib;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class RepeatTimerTest {
   private List<TickTimerCallback> before;

   @BeforeAll
   static void bootstrap(){
      // RepeatTimer reschedules through BorisLib, whose static init registers items
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @BeforeEach
   void snapshotTimers(){
      before = new ArrayList<>(BorisLib.SERVER_TIMER_CALLBACKS);
   }

   @AfterEach
   void restoreTimers(){
      BorisLib.SERVER_TIMER_CALLBACKS.clear();
      BorisLib.SERVER_TIMER_CALLBACKS.addAll(before);
   }

   /** Removes and returns the timers queued since the test started. */
   private List<TickTimerCallback> takeQueued(){
      List<TickTimerCallback> queued = new ArrayList<>(BorisLib.SERVER_TIMER_CALLBACKS.subList(before.size(), BorisLib.SERVER_TIMER_CALLBACKS.size()));
      BorisLib.SERVER_TIMER_CALLBACKS.subList(before.size(), BorisLib.SERVER_TIMER_CALLBACKS.size()).clear();
      return queued;
   }

   @Test
   void firstFireWaitsOneInterval(){
      assertEquals(20, new RepeatTimer(20, 5, () -> {}, null).getTimer());
   }

   @Test
   void eachFireQueuesTheNextOnTheServerDriver(){
      AtomicInteger runs = new AtomicInteger();
      TickTimerCallback timer = new RepeatTimer(10, 3, runs::incrementAndGet, null);
      for(int i = 1; i <= 3; i++){
         timer.onTimer();
         assertEquals(i, runs.get());
         List<TickTimerCallback> queued = takeQueued();
         if(i < 3){
            assertEquals(1, queued.size());
            TickTimerCallback next = assertInstanceOf(RepeatTimer.class, queued.getFirst());
            assertEquals(10, next.getTimer());
            assertNotSame(timer, next);
            timer = next;
         }else{
            assertEquals(List.of(), queued);
         }
      }
   }

   @Test
   void zeroOrOneRepeatsRunOnce(){
      AtomicInteger runs = new AtomicInteger();
      for(int ticks : new int[]{1, 0, -3}){
         new RepeatTimer(5, ticks, runs::incrementAndGet, null).onTimer();
         assertEquals(List.of(), takeQueued());
      }
      assertEquals(3, runs.get());
   }

   @Test
   void throwingTaskStopsTheRepeats(){
      RepeatTimer timer = new RepeatTimer(5, 4, () -> {
         throw new IllegalStateException("boom");
      }, null);
      assertThrows(IllegalStateException.class, timer::onTimer);
      assertEquals(List.of(), takeQueued());
   }
}

package net.borisshoes.borislib.callbacks;

import net.borisshoes.borislib.timers.GenericTimer;
import org.junit.jupiter.api.Test;

import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.*;

class ServerTickCallbackTest {

   @Test
   void runTimerFiresTheTimer(){
      AtomicInteger runs = new AtomicInteger();
      ServerTickCallback.runTimer(new GenericTimer(0, runs::incrementAndGet));
      assertEquals(1, runs.get());
   }

   @Test
   void runTimerSwallowsExceptions(){
      GenericTimer timer = new GenericTimer(0, () -> {
         throw new IllegalStateException("boom");
      });
      assertDoesNotThrow(() -> ServerTickCallback.runTimer(timer));
   }

   @Test
   void runTimerLetsErrorsThrough(){
      // Only Exceptions are isolated; an Error such as running out of memory still propagates
      GenericTimer timer = new GenericTimer(0, () -> {
         throw new StackOverflowError();
      });
      assertThrows(StackOverflowError.class, () -> ServerTickCallback.runTimer(timer));
   }
}

package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.BorisLib;
import net.borisshoes.borislib.timers.GenericTimer;
import net.borisshoes.borislib.timers.RepeatTimer;
import net.borisshoes.borislib.timers.TickTimerCallback;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;

import java.util.ArrayList;
import java.util.List;

public class TimerGameTests {

   // Delays are measured against a 0-delay timer queued at the same moment, so the result does not depend on where
   // in the tick the test body runs relative to BorisLib's end-of-tick timer pass

   @GameTest(maxTicks = 40)
   public void serverTimerFiresAfterItsDelay(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      int[] fired = {-1, -1, 0};
      BorisLib.addTickTimerCallback(new GenericTimer(0, () -> fired[0] = server.getTickCount()));
      BorisLib.addTickTimerCallback(new GenericTimer(7, () -> {
         fired[1] = server.getTickCount();
         fired[2]++;
      }));

      helper.runAfterDelay(20, () -> {
         helper.assertTrue(fired[0] >= 0, "0-delay timer fired");
         helper.assertValueEqual(fired[1] - fired[0], 7, "ticks between the 0-delay and 7-delay timers");
         helper.assertValueEqual(fired[2], 1, "times the 7-delay timer fired");
         helper.succeed();
      });
   }

   @GameTest(maxTicks = 40)
   public void worldTimerFiresAfterItsDelay(GameTestHelper helper){
      ServerLevel level = helper.getLevel();
      MinecraftServer server = level.getServer();
      int[] fired = {-1, -1, 0};
      BorisLib.addTickTimerCallback(level, new GenericTimer(0, () -> fired[0] = server.getTickCount()));
      BorisLib.addTickTimerCallback(level, new GenericTimer(7, () -> {
         fired[1] = server.getTickCount();
         fired[2]++;
      }));

      helper.runAfterDelay(20, () -> {
         helper.assertTrue(fired[0] >= 0, "0-delay world timer fired");
         helper.assertValueEqual(fired[1] - fired[0], 7, "ticks between the 0-delay and 7-delay world timers");
         helper.assertValueEqual(fired[2], 1, "times the 7-delay world timer fired");
         helper.succeed();
      });
   }

   @GameTest(maxTicks = 40)
   public void zeroDelayServerTimerFromATimerFiresTheSameTick(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      int[] fired = {-1, -1};
      BorisLib.addTickTimerCallback(new GenericTimer(3, () -> {
         fired[0] = server.getTickCount();
         BorisLib.addTickTimerCallback(new GenericTimer(0, () -> fired[1] = server.getTickCount()));
      }));

      helper.runAfterDelay(15, () -> {
         helper.assertTrue(fired[0] >= 0, "outer timer fired");
         helper.assertValueEqual(fired[1], fired[0], "tick of the nested 0-delay timer");
         helper.succeed();
      });
   }

   @GameTest(maxTicks = 40)
   public void zeroDelayWorldTimerFromATimerFiresTheSameTick(GameTestHelper helper){
      ServerLevel level = helper.getLevel();
      MinecraftServer server = level.getServer();
      int[] fired = {-1, -1};
      BorisLib.addTickTimerCallback(level, new GenericTimer(3, () -> {
         fired[0] = server.getTickCount();
         BorisLib.addTickTimerCallback(level, new GenericTimer(0, () -> fired[1] = server.getTickCount()));
      }));

      helper.runAfterDelay(15, () -> {
         helper.assertTrue(fired[0] >= 0, "outer world timer fired");
         helper.assertValueEqual(fired[1], fired[0], "tick of the nested 0-delay world timer");
         helper.succeed();
      });
   }

   @GameTest(maxTicks = 60)
   public void repeatTimerRunsEveryIntervalTheRequestedTimes(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      int[] start = {-1};
      List<Integer> serverFires = new ArrayList<>();
      List<Integer> worldFires = new ArrayList<>();
      BorisLib.addTickTimerCallback(new GenericTimer(0, () -> start[0] = server.getTickCount()));
      BorisLib.addTickTimerCallback(new RepeatTimer(3, 4, () -> serverFires.add(server.getTickCount()), null));
      BorisLib.addTickTimerCallback(helper.getLevel(), new RepeatTimer(3, 4, () -> worldFires.add(server.getTickCount()), helper.getLevel()));

      helper.runAfterDelay(30, () -> {
         int s = start[0];
         helper.assertValueEqual(serverFires, List.of(s + 3, s + 6, s + 9, s + 12), "server repeat timer fire ticks");
         helper.assertValueEqual(worldFires.size(), 4, "world repeat timer fire count");
         for(int i = 1; i < worldFires.size(); i++){
            helper.assertValueEqual(worldFires.get(i) - worldFires.get(i - 1), 3, "world repeat timer interval");
         }
         helper.succeed();
      });
   }

   @GameTest(maxTicks = 40)
   public void throwingTimerDoesNotStopTheOthers(GameTestHelper helper){
      boolean[] ran = {false};
      TickTimerCallback throwing = new GenericTimer(1, () -> {
         throw new IllegalStateException("Intentional test failure in a timer, ignore");
      });
      BorisLib.addTickTimerCallback(throwing);
      BorisLib.addTickTimerCallback(new GenericTimer(1, () -> ran[0] = true));

      helper.runAfterDelay(10, () -> {
         helper.assertTrue(ran[0], "timer queued after a throwing one still fired");
         helper.assertTrue(!BorisLib.SERVER_TIMER_CALLBACKS.contains(throwing), "throwing timer was removed");
         helper.succeed();
      });
   }
}

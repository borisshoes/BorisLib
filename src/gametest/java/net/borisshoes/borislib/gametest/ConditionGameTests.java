package net.borisshoes.borislib.gametest;

import net.borisshoes.borislib.conditions.ConditionInstance;
import net.borisshoes.borislib.conditions.Conditions;
import net.fabricmc.fabric.api.gametest.v1.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.resources.Identifier;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.scores.PlayerTeam;

import java.util.List;
import java.util.Optional;

import static net.borisshoes.borislib.gametest.BorisLibGameTests.COUNTING;
import static net.borisshoes.borislib.gametest.BorisLibGameTests.id;

public class ConditionGameTests {
   private static final Identifier A = id("source_a");
   private static final Identifier B = id("source_b");
   private static final float EPSILON = 1e-5f;

   private static Pig spawnPig(GameTestHelper helper){
      return helper.spawnWithNoFreeWill(EntityTypes.PIG, 2, 2, 2);
   }

   private static void assertNear(GameTestHelper helper, double expected, double actual, String what){
      helper.assertTrue(Math.abs(expected - actual) < EPSILON, what + ": expected " + expected + " but was " + actual);
   }

   @GameTest
   public void addReplaceAndRemoveFireHooks(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);

      helper.assertValueEqual(Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 1.0f)), Conditions.AddResult.ADDED, "first add");
      helper.assertTrue(Conditions.isActive(pig, COUNTING), "condition active after add");
      assertNear(helper, 1.0f, Conditions.getConditionValue(pig, COUNTING), "value after first add");

      // Stacking ADD_VALUE instances sum
      helper.assertValueEqual(Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, B, ConditionInstance.INFINITE_DURATION, 2.0f)), Conditions.AddResult.ADDED, "second add");
      assertNear(helper, 3.0f, Conditions.getConditionValue(pig, COUNTING), "value after second add");

      // Same (condition, id) pair replaces in place
      helper.assertValueEqual(Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 0.5f)), Conditions.AddResult.REPLACED, "re-add of A");
      assertNear(helper, 2.5f, Conditions.getConditionValue(pig, COUNTING), "value after replace");
      helper.assertValueEqual(Conditions.getConditionInstancesOf(pig.getUUID(), COUNTING).size(), 2, "instance count");
      assertNear(helper, 0.5f, Conditions.getConditionInstance(pig.getUUID(), COUNTING, A).getValue(), "replaced instance value");
      assertNear(helper, 2.5f, Conditions.getConditionValue(pig.getUUID(), COUNTING), "value by UUID");

      helper.assertTrue(Conditions.removeCondition(server, pig, COUNTING, A), "removing A");
      helper.assertTrue(!Conditions.removeCondition(server, pig, COUNTING, A), "removing A twice");
      assertNear(helper, 2.0f, Conditions.getConditionValue(pig, COUNTING), "value after removing A");

      helper.assertValueEqual(Conditions.removeConditions(server, pig, COUNTING), 1, "instances removed by type");
      helper.assertTrue(!Conditions.isActive(pig, COUNTING), "condition inactive after removing all");
      helper.assertTrue(Conditions.getConditionInstances(pig.getUUID()).isEmpty(), "no instances left");
      helper.assertTrue(Conditions.getConditionData().get(pig.getUUID()) == null, "empty record dropped from the store");

      helper.assertValueEqual(CountingCondition.events(pig), List.of("activate:1.0", "change:1.0->3.0", "change:3.0->2.5", "change:2.5->2.0", "deactivate:2.0"), "hook order");
      helper.succeed();
   }

   @GameTest
   public void addIfStrongerKeepsTheStrongerInstance(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);

      Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 2.0f));
      helper.assertValueEqual(Conditions.addConditionIfStronger(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 1.0f)), Conditions.AddResult.REJECTED, "weaker instance");
      assertNear(helper, 2.0f, Conditions.getConditionValue(pig, COUNTING), "value after weaker add");
      helper.assertValueEqual(Conditions.addConditionIfStronger(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 2.0f)), Conditions.AddResult.REPLACED, "equal instance");
      helper.assertValueEqual(Conditions.addConditionIfStronger(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 3.0f)), Conditions.AddResult.REPLACED, "stronger instance");
      assertNear(helper, 3.0f, Conditions.getConditionValue(pig, COUNTING), "value after stronger add");
      Conditions.removeAllConditions(server, pig);
      helper.succeed();
   }

   @GameTest
   public void nonStackingInstancesCompete(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);

      Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 4.0f, false, true, AttributeModifier.Operation.ADD_VALUE));
      Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, B, ConditionInstance.INFINITE_DURATION, 3.0f, false, true, AttributeModifier.Operation.ADD_VALUE));
      assertNear(helper, 4.0f, Conditions.getConditionValue(pig, COUNTING), "strongest non-stacking instance prevails");
      helper.assertTrue(!Conditions.getPrevailingCondition(pig, COUNTING).fromStacking(), "prevailing value comes from a non-stacking instance");
      Conditions.removeCondition(server, pig, COUNTING, A);
      assertNear(helper, 3.0f, Conditions.getConditionValue(pig, COUNTING), "next strongest after removal");
      Conditions.removeAllConditions(server, pig);
      helper.succeed();
   }

   @GameTest(maxTicks = 60)
   public void instancesExpireWithEntityTicks(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);

      Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, A, 5, 1.0f));
      Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, B, 15, 2.0f));
      assertNear(helper, 3.0f, Conditions.getConditionValue(pig, COUNTING), "value with both instances");

      helper.runAfterDelay(10, () -> {
         assertNear(helper, 2.0f, Conditions.getConditionValue(pig, COUNTING), "value once the short instance expired");
         helper.assertValueEqual(Conditions.getConditionInstancesOf(pig.getUUID(), COUNTING).size(), 1, "instances left after the first expiry");
      });
      helper.runAfterDelay(25, () -> {
         helper.assertTrue(!Conditions.isActive(pig, COUNTING), "condition inactive once every instance expired");
         helper.assertTrue(Conditions.getConditionInstances(pig.getUUID()).isEmpty(), "no instances left");
         helper.assertValueEqual(CountingCondition.events(pig), List.of("activate:1.0", "change:1.0->3.0", "change:3.0->2.0", "deactivate:2.0"), "hook order");
         // onTick fires after expired instances are dropped, so the 15 tick instance is ticked 14 times
         helper.assertValueEqual(CountingCondition.ticks(pig), 14, "onTick calls");
         helper.succeed();
      });
   }

   @GameTest
   public void cleanseCanSkipPersistentInstances(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);

      ConditionInstance persistent = new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 1.0f, true, Optional.empty(), true, AttributeModifier.Operation.ADD_VALUE, null);
      Conditions.addCondition(server, pig, persistent);
      Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, B, ConditionInstance.INFINITE_DURATION, 2.0f));

      helper.assertValueEqual(Conditions.removeConditionsIf(server, pig, instance -> !instance.isPersistent()), 1, "instances cleansed");
      helper.assertValueEqual(Conditions.getConditionInstances(pig.getUUID()), List.of(persistent), "remaining instances");
      assertNear(helper, 1.0f, Conditions.getConditionValue(pig, COUNTING), "value after cleanse");
      Conditions.removeAllConditions(server, pig);
      helper.succeed();
   }

   @GameTest
   public void attributeConditionsUseTransientModifiers(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);
      AttributeInstance gravity = pig.getAttribute(Attributes.GRAVITY);
      Identifier modifierId = Conditions.GRAVITAS.value().getId();
      double base = gravity.getValue();

      Conditions.addCondition(server, pig, new ConditionInstance(Conditions.GRAVITAS, A, ConditionInstance.INFINITE_DURATION, 1.0f));
      AttributeModifier modifier = gravity.getModifier(modifierId);
      helper.assertTrue(modifier != null, "Gravitas modifier added on activation");
      helper.assertValueEqual(modifier.operation(), AttributeModifier.Operation.ADD_MULTIPLIED_BASE, "modifier operation");
      assertNear(helper, 1.0, modifier.amount(), "modifier amount");
      helper.assertTrue(!gravity.getPermanentModifiers().contains(modifier), "modifier is transient");
      assertNear(helper, base * 2.0, gravity.getValue(), "gravity doubled");

      Conditions.addCondition(server, pig, new ConditionInstance(Conditions.GRAVITAS, B, ConditionInstance.INFINITE_DURATION, 0.5f));
      assertNear(helper, 1.5, gravity.getModifier(modifierId).amount(), "modifier amount after change");
      helper.assertTrue(gravity.getPermanentModifiers().isEmpty(), "still no permanent modifiers");

      Conditions.removeAllConditions(server, pig);
      helper.assertTrue(!gravity.hasModifier(modifierId), "modifier removed on deactivation");
      assertNear(helper, base, gravity.getValue(), "gravity restored");
      helper.succeed();
   }

   @GameTest
   public void entityLoadReattachesAttributeModifiers(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);
      AttributeInstance armor = pig.getAttribute(Attributes.ARMOR);
      Identifier modifierId = Conditions.SUNDER.value().getId();

      Conditions.addCondition(server, pig, new ConditionInstance(Conditions.SUNDER, A, ConditionInstance.INFINITE_DURATION, 1.0f));
      helper.assertTrue(armor.hasModifier(modifierId), "Sunder modifier added");
      // A reloaded entity has lost its transient modifiers; the entity-load hook must put them back
      armor.removeModifier(modifierId);
      Conditions.onEntityLoad(pig, helper.getLevel());
      AttributeModifier modifier = armor.getModifier(modifierId);
      helper.assertTrue(modifier != null, "modifier reattached on entity load");
      assertNear(helper, -0.5, modifier.amount(), "reattached modifier amount (attenuate(1) - 1)");
      helper.assertTrue(armor.getPermanentModifiers().isEmpty(), "reattached modifier is transient");
      Conditions.removeAllConditions(server, pig);
      helper.assertTrue(!armor.hasModifier(modifierId), "modifier removed on deactivation");
      helper.succeed();
   }

   @GameTest
   public void conditionsTheEntityCannotTakeAreRejected(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);

      // Span only applies to players
      helper.assertValueEqual(Conditions.addCondition(server, pig, new ConditionInstance(Conditions.SPAN, A, ConditionInstance.INFINITE_DURATION, 1.0f)), Conditions.AddResult.REJECTED, "players-only condition on a pig");
      helper.assertTrue(Conditions.getConditionInstances(pig.getUUID()).isEmpty(), "rejected add stores nothing");
      helper.assertTrue(Conditions.getConditionData().get(pig.getUUID()) == null, "rejected add creates no record");
      helper.succeed();
   }

   @GameTest
   public void harmfulConditionsSkipAllies(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig target = spawnPig(helper);
      Pig ally = helper.spawnWithNoFreeWill(EntityTypes.PIG, 4, 2, 4);
      Pig stranger = helper.spawnWithNoFreeWill(EntityTypes.PIG, 5, 2, 5);
      PlayerTeam team = server.getScoreboard().addPlayerTeam("borislib_test_" + target.getUUID().toString().substring(0, 8));
      try{
         server.getScoreboard().addPlayerToTeam(target.getScoreboardName(), team);
         server.getScoreboard().addPlayerToTeam(ally.getScoreboardName(), team);

         ConditionInstance fromAlly = new ConditionInstance(Conditions.VULNERABILITY, A, ConditionInstance.INFINITE_DURATION, 1.0f, true, Optional.empty(), false, AttributeModifier.Operation.ADD_VALUE, ally.getUUID());
         helper.assertValueEqual(Conditions.addCondition(server, target, fromAlly), Conditions.AddResult.REJECTED, "harmful condition from an ally");
         ConditionInstance fromStranger = new ConditionInstance(Conditions.VULNERABILITY, B, ConditionInstance.INFINITE_DURATION, 1.0f, true, Optional.empty(), false, AttributeModifier.Operation.ADD_VALUE, stranger.getUUID());
         helper.assertValueEqual(Conditions.addCondition(server, target, fromStranger), Conditions.AddResult.ADDED, "harmful condition from a stranger");
         // Beneficial conditions are never blocked by alliances
         ConditionInstance buffFromAlly = new ConditionInstance(Conditions.FORTITUDE, A, ConditionInstance.INFINITE_DURATION, 1.0f, true, Optional.empty(), false, AttributeModifier.Operation.ADD_VALUE, ally.getUUID());
         helper.assertValueEqual(Conditions.addCondition(server, target, buffFromAlly), Conditions.AddResult.ADDED, "beneficial condition from an ally");
         Conditions.removeAllConditions(server, target);
      }finally{
         server.getScoreboard().removePlayerTeam(team);
      }
      helper.succeed();
   }

   @GameTest
   public void damageConditionsScaleHits(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig vulnerable = spawnPig(helper);
      Pig fortified = helper.spawnWithNoFreeWill(EntityTypes.PIG, 5, 2, 5);

      Conditions.addCondition(server, vulnerable, new ConditionInstance(Conditions.VULNERABILITY, A, ConditionInstance.INFINITE_DURATION, 1.0f));
      float before = vulnerable.getHealth();
      vulnerable.hurtServer(helper.getLevel(), vulnerable.damageSources().generic(), 2.0f);
      assertNear(helper, before - 4.0f, vulnerable.getHealth(), "Vulnerability 1 doubles the hit");

      Conditions.addCondition(server, fortified, new ConditionInstance(Conditions.FORTITUDE, A, ConditionInstance.INFINITE_DURATION, Float.POSITIVE_INFINITY));
      before = fortified.getHealth();
      helper.assertTrue(!fortified.hurtServer(helper.getLevel(), fortified.damageSources().generic(), 2.0f), "infinite Fortitude cancels the hit");
      assertNear(helper, before, fortified.getHealth(), "health after a cancelled hit");

      Conditions.removeAllConditions(server, vulnerable);
      Conditions.removeAllConditions(server, fortified);
      helper.succeed();
   }

   @GameTest
   public void deathClearsConditions(GameTestHelper helper){
      MinecraftServer server = helper.getLevel().getServer();
      Pig pig = spawnPig(helper);

      Conditions.addCondition(server, pig, new ConditionInstance(COUNTING, A, ConditionInstance.INFINITE_DURATION, 1.0f));
      helper.kill(pig);
      helper.assertTrue(Conditions.getConditionInstances(pig.getUUID()).isEmpty(), "no instances after death");
      helper.assertTrue(Conditions.getConditionData().get(pig.getUUID()) == null, "record dropped after death");
      helper.assertValueEqual(CountingCondition.events(pig), List.of("activate:1.0", "deactivate:1.0"), "hook order");
      helper.succeed();
   }
}

package net.borisshoes.borislib.events;

import net.minecraft.resources.Identifier;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class EventTest {
   private static final Identifier ATTACK = Identifier.fromNamespaceAndPath("borislib_test", "attack");
   private static final Identifier HEAL = Identifier.fromNamespaceAndPath("borislib_test", "heal");

   private static class AttackEvent extends Event {
      int expiries;

      AttackEvent(int lifespan){
         super(ATTACK, lifespan);
      }

      @Override
      public void onExpiry(){
         expiries++;
      }

      int getTimeAlive(){
         return timeAlive;
      }
   }

   private static class CriticalAttackEvent extends AttackEvent {
      CriticalAttackEvent(int lifespan){
         super(lifespan);
      }
   }

   private static class HealEvent extends Event {
      HealEvent(int lifespan){
         super(HEAL, lifespan);
      }
   }

   @BeforeEach
   void clearBefore(){
      Event.RECENT_EVENTS.clear();
   }

   @AfterEach
   void clearAfter(){
      Event.RECENT_EVENTS.clear();
   }

   @Test
   void keepsIdAndLifespan(){
      AttackEvent event = new AttackEvent(20);
      assertEquals(ATTACK, event.id);
      assertEquals(20, event.lifespan);
      assertEquals(0, event.getTimeAlive());
      assertFalse(event.isExpired());
   }

   @Test
   void everyEventGetsItsOwnUuid(){
      AttackEvent first = new AttackEvent(20);
      AttackEvent second = new AttackEvent(20);
      assertNotNull(first.getUuid());
      assertNotEquals(first.getUuid(), second.getUuid());
      assertEquals(first.getUuid(), first.getUuid());
   }

   @Test
   void expiresWhenTicksReachLifespan(){
      AttackEvent event = new AttackEvent(3);
      event.tick();
      event.tick();
      assertFalse(event.isExpired());
      assertEquals(0, event.expiries);
      event.tick();
      assertEquals(3, event.getTimeAlive());
      assertTrue(event.isExpired());
      assertEquals(1, event.expiries);
   }

   @Test
   void onExpiryRepeatsIfTickedPastLifespan(){
      // Pins current behaviour: tick() calls onExpiry on every tick at or past the lifespan, so "exactly once"
      // relies on the driver removing expired events in the same tick
      AttackEvent event = new AttackEvent(1);
      event.tick();
      event.tick();
      event.tick();
      assertEquals(3, event.expiries);
   }

   @Test
   void zeroLifespanIsExpiredImmediately(){
      AttackEvent event = new AttackEvent(0);
      assertTrue(event.isExpired());
      assertEquals(0, event.expiries);
      event.tick();
      assertEquals(1, event.expiries);
   }

   @Test
   void markForRemovalExpiresWithoutOnExpiry(){
      AttackEvent event = new AttackEvent(100);
      event.markForRemoval();
      assertTrue(event.isExpired());
      assertEquals(0, event.expiries);
      assertEquals(0, event.getTimeAlive());
   }

   @Test
   void addEventAppendsInOrder(){
      AttackEvent first = new AttackEvent(10);
      HealEvent second = new HealEvent(10);
      Event.addEvent(first);
      Event.addEvent(second);
      Event.addEvent(first);
      assertEquals(List.of(first, second, first), Event.RECENT_EVENTS);
   }

   @Test
   void getEventsOfTypeFiltersByClassIncludingSubclasses(){
      AttackEvent attack = new AttackEvent(10);
      HealEvent heal = new HealEvent(10);
      CriticalAttackEvent critical = new CriticalAttackEvent(10);
      Event.addEvent(attack);
      Event.addEvent(heal);
      Event.addEvent(critical);
      assertEquals(List.of(attack, critical), Event.getEventsOfType(AttackEvent.class));
      assertEquals(List.of(critical), Event.getEventsOfType(CriticalAttackEvent.class));
      assertEquals(List.of(heal), Event.getEventsOfType(HealEvent.class));
      assertEquals(List.of(attack, heal, critical), Event.getEventsOfType(Event.class));
   }

   @Test
   void getEventsOfTypeIncludesExpiredEventsUntilPruned(){
      AttackEvent event = new AttackEvent(1);
      Event.addEvent(event);
      event.tick();
      assertEquals(List.of(event), Event.getEventsOfType(AttackEvent.class));
      // The server tick prunes with this
      Event.RECENT_EVENTS.removeIf(Event::isExpired);
      assertEquals(List.of(), Event.getEventsOfType(AttackEvent.class));
   }

   @Test
   void getEventsOfTypeReturnsANewList(){
      Event.addEvent(new AttackEvent(10));
      List<AttackEvent> found = Event.getEventsOfType(AttackEvent.class);
      found.clear();
      assertEquals(1, Event.RECENT_EVENTS.size());
      assertEquals(List.of(), Event.getEventsOfType(HealEvent.class));
   }
}

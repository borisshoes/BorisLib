package net.borisshoes.borislib.utils;

import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class SoundUtilsTest {

   @BeforeAll
   static void bootstrap(){
      // Sounds are looked up in the sound event registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   @Test
   void getSoundLooksUpVanillaSounds(){
      Holder.Reference<SoundEvent> sound = SoundUtils.getSound("entity.zombie.ambient");
      assertEquals(SoundEvents.ZOMBIE_AMBIENT, sound.value());
      assertEquals(Identifier.withDefaultNamespace("entity.zombie.ambient"), sound.key().identifier());
   }

   @Test
   void getSoundReturnsTheRegisteredHolder(){
      assertSame(SoundUtils.getSound("block.note_block.harp"), SoundUtils.getSound("block.note_block.harp"));
      assertEquals(SoundEvents.SOUL_ESCAPE.value(), SoundUtils.getSound("particle.soul_escape").value());
   }
}

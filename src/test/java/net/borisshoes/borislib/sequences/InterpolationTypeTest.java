package net.borisshoes.borislib.sequences;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class InterpolationTypeTest {

   @Test
   void constantsAreStable(){
      // The test commands parse these by name
      assertArrayEquals(new InterpolationType[]{InterpolationType.LINEAR, InterpolationType.EASE_IN, InterpolationType.EASE_OUT, InterpolationType.EASE_IN_OUT, InterpolationType.CUBIC, InterpolationType.STEP}, InterpolationType.values());
      for(InterpolationType type : InterpolationType.values()){
         assertSame(type, InterpolationType.valueOf(type.name()));
      }
   }
}

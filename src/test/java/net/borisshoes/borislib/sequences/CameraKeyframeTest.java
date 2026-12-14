package net.borisshoes.borislib.sequences;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class CameraKeyframeTest {

   @Test
   void builderDefaults(){
      CameraKeyframe keyframe = CameraKeyframe.at(0.25).build();
      assertEquals(0.25, keyframe.time());
      assertEquals(Vec3.ZERO, keyframe.position());
      assertEquals(0.0f, keyframe.yaw());
      assertEquals(0.0f, keyframe.pitch());
      assertEquals(InterpolationType.LINEAR, keyframe.positionInterp());
      assertEquals(InterpolationType.LINEAR, keyframe.rotationInterp());
   }

   @Test
   void builderSetsEveryField(){
      CameraKeyframe keyframe = CameraKeyframe.at(0.5).pos(100, 64, 200).rot(-45, 10).interp(InterpolationType.EASE_IN_OUT).build();
      assertEquals(new CameraKeyframe(0.5, new Vec3(100, 64, 200), -45.0f, 10.0f, InterpolationType.EASE_IN_OUT, InterpolationType.EASE_IN_OUT), keyframe);

      CameraKeyframe vector = CameraKeyframe.at(1.0).pos(new Vec3(1, 2, 3)).build();
      assertEquals(new Vec3(1, 2, 3), vector.position());
   }

   @Test
   void interpolationsCanDiffer(){
      CameraKeyframe keyframe = CameraKeyframe.at(0.5).posInterp(InterpolationType.CUBIC).rotInterp(InterpolationType.STEP).build();
      assertEquals(InterpolationType.CUBIC, keyframe.positionInterp());
      assertEquals(InterpolationType.STEP, keyframe.rotationInterp());

      // The shared setter overrides both, and later calls win
      CameraKeyframe overridden = CameraKeyframe.at(0.5).posInterp(InterpolationType.CUBIC).interp(InterpolationType.EASE_IN).rotInterp(InterpolationType.EASE_OUT).build();
      assertEquals(InterpolationType.EASE_IN, overridden.positionInterp());
      assertEquals(InterpolationType.EASE_OUT, overridden.rotationInterp());
   }

   @Test
   void builderIsReusable(){
      CameraKeyframe.Builder builder = CameraKeyframe.at(0.0).pos(1, 2, 3);
      CameraKeyframe first = builder.build();
      CameraKeyframe second = builder.rot(90, 0).build();
      assertEquals(0.0f, first.yaw());
      assertEquals(90.0f, second.yaw());
      assertEquals(first.position(), second.position());
   }

   @Test
   void timeIsNotValidated(){
      // Times outside [0, 1] are kept as given; CameraPath clamps the evaluation time instead
      assertEquals(-1.0, CameraKeyframe.at(-1.0).build().time());
      assertEquals(2.0, CameraKeyframe.at(2.0).build().time());
   }
}

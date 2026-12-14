package net.borisshoes.borislib.sequences;

import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CameraPathTest {
   private static final double EPSILON = 1e-9;

   private static CameraPath line(InterpolationType interp){
      return CameraPath.builder()
            .add(0.0, new Vec3(0, 0, 0), 0.0f, 0.0f)
            .add(1.0, new Vec3(10, 20, -30), 90.0f, 40.0f, interp)
            .build();
   }

   private static void assertPosition(Vec3 expected, Vec3 actual){
      assertEquals(expected.x, actual.x, EPSILON, "x");
      assertEquals(expected.y, actual.y, EPSILON, "y");
      assertEquals(expected.z, actual.z, EPSILON, "z");
   }

   /** The fraction of the way from the first to the last keyframe of {@link #line} at time {@code t}. */
   private static double progress(CameraPath path, double t){
      return path.evaluate(t).position().x / 10.0;
   }

   @Test
   void builderRejectsEmptyPaths(){
      assertThrows(IllegalStateException.class, () -> CameraPath.builder().build());
   }

   @Test
   void keyframesAreSortedAndImmutable(){
      CameraKeyframe late = CameraKeyframe.at(0.9).build();
      CameraKeyframe early = CameraKeyframe.at(0.1).build();
      CameraKeyframe middle = CameraKeyframe.at(0.5).build();
      CameraPath.Builder builder = CameraPath.builder().add(late).add(early).add(middle);
      CameraPath path = builder.build();
      assertEquals(List.of(early, middle, late), path.getKeyframes());
      assertThrows(UnsupportedOperationException.class, () -> path.getKeyframes().add(early));

      // Adding to the builder afterwards does not change a built path
      builder.add(CameraKeyframe.at(1.0).build());
      assertEquals(3, path.getKeyframes().size());
   }

   @Test
   void singleKeyframeIsConstant(){
      CameraPath path = CameraPath.builder().add(CameraKeyframe.at(0.5).pos(1, 2, 3).rot(45, -10).build()).build();
      for(double t : new double[]{0.0, 0.25, 0.5, 1.0, -3.0, 7.0, Double.NaN}){
         CameraPathSample sample = path.evaluate(t);
         assertEquals(new Vec3(1, 2, 3), sample.position(), "t=" + t);
         assertEquals(45.0f, sample.yaw());
         assertEquals(-10.0f, sample.pitch());
      }
   }

   @Test
   void staticViewHoldsStill(){
      CameraPath path = CameraPath.staticView(new Vec3(5, 70, -5), 120.0f, 15.0f);
      assertEquals(2, path.getKeyframes().size());
      assertEquals(0.0, path.getKeyframes().get(0).time());
      assertEquals(1.0, path.getKeyframes().get(1).time());
      for(double t : new double[]{0.0, 0.3, 0.77, 1.0}){
         CameraPathSample sample = path.evaluate(t);
         assertPosition(new Vec3(5, 70, -5), sample.position());
         assertEquals(120.0f, sample.yaw(), 1e-4f);
         assertEquals(15.0f, sample.pitch(), 1e-4f);
      }
   }

   @Test
   void endpointsAreExact(){
      CameraPath path = line(InterpolationType.LINEAR);
      CameraPathSample start = path.evaluate(0.0);
      assertEquals(Vec3.ZERO, start.position());
      assertEquals(0.0f, start.yaw());
      assertEquals(0.0f, start.pitch());

      CameraPathSample end = path.evaluate(1.0);
      assertEquals(new Vec3(10, 20, -30), end.position());
      assertEquals(90.0f, end.yaw());
      assertEquals(40.0f, end.pitch());
   }

   @Test
   void timeIsClampedToTheUnitRange(){
      CameraPath path = line(InterpolationType.LINEAR);
      assertEquals(path.evaluate(0.0), path.evaluate(-0.5));
      assertEquals(path.evaluate(0.0), path.evaluate(Double.NEGATIVE_INFINITY));
      assertEquals(path.evaluate(1.0), path.evaluate(1.5));
      assertEquals(path.evaluate(1.0), path.evaluate(Double.POSITIVE_INFINITY));
   }

   @Test
   void nanTimeIsNotClamped(){
      // NaN passes through the clamp, so the interpolated sample is NaN as well
      CameraPathSample sample = line(InterpolationType.LINEAR).evaluate(Double.NaN);
      assertTrue(Double.isNaN(sample.position().x));
      assertTrue(Double.isNaN(sample.position().y));
      assertTrue(Double.isNaN(sample.position().z));
      assertTrue(Float.isNaN(sample.yaw()));
      assertTrue(Float.isNaN(sample.pitch()));
   }

   @Test
   void pathHoldsOutsideItsKeyframes(){
      CameraPath path = CameraPath.builder()
            .add(0.2, new Vec3(0, 0, 0), 0.0f, 0.0f)
            .add(0.8, new Vec3(6, 0, 0), 0.0f, 30.0f)
            .build();
      assertEquals(Vec3.ZERO, path.evaluate(0.0).position());
      assertEquals(Vec3.ZERO, path.evaluate(0.1).position());
      assertPosition(new Vec3(3, 0, 0), path.evaluate(0.5).position());
      assertEquals(15.0f, path.evaluate(0.5).pitch(), 1e-4f);
      assertEquals(new Vec3(6, 0, 0), path.evaluate(0.9).position());
      assertEquals(new Vec3(6, 0, 0), path.evaluate(1.0).position());
   }

   @Test
   void linearInterpolation(){
      CameraPath path = line(InterpolationType.LINEAR);
      assertPosition(new Vec3(5, 10, -15), path.evaluate(0.5).position());
      assertPosition(new Vec3(2.5, 5, -7.5), path.evaluate(0.25).position());
      assertEquals(45.0f, path.evaluate(0.5).yaw(), 1e-4f);
      assertEquals(20.0f, path.evaluate(0.5).pitch(), 1e-4f);
   }

   @Test
   void easeIn(){
      CameraPath path = line(InterpolationType.EASE_IN);
      assertEquals(0.125, progress(path, 0.5), EPSILON);
      assertEquals(0.015625, progress(path, 0.25), EPSILON);
      assertEquals(11.25f, path.evaluate(0.5).yaw(), 1e-4f);
   }

   @Test
   void easeOut(){
      CameraPath path = line(InterpolationType.EASE_OUT);
      assertEquals(0.875, progress(path, 0.5), EPSILON);
      assertEquals(0.578125, progress(path, 0.25), EPSILON);
   }

   @Test
   void easeInOut(){
      CameraPath path = line(InterpolationType.EASE_IN_OUT);
      assertEquals(0.0625, progress(path, 0.25), EPSILON);
      assertEquals(0.5, progress(path, 0.5), EPSILON);
      assertEquals(0.9375, progress(path, 0.75), EPSILON);
      // Symmetric around the midpoint
      assertEquals(1.0, progress(path, 0.1) + progress(path, 0.9), EPSILON);
   }

   @Test
   void easedCurvesAreMonotonic(){
      for(InterpolationType type : InterpolationType.values()){
         CameraPath path = line(type);
         double previous = progress(path, 0.0);
         for(int i = 1; i <= 100; i++){
            double current = progress(path, i / 100.0);
            assertTrue(current >= previous - EPSILON, type + " at " + i);
            assertTrue(current >= 0.0 - EPSILON && current <= 1.0 + EPSILON, type + " at " + i);
            previous = current;
         }
      }
   }

   @Test
   void stepHoldsUntilTheNextKeyframe(){
      CameraPath path = line(InterpolationType.STEP);
      assertEquals(Vec3.ZERO, path.evaluate(0.5).position());
      assertEquals(Vec3.ZERO, path.evaluate(0.999).position());
      assertEquals(0.0f, path.evaluate(0.999).yaw());
      assertEquals(0.0f, path.evaluate(0.999).pitch());
      assertEquals(new Vec3(10, 20, -30), path.evaluate(1.0).position());
      assertEquals(90.0f, path.evaluate(1.0).yaw());
   }

   @Test
   void cubicWithTwoKeyframesEasesBetweenThem(){
      // The missing neighbours repeat the endpoints, which gives a symmetric ease rather than a straight line
      CameraPath path = line(InterpolationType.CUBIC);
      assertEquals(0.5, progress(path, 0.5), EPSILON);
      assertEquals(0.203125, progress(path, 0.25), EPSILON);
      assertEquals(0.796875, progress(path, 0.75), EPSILON);
      // Rotation is never splined: cubic rotation is linear
      assertEquals(45.0f, path.evaluate(0.5).yaw(), 1e-4f);
      assertEquals(22.5f, path.evaluate(0.25).yaw(), 1e-4f);
   }

   @Test
   void cubicPassesThroughEveryKeyframe(){
      CameraPath path = CameraPath.builder()
            .add(0.0, new Vec3(0, 0, 0), 0.0f, 0.0f)
            .add(0.25, new Vec3(4, 8, 0), 0.0f, 0.0f, InterpolationType.CUBIC)
            .add(0.5, new Vec3(-2, 3, 5), 0.0f, 0.0f, InterpolationType.CUBIC)
            .add(1.0, new Vec3(7, 7, 7), 0.0f, 0.0f, InterpolationType.CUBIC)
            .build();
      for(CameraKeyframe keyframe : path.getKeyframes()){
         assertPosition(keyframe.position(), path.evaluate(keyframe.time()).position());
      }
      // Continuous on both sides of an inner keyframe
      for(double t : new double[]{0.25 - 1e-9, 0.25 + 1e-9}){
         assertEquals(0.0, path.evaluate(t).position().distanceTo(new Vec3(4, 8, 0)), 1e-6, "t=" + t);
      }
   }

   @Test
   void cubicOnEvenlySpacedCollinearPointsIsLinear(){
      CameraPath path = CameraPath.builder()
            .add(0.0, new Vec3(0, 0, 0), 0.0f, 0.0f)
            .add(1.0 / 3.0, new Vec3(10, 0, 0), 0.0f, 0.0f, InterpolationType.CUBIC)
            .add(2.0 / 3.0, new Vec3(20, 0, 0), 0.0f, 0.0f, InterpolationType.CUBIC)
            .add(1.0, new Vec3(30, 0, 0), 0.0f, 0.0f, InterpolationType.CUBIC)
            .build();
      assertEquals(15.0, path.evaluate(0.5).position().x, 1e-6);
   }

   @Test
   void segmentUsesTheInterpolationOfItsEndKeyframe(){
      CameraPath path = CameraPath.builder()
            .add(CameraKeyframe.at(0.0).pos(0, 0, 0).interp(InterpolationType.STEP).build())
            .add(CameraKeyframe.at(0.5).pos(10, 0, 0).interp(InterpolationType.LINEAR).build())
            .add(CameraKeyframe.at(1.0).pos(20, 0, 0).interp(InterpolationType.STEP).build())
            .build();
      // The first keyframe's STEP is ignored, so the first segment is linear
      assertPosition(new Vec3(5, 0, 0), path.evaluate(0.25).position());
      // The second segment steps because its end keyframe does
      assertPosition(new Vec3(10, 0, 0), path.evaluate(0.75).position());
      assertPosition(new Vec3(10, 0, 0), path.evaluate(0.5).position());
   }

   @Test
   void positionAndRotationInterpolateIndependently(){
      CameraPath path = CameraPath.builder()
            .add(0.0, new Vec3(0, 0, 0), 0.0f, 0.0f)
            .add(CameraKeyframe.at(1.0).pos(10, 0, 0).rot(90, 40).posInterp(InterpolationType.LINEAR).rotInterp(InterpolationType.STEP).build())
            .build();
      CameraPathSample sample = path.evaluate(0.5);
      assertPosition(new Vec3(5, 0, 0), sample.position());
      assertEquals(0.0f, sample.yaw());
      assertEquals(0.0f, sample.pitch());

      CameraPath eased = CameraPath.builder()
            .add(0.0, new Vec3(0, 0, 0), 0.0f, 0.0f)
            .add(CameraKeyframe.at(1.0).pos(10, 0, 0).rot(80, 40).posInterp(InterpolationType.STEP).rotInterp(InterpolationType.EASE_IN).build())
            .build();
      CameraPathSample easedSample = eased.evaluate(0.5);
      assertEquals(Vec3.ZERO, easedSample.position());
      assertEquals(10.0f, easedSample.yaw(), 1e-4f);
      assertEquals(5.0f, easedSample.pitch(), 1e-4f);
   }

   @Test
   void yawTakesTheShortestArc(){
      CameraPath wrap = CameraPath.builder()
            .add(0.0, Vec3.ZERO, 170.0f, 0.0f)
            .add(1.0, Vec3.ZERO, -170.0f, 0.0f)
            .build();
      assertEquals(175.0f, wrap.evaluate(0.25).yaw(), 1e-4f);
      assertEquals(180.0f, wrap.evaluate(0.5).yaw(), 1e-4f);
      // The lerped yaw is not wrapped back into [-180, 180]
      assertEquals(185.0f, wrap.evaluate(0.75).yaw(), 1e-4f);

      CameraPath backwards = CameraPath.builder()
            .add(0.0, Vec3.ZERO, 350.0f, 0.0f)
            .add(1.0, Vec3.ZERO, 10.0f, 0.0f)
            .build();
      assertEquals(360.0f, backwards.evaluate(0.5).yaw(), 1e-4f);
      assertEquals(10.0f, backwards.evaluate(1.0).yaw());

      // An exact half turn goes the negative way
      CameraPath halfTurn = CameraPath.builder()
            .add(0.0, Vec3.ZERO, 0.0f, 0.0f)
            .add(1.0, Vec3.ZERO, 180.0f, 0.0f)
            .build();
      assertEquals(-90.0f, halfTurn.evaluate(0.5).yaw(), 1e-4f);
   }

   @Test
   void pitchIsPlainLerp(){
      CameraPath path = CameraPath.builder()
            .add(0.0, Vec3.ZERO, 0.0f, -90.0f)
            .add(1.0, Vec3.ZERO, 0.0f, 90.0f)
            .build();
      assertEquals(0.0f, path.evaluate(0.5).pitch(), 1e-4f);
      assertEquals(-45.0f, path.evaluate(0.25).pitch(), 1e-4f);
   }

   @Test
   void manySegmentsPickTheRightOne(){
      CameraPath.Builder builder = CameraPath.builder();
      for(int i = 0; i <= 10; i++){
         builder.add(i / 10.0, new Vec3(i * i, 0, 0), 0.0f, 0.0f);
      }
      CameraPath path = builder.build();
      for(int i = 0; i < 10; i++){
         // Halfway through each segment is the average of its two ends
         double expected = (i * i + (i + 1) * (i + 1)) / 2.0;
         assertEquals(expected, path.evaluate((i + 0.5) / 10.0).position().x, 1e-6, "segment " + i);
      }
   }

   @Test
   void duplicateTimesJumpToTheLaterKeyframe(){
      CameraPath path = CameraPath.builder()
            .add(0.0, new Vec3(0, 0, 0), 0.0f, 0.0f)
            .add(0.5, new Vec3(10, 0, 0), 0.0f, 0.0f)
            .add(0.5, new Vec3(100, 0, 0), 0.0f, 0.0f)
            .add(1.0, new Vec3(200, 0, 0), 0.0f, 0.0f)
            .build();
      // Keyframes sharing a time keep the order they were added in
      assertEquals(new Vec3(10, 0, 0), path.getKeyframes().get(1).position());
      assertPosition(new Vec3(9.8, 0, 0), path.evaluate(0.49).position());
      assertPosition(new Vec3(100, 0, 0), path.evaluate(0.5).position());
      assertPosition(new Vec3(150, 0, 0), path.evaluate(0.75).position());
   }

   @Test
   void zeroSampleIsTheOrigin(){
      assertEquals(Vec3.ZERO, CameraPathSample.ZERO.position());
      assertEquals(0.0f, CameraPathSample.ZERO.yaw());
      assertEquals(0.0f, CameraPathSample.ZERO.pitch());
   }
}

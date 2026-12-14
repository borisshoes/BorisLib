package net.borisshoes.borislib.utils;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class MathUtilsTest {
   private static final double EPS = 1e-6;

   private static Pair<Vec3, Vec3> line(double x1, double y1, double z1, double x2, double y2, double z2){
      return Pair.of(new Vec3(x1, y1, z1), new Vec3(x2, y2, z2));
   }

   private static void assertVec(Vec3 expected, Vec3 actual, double eps){
      assertTrue(expected.distanceTo(actual) < eps, "expected " + expected + " but was " + actual);
   }

   // Merged segments may come back in either orientation
   private static void assertSegment(Pair<Vec3, Vec3> expected, Pair<Vec3, Vec3> actual){
      boolean same = expected.getFirst().distanceTo(actual.getFirst()) < EPS && expected.getSecond().distanceTo(actual.getSecond()) < EPS;
      boolean flipped = expected.getFirst().distanceTo(actual.getSecond()) < EPS && expected.getSecond().distanceTo(actual.getFirst()) < EPS;
      assertTrue(same || flipped, "expected " + expected + " but was " + actual);
   }

   @Test
   void mergeReturnsShortListsUnchanged(){
      List<Pair<Vec3, Vec3>> empty = new ArrayList<>();
      assertSame(empty, MathUtils.mergeColinearLines(empty));
      List<Pair<Vec3, Vec3>> single = List.of(line(0, 0, 0, 1, 0, 0));
      assertSame(single, MathUtils.mergeColinearLines(single));
   }

   @Test
   void mergeJoinsSegmentsSharingAnEndpoint(){
      List<Pair<Vec3, Vec3>> merged = MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 1, 0, 0), line(1, 0, 0, 3, 0, 0)));
      assertEquals(1, merged.size());
      assertSegment(line(0, 0, 0, 3, 0, 0), merged.getFirst());
   }

   @Test
   void mergeJoinsOverlappingSegments(){
      List<Pair<Vec3, Vec3>> merged = MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 2, 2, 2), line(1, 1, 1, 5, 5, 5)));
      assertEquals(1, merged.size());
      assertSegment(line(0, 0, 0, 5, 5, 5), merged.getFirst());
   }

   @Test
   void mergeAbsorbsContainedSegments(){
      List<Pair<Vec3, Vec3>> merged = MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 0, 10, 0), line(0, 3, 0, 0, 4, 0)));
      assertEquals(1, merged.size());
      assertSegment(line(0, 0, 0, 0, 10, 0), merged.getFirst());
   }

   @Test
   void mergeHandlesReversedSegments(){
      List<Pair<Vec3, Vec3>> merged = MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 2, 0, 0), line(5, 0, 0, 1, 0, 0)));
      assertEquals(1, merged.size());
      assertSegment(line(0, 0, 0, 5, 0, 0), merged.getFirst());
   }

   @Test
   void mergeChainsManySegments(){
      List<Pair<Vec3, Vec3>> lines = List.of(line(3, 0, 0, 4, 0, 0), line(0, 0, 0, 1, 0, 0), line(2, 0, 0, 3, 0, 0), line(1, 0, 0, 2, 0, 0));
      List<Pair<Vec3, Vec3>> merged = MathUtils.mergeColinearLines(lines);
      assertEquals(1, merged.size());
      assertSegment(line(0, 0, 0, 4, 0, 0), merged.getFirst());
   }

   @Test
   void mergeKeepsDisjointColinearSegments(){
      List<Pair<Vec3, Vec3>> merged = MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 1, 0, 0), line(2, 0, 0, 3, 0, 0)));
      assertEquals(2, merged.size());
   }

   @Test
   void mergeKeepsNonColinearSegments(){
      // Parallel, and touching at an angle
      assertEquals(2, MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 1, 0, 0), line(0, 1, 0, 1, 1, 0))).size());
      assertEquals(2, MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 1, 0, 0), line(1, 0, 0, 1, 1, 0))).size());
   }

   @Test
   void mergeDoesNotMutateInput(){
      List<Pair<Vec3, Vec3>> lines = new ArrayList<>(List.of(line(0, 0, 0, 1, 0, 0), line(1, 0, 0, 2, 0, 0)));
      MathUtils.mergeColinearLines(lines);
      assertEquals(2, lines.size());
   }

   @Test
   void lineInsideBlocksRequiresNonEmptySet(){
      assertFalse(MathUtils.isLineInsideBlocks(new Vec3(0.5, 0.5, 0.5), new Vec3(0.5, 0.5, 0.5), Set.of(), 0.1));
   }

   @Test
   void lineInsideBlocksChecksEndpoints(){
      Set<BlockPos> blocks = Set.of(new BlockPos(0, 0, 0));
      assertTrue(MathUtils.isLineInsideBlocks(new Vec3(0.5, 0.5, 0.5), new Vec3(0.5, 0.5, 0.5), blocks, 0.1));
      assertFalse(MathUtils.isLineInsideBlocks(new Vec3(0.5, 0.5, 0.5), new Vec3(1.5, 0.5, 0.5), blocks, 0.1));
      assertFalse(MathUtils.isLineInsideBlocks(new Vec3(-0.5, 0.5, 0.5), new Vec3(0.5, 0.5, 0.5), blocks, 0.1));
   }

   @Test
   void lineInsideBlocksFindsGaps(){
      Set<BlockPos> withGap = Set.of(new BlockPos(0, 0, 0), new BlockPos(2, 0, 0));
      assertFalse(MathUtils.isLineInsideBlocks(new Vec3(0.5, 0.5, 0.5), new Vec3(2.5, 0.5, 0.5), withGap, 0.25));
      Set<BlockPos> filled = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0), new BlockPos(2, 0, 0));
      assertTrue(MathUtils.isLineInsideBlocks(new Vec3(0.5, 0.5, 0.5), new Vec3(2.5, 0.5, 0.5), filled, 0.25));
   }

   @Test
   void lineInsideBlocksFollowsDiagonals(){
      Set<BlockPos> diagonal = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 1, 0), new BlockPos(0, 1, 0), new BlockPos(1, 0, 0));
      assertTrue(MathUtils.isLineInsideBlocks(new Vec3(0.2, 0.2, 0.5), new Vec3(1.8, 1.8, 0.5), diagonal, 0.1));
      Set<BlockPos> corners = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 1, 0), new BlockPos(1, 0, 0));
      // Passes through (0, 1, 0) on the way, which is missing
      assertFalse(MathUtils.isLineInsideBlocks(new Vec3(0.1, 0.6, 0.5), new Vec3(1.4, 1.9, 0.5), corners, 0.05));
   }

   @Test
   void inConeAcceptsPointsAlongTheAxis(){
      Vec3 center = Vec3.ZERO;
      Vec3 dir = new Vec3(1, 0, 0);
      assertTrue(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(0.01, 0, 0)));
      assertTrue(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(5, 0, 0)));
      assertTrue(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(10, 0, 0)));
   }

   @Test
   void inConeRejectsPointsBehindOrBeyondRange(){
      Vec3 center = Vec3.ZERO;
      Vec3 dir = new Vec3(1, 0, 0);
      assertFalse(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(-1, 0, 0)));
      assertFalse(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(0, 0, 0.5)));
      assertFalse(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(11, 0, 0)));
   }

   @Test
   void inConeWidensWithDistance(){
      Vec3 center = Vec3.ZERO;
      Vec3 dir = new Vec3(0, 0, 1);
      // Half width is 1 at the center and 3 at the far end
      assertTrue(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(0.9, 0, 0.01)));
      assertFalse(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(1.1, 0, 0.01)));
      assertTrue(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(0, 2.8, 9.5)));
      assertFalse(MathUtils.inCone(center, dir, 10, 2, 6, new Vec3(0, 3.5, 9.5)));
   }

   @Test
   void inConeIsTranslationInvariant(){
      Vec3 offset = new Vec3(100, -20, 7);
      Vec3 dir = new Vec3(0, 1, 0);
      assertTrue(MathUtils.inCone(offset, dir, 10, 2, 6, offset.add(0.5, 4, 0)));
      assertFalse(MathUtils.inCone(offset, dir, 10, 2, 6, offset.add(0.5, -4, 0)));
   }

   @Test
   void distToLineMeasuresPerpendicularDistanceInsideTheSegment(){
      Vec3 start = new Vec3(0, 0, 0);
      Vec3 end = new Vec3(10, 0, 0);
      assertEquals(3.0, MathUtils.distToLine(new Vec3(5, 3, 0), start, end), EPS);
      assertEquals(5.0, MathUtils.distToLine(new Vec3(2, 3, 4), start, end), EPS);
      assertEquals(0.0, MathUtils.distToLine(new Vec3(7, 0, 0), start, end), EPS);
   }

   @Test
   void distToLineClampsToEndpoints(){
      Vec3 start = new Vec3(0, 0, 0);
      Vec3 end = new Vec3(10, 0, 0);
      assertEquals(5.0, MathUtils.distToLine(new Vec3(-3, 4, 0), start, end), EPS);
      assertEquals(5.0, MathUtils.distToLine(new Vec3(13, 0, 4), start, end), EPS);
      assertEquals(2.0, MathUtils.distToLine(new Vec3(-2, 0, 0), start, end), EPS);
   }

   @Test
   void distToDegenerateLineIsDistanceToThePoint(){
      Vec3 point = new Vec3(1, 1, 1);
      assertEquals(5.0, MathUtils.distToLine(new Vec3(4, 5, 1), point, point), EPS);
   }

   @Test
   void randomSpherePointStaysInsideTheBall(){
      Vec3 center = new Vec3(10, 64, -10);
      for(int i = 0; i < 2000; i++){
         Vec3 point = MathUtils.randomSpherePoint(center, 3.0);
         assertTrue(point.distanceTo(center) <= 3.0 + EPS);
      }
   }

   @Test
   void randomSpherePointWithZeroRangeIsTheCenter(){
      Vec3 center = new Vec3(1, 2, 3);
      assertVec(center, MathUtils.randomSpherePoint(center, 0.0), EPS);
   }

   @Test
   void hollowRandomSpherePointStaysInTheShell(){
      Vec3 center = new Vec3(0, 100, 0);
      for(int i = 0; i < 2000; i++){
         double dist = MathUtils.randomSpherePoint(center, 8.0, 2.0).distanceTo(center);
         assertTrue(dist >= 2.0 - EPS && dist <= 8.0 + EPS, "distance " + dist);
      }
   }

   @Test
   void rotatePointMapsPositiveXOntoTheLookDirection(){
      float[][] rotations = {{0, 0}, {90, 0}, {-90, 0}, {180, 0}, {45, 30}, {-120, -60}, {10, 89}};
      for(float[] rot : rotations){
         float yaw = rot[0];
         float pitch = rot[1];
         Vec3 expected = Vec3.directionFromRotation(pitch, yaw);
         assertVec(expected, MathUtils.rotatePoint(new Vec3(1, 0, 0), yaw, pitch, 0), 1e-4);
         // Roll spins around the look direction, so the axis itself does not move
         assertVec(expected, MathUtils.rotatePoint(new Vec3(1, 0, 0), yaw, pitch, 73), 1e-4);
      }
   }

   @Test
   void rotatePointByDirectionMatchesYawPitch(){
      Vec3[] directions = {new Vec3(0, 0, 1), new Vec3(-1, 0, 0), new Vec3(1, 1, 1).normalize(), new Vec3(0.3, -0.8, -0.2).normalize()};
      for(Vec3 dir : directions){
         assertVec(dir, MathUtils.rotatePoint(new Vec3(1, 0, 0), dir, 0), 1e-4);
         assertVec(dir, MathUtils.rotatePoint(new Vec3(1, 0, 0), dir, 120), 1e-4);
      }
   }

   @Test
   void rotatePointPreservesLength(){
      Vec3 point = new Vec3(1.5, -2, 0.25);
      assertEquals(point.length(), MathUtils.rotatePoint(point, 37, -12, 200).length(), 1e-4);
      assertEquals(point.length(), MathUtils.rotatePoint(point, new Vec3(0, 1, 0.5).normalize(), -45).length(), 1e-4);
   }

   @Test
   void rotatePointRollTurnsPerpendicularPoints(){
      Vec3 point = new Vec3(0, 1, 0);
      Vec3 unrolled = MathUtils.rotatePoint(point, 0, 0, 0);
      Vec3 rolled = MathUtils.rotatePoint(point, 0, 0, 90);
      // The look axis is +Z here; rolling 90 degrees makes the result perpendicular to the unrolled one
      assertEquals(0.0, unrolled.dot(rolled), 1e-4);
      assertEquals(0.0, rolled.z, 1e-4);
      assertVec(unrolled, MathUtils.rotatePoint(point, 0, 0, 360), 1e-4);
   }

   @Test
   void zeroLengthSegmentsOnlyMergeWithWhatTheyLieOn(){
      // A point off the line must not pull the line onto itself
      List<Pair<Vec3, Vec3>> offLine = MathUtils.mergeColinearLines(List.of(line(0, 5, 0, 0, 5, 0), line(-1, 0, 0, 1, 0, 0)));
      assertEquals(2, offLine.size());
      assertEquals(2, MathUtils.mergeColinearLines(List.of(line(0, 0, 0, 0, 0, 0), line(5, 5, 5, 5, 5, 5))).size());
      // A point on the segment is absorbed into it
      List<Pair<Vec3, Vec3>> onLine = MathUtils.mergeColinearLines(List.of(line(0.5, 0, 0, 0.5, 0, 0), line(-1, 0, 0, 1, 0, 0)));
      assertEquals(1, onLine.size());
      assertSegment(line(-1, 0, 0, 1, 0, 0), onLine.getFirst());
   }

   @Test
   void lineInsideBlocksDoesNotSamplePastTheEnd(){
      Set<BlockPos> blocks = Set.of(new BlockPos(0, 0, 0), new BlockPos(1, 0, 0));
      // A step of 1 from x=0.5 used to land on x=2.5, outside the blocks, although the line ends at x=1.9
      assertTrue(MathUtils.isLineInsideBlocks(new Vec3(0.5, 0.5, 0.5), new Vec3(1.9, 0.5, 0.5), blocks, 1.0));
   }

   @Test
   void lineInsideBlocksRejectsANonPositiveStep(){
      Set<BlockPos> blocks = Set.of(new BlockPos(0, 0, 0));
      assertThrows(IllegalArgumentException.class, () -> MathUtils.isLineInsideBlocks(new Vec3(0.1, 0.5, 0.5), new Vec3(0.9, 0.5, 0.5), blocks, 0.0));
      assertThrows(IllegalArgumentException.class, () -> MathUtils.isLineInsideBlocks(new Vec3(0.1, 0.5, 0.5), new Vec3(0.9, 0.5, 0.5), blocks, Double.NaN));
   }

   @Test
   void inConeDoesNotDependOnTheDirectionLength(){
      Vec3 center = Vec3.ZERO;
      Vec3 target = new Vec3(10.2, 0, 0);
      assertEquals(MathUtils.inCone(center, new Vec3(1, 0, 0), 10, 2, 6, target), MathUtils.inCone(center, new Vec3(2, 0, 0), 10, 2, 6, target));
      assertEquals(MathUtils.inCone(center, new Vec3(1, 0, 0), 10, 2, 6, new Vec3(0.9, 0, 0.01)), MathUtils.inCone(center, new Vec3(0.25, 0, 0), 10, 2, 6, new Vec3(0.9, 0, 0.01)));
   }

   @Test
   void hollowRandomSpherePointReachesTheInnerRadius(){
      Vec3 center = Vec3.ZERO;
      double closest = Double.MAX_VALUE;
      for(int i = 0; i < 20000; i++){
         closest = Math.min(closest, MathUtils.randomSpherePoint(center, 8.0, 1.0).distanceTo(center));
      }
      // Uniform in the shell between 1 and 8, so some points land well inside the old effective minimum of 4
      assertTrue(closest >= 1.0 - EPS && closest < 2.0, "closest " + closest);
   }

   @Test
   void randomSpherePointWithEqualRadiiIsOnTheSphere(){
      Vec3 center = new Vec3(3, 4, 5);
      for(int i = 0; i < 100; i++){
         assertEquals(2.5, MathUtils.randomSpherePoint(center, 2.5, 2.5).distanceTo(center), EPS);
      }
   }
}

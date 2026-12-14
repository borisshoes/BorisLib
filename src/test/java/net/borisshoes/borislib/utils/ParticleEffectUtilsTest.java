package net.borisshoes.borislib.utils;

import com.mojang.datafixers.util.Pair;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class ParticleEffectUtilsTest {
   private static final double EPS = 1e-9;

   @Test
   void phiIsTheGoldenRatio(){
      assertEquals(1.618033988749895, ParticleEffectUtils.PHI, EPS);
      assertEquals(ParticleEffectUtils.PHI + 1, ParticleEffectUtils.PHI * ParticleEffectUtils.PHI, EPS);
   }

   @Test
   void circlePointsLieOnTheCircle(){
      Vec3 center = new Vec3(5, 70, -3);
      List<Vec3> points = ParticleEffectUtils.getCirclePoints(center, 4, 16, 0);
      assertEquals(16, points.size());
      for(Vec3 point : points){
         assertEquals(70.0, point.y, EPS);
         assertEquals(4.0, Math.hypot(point.x - center.x, point.z - center.z), EPS);
      }
   }

   @Test
   void circlePointsStartAtThetaAndAreEvenlySpaced(){
      List<Vec3> points = ParticleEffectUtils.getCirclePoints(Vec3.ZERO, 1, 4, 0);
      assertTrue(points.get(0).distanceTo(new Vec3(1, 0, 0)) < EPS);
      assertTrue(points.get(1).distanceTo(new Vec3(0, 0, 1)) < EPS);
      assertTrue(points.get(2).distanceTo(new Vec3(-1, 0, 0)) < EPS);
      assertTrue(points.get(3).distanceTo(new Vec3(0, 0, -1)) < EPS);
      List<Vec3> rotated = ParticleEffectUtils.getCirclePoints(Vec3.ZERO, 1, 4, Math.PI / 2);
      assertTrue(rotated.get(0).distanceTo(new Vec3(0, 0, 1)) < EPS);
   }

   @Test
   void circlePointsWithNoIntervalsIsEmpty(){
      assertTrue(ParticleEffectUtils.getCirclePoints(Vec3.ZERO, 1, 0, 0).isEmpty());
      assertTrue(ParticleEffectUtils.getCirclePoints(Vec3.ZERO, 1, -3, 0).isEmpty());
   }

   @Test
   void adjustTimeSnapsToMultiplesOfTheSpeed(){
      assertEquals(10, ParticleEffectUtils.adjustTime(10, 1));
      assertEquals(9, ParticleEffectUtils.adjustTime(10, 3));
      assertEquals(12, ParticleEffectUtils.adjustTime(13, 4));
      assertEquals(0, ParticleEffectUtils.adjustTime(2, 3));
      assertEquals(10, ParticleEffectUtils.adjustTime(10, 0.5));
      assertEquals(9, ParticleEffectUtils.adjustTime(10, 1.5));
   }

   @Test
   void particleDensityCoeffGrowsWithRadius(){
      assertEquals(0.0, ParticleEffectUtils.particleDensityCoeff(0), EPS);
      assertEquals(1.1, ParticleEffectUtils.particleDensityCoeff(1), EPS);
      assertEquals(8.8, ParticleEffectUtils.particleDensityCoeff(4), EPS);
      assertTrue(ParticleEffectUtils.particleDensityCoeff(3) > ParticleEffectUtils.particleDensityCoeff(2));
   }

   @Test
   void icosahedronHasTwelveEquidistantVertices(){
      List<Vec3> points = ParticleEffectUtils.getIcosahedronPoints();
      assertEquals(12, points.size());
      double radius = Math.sqrt(1 + ParticleEffectUtils.PHI * ParticleEffectUtils.PHI);
      Set<Vec3> unique = new HashSet<>(points);
      assertEquals(12, unique.size());
      for(Vec3 point : points){
         assertEquals(radius, point.length(), EPS);
      }
   }

   @Test
   void icosahedronEdgesFormTheSolid(){
      List<Vec3> points = ParticleEffectUtils.getIcosahedronPoints();
      List<Pair<Vec3, Vec3>> edges = ParticleEffectUtils.getIcosahedronPairs(points);
      assertEquals(30, edges.size());
      Map<Vec3, Integer> degree = new HashMap<>();
      Set<Set<Vec3>> unique = new HashSet<>();
      for(Pair<Vec3, Vec3> edge : edges){
         // Every edge of a regular icosahedron with these vertices has length 2
         assertEquals(2.0, edge.getFirst().distanceTo(edge.getSecond()), EPS);
         assertTrue(unique.add(Set.of(edge.getFirst(), edge.getSecond())), "duplicate edge " + edge);
         degree.merge(edge.getFirst(), 1, Integer::sum);
         degree.merge(edge.getSecond(), 1, Integer::sum);
      }
      assertEquals(12, degree.size());
      for(int count : degree.values()){
         assertEquals(5, count);
      }
   }

   @Test
   void icosahedronPairsUseTheGivenPoints(){
      List<Vec3> scaled = ParticleEffectUtils.getIcosahedronPoints().stream().map(p -> p.scale(3).add(10, 0, 0)).toList();
      for(Pair<Vec3, Vec3> edge : ParticleEffectUtils.getIcosahedronPairs(scaled)){
         assertTrue(scaled.contains(edge.getFirst()));
         assertTrue(scaled.contains(edge.getSecond()));
         assertEquals(6.0, edge.getFirst().distanceTo(edge.getSecond()), 1e-6);
      }
   }
}

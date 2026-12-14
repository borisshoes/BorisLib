package net.borisshoes.borislib.utils;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

class SpawnPileTest {
   private static final double EPS = 1e-9;

   @BeforeAll
   static void bootstrap(){
      // Block states come from the block registry
      SharedConstants.tryDetectVersion();
      Bootstrap.bootStrap();
   }

   /** A block column world from y = 0 to 63 where anything unset is air. */
   private static class Column implements BlockGetter {
      private final Map<BlockPos, BlockState> states = new HashMap<>();

      Column fill(int x, int z, int fromY, int toY, Block block){
         for(int y = fromY; y <= toY; y++){
            states.put(new BlockPos(x, y, z), block.defaultBlockState());
         }
         return this;
      }

      @Override
      public BlockEntity getBlockEntity(BlockPos pos){
         return null;
      }

      @Override
      public BlockState getBlockState(BlockPos pos){
         return states.getOrDefault(pos, Blocks.AIR.defaultBlockState());
      }

      @Override
      public FluidState getFluidState(BlockPos pos){
         return getBlockState(pos).getFluidState();
      }

      @Override
      public int getHeight(){
         return 64;
      }

      @Override
      public int getMinY(){
         return 0;
      }
   }

   @Test
   void distanceIsHorizontalEuclidean(){
      assertEquals(5.0, new SpawnPile(0, 0).getDistance(new SpawnPile(3, 4)), EPS);
      assertEquals(5.0, new SpawnPile(3, 4).getDistance(new SpawnPile(0, 0)), EPS);
      assertEquals(0.0, new SpawnPile(-2, 7).getDistance(new SpawnPile(-2, 7)), EPS);
   }

   @Test
   void absoluteIsDistanceFromOrigin(){
      assertEquals(13.0, new SpawnPile(-5, 12).absolute(), EPS);
      assertEquals(0.0, new SpawnPile(0, 0).absolute(), EPS);
   }

   @Test
   void normalizeMakesUnitLength(){
      SpawnPile pile = new SpawnPile(3, -4);
      pile.normalize();
      assertEquals(0.6, pile.x, EPS);
      assertEquals(-0.8, pile.z, EPS);
      assertEquals(1.0, pile.absolute(), EPS);
   }

   @Test
   void subtractIsComponentWise(){
      SpawnPile pile = new SpawnPile(10, 5);
      pile.subtract(new SpawnPile(3, -2));
      assertEquals(7.0, pile.x, EPS);
      assertEquals(7.0, pile.z, EPS);
   }

   @Test
   void clampReportsChanges(){
      SpawnPile inside = new SpawnPile(5, 5);
      assertFalse(inside.clamp(0, 0, 10, 10));
      assertEquals(5.0, inside.x, EPS);
      SpawnPile low = new SpawnPile(-5, 15);
      assertTrue(low.clamp(0, 0, 10, 10));
      assertEquals(0.0, low.x, EPS);
      assertEquals(10.0, low.z, EPS);
      SpawnPile high = new SpawnPile(20, -3);
      assertTrue(high.clamp(0, 0, 10, 10));
      assertEquals(10.0, high.x, EPS);
      assertEquals(0.0, high.z, EPS);
      SpawnPile edge = new SpawnPile(10, 0);
      assertFalse(edge.clamp(0, 0, 10, 10));
   }

   @Test
   void setPileLocationStaysInBounds(){
      RandomSource random = RandomSource.create(1234L);
      SpawnPile pile = new SpawnPile(0, 0);
      for(int i = 0; i < 500; i++){
         pile.setPileLocation(random, -10, 20, 5, 30);
         assertTrue(pile.x >= -10 && pile.x <= 5, "x " + pile.x);
         assertTrue(pile.z >= 20 && pile.z <= 30, "z " + pile.z);
      }
   }

   @Test
   void surfaceYIsAboveTheHighestGroundWithHeadroom(){
      Column world = new Column().fill(0, 0, 0, 10, Blocks.STONE);
      assertEquals(11, SpawnPile.getSurfaceY(world, 50, 0, 0));
      assertEquals(11, new SpawnPile(0, 0).getY(world, 50));
   }

   @Test
   void surfaceYSkipsLedgesWithoutTwoBlocksOfAir(){
      // Ground at 0..10, a one block gap at 11, a ceiling at 12..20, then open sky
      Column world = new Column().fill(0, 0, 0, 10, Blocks.STONE).fill(0, 0, 12, 20, Blocks.STONE);
      assertEquals(21, SpawnPile.getSurfaceY(world, 50, 0, 0));
      // Under the ceiling the one block gap does not count, so the search falls back to maxY + 1
      assertEquals(12, SpawnPile.getSurfaceY(world, 11, 0, 0));
      Column cave = new Column().fill(0, 0, 0, 10, Blocks.STONE).fill(0, 0, 13, 20, Blocks.STONE);
      assertEquals(11, SpawnPile.getSurfaceY(cave, 12, 0, 0));
   }

   @Test
   void surfaceYOfEmptyColumnFallsBackAboveMaxY(){
      Column world = new Column();
      assertEquals(51, SpawnPile.getSurfaceY(world, 50, 0, 0));
      assertEquals(51, new SpawnPile(0, 0).getY(world, 50));
   }

   @Test
   void surfaceYUsesThePileColumn(){
      Column world = new Column().fill(3, -2, 0, 5, Blocks.DIRT).fill(0, 0, 0, 20, Blocks.DIRT);
      assertEquals(6, new SpawnPile(3.7, -1.2).getY(world, 50));
      assertEquals(6, SpawnPile.getSurfaceY(world, 50, 3, -2));
   }

   @Test
   void hazardousGroundIsUnsafe(){
      // Tags are not bound in unit tests, so only the blocks checked before the spawn-prevention tag are covered
      Block[] hazards = {Blocks.CACTUS, Blocks.POWDER_SNOW, Blocks.WITHER_ROSE, Blocks.SWEET_BERRY_BUSH};
      for(Block hazard : hazards){
         Column world = new Column().fill(0, 0, 0, 9, Blocks.STONE).fill(0, 0, 10, 10, hazard);
         assertFalse(new SpawnPile(0, 0).isSafe(world, 50), hazard.toString());
      }
   }
}

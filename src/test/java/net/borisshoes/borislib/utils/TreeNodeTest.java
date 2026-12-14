package net.borisshoes.borislib.utils;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

class TreeNodeTest {

   private static TreeNode<String> node(String data, TreeNode<String> parent){
      TreeNode<String> node = new TreeNode<>(data, new HashSet<>(), parent);
      if(parent != null) parent.addChild(node);
      return node;
   }

   private static Set<String> data(List<TreeNode<String>> nodes){
      Set<String> set = new HashSet<>();
      for(TreeNode<String> node : nodes){
         set.add(node.getData());
      }
      return set;
   }

   @Test
   void rootHasDepthZeroAndNoParent(){
      TreeNode<String> root = node("root", null);
      assertTrue(root.isRoot());
      assertTrue(root.isLeaf());
      assertEquals(0, root.getDepth());
      assertNull(root.getParent());
      assertEquals("root", root.getData());
   }

   @Test
   void depthCountsDistanceFromRoot(){
      TreeNode<String> root = node("root", null);
      TreeNode<String> child = node("child", root);
      TreeNode<String> grandchild = node("grandchild", child);
      assertEquals(1, child.getDepth());
      assertEquals(2, grandchild.getDepth());
      assertFalse(child.isRoot());
      assertSame(root, child.getParent());
      assertFalse(root.isLeaf());
      assertTrue(grandchild.isLeaf());
   }

   @Test
   void addAndRemoveChildDoNotTouchParent(){
      TreeNode<String> root = node("root", null);
      TreeNode<String> orphan = new TreeNode<>("orphan", new HashSet<>(), null);
      root.addChild(orphan);
      assertTrue(root.getChildren().contains(orphan));
      assertTrue(orphan.isRoot());
      root.removeChild(orphan);
      assertTrue(root.isLeaf());
      root.removeChild(orphan);
      assertTrue(root.isLeaf());
   }

   @Test
   void setParentChangesDepth(){
      TreeNode<String> a = node("a", null);
      TreeNode<String> b = node("b", a);
      TreeNode<String> c = node("c", null);
      c.setParent(b);
      assertEquals(2, c.getDepth());
      c.setParent(null);
      assertEquals(0, c.getDepth());
   }

   @Test
   void getChildrenIsTheLiveSet(){
      Set<TreeNode<String>> children = new HashSet<>();
      TreeNode<String> root = new TreeNode<>("root", children, null);
      TreeNode<String> child = new TreeNode<>("child", new HashSet<>(), root);
      root.getChildren().add(child);
      assertTrue(children.contains(child));
   }

   @Test
   void countAllDescendantsOfLeafIsZero(){
      assertEquals(0, node("leaf", null).countAllDescendants());
   }

   @Test
   void collectsAllLeaves(){
      TreeNode<String> root = node("root", null);
      TreeNode<String> a = node("a", root);
      node("a1", a);
      node("a2", a);
      node("b", root);
      TreeNode<String> c = node("c", root);
      TreeNode<String> c1 = node("c1", c);
      node("c1x", c1);
      assertEquals(Set.of("a1", "a2", "b", "c1x"), data(root.getAllLeaves(new ArrayList<>())));
      assertEquals(Set.of("c1x"), data(c.getAllLeaves(new ArrayList<>())));
   }

   @Test
   void leafIsItsOwnOnlyLeaf(){
      TreeNode<String> leaf = node("leaf", null);
      List<TreeNode<String>> leaves = leaf.getAllLeaves(new ArrayList<>());
      assertEquals(1, leaves.size());
      assertSame(leaf, leaves.getFirst());
   }

   @Test
   void collectsAllNodesIncludingSelf(){
      TreeNode<String> root = node("root", null);
      TreeNode<String> a = node("a", root);
      node("a1", a);
      node("b", root);
      List<TreeNode<String>> nodes = root.getAllNodes(new ArrayList<>());
      assertEquals(4, nodes.size());
      assertSame(root, nodes.getFirst());
      assertEquals(Set.of("root", "a", "a1", "b"), data(nodes));
   }

   @Test
   void accumulatorIsReturnedAndAppendedTo(){
      TreeNode<String> root = node("root", null);
      node("a", root);
      List<TreeNode<String>> list = new ArrayList<>();
      list.add(node("existing", null));
      assertSame(list, root.getAllNodes(list));
      assertEquals(3, list.size());
      assertSame(list, root.getAllLeaves(list));
      assertEquals(4, list.size());
   }

   @Test
   void countAllDescendantsCountsEveryLevel(){
      TreeNode<String> root = node("root", null);
      TreeNode<String> a = node("a", root);
      node("b", root);
      TreeNode<String> a1 = node("a1", a);
      node("a2", a);
      node("a1x", a1);
      assertEquals(5, root.countAllDescendants());
      assertEquals(3, a.countAllDescendants());
      assertEquals(1, a1.countAllDescendants());
   }
}

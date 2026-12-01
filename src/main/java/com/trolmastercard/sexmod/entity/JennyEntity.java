package com.trolmastercard.sexmod.entity;

import net.minecraft.world.World;

/**
 * Legacy entity id "jenny", kept ONLY so old worlds / world-gen houses that
 * still reference it keep loading. All behaviour, scenes, animations and the
 * model now live in {@link EllieEntity}: Jenny and Ellie are one character,
 * and this subclass has no logic of its own.
 */
public class JennyEntity extends EllieEntity {
   public JennyEntity(World world) {
      super(world);
   }

   public static JennyEntity createJenny(World world) {
      JennyEntity jenny = new JennyEntity(world);
      jenny.isSpecialState = true;
      return jenny;
   }
}

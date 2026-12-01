package com.trolmastercard.sexmod.entity.api;

/**
 * Read-only stats exposed to the mega-menu "Stats" tab.
 * <p>
 * {@code EllieEntity} implements this with placeholder fields; replace the
 * getters with your real backend values (synced data parameters, NBT, ...).
 * The GUI only ever calls these two getters.
 */
public interface IEllieStats {
   /** @return Ellie's current hunger value shown as "Hunger: X". */
   int getHunger();

   /** @return Ellie's current affection value shown as "Affection: Y". */
   int getAffection();
}

package com.trolmastercard.sexmod.util;

import com.trolmastercard.sexmod.client.model.EllieNpcModel;
import com.trolmastercard.sexmod.client.model.JennyNpcModel;
import com.trolmastercard.sexmod.client.model.SexSceneModel;
import com.trolmastercard.sexmod.client.renderer.EllieRenderer;
import com.trolmastercard.sexmod.client.renderer.GirlRenderer;
import com.trolmastercard.sexmod.client.renderer.JennyRenderer;
import com.trolmastercard.sexmod.client.renderer.SexSceneRenderer;
import com.trolmastercard.sexmod.entity.EllieEntity;
import com.trolmastercard.sexmod.entity.ElliePlayerEntity;
import com.trolmastercard.sexmod.entity.JennyEntity;
import com.trolmastercard.sexmod.entity.JennyPlayerEntity;
import com.trolmastercard.sexmod.entity.SexSceneEntity;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.client.registry.RenderingRegistry;

/**
 * Registers all entity renderers with the RenderManager (CLIENT).
 */
public class RenderHandler {
   public static void register() {
      // skin cache must not survive a session change (players can change skins)
      MinecraftForge.EVENT_BUS.register(GirlRenderer.SkinCacheInvalidator.INSTANCE);
      RenderingRegistry.registerEntityRenderingHandler(JennyEntity.class, entity -> new JennyRenderer(entity, new JennyNpcModel(), -0.15));
      RenderingRegistry.registerEntityRenderingHandler(EllieEntity.class, entity -> new EllieRenderer(entity, new EllieNpcModel(), 0.05));
      RenderingRegistry.registerEntityRenderingHandler(JennyPlayerEntity.class, entity -> new PlayerJennyRenderer(entity, new JennyNpcModel()));
      RenderingRegistry.registerEntityRenderingHandler(ElliePlayerEntity.class, entity -> new PlayerEllieRenderer(entity, new EllieNpcModel()));
      RenderingRegistry.registerEntityRenderingHandler(SexSceneEntity.class, entity -> new SexSceneRenderer(entity, new SexSceneModel()));
   }
}

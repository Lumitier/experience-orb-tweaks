package com.lumitier.xporbtweaks.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.lumitier.xporbtweaks.XpOrbTweaks;
import net.minecraft.client.render.entity.EntityRenderDispatcher;
import net.minecraft.client.render.entity.state.EntityRenderState;
import net.minecraft.client.render.entity.state.ExperienceOrbEntityRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Schattengroesse auf 1.21.8.
 *
 * Bis 1.21.8 steht der Schattenradius nicht im RenderState, sondern wird beim
 * Zeichnen im EntityRenderDispatcher vom Renderer erfragt. Ab 1.21.9 setzt
 * die Mod ihn direkt im RenderState. Hier wird derselbe Faktor an der Stelle
 * angewendet, an der 1.21.8 ihn liest. ModifyExpressionValue ist stapelbar -
 * Shadow Tweaks greift an derselben Stelle ein, beides vertraegt sich.
 */
@Mixin(EntityRenderDispatcher.class)
public abstract class EntityRenderDispatcherMixin {

	@ModifyExpressionValue(
		method = "render(Lnet/minecraft/client/render/entity/state/EntityRenderState;DDDLnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;ILnet/minecraft/client/render/entity/EntityRenderer;)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/EntityRenderer;getShadowRadius(Lnet/minecraft/client/render/entity/state/EntityRenderState;)F")
	)
	private float xporbtweaks$shadowScale(float original, EntityRenderState state) {
		if (state instanceof ExperienceOrbEntityRenderState && XpOrbTweaks.active() && XpOrbTweaks.scaleShadow) {
			return original * XpOrbTweaks.clamp(XpOrbTweaks.scale, XpOrbTweaks.MIN_SCALE, XpOrbTweaks.VANILLA_SCALE) / XpOrbTweaks.VANILLA_SCALE;
		}
		return original;
	}
}

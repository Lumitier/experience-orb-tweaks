package com.lumitier.xporbtweaks.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lumitier.xporbtweaks.XpOrbTweaks;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.entity.ExperienceOrbRenderer;
import net.minecraft.client.renderer.entity.state.ExperienceOrbRenderState;
import com.mojang.blaze3d.vertex.PoseStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/**
 * Eingriffe in den Vanilla-Renderer der Erfahrungskugeln.
 *
 * Alle Ziele sind gegen den dekompilierten 1.21.11-Code (Yarn 1.21.11+build.6)
 * und gegen javap auf dem gemergten Jar verifiziert. Der Vanilla-Code:
 *
 *   (Beschreibung von 1.21.11 - auf 1.21.8 siehe xporbtweaks$vertexColor.)
 *   render(state, matrices, queue, camera):
 *     int i = state.size;                         -> UV-Kachel der Textur
 *     float o = state.age / 2.0F;                 -> Pulsphase
 *     int p = (sin(o) + 1) * 0.5 * 255;           (rot, pulsierend)
 *     int q = 255;                                (gruen, konstant)
 *     int r = (sin(o + 4PI/3) + 1) * 0.1 * 255;   (blau, pulsierend)
 *     matrixStack.scale(0.3F, 0.3F, 0.3F);        -> Groesse
 *     queue.submitCustom(matrices, LAYER, lambda) -> vier Vertices
 *     super.render(...)                           -> Schatten, Outline
 *
 *   getBlockLight(entity, pos):
 *     return clamp(super.getBlockLight(...) + 7, 0, 15)
 *
 * WARUM submitCustom umgeleitet statt einzelne Konstanten gepatcht wird:
 * Der Gruenkanal ist eine feste 255 INNERHALB des Lambdas, und die Pulsphase
 * liegt in vertex() gar nicht vor. Fuer eine frei waehlbare Farbe, die pro
 * Kugel aus age berechnet wird, braucht es beides. Das Lambda traegt im
 * gemappten Jar den Namen method_72982 - ein unzuverlaessiges Injektionsziel.
 * Deshalb wird der submitCustom-Aufruf als Ganzes ersetzt: alles davor (push,
 * translate, Kameraausrichtung, scale) und danach (pop, super.render mit
 * Schatten) bleibt Vanilla und damit kompatibel mit anderen Mods.
 *
 * Die Allokation des eigenen Lambdas entspricht exakt dem, was Vanilla an
 * dieser Stelle ohnehin tut - kein zusaetzlicher Druck auf den GC.
 *
 * WICHTIG - Bridge-Methoden: render, getBlockLight und updateRenderState gibt
 * es zusaetzlich als synthetische Bruecken mit gleichem Namen. Deshalb ueberall
 * der volle Deskriptor; ein blosser Methodenname wuerde mehrdeutig matchen.
 */
@Mixin(ExperienceOrbRenderer.class)
public class ExperienceOrbEntityRendererMixin {

	// ------------------------------------------------------------------
	// Kugeln komplett ausblenden
	// ------------------------------------------------------------------

	@Inject(
		method = "render(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void xporbtweaks$maybeSkip(ExperienceOrbRenderState state, PoseStack matrices,
	                                   MultiBufferSource consumers, int light,
	                                   CallbackInfo ci) {
		if (XpOrbTweaks.active() && !XpOrbTweaks.renderOrbs) {
			ci.cancel();
		}
	}

	// ------------------------------------------------------------------
	// Groesse: Vanilla skaliert mit 0.3F, wir setzen den Wert direkt.
	// ------------------------------------------------------------------

	@WrapOperation(
		method = "render(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At(value = "INVOKE", target = "Lcom/mojang/blaze3d/vertex/PoseStack;scale(FFF)V")
	)
	private void xporbtweaks$scale(PoseStack matrices, float x, float y, float z,
	                               Operation<Void> original) {
		if (!XpOrbTweaks.active()) {
			original.call(matrices, x, y, z);
			return;
		}
		float s = XpOrbTweaks.clamp(XpOrbTweaks.scale, 0.05F, XpOrbTweaks.VANILLA_SCALE);
		original.call(matrices, s, s, s);
	}

	// ------------------------------------------------------------------
	// Farbe: eigener Eckpunkt statt Vanillas vertex().
	//
	// 1.21.8 zeichnet noch direkt: render() ruft viermal die private
	// statische vertex(...) mit fester Farbe (rot/blau pulsierend, gruen
	// 255, Deckkraft 128). Jeder dieser Aufrufe wird hier ersetzt - Lage,
	// Textur und Licht kommen von Vanilla, Farbe von uns.
	// Alles drumherum (push, Kameraausrichtung, scale, pop, Schatten)
	// bleibt Vanilla.
	// ------------------------------------------------------------------

	@WrapOperation(
		method = "render(Lnet/minecraft/client/renderer/entity/state/ExperienceOrbRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/ExperienceOrbRenderer;vertex(Lcom/mojang/blaze3d/vertex/VertexConsumer;Lcom/mojang/blaze3d/vertex/PoseStack$Pose;FFIIIFFI)V")
	)
	private void xporbtweaks$vertexColor(VertexConsumer consumer, PoseStack.Pose entry,
	                                     float x, float y, int red, int green, int blue,
	                                     float u, float v, int light,
	                                     Operation<Void> original,
	                                     ExperienceOrbRenderState state, PoseStack matrices,
	                                     MultiBufferSource consumers, int lightArg) {
		if (!XpOrbTweaks.active()) {
			original.call(consumer, entry, x, y, red, green, blue, u, v, light);
			return;
		}
		final int argb = XpOrbTweaks.resolveColor(state.ageInTicks);

		xporbtweaks$vertex(consumer, entry, x, y,
			(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF,
			u, v, light);
	}

	@Unique
	private static void xporbtweaks$vertex(VertexConsumer consumer, PoseStack.Pose entry,
	                                       float x, float y,
	                                       int red, int green, int blue, int alpha,
	                                       float u, float v, int light) {
		consumer.addVertex(entry, x, y, 0.0F)
			.setColor(red, green, blue, alpha)
			.setUv(u, v)
			.setOverlay(OverlayTexture.NO_OVERLAY)
			.setLight(light)
			.setNormal(entry, 0.0F, 1.0F, 0.0F);
	}
}

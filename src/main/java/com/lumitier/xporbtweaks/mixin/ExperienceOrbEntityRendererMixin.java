package com.lumitier.xporbtweaks.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.lumitier.xporbtweaks.XpOrbTweaks;
import net.minecraft.client.render.OverlayTexture;
import net.minecraft.client.render.VertexConsumerProvider;
import net.minecraft.client.render.VertexConsumer;
import net.minecraft.client.render.entity.ExperienceOrbEntityRenderer;
import net.minecraft.client.render.entity.state.ExperienceOrbEntityRenderState;
import net.minecraft.client.util.math.MatrixStack;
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
@Mixin(ExperienceOrbEntityRenderer.class)
public class ExperienceOrbEntityRendererMixin {

	// ------------------------------------------------------------------
	// Kugeln komplett ausblenden
	// ------------------------------------------------------------------

	@Inject(
		method = "render(Lnet/minecraft/client/render/entity/state/ExperienceOrbEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At("HEAD"),
		cancellable = true
	)
	private void xporbtweaks$maybeSkip(ExperienceOrbEntityRenderState state, MatrixStack matrices,
	                                   VertexConsumerProvider consumers, int light,
	                                   CallbackInfo ci) {
		if (XpOrbTweaks.active() && !XpOrbTweaks.renderOrbs) {
			ci.cancel();
		}
	}

	// ------------------------------------------------------------------
	// Groesse: Vanilla skaliert mit 0.3F, wir setzen den Wert direkt.
	// ------------------------------------------------------------------

	@WrapOperation(
		method = "render(Lnet/minecraft/client/render/entity/state/ExperienceOrbEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/util/math/MatrixStack;scale(FFF)V")
	)
	private void xporbtweaks$scale(MatrixStack matrices, float x, float y, float z,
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
		method = "render(Lnet/minecraft/client/render/entity/state/ExperienceOrbEntityRenderState;Lnet/minecraft/client/util/math/MatrixStack;Lnet/minecraft/client/render/VertexConsumerProvider;I)V",
		at = @At(value = "INVOKE", target = "Lnet/minecraft/client/render/entity/ExperienceOrbEntityRenderer;vertex(Lnet/minecraft/client/render/VertexConsumer;Lnet/minecraft/client/util/math/MatrixStack$Entry;FFIIIFFI)V")
	)
	private void xporbtweaks$vertexColor(VertexConsumer consumer, MatrixStack.Entry entry,
	                                     float x, float y, int red, int green, int blue,
	                                     float u, float v, int light,
	                                     Operation<Void> original,
	                                     ExperienceOrbEntityRenderState state, MatrixStack matrices,
	                                     VertexConsumerProvider consumers, int lightArg) {
		if (!XpOrbTweaks.active()) {
			original.call(consumer, entry, x, y, red, green, blue, u, v, light);
			return;
		}
		final int argb = XpOrbTweaks.resolveColor(state.age);

		xporbtweaks$vertex(consumer, entry, x, y,
			(argb >> 16) & 0xFF, (argb >> 8) & 0xFF, argb & 0xFF, (argb >>> 24) & 0xFF,
			u, v, light);
	}

	@Unique
	private static void xporbtweaks$vertex(VertexConsumer consumer, MatrixStack.Entry entry,
	                                       float x, float y,
	                                       int red, int green, int blue, int alpha,
	                                       float u, float v, int light) {
		consumer.vertex(entry, x, y, 0.0F)
			.color(red, green, blue, alpha)
			.texture(u, v)
			.overlay(OverlayTexture.DEFAULT_UV)
			.light(light)
			.normal(entry, 0.0F, 1.0F, 0.0F);
	}
}

package com.lumitier.xporbtweaks.client;

import com.lumitier.lumilib.api.LumiLibApi;
import com.lumitier.lumilib.api.LumiMod;
import com.lumitier.lumilib.api.SettingsPage;
import com.lumitier.xporbtweaks.XpOrbTweaks;
import com.lumitier.xporbtweaks.config.XpOrbTweaksScreen;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.ModContainer;
import net.minecraft.network.chat.Component;

/**
 * Anmeldung bei LumiLib.
 *
 * WARUM EINE EIGENE KLASSE - das ist der wichtige Teil:
 * LumiLib ist OPTIONAL. Stuende der Verweis darauf im Initialisierer der
 * Mod, wuerde die Java-Laufzeit beim Start versuchen, LumiLibs Klassen
 * aufzuloesen - und ohne LumiLib startet die Mod gar nicht mehr. Liegt
 * der Verweis dagegen in einer eigenen Klasse, wird sie erst geladen,
 * wenn jemand sie anfasst. Vorher wird abgefragt, ob LumiLib da ist.
 *
 * NAME, VERSION UND BESCHREIBUNG KOMMEN AUS DER fabric.mod.json:
 * Sie stehen dort ohnehin, Mod Menu und Modrinth lesen dieselben Werte.
 * Sie hier noch einmal einzutragen hiesse, zwei Stellen gleich halten zu
 * muessen - und nach dem naechsten Versionssprung stuende im Hub die
 * alte Nummer.
 *
 * ZUM ICON: nichts zu tun. LumiLib liest es aus dem Jar dieser Mod.
 */
public final class LumiLibCompat {

	private LumiLibCompat() {}

	public static void register() {
		ModContainer container = FabricLoader.getInstance()
			.getModContainer(XpOrbTweaks.MOD_ID).orElse(null);

		String version = container == null ? ""
			: container.getMetadata().getVersion().getFriendlyString();
		String name = container == null ? "Experience Orb Tweaks"
			: container.getMetadata().getName();
		String summary = container == null ? ""
			: container.getMetadata().getDescription();

		LumiLibApi.register(new LumiMod(
			XpOrbTweaks.MOD_ID,
			Component.literal(name),
			version,
			Component.literal(summary),
			// Kein eigenes Sprite - LumiLib nimmt das Icon aus dem Jar.
			null,
			// Der bestehende YACL-Bildschirm. Sobald LumiLib Schieberegler
			// und Farbwaehler kann, wird daraus eine SettingsPage und die
			// Einstellungen stehen direkt im Hub.
			// YACL bleibt als Rueckfallebene - Mod Menus Zahnrad
			// oeffnet weiterhin diesen Bildschirm.
			XpOrbTweaksScreen::create,
			LumiLibCompat::settings));

		// Server-Regeln (LumiLibControlPlugin). Eigener Fang: Mit einer
		// LumiLib aelter als 1.3.0 gibt es die Methode nicht - dann soll die
		// Mod trotzdem im Hub stehen, nur eben ohne Server-Steuerung.
		try {
			LumiLibApi.onServerRulesChanged(() ->
				XpOrbTweaks.serverDisabled = LumiLibApi.isDisabledByServer(XpOrbTweaks.MOD_ID));
		} catch (Throwable t) {
			XpOrbTweaks.LOGGER.warn("[XP Orb Tweaks] LumiLib is too old for server control (needs 1.3.0+).");
		}
	}

	/**
	 * Die Einstellungen, wie LumiLibs Hub sie zeichnet.
	 *
	 * DIESELBEN FELDER wie der YACL-Bildschirm, nur anders beschrieben.
	 * Beide Wege schreiben direkt in die statischen Felder von
	 * XpOrbTweaks und rufen dasselbe save() - es gibt also nur EINEN
	 * Stand, egal ueber welchen Weg man ihn aendert.
	 */
	private static SettingsPage settings() {
		return SettingsPage.builder(XpOrbTweaks.MOD_ID)
			.section("general")
				.toggle("mod_enabled",
					() -> XpOrbTweaks.enabled, v -> XpOrbTweaks.enabled = v, true)
			.section("scale")
				.slider("scale", XpOrbTweaks.MIN_SCALE, XpOrbTweaks.VANILLA_SCALE, 0.01F,
					() -> XpOrbTweaks.scale, v -> XpOrbTweaks.scale = v, 0.30F)
				.toggle("scale_shadow",
					() -> XpOrbTweaks.scaleShadow, v -> XpOrbTweaks.scaleShadow = v, true)
			.section("pulse")
				.toggle("should_pulse",
					() -> XpOrbTweaks.shouldPulse, v -> XpOrbTweaks.shouldPulse = v, true)
				.intSlider("pulse_speed", 0, 50, 1,
					() -> XpOrbTweaks.pulseSpeed, v -> XpOrbTweaks.pulseSpeed = v, 10)
			.section("color")
				.row(colour("color", () -> XpOrbTweaks.color, v -> XpOrbTweaks.color = v),
					() -> XpOrbTweaks.color = XpOrbTweaks.DEFAULT_COLOR,
					() -> XpOrbTweaks.color == XpOrbTweaks.DEFAULT_COLOR)
				.row(colour("pulse_color", () -> XpOrbTweaks.pulseColor, v -> XpOrbTweaks.pulseColor = v),
					() -> XpOrbTweaks.pulseColor = XpOrbTweaks.DEFAULT_PULSE_COLOR,
					() -> XpOrbTweaks.pulseColor == XpOrbTweaks.DEFAULT_PULSE_COLOR)
				.intSlider("opacity", XpOrbTweaks.MIN_OPACITY, XpOrbTweaks.MAX_OPACITY, 5,
					() -> XpOrbTweaks.opacity, v -> XpOrbTweaks.opacity = v, XpOrbTweaks.MAX_OPACITY)
			.section("rainbow")
				.toggle("rainbow",
					() -> XpOrbTweaks.rainbow, v -> XpOrbTweaks.rainbow = v, false)
				.intSlider("rainbow_speed", 1, 50, 1,
					() -> XpOrbTweaks.rainbowSpeed, v -> XpOrbTweaks.rainbowSpeed = v, 10)
			.save(XpOrbTweaks::save)
			.build();
	}

	/**
	 * Farbe ohne Deckkraftbalken - die Deckkraft hat ihren eigenen Regler.
	 * opaque() gibt es erst seit LumiLib 2.4.0-beta.3 und wird deshalb ueber
	 * den Namen gerufen; fehlt es, bleibt der Balken da und wirkt nur nicht.
	 */
	private static SettingsPage.Colour colour(String id, java.util.function.IntSupplier getter,
	                                          java.util.function.IntConsumer setter) {
		String key = "xporbtweaks.option." + id;
		SettingsPage.Colour c = new SettingsPage.Colour(
			Component.translatable(key), Component.translatable(key + ".desc"),
			() -> getter.getAsInt() | 0xFF000000,
			v -> setter.accept((v & 0xFFFFFF) | (XpOrbTweaks.DEFAULT_COLOR & 0xFF000000)));
		try {
			SettingsPage.Colour.class.getMethod("opaque").invoke(c);
		} catch (ReflectiveOperationException e) {
			// aelteres LumiLib
		}
		return c;
	}
}

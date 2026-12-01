package com.lumitier.xporbtweaks.client;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Client-Entrypoint.
 *
 * Phase 1: Nur Lade-Nachweis, noch keine Funktion.
 * Die Renderer-Hooks kommen in Phase 2.
 */
@net.neoforged.fml.common.Mod(value = "xporbtweaks", dist = net.neoforged.api.distmarker.Dist.CLIENT)
public class XpOrbTweaksClient {

	public static final String MOD_ID = "xporbtweaks";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	public XpOrbTweaksClient(net.neoforged.bus.api.IEventBus modBus, net.neoforged.fml.ModContainer container) {
		container.registerExtensionPoint(net.neoforged.neoforge.client.gui.IConfigScreenFactory.class,
			(net.neoforged.neoforge.client.gui.IConfigScreenFactory) (mod, parent) -> com.lumitier.xporbtweaks.config.ModMenuIntegration.create(parent));

		com.lumitier.xporbtweaks.XpOrbTweaks.load();
		LOGGER.info("[XP Orb Tweaks] Client-Init ok. (Phase 1: Geruest + Config, noch keine Renderer-Hooks.)");

		// LumiLib ist optional - deshalb erst fragen, dann anfassen.
		// Der Fang um Throwable ist Absicht: LumiLib hat einen eigenen
		// Versionsrhythmus. Aendert sich dort etwas, soll DIESE Mod
		// weiterlaufen und nur nicht im Hub auftauchen.
		if (com.lumitier.lumilib.Platform.isModLoaded("lumilib")) {
			try {
				LumiLibCompat.register();
			} catch (Throwable t) {
				LOGGER.warn("[Experience Orb Tweaks] ... LumiLib-Anmeldung fehlgeschlagen.", t);
			}
		}
	}
}

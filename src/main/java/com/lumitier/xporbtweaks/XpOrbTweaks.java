package com.lumitier.xporbtweaks;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import net.fabricmc.loader.api.FabricLoader;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.Reader;
import java.io.Writer;
import java.nio.file.Files;
import java.nio.file.Path;

/**
 * Mod-weiter Zustand + Config.
 *
 * Statische Felder, damit die Renderer-Mixins im Hot-Path ohne Lookup und ohne
 * Allokation darauf zugreifen koennen. Die YACL-Oberflaeche schreibt direkt
 * hinein (Live-Wirkung), save()/load() persistiert als JSON.
 */
public final class XpOrbTweaks {

	public static final String MOD_ID = "xporbtweaks";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	private XpOrbTweaks() {}

	// ------------------------------------------------------------------
	// Defaults
	//
	// Vanilla skaliert mit 0.3F, setzt Alpha hart auf 128 (0x80), addiert +7
	// auf das Blocklicht und teilt age durch 2.0F. Die Farbe laeuft in Vanilla
	// zwischen Gruen und einem gelblichen Ton - das bilden color/pulseColor ab.
	// ------------------------------------------------------------------

	public static final int DEFAULT_COLOR       = 0x8000FF00;
	public static final int DEFAULT_PULSE_COLOR = 0x80FFFF33;

	/**
	 * FAIR: NIE GROESSER ALS VANILLA.
	 *
	 * Eine Kugel mit viel XP konnte bis zu zehn Bloecke gross werden und
	 * ragte dann um ganze Waende herum. Deshalb geht die Groesse
	 * nur nach unten - auch bei Werten, die jemand von Hand in die Datei
	 * schreibt.
	 *
	 * Und alle Kugeln sehen gleich eingestellt aus: Zahl, Groesse und Farbe
	 * nach XP-Wert sind raus, weil man damit mehr ablesen konnte als in
	 * Vanilla. Bitte nicht wieder einbauen.
	 */
	public static final float VANILLA_SCALE = 0.30F;

	/** Mod global an/aus. */
	public static volatile boolean enabled = true;

	/**
	 * Vom Server abgeschaltet (LumiLibControlPlugin ueber LumiLib).
	 *
	 * Bewusst ein EIGENES Feld und nicht "enabled = false": Das hier gilt
	 * nur fuer die aktuelle Verbindung und wird nie gespeichert. Sonst
	 * waere die Mod nach dem Besuch eines einzigen Servers dauerhaft aus.
	 */
	public static volatile boolean serverDisabled = false;

	/** Wirkt die Mod gerade? Eigener Schalter UND der Server muessen es erlauben. */
	public static boolean active() {
		return enabled && !serverDisabled;
	}

	/** Erfahrungskugeln ueberhaupt zeichnen. */
	public static volatile boolean renderOrbs = true;

	/** Absolute Groesse. Vanilla ist 0.30, das ist zugleich das Maximum. */
	public static volatile float scale = VANILLA_SCALE;

	/** Schatten mit der Groesse mitskalieren. */
	public static volatile boolean scaleShadow = true;

	/** Farbpulsieren an/aus. */
	public static volatile boolean shouldPulse = true;

	/** Pulsgeschwindigkeit. 10 entspricht Vanilla (Divisor 2.0). */
	public static volatile int pulseSpeed = 10;

	/** Grundfarbe als ARGB. Der Alphakanal ist die Deckkraft. */
	public static volatile int color = DEFAULT_COLOR;

	/** Zielfarbe des Pulsierens als ARGB. */
	public static volatile int pulseColor = DEFAULT_PULSE_COLOR;

	/** Regenbogenmodus: ueberschreibt beide Farben. */
	public static volatile boolean rainbow = false;

	/** Deckkraft im Regenbogenmodus, 0..255. */
	public static volatile int rainbowOpacity = 255;

	/** Regenbogengeschwindigkeit. 10 entspricht ca. 5 Sekunden pro Runde. */
	public static volatile int rainbowSpeed = 10;

	// ------------------------------------------------------------------
	// Farbberechnung fuer den Renderer
	// ------------------------------------------------------------------

	private static int lerp8(int a, int b, float t) {
		return clampInt((int) (a + (b - a) * t), 0, 255);
	}

	/** Lineare Interpolation zweier ARGB-Werte. */
	public static int lerpArgb(int c1, int c2, float t) {
		int a = lerp8((c1 >>> 24) & 0xFF, (c2 >>> 24) & 0xFF, t);
		int r = lerp8((c1 >> 16)  & 0xFF, (c2 >> 16)  & 0xFF, t);
		int g = lerp8((c1 >> 8)   & 0xFF, (c2 >> 8)   & 0xFF, t);
		int b = lerp8(c1          & 0xFF, c2          & 0xFF, t);
		return (a << 24) | (r << 16) | (g << 8) | b;
	}

	// Der Regenbogen-Farbton haengt nur an der Uhrzeit, nicht am einzelnen Orb.
	// Einmal pro Millisekunde rechnen reicht. Nur vom Render-Thread benutzt.
	private static long rainbowLastMs = Long.MIN_VALUE;
	private static int rainbowCached = 0xFFFFFF;

	/** Aktueller Regenbogen-Farbwert als 0xRRGGBB. */
	public static int rainbowRgb() {
		long now = System.currentTimeMillis();
		if (now != rainbowLastMs) {
			int speed = clampInt(rainbowSpeed, 1, 50);
			float period = 50000.0F / speed;
			float hue = (now % (long) period) / period;
			rainbowCached = java.awt.Color.HSBtoRGB(hue, 1.0F, 1.0F) & 0xFFFFFF;
			rainbowLastMs = now;
		}
		return rainbowCached;
	}

	/**
	 * Endgueltige Farbe einer Kugel als ARGB.
	 *
	 * Reihenfolge: Regenbogen schlaegt Pulsieren, Pulsieren schlaegt Grundfarbe.
	 */
	public static int resolveColor(float age) {
		if (rainbow) {
			return (clampInt(rainbowOpacity, 0, 255) << 24) | rainbowRgb();
		}
		int sp = clampInt(pulseSpeed, 0, 50);
		if (!shouldPulse || sp == 0) {
			return color;
		}
		// Vanilla: age / 2.0F. pulseSpeed 10 trifft das exakt.
		float divisor = 20.0F / sp;
		float t = ((float) Math.sin(age / divisor) + 1.0F) * 0.5F;
		return lerpArgb(color, pulseColor, t);
	}

	// ------------------------------------------------------------------
	// Clamp-Helfer
	// ------------------------------------------------------------------

	public static float clamp(float v, float min, float max) {
		if (Float.isNaN(v)) {
			return min;
		}
		return v < min ? min : (v > max ? max : v);
	}

	public static int clampInt(int v, int min, int max) {
		return v < min ? min : (v > max ? max : v);
	}

	/** Alle Werte in gueltige Bereiche zwingen. */
	public static void sanitize() {
		scale          = clamp(scale, 0.05F, VANILLA_SCALE);
		pulseSpeed     = clampInt(pulseSpeed, 0, 50);
		rainbowOpacity = clampInt(rainbowOpacity, 0, 255);
		rainbowSpeed   = clampInt(rainbowSpeed, 1, 50);
	}

	// ------------------------------------------------------------------
	// Persistenz (GSON kommt mit Minecraft)
	// ------------------------------------------------------------------

	private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

	private static Path configPath() {
		return FabricLoader.getInstance().getConfigDir().resolve(MOD_ID + ".json");
	}

	/** Reines Daten-Transferobjekt fuer JSON. */
	private static final class Data {
		boolean enabled = true;
		boolean renderOrbs = true;
		float scale = VANILLA_SCALE;
		boolean scaleShadow = true;
		boolean shouldPulse = true;
		int pulseSpeed = 10;
		int color = DEFAULT_COLOR;
		int pulseColor = DEFAULT_PULSE_COLOR;
		boolean rainbow = false;
		int rainbowOpacity = 255;
		int rainbowSpeed = 10;
	}

	public static void load() {
		Path p = configPath();
		try {
			if (Files.exists(p)) {
				try (Reader r = Files.newBufferedReader(p)) {
					Data d = GSON.fromJson(r, Data.class);
					if (d != null) {
						enabled        = d.enabled;
						renderOrbs     = d.renderOrbs;
						scale          = d.scale;
						scaleShadow    = d.scaleShadow;
						shouldPulse    = d.shouldPulse;
						pulseSpeed     = d.pulseSpeed;
						color          = d.color;
						pulseColor     = d.pulseColor;
						rainbow        = d.rainbow;
						rainbowOpacity = d.rainbowOpacity;
						rainbowSpeed   = d.rainbowSpeed;
					}
				}
			}
		} catch (Exception e) {
			LOGGER.warn("[XP Orb Tweaks] Config konnte nicht geladen werden, nutze Defaults.", e);
		}
		sanitize();
		save();
	}

	public static void save() {
		sanitize();
		Path p = configPath();
		try {
			Files.createDirectories(p.getParent());
			Data d = new Data();
			d.enabled        = enabled;
			d.renderOrbs     = renderOrbs;
			d.scale          = scale;
			d.scaleShadow    = scaleShadow;
			d.shouldPulse    = shouldPulse;
			d.pulseSpeed     = pulseSpeed;
			d.color          = color;
			d.pulseColor     = pulseColor;
			d.rainbow        = rainbow;
			d.rainbowOpacity = rainbowOpacity;
			d.rainbowSpeed   = rainbowSpeed;
			try (Writer w = Files.newBufferedWriter(p)) {
				GSON.toJson(d, w);
			}
		} catch (Exception e) {
			LOGGER.warn("[XP Orb Tweaks] Config konnte nicht gespeichert werden.", e);
		}
	}
}

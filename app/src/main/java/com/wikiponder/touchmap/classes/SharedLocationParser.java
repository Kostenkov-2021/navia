package com.wikiponder.touchmap.classes;

import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Reads a place's coordinates from text another app shared with Navia: a geo: link, a Google Maps,
 * OpenStreetMap, Apple Maps or Navia Web link, or plain numbers such as "52.37, 4.89". Pure Java (no
 * android.net.Uri) so it can be unit-tested. Short links (maps.app.goo.gl and the like) carry no
 * coordinates and are not followed: that would need a network request, so they give null.
 */
public final class SharedLocationParser {

	public static final class Result {
		public final double lat, lon;
		/** The place's name if the link carried one, else null. */
		public final String name;

		Result(double lat, double lon, String name) {
			this.lat = lat;
			this.lon = lon;
			this.name = name == null || name.isBlank() ? null : name.trim();
		}
	}

	private static final String NUM = "[+-]?\\d{1,3}(?:\\.\\d+)?";
	private static final Pattern PAIR = Pattern.compile("^\\s*(" + NUM + ")\\s*[,;\\s]\\s*(" + NUM + ")(?!\\d)(.*)$", Pattern.DOTALL);
	private static final Pattern PAIR_ANYWHERE = Pattern.compile("(?<![\\d.])(" + NUM + ")\\s*[,;]\\s*(" + NUM + ")(?![\\d.])");
	private static final Pattern LINK = Pattern.compile("(geo:[^\\r\\n]+|https?://\\S+)", Pattern.CASE_INSENSITIVE);
	private static final Pattern GOOGLE_PLACE = Pattern.compile("!3d(" + NUM + ")!4d(" + NUM + ")");
	private static final Pattern AT = Pattern.compile("@(" + NUM + ")\\s*,\\s*(" + NUM + ")");
	private static final Pattern OSM_MAP = Pattern.compile("map=\\d+(?:\\.\\d+)?/(" + NUM + ")/(" + NUM + ")");
	private static final Pattern NAME_IN_PARENS = Pattern.compile("^(.*)\\(([^()]*)\\)\\s*$", Pattern.DOTALL);
	private static final Pattern PLACE_PATH = Pattern.compile("/place/([^/@?]+)");

	private static final Pattern SHORT_LINK = Pattern.compile(
			"https?://(?:maps\\.app\\.goo\\.gl/|goo\\.gl/maps/)[^\\s]+", Pattern.CASE_INSENSITIVE);

	private SharedLocationParser() {}

	/** A short Google Maps link in {@code text} (maps.app.goo.gl/..., goo.gl/maps/...), or null. These
	 * carry no coordinates; see {@link ShortLinkResolver}. */
	public static String findShortLink(String text) {
		if (text == null) return null;
		Matcher m = SHORT_LINK.matcher(text);
		return m.find() ? m.group().replaceAll("[)\\].,;!?\"'>]+$", "") : null;
	}

	/** Parses one web address (not free text), including Google's consent page, which wraps the real
	 * address in its continue= parameter. Null if it holds no coordinates. */
	public static Result parseUrl(String url) {
		if (url == null) return null;
		Result r = parseWebLink(url);
		if (r != null) return r;
		String cont = params(url.contains("?") ? url.substring(url.indexOf('?') + 1) : "").get("continue");
		return cont != null ? parseWebLink(cont) : null;
	}

	/** The first place found in {@code text}, or null if there is none. */
	public static Result parse(String text) {
		if (text == null) return null;
		Matcher m = LINK.matcher(text);
		boolean hadLink = false;
		while (m.find()) {
			hadLink = true;
			String link = m.group(1).trim();
			boolean geo = link.regionMatches(true, 0, "geo:", 0, 4);
			// A web link at the end of a sentence or in brackets: drop the punctuation after it.
			if (!geo) link = link.replaceAll("[)\\].,;!?\"'>]+$", "");
			Result r = geo ? parseGeo(link.substring(4)) : parseWebLink(link);
			if (r != null) return r;
		}
		if (hadLink) return null;   // a link without coordinates (short link, geo:0,0): don't guess from other numbers
		// No link: plain coordinates, e.g. "52.37, 4.89" or "52.37 4.89".
		Matcher p = PAIR.matcher(text);
		if (p.find()) {
			Result r = make(p.group(1), p.group(2), null);
			if (r != null) return r;
		}
		Matcher any = PAIR_ANYWHERE.matcher(text);
		while (any.find()) {
			Result r = make(any.group(1), any.group(2), null);
			if (r != null) return r;
		}
		return null;
	}

	/** geo:lat,lon[,alt][;u=..][?q=lat,lon(Name)] and geo:0,0?q=lat,lon(Name). */
	private static Result parseGeo(String body) {
		String head = body, query = "";
		int q = body.indexOf('?');
		if (q >= 0) { head = body.substring(0, q); query = body.substring(q + 1); }
		int semi = head.indexOf(';');
		if (semi >= 0) head = head.substring(0, semi);
		String[] parts = head.split(",");
		String name = null;
		String qParam = params(query).get("q");
		if (qParam != null) {
			Matcher n = NAME_IN_PARENS.matcher(qParam);
			if (n.matches()) { name = n.group(2); qParam = n.group(1); }
		}
		if (parts.length >= 2) {
			Result r = make(parts[0], parts[1], name);
			// geo:0,0 is "no position": the real one is in q.
			if (r != null && !(r.lat == 0 && r.lon == 0)) return r;
		}
		if (qParam != null) {
			Matcher p = PAIR.matcher(qParam);
			if (p.find()) return make(p.group(1), p.group(2), name);
		}
		return null;
	}

	/** Google Maps, OpenStreetMap, Apple Maps and Navia Web links. */
	private static Result parseWebLink(String url) {
		String fragment = "", rest = url;
		int hash = rest.indexOf('#');
		if (hash >= 0) { fragment = rest.substring(hash + 1); rest = rest.substring(0, hash); }
		String query = "", path = rest;
		int qm = rest.indexOf('?');
		if (qm >= 0) { query = rest.substring(qm + 1); path = rest.substring(0, qm); }
		Map<String, String> q = params(query);
		String name = null;
		Matcher pp = PLACE_PATH.matcher(path);
		if (pp.find()) {
			name = decode(pp.group(1)).replace('+', ' ');
			if (PAIR.matcher(name).find()) name = null;   // /place/52.37,4.89/ is just the coordinates again
		}

		// Google: !3d<lat>!4d<lon> is the place itself; @lat,lon is only where the map is centered.
		Matcher g = GOOGLE_PLACE.matcher(url);
		if (g.find()) { Result r = make(g.group(1), g.group(2), name); if (r != null) return r; }

		for (String key : new String[]{"ll", "q", "query", "destination", "daddr", "center", "sll"}) {
			String v = q.get(key);
			if (v == null) continue;
			String label = null;
			Matcher n = NAME_IN_PARENS.matcher(v);
			if (n.matches()) { label = n.group(2); v = n.group(1); }
			Matcher p = PAIR.matcher(v);
			if (p.find()) {
				Result r = make(p.group(1), p.group(2), label != null ? label : name);
				if (r != null) return r;
			}
		}
		String lat = q.get("lat") != null ? q.get("lat") : q.get("mlat");
		String lon = q.get("lon") != null ? q.get("lon") : q.get("lng") != null ? q.get("lng") : q.get("mlon");
		if (lat != null && lon != null) {
			Result r = make(lat, lon, name);
			if (r != null) return r;
		}
		Matcher at = AT.matcher(path);
		if (at.find()) { Result r = make(at.group(1), at.group(2), name); if (r != null) return r; }
		Matcher osm = OSM_MAP.matcher(fragment);
		if (osm.find()) { Result r = make(osm.group(1), osm.group(2), name); if (r != null) return r; }
		Matcher fp = PAIR.matcher(fragment);   // Navia Web: ...#lat,lon
		if (fp.find()) return make(fp.group(1), fp.group(2), name);
		return null;
	}

	private static Result make(String latText, String lonText, String name) {
		try {
			double lat = Double.parseDouble(latText.trim()), lon = Double.parseDouble(lonText.trim());
			if (Math.abs(lat) > 90 || Math.abs(lon) > 180) return null;
			if (lat == 0 && lon == 0 && name == null) return null;   // "0,0" is a placeholder, not a place
			return new Result(lat, lon, name);
		} catch (NumberFormatException e) {
			return null;
		}
	}

	private static Map<String, String> params(String query) {
		Map<String, String> out = new HashMap<>();
		if (query == null || query.isEmpty()) return out;
		for (String kv : query.split("&")) {
			int eq = kv.indexOf('=');
			if (eq <= 0) continue;
			out.putIfAbsent(kv.substring(0, eq).toLowerCase(Locale.ROOT), decode(kv.substring(eq + 1)));
		}
		return out;
	}

	private static String decode(String s) {
		try {
			return URLDecoder.decode(s, StandardCharsets.UTF_8);
		} catch (IllegalArgumentException e) {
			return s;
		}
	}
}

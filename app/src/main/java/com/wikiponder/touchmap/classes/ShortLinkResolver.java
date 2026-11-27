package com.wikiponder.touchmap.classes;

import java.io.IOException;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

/**
 * Finds the coordinates behind a short Google Maps link (maps.app.goo.gl/...). Such a link holds no
 * coordinates: Google answers it with a redirect to the full map address, which does. This asks for
 * that redirect only (nothing is downloaded or sent besides the link the user shared) and reads the
 * place from the address it points to. Must run off the main thread.
 */
public final class ShortLinkResolver {
	private static final int MAX_HOPS = 6;

	private ShortLinkResolver() {}

	/** The place behind {@code shortLink}, or null if it could not be found (offline, expired, ...). */
	public static SharedLocationParser.Result resolve(String shortLink) {
		String url = shortLink;
		for (int hop = 0; hop < MAX_HOPS && url != null; hop++) {
			if (!isGoogleHost(url)) return null;   // follow Google's own redirects only
			String next;
			try {
				next = redirectTarget(url);
			} catch (IOException e) {
				return null;
			}
			if (next == null) return null;
			SharedLocationParser.Result r = SharedLocationParser.parseUrl(next);
			if (r != null) return r;
			url = next;
		}
		return null;
	}

	private static String redirectTarget(String url) throws IOException {
		HttpURLConnection conn = (HttpURLConnection) new URL(url).openConnection();
		try {
			conn.setInstanceFollowRedirects(false);
			conn.setConnectTimeout(8000);
			conn.setReadTimeout(8000);
			conn.setRequestProperty("User-Agent", "Mozilla/5.0 (Linux; Android 14) Navia");
			int code = conn.getResponseCode();
			if (code < 300 || code >= 400) return null;
			String loc = conn.getHeaderField("Location");
			if (loc == null) return null;
			return new URL(new URL(url), loc).toString();
		} finally {
			conn.disconnect();
		}
	}

	private static boolean isGoogleHost(String url) {
		try {
			String host = new URL(url).getHost().toLowerCase(Locale.ROOT);
			return host.equals("goo.gl") || host.endsWith(".goo.gl") || host.equals("google.com")
					|| host.endsWith(".google.com") || host.equals("g.co") || host.matches("(.+\\.)?google\\.[a-z.]{2,6}");
		} catch (IOException e) {
			return false;
		}
	}
}

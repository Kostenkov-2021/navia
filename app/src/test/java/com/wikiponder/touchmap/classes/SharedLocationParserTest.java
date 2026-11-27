package com.wikiponder.touchmap.classes;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertNull;

import org.junit.Test;

public class SharedLocationParserTest {
	private static void at(String text, double lat, double lon, String name) {
		SharedLocationParser.Result r = SharedLocationParser.parse(text);
		assertNotNull(text, r);
		assertEquals(text, lat, r.lat, 1e-6);
		assertEquals(text, lon, r.lon, 1e-6);
		assertEquals(text, name, r.name);
	}

	@Test public void geoLinks() {
		at("geo:52.3702,4.8952", 52.3702, 4.8952, null);
		at("geo:52.3702,4.8952,12?z=15", 52.3702, 4.8952, null);
		at("geo:0,0?q=52.3702,4.8952(Caf%C3%A9 Central)", 52.3702, 4.8952, "Café Central");
		at("geo:52.37,4.89?q=52.37,4.89(Dam Square)", 52.37, 4.89, "Dam Square");
		at("geo:-33.86,151.21", -33.86, 151.21, null);
	}

	@Test public void googleMaps() {
		at("https://www.google.com/maps/place/Dam+Square/@52.3731,4.8926,17z/data=!3m1!4b1!4m6!3m5!1s0x0:0x1!8m2!3d52.3732!4d4.8933",
				52.3732, 4.8933, "Dam Square");
		at("https://www.google.com/maps/@52.3702,4.8952,15z", 52.3702, 4.8952, null);
		at("https://www.google.com/maps?q=52.3702,4.8952", 52.3702, 4.8952, null);
		at("https://www.google.com/maps/search/?api=1&query=52.3702%2C4.8952", 52.3702, 4.8952, null);
		at("https://www.google.com/maps/dir/?api=1&destination=52.3702,4.8952&travelmode=walking", 52.3702, 4.8952, null);
	}

	@Test public void openStreetMapAppleAndNavia() {
		at("https://www.openstreetmap.org/#map=17/52.3702/4.8952", 52.3702, 4.8952, null);
		at("https://www.openstreetmap.org/?mlat=52.3702&mlon=4.8952#map=16/52.3/4.8", 52.3702, 4.8952, null);
		at("https://maps.apple.com/?ll=52.3702,4.8952&q=Dam", 52.3702, 4.8952, null);
		at("https://wikiponder.com/navia/app/?lat=52.37&lon=4.89", 52.37, 4.89, null);
		at("https://wikiponder.com/navia/app/#52.37,4.89", 52.37, 4.89, null);
	}

	@Test public void sharedTextAndPlainNumbers() {
		at("Dam Square\nhttps://www.google.com/maps?q=52.3731,4.8926\nShared from Maps", 52.3731, 4.8926, null);
		at("52.3702, 4.8952", 52.3702, 4.8952, null);
		at("52.3702 4.8952", 52.3702, 4.8952, null);
		at("-33.86;151.21", -33.86, 151.21, null);
		at("Meet me at 48.8584, 2.2945 tonight", 48.8584, 2.2945, null);
	}

	@Test public void notALocation() {
		assertNull(SharedLocationParser.parse(null));
		assertNull(SharedLocationParser.parse(""));
		assertNull(SharedLocationParser.parse("hello world"));
		assertNull(SharedLocationParser.parse("https://maps.app.goo.gl/abc123"));
		assertNull(SharedLocationParser.parse("geo:0,0"));
		assertNull(SharedLocationParser.parse("91.0, 4.0"));
		assertNull(SharedLocationParser.parse("52.0, 181.0"));
		assertNull(SharedLocationParser.parse("Call 2026, 11 times"));
	}

	@Test public void shortLinksAndRedirectTargets() {
		assertEquals("https://maps.app.goo.gl/AbCd123", SharedLocationParser.findShortLink("Dropped pin\nhttps://maps.app.goo.gl/AbCd123"));
		assertEquals("https://goo.gl/maps/xyz", SharedLocationParser.findShortLink("see https://goo.gl/maps/xyz."));
		assertNull(SharedLocationParser.findShortLink("https://www.google.com/maps?q=1,2"));
		SharedLocationParser.Result r = SharedLocationParser.parseUrl("https://www.google.com/maps/place/52.3702,4.8952/@52.3702,4.8952,17z");
		assertNotNull(r);
		assertEquals(52.3702, r.lat, 1e-6);
		assertNull(r.name);
		r = SharedLocationParser.parseUrl("https://consent.google.com/m?continue=https://www.google.com/maps/place/Dam+Square/%4052.3731,4.8926,17z&gl=DE");
		assertNotNull(r);
		assertEquals(4.8926, r.lon, 1e-6);
		assertNull(SharedLocationParser.parseUrl("https://www.google.com/"));
	}
}

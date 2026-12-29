package com.onefilm.android.tv.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertTrue;

/** R2D-057 / R2D-058：/device 统一契约 JSON 合并与 capabilities 纯 JVM 单测。 */
public class DeviceInfoJsonTest {

    @Test
    public void mergesCommonFieldsAndPreservesLegacyDeviceFields() {
        String raw = "{\"uuid\":\"u-1\",\"name\":\"客厅电视\",\"ip\":\"http://old:1\",\"type\":0,\"id\":7,"
                + "\"serial\":\"S\",\"eth\":\"e\",\"wlan\":\"w\",\"time\":12345}";
        String out = DeviceInfoJson.buildJson(raw, "com.onefilm.android.tv", "0.1.80", "http://192.168.1.9:9978");
        JsonObject obj = JsonParser.parseString(out).getAsJsonObject();

        assertEquals("u-1", obj.get("uuid").getAsString());
        assertEquals(7, obj.get("id").getAsInt());
        assertEquals("http://192.168.1.9:9978", obj.get("ip").getAsString());
        assertEquals("客厅电视", obj.get("name").getAsString());
        assertEquals(0, obj.get("type").getAsInt());
        assertEquals("android-tv", obj.get("platform").getAsString());
        assertEquals("0.1.80", obj.get("version").getAsString());
        assertEquals("S", obj.get("serial").getAsString());
        assertEquals(12345L, obj.get("time").getAsLong());
        assertTrue(obj.getAsJsonObject("capabilities").get("aiSubtitle").getAsBoolean());
        assertTrue(obj.getAsJsonObject("capabilities").get("danmaku").getAsBoolean());
        assertTrue(obj.getAsJsonObject("capabilities").get("filePlay").getAsBoolean());
    }

    @Test
    public void platformAndCapabilitiesFollowPackageAndType() {
        assertEquals("lite", DeviceInfoJson.platformFor("com.onefilm.android.tv.lite", 0));
        assertEquals("android-mobile", DeviceInfoJson.platformFor("com.onefilm.android.tv.mobile", 1));
        assertEquals("android-mobile", DeviceInfoJson.platformFor("com.custom.player", 1));
        assertEquals("android-tv", DeviceInfoJson.platformFor("com.onefilm.android.tv", 0));

        assertFalse(DeviceInfoJson.capabilitiesFor("com.onefilm.android.tv.lite").get("aiSubtitle").getAsBoolean());
        assertTrue(DeviceInfoJson.capabilitiesFor("com.onefilm.android.tv.mobile").get("aiSubtitle").getAsBoolean());

        JsonObject lite = JsonParser.parseString(DeviceInfoJson.buildJson("{}", "com.onefilm.android.tv.lite", "1.0", "http://x")).getAsJsonObject();
        assertEquals("lite", lite.get("platform").getAsString());
        assertFalse(lite.getAsJsonObject("capabilities").get("aiSubtitle").getAsBoolean());
        assertTrue(lite.get("type").isJsonPrimitive());
    }

    @Test
    public void toleratesMalformedOrEmptyDeviceJson() {
        JsonObject obj = JsonParser.parseString(DeviceInfoJson.buildJson("not-json", null, null, "http://127.0.0.1:9978")).getAsJsonObject();
        assertEquals("http://127.0.0.1:9978", obj.get("ip").getAsString());
        assertTrue(obj.has("uuid"));
        assertTrue(obj.has("name"));
        assertTrue(obj.has("type"));
        assertEquals("android-tv", obj.get("platform").getAsString());
        assertEquals("", obj.get("version").getAsString());
    }
}

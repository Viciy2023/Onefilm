package com.onefilm.android.tv.server;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import org.junit.Test;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;

import fi.iki.elonen.NanoHTTPD.Response;

import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertTrue;

/** R2D-053：Nano JSON 回执 Content-Type、双引号合法 JSON 与 code 非 0 契约测试。 */
public class NanoJsonResponseTest {

    @Test
    public void successAndErrorResponsesAreValidJsonWithMimeType() throws Exception {
        Response ok = Nano.jsonOk();
        assertEquals(200, ok.getStatus().getRequestStatus());
        assertTrue(ok.getMimeType().startsWith("application/json"));
        JsonObject okObj = JsonParser.parseString(readBody(ok)).getAsJsonObject();
        assertEquals(0, okObj.get("code").getAsInt());
        assertEquals("ok", okObj.get("msg").getAsString());

        String tricky = "字幕不存在：\"a.srt\"\n第二行";
        Response err = Nano.jsonError(Response.Status.CONFLICT, tricky);
        assertEquals(409, err.getStatus().getRequestStatus());
        assertTrue(err.getMimeType().startsWith("application/json"));
        JsonObject errObj = JsonParser.parseString(readBody(err)).getAsJsonObject();
        assertEquals(409, errObj.get("code").getAsInt());
        assertEquals(tricky, errObj.get("msg").getAsString());
        assertTrue(errObj.get("code").getAsInt() != 0);
    }

    private static String readBody(Response response) throws Exception {
        ByteArrayOutputStream buffer = new ByteArrayOutputStream();
        InputStream in = response.getData();
        byte[] tmp = new byte[1024];
        int n;
        while ((n = in.read(tmp)) != -1) buffer.write(tmp, 0, n);
        return new String(buffer.toByteArray(), StandardCharsets.UTF_8);
    }
}

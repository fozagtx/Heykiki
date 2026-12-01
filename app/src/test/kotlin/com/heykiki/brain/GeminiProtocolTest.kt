package com.heykiki.brain

import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test

class GeminiProtocolTest {
    private fun resp(parts: String) =
        """{"candidates":[{"content":{"role":"model","parts":$parts}}]}"""

    @Test fun textOnly() {
        val t = GeminiProtocol.parseResponse(resp("""[{"text":"hello"}]"""))
        assertEquals("hello", t.text.trim())
        assertTrue(t.calls.isEmpty())
    }

    @Test fun singleCall() {
        val t = GeminiProtocol.parseResponse(
            resp("""[{"functionCall":{"name":"tap","args":{"ref":"@e3"}}}]""")
        )
        assertEquals(1, t.calls.size)
        assertEquals("tap", t.calls[0].name)
        assertEquals("@e3", t.calls[0].args["ref"]!!.jsonPrimitive.content)
    }

    @Test fun textAndCall() {
        val t = GeminiProtocol.parseResponse(
            resp("""[{"text":"tapping"},{"functionCall":{"name":"tap","args":{"ref":"@e1"}}}]""")
        )
        assertTrue(t.text.contains("tapping"))
        assertEquals(1, t.calls.size)
    }

    @Test fun errorPayloadThrows() {
        try {
            GeminiProtocol.parseResponse("""{"error":{"code":400,"message":"bad"}}""")
            fail("expected exception")
        } catch (e: IllegalStateException) { }
    }

    @Test fun blockedThrows() {
        try {
            GeminiProtocol.parseResponse("""{"promptFeedback":{"blockReason":"SAFETY"}}""")
            fail("expected exception")
        } catch (e: IllegalStateException) { }
    }

    @Test fun emptyCandidatesThrows() {
        try {
            GeminiProtocol.parseResponse("""{"candidates":[]}""")
            fail("expected exception")
        } catch (e: IllegalStateException) { }
    }

    @Test fun modelContentPreservedVerbatim() {
        val body = resp("""[{"functionCall":{"name":"tap","args":{"ref":"@e3"}},"thoughtSignature":"abc123"}]""")
        val t = GeminiProtocol.parseResponse(body)
        val expected = Json.parseToJsonElement(body).jsonObject["candidates"]!!
            .jsonArray[0].jsonObject["content"]!!.jsonObject
        assertEquals(expected, t.modelContent)
        assertTrue(t.modelContent.toString().contains("thoughtSignature"))
    }

    @Test fun buildRequestShape() {
        val u1 = GeminiProtocol.userText("first")
        val u2 = GeminiProtocol.userText("second")
        val tools = buildJsonArray { add(buildJsonObject { put("functionDeclarations", buildJsonArray { }) }) }
        val s = GeminiProtocol.buildRequest("SYSPROMPT", listOf(u1, u2), tools)
        val o = Json.parseToJsonElement(s).jsonObject
        assertTrue(o.containsKey("systemInstruction"))
        assertTrue(s.contains("SYSPROMPT"))
        assertTrue(o.containsKey("tools"))
        assertTrue(s.contains("AUTO"))
        assertTrue(s.indexOf("first") < s.indexOf("second"))
        assertEquals(2, o["contents"]!!.jsonArray.size)
    }

    @Test fun userTextShape() {
        val o = GeminiProtocol.userText("hi")
        assertEquals("user", o["role"]!!.jsonPrimitive.content)
        assertEquals("hi", o["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content)
    }

    @Test fun functionResponseShape() {
        val o = GeminiProtocol.functionResponse("tap", "done")
        val fr = o["parts"]!!.jsonArray[0].jsonObject["functionResponse"]!!.jsonObject
        assertEquals("tap", fr["name"]!!.jsonPrimitive.content)
        assertTrue(fr.containsKey("response"))
    }
}

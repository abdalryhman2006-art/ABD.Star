package app.absentmotion

import app.absentmotion.model.MediaDeclaration
import app.absentmotion.model.Scene
import app.absentmotion.model.XmlNode
import app.absentmotion.model.replaceMedia
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TemplateSwapTest {
    private val scene = Scene.parse(
        """<scene width="100" height="100">
            <media uri="amproj:long.mp4" filename="long.mp4" type="video/mp4" duration="10000000"/>
            <shape id="1" fillType="media" fillVideo="amproj:long.mp4" startTime="0" endTime="10000" inTime="0" outTime="10"/>
        </scene>""",
    )

    private fun swap(uri: String, ms: Long) = scene
        .replaceMedia("amproj:long.mp4", MediaDeclaration(XmlNode("media", mapOf("uri" to uri, "type" to "video/mp4", "duration" to "$ms"))))
        .layers.first()

    @Test fun aShorterSwapKeepsTheClipsLengthAndLoopsTheNewFile() {
        val layer = swap("amproj:short.mp4", 4_000_000)
        assertEquals("amproj:short.mp4", layer.node["fillVideo"])
        assertEquals(10000, layer.endTime)
        assertEquals("4", layer.node["outTime"])
        assertEquals("true", layer.node["loop"])
        assertEquals("0", layer.node["loopIn"])
    }

    @Test fun aLongerSwapKeepsTheEditAndDoesNotStartLooping() {
        val layer = swap("amproj:longer.mp4", 30_000_000)
        assertEquals("amproj:longer.mp4", layer.node["fillVideo"])
        assertEquals(10000, layer.endTime)
        assertEquals("10", layer.node["outTime"])
        assertNull(layer.node["loop"])
    }

    @Test fun aShorterSwapKeepsLoopingWhenTheClipAlreadyLooped() {
        val looping = Scene.parse(
            """<scene width="100" height="100">
                <media uri="amproj:loop.mp4" filename="loop.mp4" type="video/mp4" duration="10000000"/>
                <shape id="1" fillType="media" fillVideo="amproj:loop.mp4" startTime="0" endTime="10000" inTime="2" outTime="10" loop="true" loopIn="2"/>
            </scene>""",
        )
        val layer = looping
            .replaceMedia("amproj:loop.mp4", MediaDeclaration(XmlNode("media", mapOf("uri" to "amproj:tiny.mp4", "type" to "video/mp4", "duration" to "3000000"))))
            .layers.first()
        assertEquals(10000, layer.endTime)
        assertEquals("3", layer.node["outTime"])
        assertEquals("true", layer.node["loop"])
    }
}

package app.absentmotion.library

import app.absentmotion.R
import app.absentmotion.model.Layer
import app.absentmotion.model.Scene
import app.absentmotion.model.XmlNode
import app.absentmotion.model.withContent

internal data class ReadyTemplate(val id: String, val name: Int, val scene: Scene)

internal object ReadyTemplates {
    val all: List<ReadyTemplate> by lazy {
        listOf(
            ReadyTemplate("title", R.string.ready_template_title, titleCard()),
            ReadyTemplate("hook", R.string.ready_template_hook, hook()),
            ReadyTemplate("caption", R.string.ready_template_caption, caption()),
            ReadyTemplate("end", R.string.ready_template_end, endCard()),
            ReadyTemplate("quote", R.string.ready_template_quote, quote()),
        )
    }
}

private const val WHITE = 0xFFFFFFFF.toInt()
private const val SOFT = 0xCCFFFFFF.toInt()
private const val ACCENT = 0xFFFF2D6F.toInt()

private fun scene(width: Int, height: Int, fps: Int, totalMs: Int, layers: List<Layer>) =
    Scene(XmlNode("scene", linkedMapOf(
        "title" to "ABD.Star",
        "width" to "$width",
        "height" to "$height",
        "fps" to "$fps",
        "totalTime" to "$totalMs",
    ), layers.map { it.node }))

private fun text(
    content: String,
    size: Float,
    color: Int,
    x: Float,
    y: Float,
    width: Int,
    start: Int,
    end: Int,
    align: String = "center",
    weight: Int = 700,
) = Layer(XmlNode("text", linkedMapOf(
    "id" to "${Layer.newId()}",
    "startTime" to "$start",
    "endTime" to "$end",
    "fillType" to "color",
    "mediaFillMode" to "fill",
    "size" to "$size",
    "font" to "googlefonts?name=Roboto&weight=$weight",
    "wrapWidth" to "$width",
    "align" to align,
    "textMetrics" to "pixel",
))).withTransform("location", x, y, 0f).withFill("color", color).withContent(content)

private fun titleCard(): Scene {
    val w = 1080
    val h = 1920
    return scene(w, h, 30, 4000, listOf(
        text("ABD.Star", 132f, WHITE, w / 2f, h / 2f - 60f, 900, 0, 4000),
        text("make it yours", 52f, SOFT, w / 2f, h / 2f + 90f, 900, 300, 4000, weight = 400),
    ))
}

private fun hook(): Scene {
    val w = 1080
    val h = 1920
    return scene(w, h, 30, 6000, listOf(
        text("WAIT FOR IT", 128f, WHITE, w / 2f, h * 0.26f, 940, 0, 6000),
        text("watch to the end", 56f, ACCENT, w / 2f, h * 0.74f, 940, 600, 6000),
    ))
}

private fun caption(): Scene {
    val w = 1080
    val h = 1920
    return scene(w, h, 30, 5000, listOf(
        text("your words here", 64f, WHITE, w / 2f, h * 0.78f, 880, 0, 5000, weight = 500),
    ))
}

private fun endCard(): Scene {
    val w = 1080
    val h = 1920
    return scene(w, h, 30, 3500, listOf(
        text("thanks for watching", 92f, WHITE, w / 2f, h / 2f - 40f, 900, 0, 3500),
        text("follow for more", 48f, SOFT, w / 2f, h / 2f + 80f, 900, 200, 3500, weight = 400),
    ))
}

private fun quote(): Scene {
    val w = 1080
    val h = 1920
    return scene(w, h, 30, 6000, listOf(
        text("“", 200f, ACCENT, w / 2f, h * 0.30f, 900, 0, 6000),
        text("say something worth\nscreenshotting", 72f, WHITE, w / 2f, h / 2f, 860, 0, 6000, weight = 500),
    ))
}

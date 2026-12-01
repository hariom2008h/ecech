package com.esech.app

import com.esech.app.engine.CaptionCanvasRenderer
import com.esech.app.engine.SubtitleCodec
import com.esech.app.model.CaptionCue
import com.esech.app.model.CaptionPreset
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class EsechEngineUnitTest {

    @Test
    fun subtitleCodec_parsesSrtAndVttAndExportsSrt() {
        val srt = """
            1
            00:00:01,000 --> 00:00:03,500
            Hello cinema studio

            2
            00:00:04,000 --> 00:00:06,250
            हर कहानी में जादू है
        """.trimIndent()

        val cues = SubtitleCodec.parse(srt)
        assertEquals(2, cues.size)
        assertEquals(1_000L, cues[0].startMs)
        assertEquals(3_500L, cues[0].endMs)
        assertEquals(3, cues[0].words.size)
        assertEquals("हर कहानी में जादू है", cues[1].fullText)

        val exported = SubtitleCodec.exportSrt(cues)
        assertTrue(exported.contains("00:00:01,000 --> 00:00:03,500"))
        assertTrue(exported.contains("हर कहानी में जादू है"))

        val vtt = """
            WEBVTT

            00:00.500 --> 00:02.000
            <b>Opening</b> scene
        """.trimIndent()
        val vttCues = SubtitleCodec.parse(vtt)
        assertEquals(1, vttCues.size)
        assertEquals("Opening scene", vttCues.first().fullText)
    }

    @Test
    fun presetsAndOneTapCharacterStyles_areValid() {
        assertEquals(6, CaptionPreset.all.size)
        val cue = CaptionCue(
            id = "c1",
            startMs = 0L,
            endMs = 2000L,
            words = SubtitleCodec.createTimedWords("Cinema Story", 0L, 2000L),
        )
        val serifCue = CaptionCanvasRenderer.applyFirstLetterSerif(cue)
        assertTrue(serifCue.words.all { it.graphemeStyles.containsKey(0) })

        val kineticCue = CaptionCanvasRenderer.applyKineticMix(cue)
        assertTrue(kineticCue.words.all { it.graphemeStyles.isNotEmpty() })
    }
}

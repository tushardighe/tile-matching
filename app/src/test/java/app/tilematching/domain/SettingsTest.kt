package app.tilematching.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsTest {

    private val id = "1AbCdEfGhIjKlMnOpQrStUvWxYz0123456789-_abcde"

    @Test
    fun noSheetGivesTheDefaults() {
        val report = SheetSettings.parse(null)
        assertEquals(Settings(), report.settings)
        assertEquals(Settings(12, Rule.Any, true, Accent.Rose, true), report.settings)
        assertFalse(report.recognised)
        assertTrue(report.lines.none { it.fromSheet })
        assertEquals(SettingKey.entries, report.lines.map { it.key })
    }

    @Test
    fun readsEverySetting() {
        val csv = """
            "setting","value"
            "pairs","6"
            "rule","ends_of_rows"
            "help_button","no"
            "colour","plum"
            "sounds","no"
        """.trimIndent()
        val report = SheetSettings.parse(csv)
        assertEquals(Settings(6, Rule.EndsOfRows, false, Accent.Plum, false), report.settings)
        assertTrue(report.recognised)
        assertTrue(report.lines.all { it.fromSheet && it.rejected == null })
    }

    @Test
    fun parsingIsForgiving() {
        val csv = "Setting,Value\r\n  Pairs , 8.0 \r\nRULE,Ends of Rows\r\nhelp-button,Off\r\n" +
            "color,LAVENDER\r\nsounds,TRUE\r\nsomething_else,42\r\n,\r\n"
        assertEquals(Settings(8, Rule.EndsOfRows, false, Accent.Lavender, true), SheetSettings.parse(csv).settings)
        for ((word, expected) in listOf("yes" to true, "true" to true, "on" to true, "1" to true, "no" to false, "false" to false, "off" to false, "0" to false)) {
            assertEquals(word, expected, SheetSettings.parse("setting,value\nsounds,$word\nhelp_button,$word\n").settings.sounds)
        }
    }

    @Test
    fun anInvalidValueFallsBackAndIsReported() {
        val report = SheetSettings.parse("setting,value\npairs,10\nrule,ends_of_rows\ncolour,\n")
        assertEquals(Settings(rule = Rule.EndsOfRows), report.settings)
        assertEquals(
            SettingLine(SettingKey.Pairs, "12", fromSheet = false, rejected = "10"),
            report.lines.first { it.key == SettingKey.Pairs },
        )
        assertEquals("", report.lines.first { it.key == SettingKey.Colour }.rejected)
        assertTrue(report.lines.first { it.key == SettingKey.Rule }.fromSheet)
        assertNull(report.lines.first { it.key == SettingKey.Sounds }.rejected)
    }

    @Test
    fun aTabWithNoSettingsIsNotRecognised() {
        assertFalse(SheetSettings.parse("Type,Label,Link\nApp,,WhatsApp\n").recognised)
    }

    @Test
    fun findsTheSheetIdInAnyLink() {
        val expected = "https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Tiles&headers=1"
        for (link in listOf(
            "https://docs.google.com/spreadsheets/d/$id/edit?usp=sharing",
            "https://docs.google.com/spreadsheets/d/$id/edit#gid=123",
            "docs.google.com/spreadsheets/d/$id",
            "https://docs.google.com/spreadsheets/u/0/d/$id/htmlview",
            "  https://docs.google.com/spreadsheets/d/$id/gviz/tq?tqx=out:csv&sheet=Tiles ",
            id,
        )) assertEquals(link, expected, SheetSettings.fetchUrl(link))
    }

    @Test
    fun rejectsWhatIsNotASheetLink() {
        for (link in listOf("", "hello", "https://example.com/sheet", "https://docs.google.com/spreadsheets/d/e/2PACX-1vQ/pubhtml")) {
            assertNull(link, SheetSettings.fetchUrl(link))
        }
    }

    @Test
    fun csvHandlesQuotes() {
        assertEquals(
            listOf(listOf("a", "b,c", "d\"e"), listOf("f", "")),
            SheetSettings.parseCsv(Char(0xFEFF) + "a,\"b,c\",\"d\"\"e\"\nf,"),
        )
    }
}

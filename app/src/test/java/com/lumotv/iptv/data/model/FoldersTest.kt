package com.lumotv.iptv.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FoldersTest {

    private fun channel(id: String, kind: MediaKind, name: String = id) =
        Channel(id = id, sourceId = "src", name = name, url = "http://example.test/$id", kind = kind)

    @Test
    fun nombreSaneadoColapsaEspaciosYLimitaLargo() {
        assertEquals("Acción del finde", FolderRules.cleanName("  Acción   del\tfinde  "))
        assertEquals("", FolderRules.cleanName("   "))
        assertEquals(Folder.MAX_NAME, FolderRules.cleanName("x".repeat(80)).length)
    }

    @Test
    fun serializacionYParseConservanCarpetasYOrden() {
        val a = Folder(id = "f1", name = "Favoritas del finde", itemIds = listOf("c1", "m1", "s1"), createdAt = 123L)
        val b = Folder(id = "f2", name = "Para ver con niños", itemIds = emptyList(), createdAt = 456L)
        val raw = FolderRules.serialize(listOf(a, b))
        assertEquals(listOf(a, b), FolderRules.parse(raw))
        assertEquals(emptyList<Folder>(), FolderRules.parse(null))
        assertEquals(emptyList<Folder>(), FolderRules.parse("no es json"))
    }

    @Test
    fun parseTrataNullComoVacioYCreatedAtAusenteComoAhora() {
        val raw = """
            [
              {"id":"f1","name":"Una","createdAt":123,"itemIds":["a",null,"b"]},
              {"id":null,"name":"Sin id"},
              {"id":"f2","name":null},
              {"id":"f3","name":"Sin fecha","itemIds":[]}
            ]
        """.trimIndent()
        val before = System.currentTimeMillis()
        val folders = FolderRules.parse(raw)
        val after = System.currentTimeMillis()
        assertEquals(listOf("f1", "f3"), folders.map { it.id })
        assertEquals(listOf("a", "b"), folders.first().itemIds)
        assertEquals(123L, folders.first().createdAt)
        val sinFecha = folders.last()
        assertTrue("createdAt debe ser actual", sinFecha.createdAt in before..after)
        assertTrue(sinFecha.itemIds.isEmpty())
    }

    @Test
    fun parseRescataObjetosCompletosDeRaizTruncada() {
        val raw = """[{"id":"f1","name":"Completa","itemIds":["a","b"],"createdAt":10},{"id":"f2","name":"Cortada","itemIds":["x""""
        val folders = FolderRules.parse(raw)
        assertEquals(listOf("f1"), folders.map { it.id })
        assertEquals(listOf("a", "b"), folders.first().itemIds)
        assertEquals(emptyList<Folder>(), FolderRules.parse("["))
        assertEquals(emptyList<Folder>(), FolderRules.parse("[{\"id\":\"f1\""))
    }

    @Test
    fun nombreSaneadoNoParteEmojisNiDejaEspaciosFinales() {
        val emoji = "😀"
        val raw = "a".repeat(Folder.MAX_NAME - 1) + emoji
        val cleaned = FolderRules.cleanName(raw)
        assertEquals(Folder.MAX_NAME + 1, cleaned.length) // 39 + 2 unidades UTF-16 del emoji
        assertTrue(cleaned.endsWith(emoji))
        assertEquals(Folder.MAX_NAME, cleaned.codePointCount(0, cleaned.length))
        val withSpace = "x".repeat(Folder.MAX_NAME - 1) + " y"
        assertEquals(Folder.MAX_NAME - 1, FolderRules.cleanName(withSpace).length)
        assertEquals(cleaned, FolderRules.cleanName(raw + "   "))
    }

    @Test
    fun parseIgnoraEntradasInvalidasYDuplicados() {
        val raw = """
            [
              {"id":"f1","name":"Una","itemIds":["a","a"," b ",""]},
              {"id":"","name":"Sin id"},
              {"id":"f2","name":"   "},
              {"id":"f1","name":"Duplicada","itemIds":[]},
              {"id":"f3","name":"Tres","itemIds":["x"]}
            ]
        """.trimIndent()
        val folders = FolderRules.parse(raw)
        assertEquals(listOf("f1", "f3"), folders.map { it.id })
        assertEquals(listOf("a", "b"), folders.first().itemIds)
    }

    @Test
    fun addItemEvitaDuplicadosYBlancos() {
        val base = Folder(id = "f", name = "Carpeta")
        val added = FolderRules.addItem(base, " c1 ")
        assertNotNull(added)
        assertEquals(listOf("c1"), added!!.itemIds)
        assertNull(FolderRules.addItem(added, "c1"))
        assertNull(FolderRules.addItem(added, "   "))
        val full = base.copy(itemIds = List(Folder.MAX_ITEMS) { "i$it" })
        assertNull(FolderRules.addItem(full, "nuevo"))
    }

    @Test
    fun removeItemSoloSiExiste() {
        val folder = Folder(id = "f", name = "Carpeta", itemIds = listOf("a", "b"))
        assertEquals(listOf("b"), FolderRules.removeItem(folder, "a")?.itemIds)
        assertNull(FolderRules.removeItem(folder, "z"))
        assertNull(FolderRules.removeItem(folder, " "))
    }

    @Test
    fun resolveRespetaOrdenTipoYOmiteFaltantes() {
        val live = channel("c1", MediaKind.LIVE)
        val movie = channel("m1", MediaKind.MOVIE)
        val series = channel("s1", MediaKind.SERIES)
        val episode = channel("e1", MediaKind.EPISODE)
        val byId = listOf(live, movie, series, episode).associateBy { it.id }
        val folder = Folder(id = "f", name = "Mix", itemIds = listOf("m1", "fantasma", "c1", "s1", "e1"))
        assertEquals(listOf(movie, live, series), FolderRules.resolve(folder, byId))
        assertEquals(listOf(movie), FolderRules.resolve(folder, byId, MediaKind.MOVIE))
        assertEquals(emptyList<Channel>(), FolderRules.resolve(folder, byId, MediaKind.LIVE).filter { it.kind != MediaKind.LIVE })
    }

    @Test
    fun channelsInFoldersDeduplicaEntreCarpetas() {
        val c1 = channel("c1", MediaKind.LIVE)
        val m1 = channel("m1", MediaKind.MOVIE)
        val byId = mapOf("c1" to c1, "m1" to m1)
        val folders = listOf(
            Folder(id = "f1", name = "A", itemIds = listOf("c1", "m1")),
            Folder(id = "f2", name = "B", itemIds = listOf("m1", "c1", "falta"))
        )
        assertEquals(listOf(c1, m1), FolderRules.channelsInFolders(folders, byId))
    }

    @Test
    fun busquedaDeCarpetasIgnoraTildesYMayusculas() {
        val folders = listOf(
            Folder(id = "1", name = "Acción y aventura"),
            Folder(id = "2", name = "Películas chilenas"),
            Folder(id = "3", name = "Para el finde")
        )
        assertEquals(listOf("1"), FolderRules.searchFolders(folders, "accion").map { it.id })
        assertEquals(listOf("2"), FolderRules.searchFolders(folders, "PELICULAS CHILENAS").map { it.id })
        assertEquals(listOf("3"), FolderRules.searchFolders(folders, "finde").map { it.id })
        assertTrue(FolderRules.searchFolders(folders, "   ").isEmpty())
        assertTrue(FolderRules.searchFolders(folders, "inexistente").isEmpty())
        assertFalse(FolderRules.folderNameMatches("Acción", "dep"))
        assertTrue(FolderRules.folderNameMatches("Acción", "ACCION"))
    }
}

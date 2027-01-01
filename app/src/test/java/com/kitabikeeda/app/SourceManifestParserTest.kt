package com.kitabikeeda.app

import com.kitabikeeda.app.data.remote.ExtensionManifestParser
import com.kitabikeeda.app.model.SourceType
import org.junit.Assert.assertEquals
import org.junit.Test

class SourceManifestParserTest {

    @Test
    fun parsesValidHttpsSourcesAndIgnoresHttpSources() {
        val manifestJson = """
            {
              "name": "Open Books Repo",
              "sources": [
                {
                  "id": "my_opds",
                  "name": "Library OPDS",
                  "description": "Public OPDS feed",
                  "baseUrl": "https://example.org/opds.xml",
                  "type": "OPDS",
                  "language": "en"
                },
                {
                  "id": "insecure_src",
                  "name": "Insecure Feed",
                  "baseUrl": "http://example.org/insecure.xml",
                  "type": "OPDS"
                },
                {
                  "id": "alt_gutenberg",
                  "name": "Mirror Gutendex",
                  "baseUrl": "https://gutendex.com/books/",
                  "type": "GUTENDEX"
                }
              ]
            }
        """.trimIndent()

        val sources = ExtensionManifestParser.parse(manifestJson)
        assertEquals(2, sources.size)
        assertEquals("my_opds", sources[0].id)
        assertEquals(SourceType.OPDS, sources[0].type)
        assertEquals("alt_gutenberg", sources[1].id)
        assertEquals(SourceType.GUTENDEX, sources[1].type)
    }
}

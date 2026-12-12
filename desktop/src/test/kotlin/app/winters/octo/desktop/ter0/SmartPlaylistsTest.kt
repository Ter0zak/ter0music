package app.winters.octo.desktop.ter0

import app.winters.octo.query.LibraryQuery
import app.winters.octo.query.QueryField
import app.winters.octo.query.QueryMatch
import app.winters.octo.query.QueryOp
import app.winters.octo.query.QueryRule
import app.winters.octo.query.QuerySort
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SmartPlaylistsTest {
    // Octo's rules in Navidrome's .nsp words.
    @Test
    fun rulesBecomeNavidromes() {
        val query = LibraryQuery(
            rules = listOf(
                QueryRule(QueryField.Favourite, QueryOp.Is, flag = true),
                QueryRule(QueryField.Rating, QueryOp.AtLeast, number = 4),
                QueryRule(QueryField.Year, QueryOp.Between, number = 2015, to = 2019),
                QueryRule(QueryField.Genre, QueryOp.Contains, text = "K-Pop"),
                QueryRule(QueryField.LastPlayed, QueryOp.InTheLast, days = 30),
            ),
            sort = QuerySort("MostPlayed", descending = true),
            limit = 100,
        )
        val (rules, left) = navidromeRules(query)
        assertEquals(
            """{"all":[{"is":{"loved":true}},{"gt":{"rating":3}},{"inTheRange":{"year":[2015,2019]}},{"contains":{"genre":"K-Pop"}},{"inTheLast":{"lastplayed":30}}],"sort":"playcount","order":"desc","limit":100}""",
            rules.toString(),
        )
        assertEquals(emptyList<String>(), left)
    }

    // What Navidrome can't say is named, and the rest still goes.
    @Test
    fun whatCantBeSaidIsNamed() {
        val query = LibraryQuery(
            rules = listOf(QueryRule(QueryField.Lossless, QueryOp.Is, flag = true), QueryRule(QueryField.Plays, QueryOp.AtMost, number = 0)),
            match = QueryMatch.Any,
            text = "love",
            sort = QuerySort("FolderOrder"),
        )
        val (rules, left) = navidromeRules(query)
        assertEquals("""{"any":[{"lt":{"playcount":1}}]}""", rules.toString())
        assertEquals(listOf("lossless is", "the words typed (\"love\")", "its order"), left)
        assertNull(navidromeRules(LibraryQuery(text = "love")).first)
    }
}

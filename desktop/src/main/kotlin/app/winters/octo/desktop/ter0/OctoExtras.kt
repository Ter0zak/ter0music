package app.winters.octo.desktop.ter0

import androidx.compose.runtime.Composable
import app.winters.octo.desktop.AppState
import app.winters.octo.desktop.pages.SettingsCard
import app.winters.octo.desktop.pages.SwitchRow
import app.winters.octo.design.OctoIcons
import app.winters.octo.home.HomeSection

// Octo's server adds mixes, charts, stations and a discovery radio on top of
// Navidrome. Without it those shelves stay empty, so they're hidden unless
// the switch is on (or ter0music is signed in to an Octo server).

const val OCTO_EXTRAS = "Octo server extras"

// The shelves only an Octo server fills.
val OctoOnlySections: Set<HomeSection> = setOf(
    HomeSection.MadeForYou,
    HomeSection.Stations,
    HomeSection.InternetRadio,
    HomeSection.YearMixes,
    HomeSection.GenreMixes,
    HomeSection.ArtistMixes,
    HomeSection.CountryMixes,
    HomeSection.Charts,
)

fun octoExtrasOn(app: AppState): Boolean = !Brand.OCTO_SWITCH || Ter0Settings.octoExtras || app.connection?.isOcto == true

// Whether a Home shelf is offered.
fun offersSection(app: AppState, section: HomeSection): Boolean = octoExtrasOn(app) || section !in OctoOnlySections

@Composable
fun OctoExtrasCard() {
    SettingsCard(OCTO_EXTRAS, OctoIcons.Radio) {
        SwitchRow(
            "Show Octo server features",
            "Made for you, Radio, the mixes, Charts and Discovery radio. They need Octo's own server next to Navidrome; without it they stay empty. Always on when signed in to an Octo server.",
            Ter0Settings.octoExtras,
        ) { Ter0Settings.octoExtras(it) }
    }
}

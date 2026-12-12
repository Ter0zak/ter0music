package app.winters.octo.design.ter0

// ter0music: Octo's interface names itself "Octo" in ~180 sentences. Rather
// than edit each one (every upstream update would then conflict), the text
// components (Txt, CutTxt) pass their words through here.
//
// Only the whole word "Octo", capitalised exactly so, changes: "OCTO",
// "octo", "Octopus" and the credit "Octo Player" stay as they are, which keeps
// song, artist and album names safe in all but the rarest case.
// A bridge until the Sonor-style screens (Phase 5) bring their own text.
private val OctoWord = Regex("""\bOcto\b(?! Player)""")

// Off in tests (ter0.upstreamLook=true, set in desktop/build.gradle.kts): Octo's
// tests measure and look up Octo's own sentences.
private val swapping = System.getProperty("ter0.upstreamLook") != "true"

fun ter0Words(text: String): String =
    if (swapping && "Octo" in text) text.replace(OctoWord, "ter0music") else text

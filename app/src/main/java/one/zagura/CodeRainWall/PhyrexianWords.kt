package one.zagura.CodeRainWall

/**
 * Phyrexian words, written as the ASCII keys that the PhyrexianHorizontal font draws as
 * Phyrexian glyphs. All are "confirmed words" from the MTG Wiki's Phyrexian dictionary and
 * samples pages (https://mtg.fandom.com/wiki/Phyrexian_(language)/Dictionary), which source
 * them from Wizards of the Coast cards and materials.
 *
 * In Phyrexian text a line opens with the `|` bar, words are separated by `,`, and the line
 * closes with the `.` hook, e.g. `|BePe,gDEEmeLQeB.` for "All will be one".
 */
object PhyrexianWords {
    const val LINE_START = "|"
    const val WORD_SEPARATOR = ","
    const val LINE_END = "."

    val ALL = listOf(
        "BePe,gDEEmeLQeB",   // All will be one
        "fyrshuZFGK",        // Phyrexia
        "fyrs",              // Phyrexian
        "gopreptfyrshuZFGK", // New Phyrexia
        "DFpyrs",            // Flesh
        "wUDk",              // Machine
        "dceb&",             // Oil
        "fDhEtldceb&",       // Glistening Oil
        "pcEnusL",           // Compleated
        "fcne%m",            // Complete
        "wne%m",             // Perfection
        "norn",              // Norn
        "Ducg",              // Elesh
        "wUDk&UKJ",          // Mother of Machines
        "wUDk,moDyZ",        // Father of Machines
        "wUDkmoDZ",          // Yawgmoth
        "gOcdrd",            // Sheoldred
        "Gyts",              // Gitaxias
        "DYrbreLh",          // Urabrask
        "lornScs",           // Vorinclex
        "psewtr",            // Praetor
        "ZYCs",              // Death
        "FsTuZYCs",          // Immortal
        "SEGV",              // Furnace
        "hoCgC",             // Metal
        "REvs",              // Engine
        "DFbFDv",            // Heart
        "tFRErt",            // Mind
        "QYCt",              // Blood
        "ferZ",              // Sun
        "huZFGK",            // World
        "gsWonz",            // Time
        "lrEZhl",            // Inevitable
        "RFzK",              // Corrupt
        "R&FtzK",            // Blighted
        "zvERFzK",           // Infect
        "MEQuuVV",           // Poison
        "DuAucD",            // Glory
        "tayft",             // War
        "tvOft",             // Weapon
        "JUKh",              // Matrix
        "IytPt",             // Progress
    )
}

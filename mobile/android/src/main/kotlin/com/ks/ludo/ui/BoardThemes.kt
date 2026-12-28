package com.ks.ludo.ui

import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.edit
import androidx.compose.ui.graphics.Color
import com.ks.ludo.R
import com.ks.ludo.engine.LudoColor

/** What fills the area around the square board (Spec 18 §2b). */
enum class BoardBgMode(val id: String) {
    MATCH_BOARD("match"),
    CLOTH("cloth"),
    WOOD("wood");

    companion object {
        fun fromId(id: String?): BoardBgMode = entries.find { it.id == id } ?: MATCH_BOARD
    }
}

/** Material grain/finish baked once into the board and background bitmaps. */
enum class SurfaceKind {
    CLOTH, WOOD, STONE, MARBLE, SAND, NIGHT, SNOW, PARCHMENT, BRASS, FESTIVE
}

/** Corner yard pattern and frame ornaments — all original geometric KS Labs artwork. */
enum class YardMotif {
    STITCHED, WOOD_INLAY, BUTTON_SEAM, RANGOLI, PINE_SNOW, LEAF_MOSS,
    CARVED_SANDSTONE, FORT_ARCH, SHELL_RIPPLE, CONSTELLATION, BUNTING,
    MITHAI_SWIRL, ORBIT, POOL_INLAY, GLASS_RING, PRAYER_FLAGS,
    COMPASS_MAP, STRING_LIGHTS, LANTERN
}

/** Material and small ornaments of the narrow frame around the board. */
enum class EdgeKind {
    HEM, WOOD, LAMPS, SNOW, VINE, BLOCKS, WAVE, STARS, PENNANTS, BEADS, BULBS, PANELS, INLAY, ROPE, JALI
}

/** Token silhouette drawn with light, rim highlight, shadow, and the player's shape mark. */
enum class TokenStyle {
    MAP_PIN, DISC, UPRIGHT_PIN, BUTTON, DIYA, BAUBLE, ACORN, CARVED_STONE, WATCHTOWER, SHELL, STAR_PIN, BALLOON,
    LADDU, ROCKET, INLAID_STONE, MARBLE, FLAG_PIN, BOAT, DHOLAK, LANTERN
}

/** Resolved background surface and colours used to bake a seamless repeating tile. */
@Immutable
data class ResolvedBackground(
    val id: String,
    val surface: SurfaceKind,
    val pattern: YardMotif?,
    val base: Color,
    val motif: Color,
)

/**
 * Pure data definition for one board or theme. Drawing code dispatches strictly on
 * [layout], [surface], [motif], [edge], and [tokenStyle] — never on [id] (Spec 18 §2b).
 */
@Immutable
data class BoardTheme(
    val id: String,
    val nameRes: Int,
    val surface: SurfaceKind,
    val motif: YardMotif,
    val edge: EdgeKind,
    val tokenStyle: TokenStyle,
    val colors: BoardColors,
    val boardRim: Color,
    val boardRimLight: Color,
    val boardRimShadow: Color,
    val bgBase: Color,
    val bgMotif: Color,
    val cellRecess: Color,
    val cornerOrnament: Color,
    val layout: BoardLayout = BoardLayout.FRAME,
    /** The quiet figures on the table around it, if any. */
    val backgroundMotif: YardMotif? = motif,
) {
    val homeGlow: Color get() = colors.thread
}

private val BrightWhite = Color(0xFFFAF8F3)
private val CrispWhite = Color(0xFFFFFFFF)
private val WarmIvory = Color(0xFFFDFBF7)
private val DarkInk = Color(0xFF1F1B16)
private val SoftGrid = Color(0x521F1B16)

private fun boardDyes(
    red: Long,
    green: Long,
    yellow: Long,
    blue: Long,
    onRed: Color = WarmIvory,
    onGreen: Color = WarmIvory,
    onYellow: Color = DarkInk,
    onBlue: Color = WarmIvory,
): List<Dye> = listOf(
    Dye(Color(red), onRed),
    Dye(Color(green), onGreen),
    Dye(Color(yellow), onYellow),
    Dye(Color(blue), onBlue),
)

/**
 * All boards in the order of the chooser: Classic (the default), eight with a structure of their own, then Cloth,
 * Wood and the 17 themes of Spec 18, which share one structure.
 */
object BoardThemes {
    /** The default board: the Ludo everybody knows. */
    val CLASSIC = BoardTheme(
        id = "classic",
        nameRes = R.string.board_classic,
        surface = SurfaceKind.CLOTH,
        motif = YardMotif.STITCHED,
        edge = EdgeKind.HEM,
        tokenStyle = TokenStyle.MAP_PIN,
        colors = BoardColors(
            dyes = boardDyes(0xFFE23B32, 0xFF1F9D4D, 0xFFF7C21B, 0xFF2A74D6),
            cell = Color(0xFFFFFFFF), line = SoftGrid, thread = Color(0xFFFFFFFF), ink = Color(0xFF1D1B16), mark = Color(0xFF6A675F),
        ),
        boardRim = Color(0xFF1F4FA3),
        boardRimLight = Color(0xFF1F4FA3),
        boardRimShadow = Color(0xFF1F4FA3),
        bgBase = Color(0xFF1F4FA3),
        bgMotif = Color(0xFF3D6BBB),
        cellRecess = Color(0x181F1B16),
        cornerOrnament = Color(0xFFF7C21B),
        layout = BoardLayout.CLASSIC,
        backgroundMotif = null,
    )

    val CLOTH = BoardTheme(
        id = "cloth",
        nameRes = R.string.board_cloth,
        surface = SurfaceKind.CLOTH,
        motif = YardMotif.STITCHED,
        edge = EdgeKind.HEM,
        tokenStyle = TokenStyle.UPRIGHT_PIN,
        colors = BoardColors(
            dyes = boardDyes(0xFFC4392F, 0xFF287D49, 0xFFECB222, 0xFF2364AD),
            cell = CrispWhite, line = SoftGrid, thread = WarmIvory, ink = DarkInk, mark = Color(0xFF4F463D),
        ),
        boardRim = Color(0xFF2A4E7A),
        boardRimLight = Color(0xFF567EB0),
        boardRimShadow = Color(0xFF172D4A),
        bgBase = Color(0xFF254873),
        bgMotif = Color(0xFF396191),
        cellRecess = Color(0x181F1B16),
        cornerOrnament = Color(0xFFEBD7A8),
    )

    val WOOD = BoardTheme(
        id = "wood",
        nameRes = R.string.board_wood,
        surface = SurfaceKind.WOOD,
        motif = YardMotif.WOOD_INLAY,
        edge = EdgeKind.WOOD,
        tokenStyle = TokenStyle.UPRIGHT_PIN,
        colors = BoardColors(
            dyes = boardDyes(0xFFB53226, 0xFF256D3F, 0xFFDFA31E, 0xFF1E5393),
            cell = Color(0xFFF6ECD8), line = Color(0x664A321A), thread = Color(0xFFFFF8E8), ink = Color(0xFF2A1B0E), mark = Color(0xFF6B4E31),
        ),
        boardRim = Color(0xFF6B4226),
        boardRimLight = Color(0xFFA06B43),
        boardRimShadow = Color(0xFF3D2413),
        bgBase = Color(0xFF54341F),
        bgMotif = Color(0xFF6F472B),
        cellRecess = Color(0x224A321A),
        cornerOrnament = Color(0xFFE3B96A),
    )

    val all: List<BoardTheme> = listOf(
        CLASSIC,
        // Boards with a structure of their own ([BoardLayout]).
        BoardTheme(
            id = "old_pachisi",
            nameRes = R.string.board_old_pachisi,
            surface = SurfaceKind.CLOTH,
            motif = YardMotif.RANGOLI,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.UPRIGHT_PIN,
            colors = BoardColors(
                dyes = boardDyes(0xFFB3262A, 0xFF2F6B3C, 0xFFDC9D1F, 0xFF26508F),
                cell = Color(0xFFF6E6C4), line = SoftGrid, thread = Color(0xFFFFF3D6), ink = Color(0xFF2A0F0A), mark = Color(0xFF8C1F2B),
            ),
            boardRim = Color(0xFF8C1F2B),
            boardRimLight = Color(0xFF8C1F2B),
            boardRimShadow = Color(0xFF8C1F2B),
            bgBase = Color(0xFF5B2A1C),
            bgMotif = Color(0xFF7A3B28),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFFE9C46A),
            layout = BoardLayout.PACHISI,
            backgroundMotif = null,
        ),
        BoardTheme(
            id = "garden",
            nameRes = R.string.board_garden,
            surface = SurfaceKind.STONE,
            motif = YardMotif.LEAF_MOSS,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.DISC,
            colors = BoardColors(
                dyes = boardDyes(0xFFD8433C, 0xFF0E7A4A, 0xFFF3C12F, 0xFF2F6FD0),
                cell = Color(0xFFEFE9DA), line = SoftGrid, thread = Color(0xFFFFFDF2), ink = Color(0xFF1D2B1F), mark = Color(0xFF8A8068),
            ),
            boardRim = Color(0xFF2D5A34),
            boardRimLight = Color(0xFF2D5A34),
            boardRimShadow = Color(0xFF2D5A34),
            bgBase = Color(0xFF2D5A34),
            bgMotif = Color(0xFF4B7F4F),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFFF3C12F),
            layout = BoardLayout.GARDEN,
            backgroundMotif = YardMotif.LEAF_MOSS,
        ),
        BoardTheme(
            id = "metro",
            nameRes = R.string.board_metro,
            surface = SurfaceKind.MARBLE,
            motif = YardMotif.ORBIT,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.DISC,
            colors = BoardColors(
                dyes = boardDyes(0xFFE0322F, 0xFF0A9A55, 0xFFF0AE00, 0xFF1C63C9),
                cell = Color(0xFFFFFFFF), line = SoftGrid, thread = Color(0xFFFFFFFF), ink = Color(0xFF39424E), mark = Color(0xFF39424E),
            ),
            boardRim = Color(0xFF39424E),
            boardRimLight = Color(0xFF39424E),
            boardRimShadow = Color(0xFF39424E),
            bgBase = Color(0xFFC9D1DB),
            bgMotif = Color(0xFFAAB5C2),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFF39424E),
            layout = BoardLayout.METRO,
            backgroundMotif = null,
        ),
        BoardTheme(
            id = "chakra",
            nameRes = R.string.board_chakra,
            surface = SurfaceKind.NIGHT,
            motif = YardMotif.RANGOLI,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.DISC,
            colors = BoardColors(
                dyes = boardDyes(0xFFE4572E, 0xFF17A398, 0xFFFFC914, 0xFF4D6CFA),
                cell = Color(0xFFF4EEFC), line = SoftGrid, thread = Color(0xFFFFFFFF), ink = Color(0xFF1E1238), mark = Color(0xFF6B4FB0),
            ),
            boardRim = Color(0xFF3D2A66),
            boardRimLight = Color(0xFF3D2A66),
            boardRimShadow = Color(0xFF3D2A66),
            bgBase = Color(0xFF2B1D4A),
            bgMotif = Color(0xFF4B3580),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFFFFC914),
            layout = BoardLayout.CHAKRA,
            backgroundMotif = YardMotif.RANGOLI,
        ),
        BoardTheme(
            id = "four_forts",
            nameRes = R.string.board_four_forts,
            surface = SurfaceKind.SAND,
            motif = YardMotif.CARVED_SANDSTONE,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.UPRIGHT_PIN,
            colors = BoardColors(
                dyes = boardDyes(0xFFB5382A, 0xFF3D7A45, 0xFFE0A526, 0xFF345FA3),
                cell = Color(0xFFF7EBCF), line = SoftGrid, thread = Color(0xFFFFF6E0), ink = Color(0xFF3A2412), mark = Color(0xFF9A7438),
            ),
            boardRim = Color(0xFF9A6B34),
            boardRimLight = Color(0xFF9A6B34),
            boardRimShadow = Color(0xFF9A6B34),
            bgBase = Color(0xFFC79A5B),
            bgMotif = Color(0xFFA87A40),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFFE0A526),
            layout = BoardLayout.FORTS,
            backgroundMotif = YardMotif.CARVED_SANDSTONE,
        ),
        BoardTheme(
            id = "night_sky",
            nameRes = R.string.board_night_sky,
            surface = SurfaceKind.NIGHT,
            motif = YardMotif.CONSTELLATION,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.DISC,
            colors = BoardColors(
                dyes = boardDyes(0xFFFF5A52, 0xFF35D07F, 0xFFFFD23F, 0xFF4DA3FF, onRed = DarkInk, onGreen = DarkInk, onBlue = DarkInk),
                cell = Color(0xFF1D2757), line = SoftGrid, thread = Color(0xFFFFFFFF), ink = Color(0xFF05070F), mark = Color(0xFF7F93E8),
            ),
            boardRim = Color(0xFF0D1330),
            boardRimLight = Color(0xFF0D1330),
            boardRimShadow = Color(0xFF0D1330),
            bgBase = Color(0xFF05070F),
            bgMotif = Color(0xFF2B3A7A),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFFFFD23F),
            layout = BoardLayout.NIGHT,
            backgroundMotif = YardMotif.CONSTELLATION,
        ),
        BoardTheme(
            id = "notebook",
            nameRes = R.string.board_notebook,
            surface = SurfaceKind.PARCHMENT,
            motif = YardMotif.COMPASS_MAP,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.DISC,
            colors = BoardColors(
                dyes = boardDyes(0xFFD0302F, 0xFF17803F, 0xFFC98A00, 0xFF1F55B5),
                cell = Color(0xFFFDFCF5), line = SoftGrid, thread = Color(0xFFFFFFFF), ink = Color(0xFF33415C), mark = Color(0xFF33415C),
            ),
            boardRim = Color(0xFF52667A),
            boardRimLight = Color(0xFF52667A),
            boardRimShadow = Color(0xFF52667A),
            bgBase = Color(0xFF6B7F93),
            bgMotif = Color(0xFF8799AB),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFFC98A00),
            layout = BoardLayout.NOTEBOOK,
            backgroundMotif = null,
        ),
        BoardTheme(
            id = "holi",
            nameRes = R.string.board_holi,
            surface = SurfaceKind.CLOTH,
            motif = YardMotif.BUNTING,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.BALLOON,
            colors = BoardColors(
                dyes = boardDyes(0xFFE8345F, 0xFF19A65A, 0xFFFFB800, 0xFF2D7FE0),
                cell = Color(0xFFFFFFFF), line = SoftGrid, thread = Color(0xFFFFFFFF), ink = Color(0xFF2B1840), mark = Color(0xFF8A4FBF),
            ),
            boardRim = Color(0xFF8A4FBF),
            boardRimLight = Color(0xFF8A4FBF),
            boardRimShadow = Color(0xFF8A4FBF),
            bgBase = Color(0xFF6E3A9E),
            bgMotif = Color(0xFF9B63CC),
            cellRecess = Color(0x181F1B16),
            cornerOrnament = Color(0xFFFFB800),
            layout = BoardLayout.HOLI,
            backgroundMotif = YardMotif.BUNTING,
        ),
        CLOTH,
        WOOD,
        // 1. Needle and thread
        BoardTheme(
            id = "needle_thread",
            nameRes = R.string.board_needle_thread,
            surface = SurfaceKind.CLOTH,
            motif = YardMotif.BUTTON_SEAM,
            edge = EdgeKind.HEM,
            tokenStyle = TokenStyle.BUTTON,
            colors = BoardColors(
                dyes = boardDyes(0xFFC73E4B, 0xFF2D8561, 0xFFE8B531, 0xFF2D5FA2),
                cell = Color(0xFFFCF9F2), line = Color(0x5A36465E), thread = Color(0xFFFFFAF0), ink = Color(0xFF1F2A3A), mark = Color(0xFF455773),
            ),
            boardRim = Color(0xFF344B6E),
            boardRimLight = Color(0xFF6380AB),
            boardRimShadow = Color(0xFF1D2C44),
            bgBase = Color(0xFF2A3E5C),
            bgMotif = Color(0xFF445F87),
            cellRecess = Color(0x1825344B),
            cornerOrnament = Color(0xFFF3DFAF),
        ),
        // 2. Diwali
        BoardTheme(
            id = "diwali",
            nameRes = R.string.board_diwali,
            surface = SurfaceKind.FESTIVE,
            motif = YardMotif.RANGOLI,
            edge = EdgeKind.LAMPS,
            tokenStyle = TokenStyle.DIYA,
            colors = BoardColors(
                dyes = boardDyes(0xFFC62E4E, 0xFF1F8758, 0xFFF2AE24, 0xFF3259B8),
                cell = Color(0xFFFFF7E9), line = Color(0x666E4512), thread = Color(0xFFFFE59A), ink = Color(0xFF2D1239), mark = Color(0xFFB56A10),
            ),
            boardRim = Color(0xFF4A1B5C),
            boardRimLight = Color(0xFFE5AC3F),
            boardRimShadow = Color(0xFF240B30),
            bgBase = Color(0xFF311142),
            bgMotif = Color(0xFF5A2773),
            cellRecess = Color(0x206B3A00),
            cornerOrnament = Color(0xFFFFB830),
        ),
        // 3. Christmas
        BoardTheme(
            id = "christmas",
            nameRes = R.string.board_christmas,
            surface = SurfaceKind.SNOW,
            motif = YardMotif.PINE_SNOW,
            edge = EdgeKind.SNOW,
            tokenStyle = TokenStyle.BAUBLE,
            colors = BoardColors(
                dyes = boardDyes(0xFFB8292F, 0xFF1E6B42, 0xFFE3A924, 0xFF225C9A),
                cell = Color(0xFFF8FCFF), line = Color(0x521C4434), thread = CrispWhite, ink = Color(0xFF132D22), mark = Color(0xFF2F5E4D),
            ),
            boardRim = Color(0xFF1F5438),
            boardRimLight = Color(0xFFE6F4F9),
            boardRimShadow = Color(0xFF0E2B1C),
            bgBase = Color(0xFF1A3A4A),
            bgMotif = Color(0xFF356478),
            cellRecess = Color(0x181B4352),
            cornerOrnament = Color(0xFFF2FAFD),
        ),
        // 4. Forest
        BoardTheme(
            id = "forest",
            nameRes = R.string.board_forest,
            surface = SurfaceKind.WOOD,
            motif = YardMotif.LEAF_MOSS,
            edge = EdgeKind.VINE,
            tokenStyle = TokenStyle.ACORN,
            colors = BoardColors(
                dyes = boardDyes(0xFFBD402C, 0xFF2E7D3B, 0xFFE0B02A, 0xFF2A6C99),
                cell = Color(0xFFF5F6EC), line = Color(0x5A2E4226), thread = Color(0xFFFAF8E8), ink = Color(0xFF1F2B19), mark = Color(0xFF4C6B39),
            ),
            boardRim = Color(0xFF3B572D),
            boardRimLight = Color(0xFF729E56),
            boardRimShadow = Color(0xFF1D2E15),
            bgBase = Color(0xFF233A1E),
            bgMotif = Color(0xFF3B5E31),
            cellRecess = Color(0x1A2E4226),
            cornerOrnament = Color(0xFFA5CF6E),
        ),
        // 5. Desert stone
        BoardTheme(
            id = "desert_stone",
            nameRes = R.string.board_desert_stone,
            surface = SurfaceKind.STONE,
            motif = YardMotif.CARVED_SANDSTONE,
            edge = EdgeKind.BLOCKS,
            tokenStyle = TokenStyle.CARVED_STONE,
            colors = BoardColors(
                dyes = boardDyes(0xFFB33E24, 0xFF2D7652, 0xFFDEA221, 0xFF1F6396),
                cell = Color(0xFFFAF0DC), line = Color(0x666E4E28), thread = Color(0xFFFFF5DC), ink = Color(0xFF382411), mark = Color(0xFF8C6231),
            ),
            boardRim = Color(0xFF9E6E3B),
            boardRimLight = Color(0xFFD9B077),
            boardRimShadow = Color(0xFF5A3B1B),
            bgBase = Color(0xFF7A532B),
            bgMotif = Color(0xFF9E703F),
            cellRecess = Color(0x22664620),
            cornerOrnament = Color(0xFFE9BF6F),
        ),
        // 6. Fort (high-contrast warm sandstone hill fort so tokens stand out clearly at 3 m)
        BoardTheme(
            id = "fort",
            nameRes = R.string.board_fort,
            surface = SurfaceKind.STONE,
            motif = YardMotif.FORT_ARCH,
            edge = EdgeKind.BLOCKS,
            tokenStyle = TokenStyle.WATCHTOWER,
            colors = BoardColors(
                dyes = boardDyes(0xFFC22F28, 0xFF1E7E49, 0xFFF0B224, 0xFF1F60B5),
                cell = Color(0xFFFBF3E6), line = Color(0x66463120), thread = Color(0xFFFFF7E6), ink = Color(0xFF26180F), mark = Color(0xFF6B4226),
            ),
            boardRim = Color(0xFF5B3B28),
            boardRimLight = Color(0xFFAD7D5B),
            boardRimShadow = Color(0xFF2C1B11),
            bgBase = Color(0xFF442B1E),
            bgMotif = Color(0xFF634230),
            cellRecess = Color(0x243E2716),
            cornerOrnament = Color(0xFFFFA93A),
        ),
        // 7. Sea
        BoardTheme(
            id = "sea",
            nameRes = R.string.board_sea,
            surface = SurfaceKind.SAND,
            motif = YardMotif.SHELL_RIPPLE,
            edge = EdgeKind.WAVE,
            tokenStyle = TokenStyle.SHELL,
            colors = BoardColors(
                dyes = boardDyes(0xFFD04A38, 0xFF1C8770, 0xFFF0B62B, 0xFF1A5EA8),
                cell = Color(0xFFF5FCFC), line = Color(0x52124D5E), thread = CrispWhite, ink = Color(0xFF0E2C38), mark = Color(0xFF1E6E82),
            ),
            boardRim = Color(0xFF14596E),
            boardRimLight = Color(0xFF5CB8C9),
            boardRimShadow = Color(0xFF0A3240),
            bgBase = Color(0xFF0F4C60),
            bgMotif = Color(0xFF1F748D),
            cellRecess = Color(0x18115060),
            cornerOrnament = Color(0xFFF2D6B3),
        ),
        // 8. Night of stars
        BoardTheme(
            id = "night_stars",
            nameRes = R.string.board_night_stars,
            surface = SurfaceKind.NIGHT,
            motif = YardMotif.CONSTELLATION,
            edge = EdgeKind.STARS,
            tokenStyle = TokenStyle.STAR_PIN,
            colors = BoardColors(
                dyes = boardDyes(0xFFD44354, 0xFF28966C, 0xFFF2BC38, 0xFF3976CE),
                cell = Color(0xFFECEFFA), line = Color(0x5A1C244A), thread = Color(0xFFFFF8DF), ink = Color(0xFF121633), mark = Color(0xFF3D4B8C),
            ),
            boardRim = Color(0xFF1E2654),
            boardRimLight = Color(0xFF8396E0),
            boardRimShadow = Color(0xFF0D1129),
            bgBase = Color(0xFF101533),
            bgMotif = Color(0xFF27326B),
            cellRecess = Color(0x1C141A3F),
            cornerOrnament = Color(0xFFFFE590),
        ),
        // 9. Mela
        BoardTheme(
            id = "mela",
            nameRes = R.string.board_mela,
            surface = SurfaceKind.FESTIVE,
            motif = YardMotif.BUNTING,
            edge = EdgeKind.PENNANTS,
            tokenStyle = TokenStyle.BALLOON,
            colors = BoardColors(
                dyes = boardDyes(0xFFD6384B, 0xFF238F57, 0xFFF5B51E, 0xFF2B67C2),
                cell = Color(0xFFFFFCF3), line = Color(0x555E3A1C), thread = CrispWhite, ink = Color(0xFF261724), mark = Color(0xFFC24F3A),
            ),
            boardRim = Color(0xFF8E2F4C),
            boardRimLight = Color(0xFFF2A44D),
            boardRimShadow = Color(0xFF4F1728),
            bgBase = Color(0xFF1E5470),
            bgMotif = Color(0xFF357B9E),
            cellRecess = Color(0x185B2D18),
            cornerOrnament = Color(0xFFFFCE4B),
        ),
        // 10. Mithai
        BoardTheme(
            id = "mithai",
            nameRes = R.string.board_mithai,
            surface = SurfaceKind.BRASS,
            motif = YardMotif.MITHAI_SWIRL,
            edge = EdgeKind.BEADS,
            tokenStyle = TokenStyle.LADDU,
            colors = BoardColors(
                dyes = boardDyes(0xFFC9345F, 0xFF2D8C5A, 0xFFEFA51F, 0xFF355EB0),
                cell = Color(0xFFFFF6F4), line = Color(0x526E3548), thread = Color(0xFFFFFBF0), ink = Color(0xFF3B1A26), mark = Color(0xFFB55A38),
            ),
            boardRim = Color(0xFFB5802D),
            boardRimLight = Color(0xFFF5DA8A),
            boardRimShadow = Color(0xFF6B4812),
            bgBase = Color(0xFF6E2845),
            bgMotif = Color(0xFF994264),
            cellRecess = Color(0x1A6B2D3E),
            cornerOrnament = Color(0xFFFFE08A),
        ),
        // 11. Space
        BoardTheme(
            id = "space",
            nameRes = R.string.board_space,
            surface = SurfaceKind.NIGHT,
            motif = YardMotif.ORBIT,
            edge = EdgeKind.PANELS,
            tokenStyle = TokenStyle.ROCKET,
            colors = BoardColors(
                dyes = boardDyes(0xFFE0455A, 0xFF1F9D7E, 0xFFF2BE29, 0xFF3579D9),
                cell = Color(0xFFEBF2FC), line = Color(0x5A162238), thread = Color(0xFFE8F7FF), ink = Color(0xFF0C1526), mark = Color(0xFF2A5B82),
            ),
            boardRim = Color(0xFF1B3452),
            boardRimLight = Color(0xFF5CE0C8),
            boardRimShadow = Color(0xFF0B1626),
            bgBase = Color(0xFF0C1529),
            bgMotif = Color(0xFF1E365C),
            cellRecess = Color(0x1E0D2038),
            cornerOrnament = Color(0xFF70F0D8),
        ),
        // 12. Marble garden
        BoardTheme(
            id = "marble_garden",
            nameRes = R.string.board_marble_garden,
            surface = SurfaceKind.MARBLE,
            motif = YardMotif.POOL_INLAY,
            edge = EdgeKind.INLAY,
            tokenStyle = TokenStyle.INLAID_STONE,
            colors = BoardColors(
                dyes = boardDyes(0xFFB5413B, 0xFF267D63, 0xFFD9A32A, 0xFF24699E),
                cell = BrightWhite, line = Color(0x4C3D494D), thread = CrispWhite, ink = Color(0xFF222A2D), mark = Color(0xFF4A7370),
            ),
            boardRim = Color(0xFFD1CCC2),
            boardRimLight = CrispWhite,
            boardRimShadow = Color(0xFF7A7368),
            bgBase = Color(0xFF295D5B),
            bgMotif = Color(0xFF3E807D),
            cellRecess = Color(0x142A3234),
            cornerOrnament = Color(0xFF5BB5B0),
        ),
        // 13. Kanche (glass marbles on warm wood)
        BoardTheme(
            id = "kanche",
            nameRes = R.string.board_kanche,
            surface = SurfaceKind.WOOD,
            motif = YardMotif.GLASS_RING,
            edge = EdgeKind.WOOD,
            tokenStyle = TokenStyle.MARBLE,
            colors = BoardColors(
                dyes = boardDyes(0xFFBD2E2A, 0xFF1E7E4B, 0xFFE3A21E, 0xFF1E5BA8),
                cell = Color(0xFFF6E9D2), line = Color(0x5E4C3118), thread = CrispWhite, ink = Color(0xFF26170A), mark = Color(0xFF734D2A),
            ),
            boardRim = Color(0xFF59341C),
            boardRimLight = Color(0xFF9E6840),
            boardRimShadow = Color(0xFF2E1A0C),
            bgBase = Color(0xFF3D2414),
            bgMotif = Color(0xFF5C3820),
            cellRecess = Color(0x224F3216),
            cornerOrnament = Color(0xFF8DD8E8),
        ),
        // 14. Himalaya
        BoardTheme(
            id = "himalaya",
            nameRes = R.string.board_himalaya,
            surface = SurfaceKind.SNOW,
            motif = YardMotif.PRAYER_FLAGS,
            edge = EdgeKind.SNOW,
            tokenStyle = TokenStyle.FLAG_PIN,
            colors = BoardColors(
                dyes = boardDyes(0xFFC23A32, 0xFF267E56, 0xFFEAB228, 0xFF2860AD),
                cell = Color(0xFFF5FAFD), line = Color(0x50263D52), thread = CrispWhite, ink = Color(0xFF172736), mark = Color(0xFF3C5C78),
            ),
            boardRim = Color(0xFF365470),
            boardRimLight = Color(0xFFEAF5FA),
            boardRimShadow = Color(0xFF1A2B3D),
            bgBase = Color(0xFF233C54),
            bgMotif = Color(0xFF3F6487),
            cellRecess = Color(0x181D344A),
            cornerOrnament = Color(0xFFE5EDF2),
        ),
        // 15. Treasure islands
        BoardTheme(
            id = "treasure_islands",
            nameRes = R.string.board_treasure_islands,
            surface = SurfaceKind.PARCHMENT,
            motif = YardMotif.COMPASS_MAP,
            edge = EdgeKind.ROPE,
            tokenStyle = TokenStyle.BOAT,
            colors = BoardColors(
                dyes = boardDyes(0xFFBC3B2C, 0xFF2B7A4B, 0xFFE3A322, 0xFF1F639C),
                cell = Color(0xFFF9EED4), line = Color(0x66593E1E), thread = Color(0xFFFFF8E6), ink = Color(0xFF2E1E0E), mark = Color(0xFF7A5328),
            ),
            boardRim = Color(0xFF6E4B28),
            boardRimLight = Color(0xFFC79B63),
            boardRimShadow = Color(0xFF3B2611),
            bgBase = Color(0xFF1D4F63),
            bgMotif = Color(0xFF2D6F8A),
            cellRecess = Color(0x225A3E1E),
            cornerOrnament = Color(0xFFE6BE6A),
        ),
        // 16. Sangeet night
        BoardTheme(
            id = "sangeet_night",
            nameRes = R.string.board_sangeet_night,
            surface = SurfaceKind.FESTIVE,
            motif = YardMotif.STRING_LIGHTS,
            edge = EdgeKind.BULBS,
            tokenStyle = TokenStyle.DHOLAK,
            colors = BoardColors(
                dyes = boardDyes(0xFFD93664, 0xFF1F9A76, 0xFFF5B824, 0xFF366BD4),
                cell = Color(0xFFF7F2FA), line = Color(0x522F1C45), thread = Color(0xFFFFF7E3), ink = Color(0xFF1E1030), mark = Color(0xFF5D3487),
            ),
            boardRim = Color(0xFF3B1A5C),
            boardRimLight = Color(0xFFED9A3B),
            boardRimShadow = Color(0xFF1D0A30),
            bgBase = Color(0xFF1E0E33),
            bgMotif = Color(0xFF42216B),
            cellRecess = Color(0x1E240E3D),
            cornerOrnament = Color(0xFFFFD95E),
        ),
        // 17. Old haveli
        BoardTheme(
            id = "old_haveli",
            nameRes = R.string.board_old_haveli,
            surface = SurfaceKind.STONE,
            motif = YardMotif.LANTERN,
            edge = EdgeKind.JALI,
            tokenStyle = TokenStyle.LANTERN,
            colors = BoardColors(
                dyes = boardDyes(0xFFC2442D, 0xFF2A855C, 0xFFECA828, 0xFF3262A8),
                cell = Color(0xFFF1ECE4), line = Color(0x5A2E2630), thread = Color(0xFFFFF3DC), ink = Color(0xFF1D1721), mark = Color(0xFF57475E),
            ),
            boardRim = Color(0xFF3D3145),
            boardRimLight = Color(0xFF9C84A8),
            boardRimShadow = Color(0xFF1B1520),
            bgBase = Color(0xFF231D2E),
            bgMotif = Color(0xFF3E3452),
            cellRecess = Color(0x201E1724),
            cornerOrnament = Color(0xFFFFAE42),
        ),
    )

    private val byIdMap: Map<String, BoardTheme> = all.associateBy { it.id }

    /** Looks up a theme by [id]; missing or broken entries safely fall back to [CLASSIC]. */
    fun byId(id: String?): BoardTheme = if (id != null) byIdMap[id] ?: CLASSIC else CLASSIC

    /** Resolves the surrounding background layer for any `(theme, bgMode)` pair. */
    fun resolveBackground(theme: BoardTheme, bgMode: BoardBgMode): ResolvedBackground = when (bgMode) {
        BoardBgMode.MATCH_BOARD -> ResolvedBackground(
            id = "${theme.id}:match",
            surface = theme.surface,
            pattern = theme.backgroundMotif,
            base = theme.bgBase,
            motif = theme.bgMotif,
        )
        BoardBgMode.CLOTH -> ResolvedBackground(
            id = "bg:cloth",
            surface = SurfaceKind.CLOTH,
            pattern = CLOTH.motif,
            base = CLOTH.bgBase,
            motif = CLOTH.bgMotif,
        )
        BoardBgMode.WOOD -> ResolvedBackground(
            id = "bg:wood",
            surface = SurfaceKind.WOOD,
            pattern = WOOD.motif,
            base = WOOD.bgBase,
            motif = WOOD.bgMotif,
        )
    }

    /** Convenience: index of [theme] in [all], clamped to 0. */
    fun indexOf(theme: BoardTheme): Int = all.indexOfFirst { it.id == theme.id }.coerceAtLeast(0)

    /** Next or previous theme wrapping cleanly around [all]. */
    fun step(current: BoardTheme, delta: Int): BoardTheme {
        val next = (indexOf(current) + delta).mod(all.size)
        return all[next]
    }
}

/** Persisted player choice of board/theme and surrounding background (defaults: Classic + Match). */
class BoardThemePreference(private val prefs: SharedPreferences) {
    var current: BoardTheme by mutableStateOf(BoardThemes.byId(prefs.getString(KEY_BOARD, null)))
        private set

    var backgroundMode: BoardBgMode by mutableStateOf(BoardBgMode.fromId(prefs.getString(KEY_BG, null)))
        private set

    val resolvedBackground: ResolvedBackground
        get() = BoardThemes.resolveBackground(current, backgroundMode)

    fun setBoard(theme: BoardTheme) {
        current = theme
        prefs.edit { putString(KEY_BOARD, theme.id) }
    }

    fun setBackground(mode: BoardBgMode) {
        backgroundMode = mode
        prefs.edit { putString(KEY_BG, mode.id) }
    }

    companion object {
        const val KEY_BOARD = "board_theme"
        const val KEY_BG = "board_bg"
    }
}

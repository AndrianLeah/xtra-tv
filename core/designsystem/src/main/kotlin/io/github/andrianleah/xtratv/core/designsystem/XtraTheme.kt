package io.github.andrianleah.xtratv.core.designsystem

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.sp

/*
 * What Material 3 has no token for. Every name is the one of docs/design-system.md in camelCase (`xtra.space.nav-end` is
 * `XtraTheme.space.navEnd`); `TokensTest` keeps these values equal to the docs.
 */

/** md.ref.palette: the key colours the app's roles are made from. */
data class XtraPalette(val primaryKey: Color, val tertiaryKey: Color)

/** xtra.color: one colour per row of the docs. */
class XtraColorRoles {
    val onSurfaceMeta = Color(0xFFA8A8B0)
    val live = Color(0xFFE5484D)
    val liveText = Color(0xFFFF6B81)
    val viewerDot = Color(0xFFFF4D6A)
    val follow = Color(0xFFF0284A)
    val onFollow = Color(0xFFFFFFFF)
    val adFree = Color(0xFF7EE2A8)
    val onVideo = Color(0xFFFFFFFF)
    val previewScrim = Color(0xA6000000)
    val track = Color(0x40FFFFFF)
    val noticeContainer = Color(0xFF271A42)
    val onNotice = Color(0xFFE6D6FF)
    val onNoticeVariant = Color(0xFFB9A6D9)
    val pollShare = Color(0xFF402477)
    val predictionBlue = Color(0xFF2450A8)
    val predictionPink = Color(0xFF9C2462)
    val chosenContainer = Color(0xFF29223A)
    val markBackground = Color(0xFF1B0F40)

    /** `xtra.color.people/0..4`: where things are told apart by colour and have none of their own. */
    val people = listOf(Color(0xFFFFC85A), Color(0xFF8FD3B6), Color(0xFFFF9E80), Color(0xFF7CC4FF), Color(0xFFFF90B3))
}

/** xtra.space: the 4 px grid and the named gaps. */
class XtraSpace {
    /** `xtra.space.step/n`: n × 4 px. */
    fun step(n: Int): Dp = (n * 4).px

    val page = 116.px
    val titleTop = 84.px
    val navTop = 92.px
    val navEnd = 116.px
    val titleCount = 20.px
    val titleBadge = 36.px
    val titleTabs = 24.px
    val titleField = 56.px
    val contentTop = 240.px
    val resultsTop = 114.px
    val resultsLabel = 6.px
    val resultsGroup = 36.px
    val resultsCategories = 12.px
    val resultsGap = 16.px
    val resultsCategoryColumn = 32.px
    val resultX = 12.px
    val resultY = 24.px
    val resultGap = 12.px
    val tabsTop = 28.px
    val gridTabs = 60.px
    val stateTop = 8.px
    val stateTabs = 40.px
    val stateField = 136.px
    val stateList = 152.px
    val gridColumn = 32.px
    val gridRow = 28.px
    val videoRow = 40.px
    val categoryColumn = 36.px
    val categoryRow = 40.px
    val cardText = 16.px
    val cardLines = 4.px
    val previewInset = 12.px
    val focusInset = 16.px
    val group = 8.px
    val pills = 16.px
    val iconLabel = 16.px
    val navPadding = 8.px
    val rowX = 36.px
    val sectionX = 16.px
    val sectionLabel = 24.px
    val sectionGap = 16.px
    val sectionEnd = 28.px
    val settingsGap = 68.px
    val groupLabel = 12.px
    val groupTop = 24.px
    val panelX = 28.px
    val panelTop = 64.px
    val panelTitle = 20.px
    val infoLines = 12.px
    val whoTop = 192.px
    val whoGap = 68.px
    val tileTop = 44.px
    val tileName = 36.px
    val dialog = 56.px
    val dialogGap = 28.px
    val stateTitle = 48.px
    val stateBody = 16.px
    val stateActions = 48.px
    val endedTop = 250.px
    val endedActionsGap = 50.px
    val popularShapeLift = 12.px
    val popularTextLift = 24.px
    val zapMarginStart = 104.px
    val zapMarginEnd = 100.px
    val chipX = 12.px
    val chipY = 4.px
    val chipGap = 8.px
    val overlayChipX = 20.px
    val overlayChipY = 12.px
    val buttonCompact = 28.px
    val buttonRegular = 44.px
    val buttonLarge = 64.px
    val groupMember = 28.px
    val groupGrow = 28.px
    val tabX = 40.px
    val gridTop = 40.px
    val gridBottom = 80.px
    val moreTop = 60.px
    val moreButton = 24.px
    val playerMargin = 56.px
    val playerTitleTop = 44.px
    val playerTitleGap = 16.px
    val playerBadgeTop = 72.px
    val playerInfoBeside = 48.px
    val playerInfoAboveGap = 12.px
    val playerInfoAboveTop = 16.px
    val playerInfoOverX = 108.px
    val playerInfoOverTop = 680.px
    val playerBand = 988.px
    val playerControlsOver = 972.px
    val playerButtonsOver = 968.px
    val playerBarBeside = 932.px
    val playerBarOver = 864.px
    val barGap = 20.px
    val barGapTight = 10.px
    val seekGap = 16.px
    val chatX = 32.px
    val chatY = 40.px
    val chatYOver = 48.px
    val noticeX = 16.px
    val noticeY = 12.px
    val liveCard = 24.px
    val liveCardGap = 16.px
    val liveCardHead = 8.px
    val optionX = 24.px
    val zapEdge = 12.px
    val zapEnd = 24.px
    val zapGap = 8.px
    val neighbourX = 24.px
    val neighbourGap = 28.px
    val neighbourRow = 100.px
    val liveCardTop = 28.px
    val raidGap = 24.px
    val pointsLeft = 40.px
    val pointsTop = 28.px
    val pointsInset = 72.px
    val pointsLabelStart = 96.px
    val pointsLabelEnd = 68.px
    val stepsGap = 20.px
    val stepLabel = 24.px
    val reportGap = 40.px
    val reportColumns = 80.px
    val signinMarkTop = 96.px
    val signinTitleTop = 252.px
    val signinStepsTop = 384.px
    val signinLines = 4.px
    val signinCodeTop = 580.px
    val signinCodeGap = 40.px
    val signinStatusTop = 800.px
    val signinStatusGap = 24.px
    val signinActionTop = 900.px
    val signinRemoveTop = 912.px
    val signinQrX = 1264.px
    val signinQrTop = 288.px
    val signinScanGap = 32.px
}

/** xtra.size: `xtra.size.control/large` is `controlLarge`. */
class XtraSize {
    val controlCompact = 48.px
    val controlRegular = 80.px
    val controlLarge = 104.px
    val tab = 72.px
    val hairline = 1.px
    val focusRing = 4.px
    val dot = 10.px
    val liveBadge = 38.px
    val navItem = 68.px
    val row = 88.px
    val rowPanel = 80.px
    val sectionWidth = 460.px
    val sectionHeight = 92.px
    val switchWidth = 84.px
    val switchHeight = 48.px
    val switchThumbOn = 36.px
    val switchThumbOff = 28.px
    val iconSmall = 24.px
    val iconMedium = 30.px
    val iconLarge = 52.px
    val iconDialog = 60.px
    val iconState = 110.px
    val iconField = 36.px
    val fieldHeight = 96.px
    val fieldStroke = 2.px
    val pictureNav = 44.px
    val pictureCard = 56.px
    val pictureSmall = 64.px
    val pictureMedium = 88.px
    val pictureLarge = 112.px
    val pictureXLarge = 176.px
    val headerBoxArtWidth = 132.px
    val picturePerson = 220.px
    val picturePersonFocused = 260.px
    val shapeState = 260.px
    val shapeDialog = 136.px
    val shapeCount = 84.px
    val shapeBurst = 160.px
    val shapeChosen = 44.px
    val loadingSmall = 72.px
    val loadingLarge = 176.px
    val cardWidth = 398.px
    val cardPreview = 224.px
    val cardStream = 344.px
    val cardVideo = 302.px
    val cardGlow = 56.px
    val cardWatched = 8.px
    val cardSkeletonLine = 24.px
    val result = 210.px
    val categoryWidth = 180.px
    val categoryHeight = 240.px
    val scheduleBoxArtWidth = 48.px
    val scheduleBoxArtHeight = 64.px
    val panelWidth = 479.px
    val dialogWidth = 880.px
    val messageTitle = 1600.px
    val messageBody = 1300.px
    val zapHeight = 88.px
    val neighbourHeight = 132.px
    val neighbourWidth = 420.px
    val neighbourMaxWidth = 584.px
    val tileWidth = 360.px
    val tileHeight = 440.px
    val waveStroke = 8.px
    val waveStrokeFocused = 10.px
    val waveLength = 80.px
    val waveThumbWidth = 10.px
    val waveThumbHeight = 48.px
    val waveThumbFocusedWidth = 14.px
    val waveThumbFocusedHeight = 56.px
    val waveHeight = 28.px
    val waveGap = 16.px
    val waveGapThumb = 24.px
    val waveSpeed = 32.px
    val scrim = 640.px
    val scrimBeside = 260.px
    val barHeight = 48.px
    val barTimeBeside = 94.px
    val barTimeOver = 120.px
    val barEndOver = 100.px
    val previewWidth = 320.px
    val previewHeight = 180.px
    val pointsPill = 92.px
    val liveCardButton = 40.px
    val pollOption = 70.px
    val pollOptionCompact = 56.px
    val predictionOutcome = 84.px
    val zapName = 260.px
    val tileName = 320.px
    val mark = 120.px
    val codeWidth = 110.px
    val codeHeight = 150.px
    val qrPanel = 460.px
    val qrReport = 776.px
    val qrColumn = 540.px
}

/** xtra.opacity: `xtra.opacity.lost` is `lost`. */
class XtraOpacity {
    val lost = 0.45f
    val codeFaded = 0.3f
    val qrFaded = 0.12f
    val personLost = 0.45f
    val working = 0.38f
}

/** xtra.typescale: the four styles that depend on something (a picture, the person's chat size) or sit beside the 15 roles. */
class XtraTypeRoles {
    /** The initial in a picture or a step's number: 0.46 × the picture, one rule instead of a size per picture. */
    fun initial(picture: Dp): TextStyle =
        TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = (picture.value * 0.46f).sp, lineHeightStyle = Tight)

    /** A count in a shape, the points, a download's percentage. */
    val numeral = TextStyle(fontFamily = Bricolage, fontWeight = FontWeight.Bold, fontSize = 44.pxSp, lineHeight = 52.pxSp, lineHeightStyle = Tight)

    /** The search field's text and its hint. */
    val search = TextStyle(fontFamily = Rethink, fontWeight = FontWeight.Medium, fontSize = 34.pxSp, lineHeight = 44.pxSp, lineHeightStyle = Tight)

    /** The chat, at the size the person chose. */
    fun chat(px: Int): TextStyle = TextStyle(fontFamily = Rethink, fontWeight = FontWeight.Medium, fontSize = px.pxSp)
}

object XtraTheme {
    val palette = XtraPalette(primaryKey = Color(0xFF7A3CFA), tertiaryKey = Color(0xFFE637B6))
    val colors = XtraColorRoles()
    val space = XtraSpace()
    val size = XtraSize()
    val opacity = XtraOpacity()
    val type = XtraTypeRoles()

    /** `xtra.color.focus.*`: the tones a focused item takes from [brand]. */
    fun focus(brand: Color): FocusTones = focusTones(brand)
}

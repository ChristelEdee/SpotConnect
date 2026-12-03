package com.example.spotconnect.ui.onboarding

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.spotconnect.R
import com.example.spotconnect.ui.components.HalftoneBackground
import com.example.spotconnect.ui.components.WavyText
import com.example.spotconnect.ui.theme.Jersey15
import com.example.spotconnect.ui.theme.Jersey20
import com.example.spotconnect.ui.theme.SpotConnectTheme
import com.example.spotconnect.ui.theme.onboardingBlueDark
import com.example.spotconnect.ui.theme.onboardingBlueLight
import com.example.spotconnect.ui.theme.onboardingDotInactiveDark
import com.example.spotconnect.ui.theme.onboardingDotInactiveLight
import com.example.spotconnect.ui.theme.onboardingGreenDark
import com.example.spotconnect.ui.theme.onboardingGreenLight
import com.example.spotconnect.ui.theme.onboardingRedDark
import com.example.spotconnect.ui.theme.onboardingRedLight
import com.example.spotconnect.ui.theme.onboardingYellowDark
import com.example.spotconnect.ui.theme.onboardingYellowLight

/*
 * The four welcome pages.
 *
 * This is the layout half: it holds no state and reports only the one action — Get started. The
 * pager is passed in so a preview can open on any page, and the pages themselves are described by
 * [OnboardingStep] rather than by index.
 *
 * Every page is the same shape — a two-tone title, a subtitle with highlighted words, one
 * illustration, and on the last two a caption — so the differences live in the copy and the art
 * rather than in four near-copies of the layout.
 */

/** The pages in the order they are swiped through. */
internal enum class OnboardingStep { MEET, CONNECT, CHEER, READY }

/**
 * The colours the welcome pages need beyond the Material scheme.
 *
 * Each accent has a light and a dark value, so highlighting a word never costs legibility on the
 * cream page or on the forest-green one.
 */
internal data class OnboardingPalette(
    val green: Color,
    val inactiveDot: Color,
    val blue: Color,
    val red: Color,
    val yellow: Color,
)

@Composable
internal fun onboardingPalette(): OnboardingPalette =
    if (isSystemInDarkTheme()) {
        OnboardingPalette(
            green = onboardingGreenDark,
            inactiveDot = onboardingDotInactiveDark,
            blue = onboardingBlueDark,
            red = onboardingRedDark,
            yellow = onboardingYellowDark,
        )
    } else {
        OnboardingPalette(
            green = onboardingGreenLight,
            inactiveDot = onboardingDotInactiveLight,
            blue = onboardingBlueLight,
            red = onboardingRedLight,
            yellow = onboardingYellowLight,
        )
    }

private val titleStyle =
    TextStyle(
        fontFamily = Jersey15,
        fontSize = 44.sp,
        lineHeight = 50.sp,
        textAlign = TextAlign.Center,
    )

/** The Bluetooth artwork is 400 × 183. */
private const val CONNECT_ASPECT = 400f / 183f

/** The cheering artwork is 343 × 210. */
private const val CHEER_ASPECT = 343f / 210f

/** The trophy artwork is 203 × 229. */
private const val TROPHY_ASPECT = 203f / 229f

private val subtitleStyle =
    TextStyle(
        fontFamily = Jersey20,
        fontSize = 22.sp,
        lineHeight = 28.sp,
        textAlign = TextAlign.Center,
    )

private val captionStyle =
    TextStyle(
        fontFamily = Jersey20,
        fontSize = 20.sp,
        lineHeight = 25.sp,
        textAlign = TextAlign.Center,
    )

/** A piece of a sentence and, when it is highlighted, the colour it is drawn in. */
private data class CopyPart(
    val text: String,
    val accent: Color? = null,
)

/**
 * The welcome flow.
 *
 * The halftone backdrop is the same one Home and History use, at the same strength; the pages
 * themselves are transparent over it. The dot row and the button area keep a fixed height, so
 * swiping from page 2 to page 3 does not shift the pages that came before.
 */
@Composable
fun OnboardingContent(
    onGetStarted: () -> Unit,
    modifier: Modifier = Modifier,
    pagerState: PagerState = rememberPagerState(pageCount = { OnboardingStep.entries.size }),
) {
    val steps = OnboardingStep.entries
    val palette = onboardingPalette()

    Box(
        modifier =
            modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
    ) {
        HalftoneBackground(modifier = Modifier.fillMaxSize(), alpha = 0.35f)

        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets.safeDrawing),
        ) {
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
            ) { page ->
                OnboardingPage(step = steps[page], modifier = Modifier.fillMaxSize())
            }

            OnboardingDots(
                pageCount = steps.size,
                currentPage = pagerState.currentPage,
                inactiveColor = palette.inactiveDot,
                activeColor = palette.green,
            )

            Box(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .height(88.dp)
                        .padding(horizontal = 36.dp),
                contentAlignment = Alignment.Center,
            ) {
                if (pagerState.currentPage == steps.lastIndex) {
                    GetStartedButton(onClick = onGetStarted)
                }
            }
        }
    }
}

/** One page: title, subtitle, illustration and, on the last two pages, a caption. */
@Composable
internal fun OnboardingPage(
    step: OnboardingStep,
    modifier: Modifier = Modifier,
) {
    val palette = onboardingPalette()
    val colors = MaterialTheme.colorScheme

    Column(
        modifier =
            modifier
                .fillMaxSize()
                .padding(horizontal = 30.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Spacer(modifier = Modifier.height(36.dp))

        OnboardingTitle(
            step = step,
            style = titleStyle.copy(color = colors.onBackground),
            palette = palette,
        )

        // The subtitle, picture and caption form one group, centred in the space below the title.
        BoxWithConstraints(modifier = Modifier.fillMaxWidth().weight(1f)) {
            // One subtitle line on the first page, two on the others and three on the cheering
            // page; the second and last pages also carry a caption. Those fixed heights leave the
            // artwork its share of the space.
            val subtitleHeight =
                when (step) {
                    OnboardingStep.MEET -> 28.dp
                    OnboardingStep.CHEER -> 84.dp
                    OnboardingStep.CONNECT, OnboardingStep.READY -> 56.dp
                }
            val captionHeight =
                when (step) {
                    OnboardingStep.MEET, OnboardingStep.CHEER -> 0.dp
                    OnboardingStep.CONNECT, OnboardingStep.READY -> 60.dp
                }
            val groupReserve = subtitleHeight + 35.dp + captionHeight
            val artSize =
                minOf(
                    maxWidth * 0.96f,
                    (maxHeight - groupReserve).coerceAtLeast(0.dp) * 0.96f,
                    320.dp,
                )

            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.Center,
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                OnboardingSubtitle(step = step, palette = palette)

                Spacer(modifier = Modifier.height(35.dp))

                when (step) {
                    OnboardingStep.MEET -> MeetIllustration(modifier = Modifier.size(artSize))
                    OnboardingStep.CONNECT ->
                        BluetoothIllustration(
                            modifier = Modifier.width(artSize).aspectRatio(CONNECT_ASPECT),
                        )
                    OnboardingStep.CHEER ->
                        CheerIllustration(
                            modifier = Modifier.width(artSize).aspectRatio(CHEER_ASPECT),
                        )
                    OnboardingStep.READY ->
                        TrophyIllustration(
                            modifier = Modifier.height(artSize * 0.9f).aspectRatio(TROPHY_ASPECT),
                        )
                }

                if (step != OnboardingStep.MEET && step != OnboardingStep.CHEER) {
                    Spacer(modifier = Modifier.height(35.dp))
                    OnboardingCaption(step = step, palette = palette)
                }
            }
        }
    }
}

@Composable
private fun OnboardingTitle(
    step: OnboardingStep,
    style: TextStyle,
    palette: OnboardingPalette,
) {
    val accentStyle = style.copy(color = palette.green)

    when (step) {
        OnboardingStep.MEET ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WavyTitle(text = stringResource(R.string.onboarding_title_meet_plain), style = style)
                WavyTitle(
                    text = stringResource(R.string.onboarding_title_meet_accent),
                    style = accentStyle,
                    phaseOffset = 13,
                )
            }

        OnboardingStep.CONNECT ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WavyTitle(text = stringResource(R.string.onboarding_title_connect_plain), style = style)
                WavyTitle(
                    text = stringResource(R.string.onboarding_title_connect_accent),
                    style = accentStyle,
                    phaseOffset = 12,
                )
            }

        OnboardingStep.CHEER ->
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                WavyTitle(text = stringResource(R.string.onboarding_title_cheer_plain), style = style)
                WavyTitle(
                    text = stringResource(R.string.onboarding_title_cheer_accent),
                    style = accentStyle,
                    phaseOffset = 9,
                )
                WavyTitle(
                    text = stringResource(R.string.onboarding_title_cheer_after),
                    style = style,
                    phaseOffset = 21,
                )
            }

        OnboardingStep.READY ->
            Row(
                horizontalArrangement = Arrangement.Center,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                WavyTitle(text = stringResource(R.string.onboarding_title_ready_plain), style = style)
                Spacer(modifier = Modifier.width(8.dp))
                WavyTitle(
                    text = stringResource(R.string.onboarding_title_ready_accent),
                    style = accentStyle,
                    phaseOffset = 6,
                )
            }
    }
}

/** One line of the header, waving with the same motion as the sign-in title. */
@Composable
private fun WavyTitle(
    text: String,
    style: TextStyle,
    phaseOffset: Int = 0,
) {
    WavyText(
        text = text,
        style = style,
        color = style.color,
        waveHeight = 2.5.dp,
        waveSpacing = 0.8f,
        waveDurationMillis = 6000,
        centered = true,
        phaseOffset = phaseOffset,
    )
}

@Composable
private fun OnboardingSubtitle(
    step: OnboardingStep,
    palette: OnboardingPalette,
) {
    val parts =
        when (step) {
            OnboardingStep.MEET ->
                listOf(
                    CopyPart(stringResource(R.string.onboarding_subtitle_meet_before)),
                    CopyPart(stringResource(R.string.onboarding_subtitle_meet_accent), palette.green),
                )

            OnboardingStep.CONNECT ->
                listOf(
                    CopyPart(stringResource(R.string.onboarding_subtitle_connect_before)),
                    CopyPart(stringResource(R.string.onboarding_subtitle_connect_accent), palette.blue),
                    CopyPart(stringResource(R.string.onboarding_subtitle_connect_after)),
                )

            OnboardingStep.CHEER ->
                listOf(
                    CopyPart(stringResource(R.string.onboarding_subtitle_cheer_before)),
                    CopyPart(stringResource(R.string.onboarding_subtitle_cheer_spots), palette.green),
                    CopyPart(stringResource(R.string.onboarding_subtitle_cheer_middle)),
                    CopyPart(stringResource(R.string.onboarding_subtitle_cheer_goals), palette.yellow),
                )

            OnboardingStep.READY ->
                listOf(
                    CopyPart(stringResource(R.string.onboarding_subtitle_ready_before)),
                    CopyPart(stringResource(R.string.onboarding_subtitle_ready_accent), palette.green),
                    CopyPart(stringResource(R.string.onboarding_subtitle_ready_middle)),
                    CopyPart(stringResource(R.string.onboarding_subtitle_ready_highlight), palette.yellow),
                )
        }

    Text(
        text = annotatedCopy(parts),
        style = subtitleStyle.copy(color = MaterialTheme.colorScheme.onBackground),
        fontSize = 30.sp,
        modifier = Modifier.fillMaxWidth(),
    )
}

@Composable
private fun OnboardingCaption(
    step: OnboardingStep,
    palette: OnboardingPalette,
) {
    val parts =
        when (step) {
            OnboardingStep.CONNECT ->
                listOf(
                    CopyPart(stringResource(R.string.onboarding_caption_connect_before)),
                    CopyPart(stringResource(R.string.onboarding_caption_connect_accent), palette.red),
                    CopyPart(stringResource(R.string.onboarding_caption_connect_after)),
                )

            OnboardingStep.READY ->
                listOf(
                    CopyPart(stringResource(R.string.onboarding_caption_ready_before)),
                    CopyPart(stringResource(R.string.onboarding_caption_ready_accent), palette.green),
                )

            OnboardingStep.MEET, OnboardingStep.CHEER -> emptyList()
        }

    Text(
        text = annotatedCopy(parts),
        style = captionStyle.copy(color = MaterialTheme.colorScheme.onBackground),
        fontSize = 30.sp,
        modifier = Modifier.fillMaxWidth(),
    )
}

/** Joins the parts with single spaces and colours the highlighted ones, wrapping as one paragraph. */
private fun annotatedCopy(parts: List<CopyPart>): AnnotatedString =
    buildAnnotatedString {
        parts.forEachIndexed { index, part ->
            if (index > 0) append(' ')
            if (part.accent == null) {
                append(part.text)
            } else {
                withStyle(SpanStyle(color = part.accent)) { append(part.text) }
            }
        }
    }

/**
 * The three page dots: the current one larger and in the bright accent, the others dark green.
 *
 * A screen reader hears "Page 2 of 3" rather than three unlabelled boxes.
 */
@Composable
private fun OnboardingDots(
    pageCount: Int,
    currentPage: Int,
    inactiveColor: Color,
    activeColor: Color,
) {
    val description = stringResource(R.string.onboarding_page_description, currentPage + 1, pageCount)

    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp)
                .clearAndSetSemantics { contentDescription = description },
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(pageCount) { index ->
            val active = index == currentPage
            Box(
                modifier =
                    Modifier
                        .padding(horizontal = 6.dp)
                        .size(if (active) 18.dp else 13.dp)
                        .background(if (active) activeColor else inactiveColor, CircleShape),
            )
        }
    }
}

/** The pill at the end of the last page. */
@Composable
private fun GetStartedButton(onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val shape = CircleShape
    val fill =
        Brush.verticalGradient(
            listOf(
                colors.primaryContainer,
                lerp(colors.primaryContainer, colors.surface, 0.22f),
            ),
        )

    Button(
        onClick = onClick,
        shape = shape,
        elevation = ButtonDefaults.buttonElevation(defaultElevation = 0.dp, pressedElevation = 0.dp),
        colors =
            ButtonDefaults.buttonColors(
                containerColor = Color.Transparent,
                contentColor = colors.primary,
            ),
        contentPadding = PaddingValues(0.dp),
        modifier =
            Modifier
                .fillMaxWidth()
                .height(56.dp)
                .background(fill, shape)
                .border(1.5.dp, colors.primary, shape),
    ) {
        Text(
            text = stringResource(R.string.onboarding_get_started),
            fontFamily = Jersey20,
            fontSize = 20.sp,
        )
    }
}

@Composable
private fun OnboardingPreview(step: OnboardingStep) {
    SpotConnectTheme {
        OnboardingContent(
            onGetStarted = {},
            pagerState =
                rememberPagerState(
                    initialPage = step.ordinal,
                    pageCount = { OnboardingStep.entries.size },
                ),
        )
    }
}

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun OnboardingMeetPreview() = OnboardingPreview(OnboardingStep.MEET)

@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OnboardingMeetDarkPreview() = OnboardingPreview(OnboardingStep.MEET)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun OnboardingConnectPreview() = OnboardingPreview(OnboardingStep.CONNECT)

@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OnboardingConnectDarkPreview() = OnboardingPreview(OnboardingStep.CONNECT)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun OnboardingCheerPreview() = OnboardingPreview(OnboardingStep.CHEER)

@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OnboardingCheerDarkPreview() = OnboardingPreview(OnboardingStep.CHEER)

@Preview(showBackground = true, heightDp = 900)
@Composable
private fun OnboardingReadyPreview() = OnboardingPreview(OnboardingStep.READY)

@Preview(showBackground = true, heightDp = 900, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun OnboardingReadyDarkPreview() = OnboardingPreview(OnboardingStep.READY)

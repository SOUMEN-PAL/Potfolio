package com.devbot.potfolio.content

import org.jetbrains.compose.resources.DrawableResource
import potfolio.shared.generated.resources.Res
import potfolio.shared.generated.resources.app_ev_icon
import potfolio.shared.generated.resources.app_ops_icon
import potfolio.shared.generated.resources.ev_screen_1
import potfolio.shared.generated.resources.ev_screen_2
import potfolio.shared.generated.resources.ev_screen_3
import potfolio.shared.generated.resources.ev_screen_4
import potfolio.shared.generated.resources.ops_screen_1
import potfolio.shared.generated.resources.ops_screen_2
import potfolio.shared.generated.resources.ops_screen_3
import potfolio.shared.generated.resources.project_apylock_dark
import potfolio.shared.generated.resources.project_apylock_light
import potfolio.shared.generated.resources.project_apylock_screen_dark
import potfolio.shared.generated.resources.project_apylock_screen_light
import potfolio.shared.generated.resources.project_calculator_dark
import potfolio.shared.generated.resources.project_calculator_light
import potfolio.shared.generated.resources.project_calculator_screen_dark
import potfolio.shared.generated.resources.project_calculator_screen_light
import potfolio.shared.generated.resources.project_country_quiz_dark
import potfolio.shared.generated.resources.project_country_quiz_light
import potfolio.shared.generated.resources.project_country_quiz_screen_dark
import potfolio.shared.generated.resources.project_country_quiz_screen_light
import potfolio.shared.generated.resources.project_habito_dark
import potfolio.shared.generated.resources.project_habito_light
import potfolio.shared.generated.resources.project_habito_screen_dark
import potfolio.shared.generated.resources.project_habito_screen_light
import potfolio.shared.generated.resources.project_quotify_dark
import potfolio.shared.generated.resources.project_quotify_light
import potfolio.shared.generated.resources.project_quotify_screen_dark
import potfolio.shared.generated.resources.project_quotify_screen_light
import potfolio.shared.generated.resources.project_stock_up_dark
import potfolio.shared.generated.resources.project_stock_up_light
import potfolio.shared.generated.resources.project_stock_up_screen_dark
import potfolio.shared.generated.resources.project_stock_up_screen_light
import potfolio.shared.generated.resources.project_this_website_dark
import potfolio.shared.generated.resources.project_this_website_light
import potfolio.shared.generated.resources.project_this_website_screen_dark
import potfolio.shared.generated.resources.project_this_website_screen_light
import potfolio.shared.generated.resources.project_tip_calculator_dark
import potfolio.shared.generated.resources.project_tip_calculator_light
import potfolio.shared.generated.resources.project_tip_calculator_screen_dark
import potfolio.shared.generated.resources.project_tip_calculator_screen_light
import potfolio.shared.generated.resources.project_unit_converter_dark
import potfolio.shared.generated.resources.project_unit_converter_light
import potfolio.shared.generated.resources.project_unit_converter_screen_dark
import potfolio.shared.generated.resources.project_unit_converter_screen_light
import potfolio.shared.generated.resources.project_veggito_dark
import potfolio.shared.generated.resources.project_veggito_light
import potfolio.shared.generated.resources.project_veggito_screen_dark
import potfolio.shared.generated.resources.project_veggito_screen_light

/*
 * Everything the page says lives in this file. Replace the [bracketed] placeholders
 * with your own details. A null url hides that link ("Read the docs", "Résumé") or shows
 * the row or card without a link (no pointer cursor, no ↗) until you add one.
 *
 * Only public material goes here: store listings, public repos, published articles.
 */

data class Handle(val label: String, val url: String?)

data class Profile(
    val name: String,
    val role: String,
    val company: String,
    val city: String,
    val availability: String,
    val disciplines: String,
    val revision: String,
    val headline: String,
    val headlineAccent: String,
    val story: String,
    val email: String,
    val github: Handle,
    val linkedin: Handle,
    val medium: Handle,
    /** The PDF scripts/build-resume.sh typesets. Null takes the résumé button off the page. */
    val resumeUrl: String?,
    val year: String,
)

data class Sdk(
    val part: String,
    val name: String,
    val wordmark: String,
    val summary: String,
    val targets: String,
    /** Blank hides the "REV" label in the parts list. */
    val version: String,
    /** One line for the note beside Fig. 1; defaults to [summary]. */
    val tagline: String = summary,
    val since: String = "",
    val install: String? = null,
    val docsUrl: String? = null,
    val caseStudyUrl: String? = null,
)

/** A store screenshot and its width ÷ height, so the frame can be sized before it loads. */
data class Screenshot(val image: DrawableResource, val aspect: Float)

data class ShippedApp(
    val code: String,
    /** The name as the stores list it. */
    val name: String,
    val company: String,
    val role: String,
    val summary: String,
    val platforms: String,
    val years: String,
    val playStoreUrl: String? = null,
    val appStoreUrl: String? = null,
    /** Shown after the years, e.g. "In development" for an app not in the stores yet. */
    val status: String? = null,
    /** A shorter name for the boxes in Fig. 1. */
    val shortName: String = name,
    /** Store icon and screenshots (public store assets only). */
    val icon: DrawableResource? = null,
    val screens: List<Screenshot> = emptyList(),
) {
    val inStores: Boolean get() = playStoreUrl != null || appStoreUrl != null
}

data class Project(
    val code: String,
    val name: String,
    val year: String,
    val summary: String,
    val stack: String,
    val url: String?,
    /** The blueprint drawing shown for this project when it has no [creative]. */
    val sketch: Sketch? = null,
    val isThisSite: Boolean = false,
    /** Screens from the running app, laid out on a drawing sheet; shown in place of the sketch. */
    val creative: Creative? = null,
    /** The creative's main screen on its own, for the row of phones in Fig. 0. */
    val screen: Screen? = null,
)

/**
 * A project's creative: its screens, captured from the app running on a Pixel emulator, on a
 * small drawing sheet. One per palette, so a dark page never shows a light card.
 */
data class Creative(val light: DrawableResource, val dark: DrawableResource)

/** One screen cut from a creative's main phone (the middle of three, or the first of two), per palette. */
data class Screen(val light: DrawableResource, val dark: DrawableResource)

/**
 * Where a date such as "2023" or "Dec 2023" falls on a timeline, in years: the middle of its
 * month, or the middle of a bare year. Null when it isn't a date, like "PR · MERGED".
 */
fun timelinePoint(date: String): Float? {
    val parts = date.trim().split(' ')
    val year = parts.last().toIntOrNull() ?: return null
    if (parts.size == 1) return year + 0.5f
    if (parts.size != 2) return null
    val month = Months.indexOf(parts.first().take(3).lowercase())
    if (month < 0) return null
    return year + (month + 0.5f) / 12f
}

private val Months = listOf("jan", "feb", "mar", "apr", "may", "jun", "jul", "aug", "sep", "oct", "nov", "dec")

/** Something that happened on a [date] ("2023", "Feb 2025"), named in a couple of words; Fig. 0 links it to [chapter]. */
data class Moment(val date: String, val label: String, val chapter: PageSection)

/**
 * A stretch of a job: from [from] to [to] (null is now), and what I built in it, which Fig. 0
 * links to [builtChapter].
 */
data class Stint(val from: String, val to: String?, val label: String, val built: String, val builtChapter: PageSection)

/** A chapter's numbered marker on Fig. 0's year band, at the [date] its story starts. */
data class ChapterMark(val section: PageSection, val date: String)

/**
 * Fig. 0, the page's index, drawn as the story: a column per year with the projects built in it
 * as phones, the moments and the job underneath, and a numbered marker for each chapter. Every
 * phone, icon and marker links to its place further down. Projects and posts come from the rest
 * of the portfolio.
 */
data class GlanceFigure(
    val title: String,
    /** The year the timeline starts. */
    val from: Int,
    /** Where the timeline ends, e.g. "Dec 2026". */
    val now: String,
    val milestones: List<Moment>,
    val company: String,
    val stints: List<Stint>,
    /** Where the company's bar links to. */
    val companyChapter: PageSection,
    /** Where the posts link to. */
    val postsChapter: PageSection,
    /** One per section after the prologue: this figure is the page's only index. */
    val chapters: List<ChapterMark>,
)

/** Which side project a blueprint illustration shows (drawn in ui/Illustrations.kt). */
enum class Sketch { Calculator, Quiz, UnitConverter, TipCalculator, Quotes, Marketplace, Stocks, AppLock, Backend }

/** An article or open-source entry. [meta] is a date, or a kind such as "PR · MERGED". */
data class Entry(val title: String, val meta: String, val url: String?)

/** A public coding profile and a few of its numbers. */
data class CodingProfile(val site: String, val handle: String, val url: String, val stats: List<Pair<String, String>>)

/** The appendix: how I work through a problem, and where the practice lives. */
data class PracticeFigure(val title: String, val intro: String, val questions: List<String>, val profiles: List<CodingProfile>)

/** One layer of the app's module graph, top (hosts) to bottom (common). */
data class ModuleLayer(val level: String, val modules: List<String>, val note: String, val highlight: Boolean = false)

/** One feature module of the backend: what it holds, what it may import, and whether it's built yet. */
data class ServerFeature(val name: String, val holds: String, val imports: List<String>, val built: Boolean)

/** How I structure an app and a backend — patterns only, no product internals. */
data class StructureFigure(
    val title: String,
    val intro: String,
    val appTitle: String,
    val appLayers: List<ModuleLayer>,
    val appRules: List<String>,
    val serverTitle: String,
    val serverClients: List<Pair<String, String>>,
    val serverShell: Pair<String, String>,
    val serverFeatures: List<ServerFeature>,
    val serverFoundations: List<Pair<String, String>>,
    val serverRules: List<String>,
)

/** One phase of a job, drawn as a node on the chapter-4 timeline. */
data class Phase(val dates: String, val title: String, val kind: String, val points: List<String>, val current: Boolean = false)

/** One of the ideas I build by, shown in the prologue. */
data class Principle(val title: String, val body: String)

/**
 * The frame-timing figure. The headline [stats] are measured; the bars are a schematic of the
 * pattern (see [caption]), drawn deterministically so the figure is the same on every load.
 */
data class PerfFigure(
    val title: String,
    val intro: String,
    val beforeLane: String,
    val afterLane: String,
    val beforeNote: String,
    val stats: List<Pair<String, String>>,
    val caption: String,
)

/** The opening words of one chapter of the story. */
data class ChapterText(
    val section: PageSection,
    val years: String,
    val title: String,
    val story: List<String>,
    /** A line from one of my own posts, shown as a pull quote, and where it came from. */
    val quote: String? = null,
    val quoteSource: String = "",
)

/** A single moment worth a figure of its own, like a first merged pull request. */
data class Milestone(val title: String, val body: String, val stamp: String, val stampDetail: String, val url: String?)

/** One band of the BLE stack diagram; two [boxes] side by side for the per-platform layer. */
data class BleLayer(val label: String, val boxes: List<String>, val note: String, val highlight: Boolean = false)

data class DesignNote(val title: String, val body: String)

/** The BLE showcase, kept general enough to be public: patterns, not product internals. */
data class BleShowcase(
    val title: String,
    val intro: String,
    val layers: List<BleLayer>,
    val lifecycle: List<Pair<String, String>>,
    val commandLoop: String,
    val failurePath: String,
    val installerFlow: List<String>,
    val customerFlow: List<String>,
    val notes: List<DesignNote>,
)

data class Portfolio(
    val profile: Profile,
    val principles: List<Principle>,
    val glance: GlanceFigure,
    val perf: PerfFigure,
    val zyneticPhases: List<Phase>,
    val structure: StructureFigure,
    val practice: PracticeFigure,
    val chapters: List<ChapterText>,
    val firstApps: List<Project>,
    val learningProjects: List<Project>,
    val firstPr: Milestone,
    val featuredSdk: Sdk,
    val otherSdks: List<Sdk>,
    val ble: BleShowcase,
    val apps: List<ShippedApp>,
    val nowProjects: List<Project>,
    val writing: List<Entry>,
    val openSource: List<Entry>,
    val platforms: List<String>,
) {
    fun chapter(section: PageSection): ChapterText = chapters.first { it.section == section }

    /** Every side project, oldest first, for the row of phones in Fig. 0. */
    val projectsByDate: List<Project>
        get() = (firstApps + learningProjects + nowProjects).sortedBy { timelinePoint(it.year) ?: Float.MAX_VALUE }
}

/** The story's chapters, in order. The title block's index links to these. */
enum class PageSection(val number: Int, val title: String) {
    Prologue(0, "Prologue"),
    HelloWorld(1, "Hello, world"),
    Learning(2, "Learning in public"),
    FirstPr(3, "First PR"),
    Zynetic(4, "Joining Zynetic"),
    UnderTheUi(5, "Under the UI"),
    WritingItDown(6, "Writing it down"),
    Now(7, "Now"),
    Practice(8, "Problem solving"),
}

val Me = Portfolio(
    profile = Profile(
        name = "Soumen Pal",
        role = "Software Engineer (Mobile)",
        company = "Zynetic",
        city = "Delhi NCR",
        availability = "Busy learning and growing",
        disciplines = "Mobile · Android · iOS · KMP",
        revision = "2026.12",
        headline = "I build the layers apps ",
        headlineAccent = "stand on.",
        story = "I'm a mobile engineer who keeps ending up under the UI — the SDK every screen calls, " +
            "the code other developers build on. At Zynetic that meant creating Beacon SDK, which now " +
            "carries push and in-app messages for our EV-charging app, and the Bluetooth layer that " +
            "talks to our chargers. Outside work it means Compose Multiplatform, this page included.",
        email = "soumenpal3241@gmail.com",
        github = Handle("SOUMEN-PAL", "https://github.com/SOUMEN-PAL"),
        linkedin = Handle("soumen-pal", "https://www.linkedin.com/in/soumen-pal-a8598b245/"),
        medium = Handle("@soumenpal3241", "https://medium.com/@soumenpal3241"),
        resumeUrl = "Soumen-Pal-Resume.pdf",
        year = "2026",
    ),
    principles = listOf(
        Principle(
            "An app is an experience",
            "Not a UI and some API calls. It's the haptic tap when a page settles, the animation that answers " +
                "your thumb, the small touches that make other apps feel bland next to it.",
        ),
        Principle(
            "Performance before pixels",
            "If it drops frames, it isn't finished, however good it looks. Smoothness is part of the design, " +
                "not something to fix after it.",
        ),
        Principle(
            "Measured, not guessed",
            "I read Perfetto traces over ADB frame by frame, on budget phones as well as flagships, and keep " +
                "going until the timeline is calm.",
        ),
    ),
    glance = GlanceFigure(
        title = "The story in one drawing",
        from = 2022,
        now = "Dec 2026",
        milestones = listOf(
            Moment("2022", "C++ · LPU", PageSection.HelloWorld),
            Moment("2023", "GDSC Android", PageSection.HelloWorld),
            Moment("Sep 2024", "SIH 2024", PageSection.Learning),
            Moment("Feb 2025", "First PR merged", PageSection.FirstPr),
        ),
        company = "Zynetic",
        stints = listOf(
            Stint("Jun 2025", "May 2026", "Intern", built = "BLE stack", builtChapter = PageSection.UnderTheUi),
            Stint("May 2026", null, "Engineer", built = "Beacon SDK", builtChapter = PageSection.UnderTheUi),
        ),
        companyChapter = PageSection.Zynetic,
        postsChapter = PageSection.WritingItDown,
        chapters = listOf(
            ChapterMark(PageSection.HelloWorld, "2022"),
            // Problem solving started with DSA every day on GeeksforGeeks.
            ChapterMark(PageSection.Practice, "2023"),
            ChapterMark(PageSection.Learning, "2024"),
            ChapterMark(PageSection.FirstPr, "Feb 2025"),
            ChapterMark(PageSection.Zynetic, "Jun 2025"),
            ChapterMark(PageSection.WritingItDown, "Sep 2025"),
            ChapterMark(PageSection.UnderTheUi, "2026"),
            ChapterMark(PageSection.Now, "Dec 2026"),
        ),
    ),
    perf = PerfFigure(
        title = "Performance before pixels",
        intro = "The onboarding animation above, the way I look at it: frame by frame against the " +
            "120 Hz budget. The designer's file made the first frame wait while it parsed; drawn in Compose, " +
            "the scene is there on its first frame and every frame stays under budget.",
        beforeLane = "Before · Lottie file",
        afterLane = "After · drawn in Compose",
        beforeNote = "Blank wait while the 1 MB+ file parses",
        stats = listOf(
            "0" to "janky frames at 120 Hz on a budget Android phone",
            "3 → 1.1 MB" to "animation size after taking the file apart",
            "< 1.3 %" to "of pixels differ from the designer's frames",
        ),
        caption = "Schematic of the frame-timing pattern, drawn in the style of a Perfetto trace. The numbers " +
            "above are the measured results.",
    ),
    zyneticPhases = listOf(
        Phase(
            dates = "Jun 2025 — May 2026",
            title = "Junior Application Developer",
            kind = "Internship",
            points = listOf(
                "Owned the Android and iOS apps end to end, dev to production",
                "Store releases, Firebase crash and bug triage",
                "Designed and built the BLE module from scratch",
            ),
        ),
        Phase(
            dates = "May 2026 — now",
            title = "Software Engineer",
            kind = "Full-time · pre-placement offer",
            points = listOf(
                "Same apps, same ownership",
                "Built Beacon SDK after a third-party SDK froze the app",
                "Motion, haptics and frame-time work on every release",
            ),
            current = true,
        ),
    ),
    structure = StructureFigure(
        title = "How I structure things",
        intro = "Modules in the app, a modular monolith on the server — for the same reason: a team should be " +
            "able to work on one part without stepping on the others, and the build should refuse a wrong dependency " +
            "before a reviewer has to.",
        appTitle = "The app · eight enforced layers",
        appLayers = listOf(
            ModuleLayer("L7 · Hosts", listOf("androidApp", "iosApp"), "Platform entry points, flavours, signing"),
            ModuleLayer("L6 · Shell", listOf("composeApp"), "Navigation, every nav graph, DI wiring"),
            ModuleLayer(
                "L5 · Features",
                listOf("home", "scan to charge", "wallet", "bookings", "rfid", "profile", "+ 8 more"),
                "Independent: no feature depends on another",
                highlight = true,
            ),
            ModuleLayer("L4 · UI", listOf("shared:ui", "shared:maps"), "The UI kit"),
            ModuleLayer("L3 · Design", listOf("shared:designSystem"), "Theme, type, colours, resources"),
            ModuleLayer("L2 · Logic", listOf("shared:logic"), "Only what two features must share"),
            ModuleLayer("L1 · Core", listOf("platform", "database", "networking", "auth", "messaging", "widget"), "No Compose; one owner per library"),
            ModuleLayer("L0 · Common", listOf("core:common"), "Config, logging, validation"),
        ),
        appRules = listOf(
            "A module depends only on its own layer or a lower one.",
            "No feature depends on another feature. When one needs another, the shell passes a composable slot in.",
            "A Gradle check enforces the graph on every push.",
            "Convention plugins in build-logic keep every module's setup identical.",
        ),
        serverTitle = "The server · BookAMovie, a modular monolith",
        serverClients = listOf("Mobile / user" to "/api/v1/app", "Theatre admin / web" to "/api/v1/web"),
        serverShell = "app" to "The one Spring Boot process: Flyway, Postgres, Actuator",
        serverFeatures = listOf(
            ServerFeature("identity", "Users, sessions, JWT, roles and permissions", emptyList(), built = true),
            ServerFeature("movie", "Movies", emptyList(), built = false),
            ServerFeature("theatre", "Screens and seats", emptyList(), built = false),
            ServerFeature("show", "Shows", listOf("movie", "theatre"), built = false),
            ServerFeature("booking", "Bookings and booked seats", listOf("identity", "show", "theatre"), built = false),
            ServerFeature("payment", "Payments", listOf("booking"), built = false),
            ServerFeature("review", "Reviews", listOf("identity", "movie"), built = false),
        ),
        serverFoundations = listOf("shared" to "Web, validation, API errors", "core" to "JPA, base entities, roles"),
        serverRules = listOf(
            "One deployable; every feature is its own Maven module.",
            "Inside a feature, layers are packages: api · domain · data.",
            "Imports only point down the list, so there are no cycles.",
        ),
    ),
    practice = PracticeFigure(
        title = "Problem solving",
        intro = "An accepted answer isn't the end of a problem for me. For every one, I ask three questions — and " +
            "the answers are what stay with me long after the code.",
        questions = listOf(
            "Why is it like this?",
            "Where can I use it again?",
            "How can it help me understand further, and deeper?",
        ),
        profiles = listOf(
            CodingProfile(
                site = "LeetCode",
                handle = "soumenpal3241",
                url = "https://leetcode.com/u/soumenpal3241/",
                stats = listOf("171" to "problems solved", "47 · 96 · 28" to "easy · medium · hard", "1395" to "contest rating"),
            ),
            CodingProfile(
                site = "GeeksforGeeks",
                handle = "soumenpal2341",
                url = "https://www.geeksforgeeks.org/profile/soumenpal2341",
                stats = listOf("655" to "problems solved", "1947" to "coding score", "#128" to "at LPU"),
            ),
        ),
    ),
    chapters = listOf(
        ChapterText(
            PageSection.HelloWorld, "2022 — 2023", "Hello, world",
            listOf(
                "It started in my first semester at Lovely Professional University, with C++ — I was sure templates " +
                    "were the best idea anyone ever had — and a five-week Coursera course in HTML, CSS and JavaScript.",
                "Then came Java, and DSA every day on GeeksforGeeks. In a 14,000-student intake, breaking into the top " +
                    "4,000 on the campus leaderboard felt like a big deal. In 2023 I was selected for the Google Developer " +
                    "Student Club at LPU as an Android developer, and built my first app — fighting view binding the whole way.",
            ),
            quote = "A steady rate of speed is more valuable than taking two steps at a time.",
            quoteSource = "From a 2022 post about the stairs to my room",
        ),
        ChapterText(
            PageSection.Learning, "2024", "Learning in public",
            listOf(
                "2024 is when I started building out loud. Every few weeks, a new post: a tip calculator in Compose, " +
                    "Dagger's scopes explained with two hash codes, QUOTIFY with Retrofit and MVVM — then QUOTIFY again, " +
                    "rebuilt on Room and coroutines.",
                "STOCK UP searched stocks across NYSE, BSE and NSE. ApyLock blocked the apps that steal your time. Our " +
                    "team built Veggito for the college round of Smart India Hackathon 2024. And because I wanted to know " +
                    "what happens on the other side of the API, I learned Ktor, then Spring Boot — my first backend, an " +
                    "employee-management API, took five days. Somewhere in there I started opening Perfetto traces " +
                    "over ADB just to see where the frames went, and it became a habit I never dropped.",
            ),
            quote = "Doing a course is not enough; you also need to practice. That's the key, and I learned it the hard way.",
            quoteSource = "From a 2023 post",
        ),
        ChapterText(
            PageSection.FirstPr, "Early 2025", "First PR, first job",
            listOf(
                "My first pull request to Kiwix — moving the Help screen to Jetpack Compose — was closed. I reworked " +
                    "it, and #4217 was merged in February 2025.",
                "After a few months of grinding DSA, I went back to building: Habito, a local-first habit app with " +
                    "scheduled goals and reminders. I also stopped avoiding the Canvas API and drew my own charts instead " +
                    "of reaching for a library. Then, through LPU's placement drive, " +
                    "I joined Zynetic as a Junior Application Developer intern. A month in, the first lesson from the " +
                    "front line: production builds will break, and R8 will be involved.",
            ),
        ),
        ChapterText(
            PageSection.Zynetic, "2025 — now", "Joining Zynetic",
            listOf(
                "I joined Zynetic in June 2025 as a Junior Application Developer intern and was handed the whole " +
                    "mobile ecosystem: the EV-charging app on Android and iOS, from architecture and features to " +
                    "testing, store releases, crash and bug triage in Firebase — everything between dev and production.",
                "In May 2026 the internship became a pre-placement offer and a full-time role as Software Engineer: " +
                    "the same apps, the same ownership, bigger problems.",
                "Shipping taught me what side projects couldn't. A payment gateway's callback can arrive late, so " +
                    "sometimes the right answer is a calm confirmation screen. And an onboarding animation can go from " +
                    "3 MB to 1.1 MB, draw on its first frame and hold 120 Hz on a budget phone — if you take the " +
                    "designer's Lottie apart and rebuild it in Compose, matched to their frames pixel by pixel.",
            ),
            quote = "Motion design isn't only the designer's job. The developer decides whether an animation feels physical in your hand.",
            quoteSource = "From a 2026 post on the onboarding animation",
        ),
        ChapterText(
            PageSection.UnderTheUi, "2026", "Under the UI",
            listOf(
                "One morning our ANR rate jumped from 0.1% to 40% — on flagship phones. The cause was a third-party " +
                    "push SDK whose own threads were blocking each other. We shipped a workaround within hours, but the " +
                    "real fix depended on someone else's release schedule.",
                "So we built our own: Beacon, a Kotlin Multiplatform SDK where we know where every thread runs. " +
                    "Moving our apps over was mostly a find-and-replace. The Bluetooth stack that pairs a phone with a " +
                    "charger comes from the same instinct: own the layer that can freeze your app.",
            ),
            quote = "When a dependency can freeze your app and only someone else can fix it properly, it might be time to own that piece yourself.",
            quoteSource = "From a 2026 post on why we built Beacon",
        ),
        ChapterText(
            PageSection.WritingItDown, "2025 — 2026", "Writing it down",
            listOf(
                "I started writing on Medium in 2025 — DataStore on iOS, US_ASCII on Kotlin/Native, cinterop with " +
                    "Stripe — and kept posting the smaller lessons: api versus implementation, ViewModels versus " +
                    "callbacks, and removing SwiftKlib by writing my own .def files.",
                "When an SDK I depend on falls behind, I say so constructively and send what I can upstream: a " +
                    "write-up and video on making Razorpay work in single-Activity Compose apps, and Swift Package " +
                    "Manager support plus an Xcode 27 fix for Network International's iOS SDK.",
            ),
        ),
        ChapterText(
            PageSection.Now, "Today", "Busy learning and growing",
            listOf(
                "Lately I think in modules. I restructured our EV app into eight layers the build enforces, where no " +
                    "feature can depend on another; BookAMovie, my Spring Boot side project, is a modular monolith built " +
                    "the same way. In between: experiments like a modifier-based Liquid Glass for Compose Multiplatform on iOS.",
                "I've proposed a talk on cross-platform hardware in KMP: BLE, workers and native interop. If you're " +
                    "building something that needs the layers underneath to hold, I'd like to hear about it.",
            ),
            quote = "Sometimes the technical debt you created out of convenience becomes the best opportunity to level up.",
            quoteSource = "From a 2026 post",
        ),
    ),
    firstApps = listOf(
        Project("1.1", "Calculator", "2023", "The classic first app: a calculator in Kotlin with XML views.", "Kotlin · Views · repo",
            "https://github.com/SOUMEN-PAL/Calculator", Sketch.Calculator,
            creative = Creative(Res.drawable.project_calculator_light, Res.drawable.project_calculator_dark),
            screen = Screen(Res.drawable.project_calculator_screen_light, Res.drawable.project_calculator_screen_dark)),
        Project("1.2", "Country Quiz", "2023", "Pick a name, answer the flags, get a score.", "Kotlin · Views · repo",
            "https://github.com/SOUMEN-PAL/Country-Quiz-App", Sketch.Quiz,
            creative = Creative(Res.drawable.project_country_quiz_light, Res.drawable.project_country_quiz_dark),
            screen = Screen(Res.drawable.project_country_quiz_screen_light, Res.drawable.project_country_quiz_screen_dark)),
        Project("1.3", "Unit Converter", "Dec 2023", "My first app in Jetpack Compose.", "Kotlin · Compose · repo",
            "https://github.com/SOUMEN-PAL/Unit-Converter", Sketch.UnitConverter,
            creative = Creative(Res.drawable.project_unit_converter_light, Res.drawable.project_unit_converter_dark),
            screen = Screen(Res.drawable.project_unit_converter_screen_light, Res.drawable.project_unit_converter_screen_dark)),
    ),
    learningProjects = listOf(
        Project("2.1", "Tip Calculator", "Feb 2024", "Compose, Material 3 and MVVM — the first README where I explained my architecture.",
            "Compose · MVVM · repo", "https://github.com/SOUMEN-PAL/Tip-Calculator", Sketch.TipCalculator,
            creative = Creative(Res.drawable.project_tip_calculator_light, Res.drawable.project_tip_calculator_dark),
            screen = Screen(Res.drawable.project_tip_calculator_screen_light, Res.drawable.project_tip_calculator_screen_dark)),
        Project("2.2", "QUOTIFY", "Jun 2024", "Quotes that still load offline: Retrofit for the network, Room for the cache, StateFlow in between.",
            "Retrofit · Room · repo", "https://github.com/SOUMEN-PAL/QUOTIFY", Sketch.Quotes,
            creative = Creative(Res.drawable.project_quotify_light, Res.drawable.project_quotify_dark),
            screen = Screen(Res.drawable.project_quotify_screen_light, Res.drawable.project_quotify_screen_dark)),
        Project("2.3", "Veggito", "Sep 2024", "A farmer-to-consumer marketplace with a farmers' portal, cart and Google sign-in — our Smart India Hackathon 2024 entry.",
            "Kotlin · SIH 2024 · repo", "https://github.com/SOUMEN-PAL/Veggito", Sketch.Marketplace,
            creative = Creative(Res.drawable.project_veggito_light, Res.drawable.project_veggito_dark),
            screen = Screen(Res.drawable.project_veggito_screen_light, Res.drawable.project_veggito_screen_dark)),
        Project("2.4", "STOCK UP", "Oct 2024", "Search stocks across NYSE, BSE and NSE by symbol — built to handle every screen size and every error state.",
            "Compose · repo", "https://github.com/SOUMEN-PAL/STOCKUP", Sketch.Stocks,
            creative = Creative(Res.drawable.project_stock_up_light, Res.drawable.project_stock_up_dark),
            screen = Screen(Res.drawable.project_stock_up_screen_light, Res.drawable.project_stock_up_screen_dark)),
        Project("2.5", "ApyLock", "Nov 2024", "Locks the apps that pull you away. My most-starred repo, and a hard lesson in Android's accessibility service.",
            "Kotlin · Android · repo", "https://github.com/SOUMEN-PAL/ApyLock", Sketch.AppLock,
            creative = Creative(Res.drawable.project_apylock_light, Res.drawable.project_apylock_dark),
            screen = Screen(Res.drawable.project_apylock_screen_light, Res.drawable.project_apylock_screen_dark)),
    ),
    firstPr = Milestone(
        title = "Kiwix Android #4217",
        body = "Moved the Help screen to Jetpack Compose. Merged in February 2025, after the first attempt (#4174) was closed.",
        stamp = "Merged",
        stampDetail = "kiwix-android · Feb 2025",
        url = "https://github.com/kiwix/kiwix-android/pull/4217",
    ),
    featuredSdk = Sdk(
        part = "01",
        name = "Beacon SDK",
        wordmark = "Beacon",
        summary = "A Kotlin Multiplatform client for Beacon, our self-hosted messaging platform: push, live " +
            "notifications and in-app messages on Android and iOS. Its API mirrors OneSignal SDK 5, so " +
            "moving an app over is a search-and-replace.",
        tagline = "Push, live notifications and in-app messages for Android and iOS from one Kotlin " +
            "Multiplatform library.",
        targets = "Android · iOS",
        version = "1.2.2",
        since = "2026",
        install = "implementation(\"org.zynetic.beacon:beacon-core:1.2.2\")",
    ),
    otherSdks = listOf(
        Sdk(
            part = "02",
            name = "beacon-compose",
            wordmark = "beacon-compose",
            summary = "Compose Multiplatform UI for Beacon: renders in-app messages and the push-permission prompt.",
            targets = "Android · iOS",
            version = "1.2.2",
        ),
        Sdk(
            part = "03",
            name = "Beacon Web SDK",
            wordmark = "Beacon Web SDK",
            summary = "Dependency-free JavaScript and a service worker that bring Beacon push to the browser.",
            targets = "Web",
            version = "",
        ),
    ),
    ble = BleShowcase(
        title = "Talking to a charger over Bluetooth",
        intro = "The part I'm proudest of, designed and built from scratch during my internship: a Kotlin " +
            "Multiplatform BLE stack that finds EV chargers, pairs " +
            "with them and changes their settings from a phone. The logic is written once; the radios stay " +
            "native — Android's GATT stack and iOS CoreBluetooth behind one expect/actual transport.",
        layers = listOf(
            BleLayer("L5 · UI", listOf("Compose screens & sheets"), "Chooses icons, words and units."),
            BleLayer("L4 · State", listOf("ViewModels"), "One per screen and per settings sheet."),
            BleLayer("L3 · Domain", listOf("Repositories"), "Exceptions become Result values here."),
            BleLayer(
                "L2 · Protocol",
                listOf("Protocol client"),
                "One function per command. Owns the session; frames in, typed replies out.",
                highlight = true,
            ),
            BleLayer("L1 · Transport", listOf("Android · BluetoothGatt", "iOS · CoreBluetooth"), "expect/actual, one link for the whole app."),
        ),
        lifecycle = listOf(
            "Scan" to "nearby chargers",
            "Connect" to "20 s limit",
            "Prepare" to "discover · notify",
            "Handshake" to "open the session",
            "Verify" to "charger password",
            "Ready" to "commands allowed",
        ),
        commandLoop = "One command at a time: register the reply listener, write, wait for the reply (10 s), return a typed result.",
        failurePath = "Timeout, rejected write or a lost link: disconnect and reset — always, in a finally block — then rescan, or reconnect once automatically.",
        installerFlow = listOf(
            "Find the charger by serial number or QR code.",
            "Connect and verify the charger's password.",
            "Keep the session alive across every settings screen.",
            "Each sheet reads, edits and saves with a single write.",
            "After a save, reload only the value that changed.",
        ),
        customerFlow = listOf(
            "Scan for nearby chargers, or type a serial number.",
            "Wait a short settle window, then offer one charger or a list.",
            "Pair and verify — or reconnect a known charger automatically.",
            "Remember the charger for next time.",
            "Hand the live connection to the home screen.",
        ),
        notes = listOf(
            DesignNote(
                "One command in flight, on purpose",
                "The charger's protocol has no request IDs, and an error reply doesn't say which command failed. " +
                    "A mutex and a single reply slot are the only correct way to match replies; speed comes from " +
                    "keeping the link open and negotiating bigger packets instead.",
            ),
            DesignNote(
                "Listen before you write",
                "The reply listener is registered before each write and cleared with compare-and-set, which " +
                    "fixed fast replies arriving before anyone was listening.",
            ),
            DesignNote(
                "iOS off the main queue",
                "CoreBluetooth callbacks run on their own serial queue with atomic state. The main queue had been " +
                    "acting as a hidden lock; moving off it removed a data race, a deadlock and UI stutter during long reads.",
            ),
            DesignNote(
                "Old callbacks can't kill a new connection",
                "Every callback checks it belongs to the current session, and the live charger is derived from " +
                    "\"verified and connected\", so a dropped link never leaves a stale session behind.",
            ),
            DesignNote(
                "A protocol firewall",
                "Protocol types stay behind a mapping layer, so screens never see raw frames and a value the app " +
                    "doesn't recognise is never written back to the charger.",
            ),
        ),
    ),
    apps = listOf(
        ShippedApp(
            code = "B1",
            name = "Zynetic – EV Charging Network",
            shortName = "Zynetic EV Charging",
            company = "Zynetic",
            role = "Intern → Software Engineer",
            summary = "EV charging for drivers: find a charger, scan to charge, follow the session live, top up a wallet and manage RFID cards.",
            platforms = "Android · iOS",
            years = "2025–now",
            playStoreUrl = "https://play.google.com/store/apps/details?id=org.zynetic.zyneticae",
            appStoreUrl = "https://apps.apple.com/app/id6756704895",
            icon = Res.drawable.app_ev_icon,
            screens = listOf(
                Screenshot(Res.drawable.ev_screen_1, 405f / 720f),
                Screenshot(Res.drawable.ev_screen_2, 405f / 720f),
                Screenshot(Res.drawable.ev_screen_3, 405f / 720f),
                Screenshot(Res.drawable.ev_screen_4, 405f / 720f),
            ),
        ),
        ShippedApp(
            code = "B2",
            name = "Operations App",
            company = "Zynetic",
            role = "Intern → Software Engineer",
            summary = "Field app for Zynetic's engineers: assigned tasks, site assessments with dynamic forms, and site visits.",
            platforms = "Android · iOS",
            years = "2025–now",
            playStoreUrl = "https://play.google.com/store/apps/details?id=org.zynetic.engineerapp",
            icon = Res.drawable.app_ops_icon,
            screens = listOf(
                Screenshot(Res.drawable.ops_screen_1, 648f / 1440f),
                Screenshot(Res.drawable.ops_screen_2, 648f / 1440f),
                Screenshot(Res.drawable.ops_screen_3, 648f / 1440f),
            ),
        ),
        ShippedApp(
            code = "B3",
            name = "Z1 by Zynetic",
            company = "Zynetic",
            role = "Intern → Software Engineer",
            summary = "Companion app for Zynetic chargers, built on the BLE stack in Fig. 2: pair a charger, then set it up from your phone.",
            platforms = "Android · iOS",
            years = "2025–now",
            status = "In development",
        ),
    ),
    nowProjects = listOf(
        Project("7.1", "BookAMovie", "Aug 2026", "A multi-module Spring Boot backend with JWT sessions and role-based access.",
            "Java 17 · Spring Boot · repo", "https://github.com/SOUMEN-PAL/BookAMovie", Sketch.Backend),
        Project("7.2", "This website", "2026", "Compose Multiplatform compiled to Kotlin/Wasm. Flip \"Construction lines\" at the top to see how it's laid out.",
            "Compose · Kotlin/Wasm", null, isThisSite = true,
            creative = Creative(Res.drawable.project_this_website_light, Res.drawable.project_this_website_dark),
            screen = Screen(Res.drawable.project_this_website_screen_light, Res.drawable.project_this_website_screen_dark)),
        Project("7.3", "Habito", "2025",
            "A habit app that schedules goals with exact-alarm reminders, reports screen time from usage stats " +
                "and blocks distracting apps through an accessibility service. Designed in Figma; still being built.",
            "Compose · Firebase · repo", "https://github.com/SOUMEN-PAL/Habito",
            creative = Creative(Res.drawable.project_habito_light, Res.drawable.project_habito_dark),
            screen = Screen(Res.drawable.project_habito_screen_light, Res.drawable.project_habito_screen_dark)),
    ),
    writing = listOf(
        Entry(
            "Why you must use a singleton Preference DataStore in Kotlin Multiplatform (especially on iOS)",
            "Nov 2025",
            "https://medium.com/@soumenpal3241/why-you-must-use-a-singleton-preference-datastore-in-kotlin-multiplatform-especially-on-ios-aea23f2a0886",
        ),
        Entry(
            "Building a smart, adaptive, fully animated bottom bar for onboarding in Jetpack Compose",
            "Nov 2025",
            "https://medium.com/@soumenpal3241/building-a-smart-adaptive-fully-animated-bottom-bar-for-onboarding-in-jetpack-compose-2e34bf8407c3",
        ),
        Entry(
            "US_ASCII in Compose Multiplatform / Kotlin Multiplatform",
            "Nov 2025",
            "https://medium.com/@soumenpal3241/us-ascii-in-compose-multiplatform-kotlin-multiplatform-a5c45616dbed",
        ),
        Entry(
            "Changing status bar item colours in CMP / KMP",
            "Sep 2025",
            "https://medium.com/@soumenpal3241/changing-status-bar-items-color-in-cmp-kmp-2c867c536808",
        ),
        Entry(
            "Using native iOS SDKs in Kotlin/Compose Multiplatform: a cinterop walkthrough with Stripe",
            "Sep 2025",
            "https://medium.com/@soumenpal3241/using-native-ios-sdks-in-kotlin-compose-multiplatform-a-cinterop-walkthrough-with-stripe-a7bb5f23d53c",
        ),
    ),
    openSource = listOf(
        Entry(
            "Kiwix Android — moved the Help screen to Jetpack Compose (#4217)",
            "PR · MERGED",
            "https://github.com/kiwix/kiwix-android/pull/4217",
        ),
        Entry(
            "Network International iOS SDK — Swift Package Manager support (#110)",
            "PR · OPEN",
            "https://github.com/network-international/payment-sdk-ios/pull/110",
        ),
        Entry(
            "Network International iOS SDK — fix a UIScreen() crash on Xcode 27; Swift 5, iOS 15 (#108)",
            "PR · OPEN",
            "https://github.com/network-international/payment-sdk-ios/pull/108",
        ),
        Entry(
            "Razorpay Android sample — first-class Jetpack Compose and single-Activity support (#391)",
            "ISSUE",
            "https://github.com/razorpay/razorpay-android-sample-app/issues/391",
        ),
        Entry(
            "Razorpay iOS pod — raise the deployment target to iOS 15 for Xcode 27 (#306)",
            "ISSUE",
            "https://github.com/razorpay/razorpay-pod/issues/306",
        ),
        Entry("SOUMEN-PAL on GitHub — 65 public repositories", "GITHUB", "https://github.com/SOUMEN-PAL"),
    ),
    platforms = listOf("Android", "iOS", "Web · Kotlin/Wasm"),
)

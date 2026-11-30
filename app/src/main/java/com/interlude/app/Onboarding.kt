package com.interlude.app

/**
 * The first-run experience: which groups to suggest, the firmness presets, and the steps of the tour.
 * No Android code in here, so it is unit-tested. SetupFlow.kt and Tour.kt only draw these results.
 */
object Onboarding {
    /** What kind of app something is. Read from the app's own category, with a short list of well-known apps as backup. */
    enum class Kind { GAME, SOCIAL, VIDEO, OTHER }

    class AppLite(val pkg: String, val label: String, val kind: Kind)

    class Suggestion(val name: String, val apps: List<AppLite>)

    private val KNOWN_SOCIAL = setOf(
        "com.facebook.katana", "com.facebook.lite", "com.instagram.android", "com.instagram.lite", "com.instagram.barcelona",
        "com.twitter.android", "com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.snapchat.android",
        "com.reddit.frontpage", "com.pinterest", "com.tumblr", "com.bereal.ft"
    )
    private val KNOWN_VIDEO = setOf(
        "com.google.android.youtube", "com.netflix.mediaclient", "tv.twitch.android.app", "com.disney.disneyplus",
        "com.amazon.avod.thirdpartyclient", "com.hulu.plus", "com.hbo.hbonow"
    )

    /**
     * Groups to suggest from the apps on the phone: Social, Games and Video, in that order, each only if it has apps.
     * An app goes into one suggestion only (Social first, then Video, then Games), sorted by name. [own] is left out.
     */
    fun suggestions(apps: List<AppLite>, own: String): List<Suggestion> {
        val social = ArrayList<AppLite>()
        val video = ArrayList<AppLite>()
        val games = ArrayList<AppLite>()
        apps.distinctBy { it.pkg }.filter { it.pkg != own }.forEach { a ->
            when {
                a.kind == Kind.SOCIAL || a.pkg in KNOWN_SOCIAL -> social += a
                a.kind == Kind.VIDEO || a.pkg in KNOWN_VIDEO -> video += a
                a.kind == Kind.GAME -> games += a
            }
        }
        fun sorted(l: List<AppLite>) = l.sortedBy { it.label.lowercase() }
        return listOf(
            Suggestion("Social", sorted(social)),
            Suggestion("Games", sorted(games)),
            Suggestion("Video", sorted(video))
        ).filter { it.apps.isNotEmpty() }
    }

    /** How firm a new group is. The user must pick one: there is no default. All values can be changed later on the group's Rules page. */
    class Preset(val id: String, val label: String, val baseSec: Int, val perTaskSec: Int, val checkinMin: Int, val strict: Boolean) {
        /** "5s wait, check every 10 min" */
        val line: String
            get() = "${baseSec}s wait" +
                (if (checkinMin > 0) ", check every $checkinMin min" else "") +
                (if (strict) ", blocked when time runs out" else "")
    }

    val presets: List<Preset> = listOf(
        Preset("gentle", "Gentle", 5, 5, 10, false),
        Preset("firm", "Firm", 15, 10, 5, false),
        Preset("strict", "Strict", 20, 10, 5, true)
    )

    /**
     * One step of the tour. [tab] is the tab that should be showing. [target] names the part of the screen to highlight
     * (empty for none). [tapTab], if set, is the tab to open when the user taps the highlight (or Next).
     */
    class TourStep(val id: String, val tab: Int, val target: String, val text: String, val tapTab: Int? = null)

    /** Tabs, in order: 0 Dashboard, 1 Tasks, 2 Calendar, 3 Apps, 4 Settings. */
    val tour: List<TourStep> = listOf(
        TourStep("ring", 0, "ring", "This ring is your day. Filled is done, amber is adding waiting time."),
        TourStep("tasks", 0, "tab1", "Tap Tasks. Add routines that repeat, and important tasks with a start time and a deadline.", tapTab = 1),
        TourStep("calendar", 1, "tab2", "Tap Calendar. Your deadlines show as rings on the month.", tapTab = 2),
        TourStep("apps", 2, "tab3", "Tap Apps. Each group has its own wait, limit, reminder and sleep mode.", tapTab = 3),
        TourStep("settings", 3, "tab4", "Tap Settings. Your sleep hours, look and permissions live here.", tapTab = 4),
        TourStep("done", 4, "", "You're set. You can replay this tour any time from Settings.")
    )
}

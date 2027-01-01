package com.quangln.tv.core.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.concurrent.TimeUnit

data class FootballLeague(
    val slug: String,
    val displayName: String,
    val badge: String,
    val hasStandings: Boolean = true,
    val logoUrl: String = "",
    val darkLogoUrl: String = ""
)

data class FootballMatch(
    val id: String,
    val leagueSlug: String,
    val leagueName: String,
    val homeTeam: String,
    val homeShort: String,
    val homeLogo: String,
    val awayTeam: String,
    val awayShort: String,
    val awayLogo: String,
    val homeScore: String,
    val awayScore: String,
    val state: String,
    val clockLabel: String,
    val kickoffEpochMs: Long,
    val kickoffVnLabel: String,
    val suggestedChannelIds: List<String>
) {
    val isLive: Boolean get() = state == "in"
    val isFinished: Boolean get() = state == "post"
    val isScheduled: Boolean get() = state == "pre"
}

data class FootballStandingRow(
    val rank: Int,
    val teamName: String,
    val teamLogo: String,
    val played: String,
    val wins: String,
    val draws: String,
    val losses: String,
    val goalDiff: String,
    val points: String,
    val groupName: String = ""
)

object FootballRepository {
    private const val PRIMARY_HOST = "https://site.web.api.espn.com"
    private const val FALLBACK_HOST = "https://site.api.espn.com"
    private const val BROWSER_USER_AGENT =
        "Mozilla/5.0 (Linux; Android 13) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/131.0.0.0 Mobile Safari/537.36"

    private val vnZone: ZoneId = ZoneId.of("Asia/Ho_Chi_Minh")
    private val vnDateTimeFmt: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm • dd/MM")
    private val minuteOnlyIsoRegex = Regex("""T(\d{2}:\d{2})Z$""")
    private val seasonYearPrefixRegex = Regex("""^\d{4}(?:-\d{2,4})?-""")

    private val client = OkHttpClient.Builder()
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private fun espnLeagueLogo(id: Int, dark: Boolean = false): String =
        if (dark) "https://a.espncdn.com/i/leaguelogos/soccer/500-dark/$id.png"
        else "https://a.espncdn.com/i/leaguelogos/soccer/500/$id.png"

    private fun leagueWithLogo(
        slug: String,
        displayName: String,
        badge: String,
        espnId: Int,
        hasStandings: Boolean = true
    ): FootballLeague = FootballLeague(
        slug = slug,
        displayName = displayName,
        badge = badge,
        hasStandings = hasStandings,
        logoUrl = espnLeagueLogo(espnId, dark = false),
        darkLogoUrl = espnLeagueLogo(espnId, dark = true)
    )

    val supportedLeagues: List<FootballLeague> = listOf(
        FootballLeague("live", "Hôm nay & Hot", "LIVE", hasStandings = false),
        leagueWithLogo("eng.1", "Ngoại hạng Anh", "EPL", 23),
        leagueWithLogo("uefa.champions", "Cúp C1 (UCL)", "UCL", 2),
        leagueWithLogo("esp.1", "La Liga", "ESP", 15),
        leagueWithLogo("ita.1", "Serie A", "ITA", 12),
        leagueWithLogo("ger.1", "Bundesliga", "GER", 10),
        leagueWithLogo("fra.1", "Ligue 1", "FRA", 9),
        leagueWithLogo("uefa.europa", "Cúp C2 (Europa)", "UEL", 2310),
        leagueWithLogo("uefa.europa.conf", "Cúp C3", "UECL", 20296),
        leagueWithLogo("aff.championship", "ASEAN / Tuyển VN", "VN", 2261),
        leagueWithLogo("afc.champions", "AFC C1 Châu Á", "ACL", 2200),
        leagueWithLogo("afc.asian.cup", "AFC Asian Cup", "AFC", 2243),
        leagueWithLogo("ksa.1", "Saudi Pro League", "KSA", 2488),
        leagueWithLogo("usa.1", "MLS (Mỹ)", "MLS", 19),
        leagueWithLogo("eng.fa", "FA Cup", "FA", 40, hasStandings = false),
        leagueWithLogo("fifa.world", "World Cup", "WC", 4)
    )

    fun findLeagueBySlug(slug: String): FootballLeague? {
        val clean = slug.trim()
        if (clean.isEmpty()) return null
        return supportedLeagues.firstOrNull { it.slug.equals(clean, ignoreCase = true) }
    }

    private val multiLiveSlugs = listOf(
        "eng.1", "uefa.champions", "esp.1", "ita.1", "ger.1", "fra.1", "aff.championship"
    )

    private fun executeGetJson(pathAndQuery: String): JSONObject {
        val hosts = listOf(PRIMARY_HOST, FALLBACK_HOST)
        var lastError: Throwable? = null
        for (host in hosts) {
            val url = host + pathAndQuery
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", BROWSER_USER_AGENT)
                .header("Accept", "application/json, text/plain, */*")
                .build()
            val attempt = runCatching {
                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) error("HTTP ${resp.code}")
                    val body = resp.body?.string() ?: error("Empty response")
                    JSONObject(body)
                }
            }
            if (attempt.isSuccess) return attempt.getOrThrow()
            lastError = attempt.exceptionOrNull()
        }
        throw (lastError ?: IllegalStateException("Không kết nối được máy chủ bóng đá"))
    }

    suspend fun fetchMatchesForLeague(league: FootballLeague): Result<List<FootballMatch>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val combined = if (league.slug == "live") {
                    val slugResults = coroutineScope {
                        val deferredSlugs = multiLiveSlugs.map { slug ->
                            val lg = supportedLeagues.firstOrNull { it.slug == slug }
                                ?: FootballLeague(slug, slug.uppercase(Locale.US), slug)
                            async { runCatching { fetchSingleScoreboard(lg) } }
                        }
                        val deferredAll = async { runCatching { fetchGlobalTodayScoreboard(limit = 20) } }
                        deferredSlugs.awaitAll() + deferredAll.await()
                    }
                    val successes = slugResults.filter { it.isSuccess }
                    if (successes.isEmpty()) {
                        val firstErr = slugResults.firstNotNullOfOrNull { it.exceptionOrNull() }
                        throw (firstErr ?: IllegalStateException("Không tải được dữ liệu trận đấu"))
                    }
                    successes.flatMap { it.getOrDefault(emptyList()) }
                        .distinctBy { it.id }
                } else {
                    fetchLeagueWithUpcoming(league)
                }

                combined.sortedWith(
                    compareBy<FootballMatch>(
                        {
                            when {
                                it.isLive -> 0
                                it.isScheduled -> 1
                                else -> 2
                            }
                        },
                        { if (it.isFinished) -it.kickoffEpochMs else it.kickoffEpochMs }
                    )
                )
            }
        }

    suspend fun fetchStandings(leagueSlug: String): Result<List<FootballStandingRow>> =
        withContext(Dispatchers.IO) {
            runCatching {
                val targetSlug = supportedLeagues
                    .firstOrNull { it.slug == leagueSlug && it.hasStandings }?.slug
                    ?: "eng.1"
                val root = executeGetJson("/apis/v2/sports/soccer/$targetSlug/standings")
                val rows = mutableListOf<FootballStandingRow>()

                val children = root.optJSONArray("children")
                if (children != null && children.length() > 0) {
                    val multiGroup = children.length() > 1
                    for (gIdx in 0 until children.length()) {
                        val groupObj = children.optJSONObject(gIdx) ?: continue
                        val gName = if (multiGroup) groupObj.optString("name").trim() else ""
                        val entries = groupObj.optJSONObject("standings")?.optJSONArray("entries") ?: continue
                        parseStandingEntries(entries, gName, rows)
                    }
                }

                if (rows.isEmpty()) {
                    val rootEntries = root.optJSONObject("standings")?.optJSONArray("entries")
                    if (rootEntries != null) {
                        parseStandingEntries(rootEntries, "", rows)
                    }
                }

                rows
            }
        }

    private fun parseStandingEntries(
        entries: org.json.JSONArray,
        groupName: String,
        out: MutableList<FootballStandingRow>
    ) {
        for (i in 0 until entries.length()) {
            val entry = entries.optJSONObject(i) ?: continue
            val team = entry.optJSONObject("team") ?: continue
            val teamName = team.optString("displayName").ifBlank { team.optString("name", "CLB") }
            val logos = team.optJSONArray("logos")
            val teamLogo = if (logos != null && logos.length() > 0) {
                logos.optJSONObject(0)?.optString("href").orEmpty()
            } else {
                ""
            }
            val statsArr = entry.optJSONArray("stats")
            val statMap = HashMap<String, String>()
            if (statsArr != null) {
                for (sIdx in 0 until statsArr.length()) {
                    val st = statsArr.optJSONObject(sIdx) ?: continue
                    val key = st.optString("name")
                    if (key.isNotBlank()) {
                        statMap[key] = st.optString("displayValue")
                    }
                }
            }
            out.add(
                FootballStandingRow(
                    rank = statMap["rank"]?.toIntOrNull() ?: (i + 1),
                    teamName = teamName,
                    teamLogo = teamLogo,
                    played = statMap["gamesPlayed"] ?: "0",
                    wins = statMap["wins"] ?: "0",
                    draws = statMap["ties"] ?: "0",
                    losses = statMap["losses"] ?: "0",
                    goalDiff = statMap["pointDifferential"] ?: "0",
                    points = statMap["points"] ?: "0",
                    groupName = groupName
                )
            )
        }
    }

    private suspend fun fetchLeagueWithUpcoming(league: FootballLeague): List<FootballMatch> {
        val basePath = "/apis/site/v2/sports/soccer/${league.slug}/scoreboard"
        val baseRoot = executeGetJson(basePath)
        val baseMatches = parseScoreboardEvents(baseRoot, league.slug, league.displayName)

        if (baseMatches.size >= 6) return baseMatches

        val baseDayCompact = baseRoot.optJSONObject("day")?.optString("date")
            ?.replace("-", "")
            ?.take(8)
            .orEmpty()
        val todayVnCompact = LocalDate.now(vnZone).format(DateTimeFormatter.BASIC_ISO_DATE)

        val calArr = baseRoot.optJSONArray("leagues")
            ?.optJSONObject(0)
            ?.optJSONArray("calendar")
        val extraDates = if (calArr != null) {
            buildList {
                for (i in 0 until calArr.length()) {
                    val raw = calArr.optString(i)
                    if (raw.length >= 10 && raw[4] == '-' && raw[7] == '-') {
                        val compact = raw.substring(0, 10).replace("-", "")
                        if (compact >= todayVnCompact && compact != baseDayCompact && compact !in this) {
                            add(compact)
                            if (size >= 3) break
                        }
                    }
                }
            }
        } else {
            emptyList()
        }

        if (extraDates.isEmpty()) return baseMatches

        val extraLists = coroutineScope {
            extraDates.map { dt ->
                async {
                    runCatching {
                        val root = executeGetJson("$basePath?dates=$dt")
                        parseScoreboardEvents(root, league.slug, league.displayName)
                    }.getOrDefault(emptyList())
                }
            }.awaitAll()
        }

        return (baseMatches + extraLists.flatten()).distinctBy { it.id }
    }

    private fun fetchSingleScoreboard(league: FootballLeague): List<FootballMatch> {
        val root = executeGetJson("/apis/site/v2/sports/soccer/${league.slug}/scoreboard")
        return parseScoreboardEvents(root, league.slug, league.displayName)
    }

    private fun fetchGlobalTodayScoreboard(limit: Int = 20): List<FootballMatch> {
        val root = executeGetJson("/apis/site/v2/sports/soccer/all/scoreboard")
        return parseScoreboardEvents(root, "all", "", maxItems = limit)
    }

    private fun parseScoreboardEvents(
        root: JSONObject,
        leagueSlug: String,
        leagueName: String,
        maxItems: Int = Int.MAX_VALUE
    ): List<FootballMatch> {
        val events = root.optJSONArray("events") ?: return emptyList()
        val suggested = suggestedChannelsForLeague(leagueSlug)
        val cap = minOf(events.length(), maxItems)

        return buildList {
            for (i in 0 until cap) {
                val ev = events.optJSONObject(i) ?: continue
                val compArr = ev.optJSONArray("competitions") ?: continue
                if (compArr.length() == 0) continue
                val comp = compArr.optJSONObject(0) ?: continue
                val competitors = comp.optJSONArray("competitors") ?: continue
                if (competitors.length() < 2) continue

                var homeObj: JSONObject? = null
                var awayObj: JSONObject? = null
                for (cIdx in 0 until competitors.length()) {
                    val c = competitors.optJSONObject(cIdx) ?: continue
                    when (c.optString("homeAway")) {
                        "home" -> homeObj = c
                        "away" -> awayObj = c
                    }
                }
                val home = homeObj ?: competitors.getJSONObject(0)
                val away = awayObj ?: competitors.getJSONObject(1)

                val homeTeamObj = home.optJSONObject("team")
                val awayTeamObj = away.optJSONObject("team")

                val statusObj = ev.optJSONObject("status")
                val typeObj = statusObj?.optJSONObject("type")
                val state = typeObj?.optString("state", "pre").orEmpty().ifBlank { "pre" }
                val displayClock = statusObj?.optString("displayClock").orEmpty()
                val shortDetail = typeObj?.optString("shortDetail").orEmpty()

                val rawDate = ev.optString("date")
                val kickoffMs = parseIsoDateMillis(rawDate)
                val vnKickoff = formatVnDateTime(kickoffMs)
                val clockLabel = when (state) {
                    "in" -> displayClock.ifBlank { shortDetail.ifBlank { "LIVE" } }
                    "post" -> "FT"
                    else -> vnKickoff
                }

                val resolvedLeagueName = leagueName.ifBlank {
                    formatSeasonLeagueName(ev.optJSONObject("season")?.optString("slug").orEmpty())
                }

                add(
                    FootballMatch(
                        id = ev.optString("id", "${leagueSlug}_$i"),
                        leagueSlug = leagueSlug,
                        leagueName = resolvedLeagueName,
                        homeTeam = homeTeamObj?.optString("displayName").orEmpty().ifBlank { "Đội nhà" },
                        homeShort = homeTeamObj?.optString("abbreviation").orEmpty().ifBlank { "HOME" },
                        homeLogo = homeTeamObj?.optString("logo").orEmpty(),
                        awayTeam = awayTeamObj?.optString("displayName").orEmpty().ifBlank { "Đội khách" },
                        awayShort = awayTeamObj?.optString("abbreviation").orEmpty().ifBlank { "AWAY" },
                        awayLogo = awayTeamObj?.optString("logo").orEmpty(),
                        homeScore = home.optString("score", "0"),
                        awayScore = away.optString("score", "0"),
                        state = state,
                        clockLabel = clockLabel,
                        kickoffEpochMs = kickoffMs,
                        kickoffVnLabel = vnKickoff,
                        suggestedChannelIds = suggested
                    )
                )
            }
        }
    }

    private fun formatSeasonLeagueName(seasonSlug: String): String {
        val cleaned = seasonSlug.trim().replace(seasonYearPrefixRegex, "")
        if (cleaned.isBlank() || cleaned == "regular-season") return "Bóng đá Quốc tế"
        return cleaned.split("-")
            .filter { it.isNotBlank() }
            .joinToString(" ") { part ->
                part.replaceFirstChar { ch ->
                    if (ch.isLowerCase()) ch.titlecase(Locale.US) else ch.toString()
                }
            }
            .ifBlank { "Bóng đá Quốc tế" }
    }

    private fun parseIsoDateMillis(raw: String): Long {
        if (raw.isBlank()) return System.currentTimeMillis()
        val normalized = raw.trim().replace(minuteOnlyIsoRegex, "T$1:00Z")
        return runCatching { Instant.parse(normalized).toEpochMilli() }
            .getOrElse { System.currentTimeMillis() }
    }

    private fun formatVnDateTime(epochMs: Long): String = runCatching {
        Instant.ofEpochMilli(epochMs).atZone(vnZone).format(vnDateTimeFmt)
    }.getOrDefault("Sắp diễn ra")

    private fun suggestedChannelsForLeague(slug: String): List<String> = when {
        slug == "aff.championship" || slug.startsWith("afc.") -> listOf(
            "vtv5", "htvsport", "vtv2", "vtv10", "fifaplus"
        )
        slug == "eng.1" || slug == "esp.1" || slug == "fra.1" -> listOf(
            "beinsportsxtra1080p", "beinsportsenglish1576p", "cbsgolazo", "likegeckochrome156000safari5", "fifaplus"
        )
        slug == "ita.1" || slug.startsWith("uefa.") -> listOf(
            "cbsgolazo", "beinsportsxtra1080p", "likegeckochrome156000safari5", "likegeckochrome149000safari5", "fifaplus"
        )
        slug == "ger.1" -> listOf(
            "likegeckochrome156000safari5", "likegeckochrome149000safari5", "beinsportsxtra1080p", "cbsgolazo"
        )
        else -> listOf("fifaplus", "beinsportsxtra1080p", "cbsgolazo", "htvsport", "vtv5")
    }
}

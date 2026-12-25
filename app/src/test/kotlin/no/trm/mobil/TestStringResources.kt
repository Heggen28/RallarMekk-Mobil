package no.trm.mobil

import no.trm.mobil.player.AutoMenuStrings
import no.trm.mobil.player.QuickTileStrings
import org.w3c.dom.Element
import java.io.File
import java.util.Locale
import javax.xml.parsers.DocumentBuilderFactory

/**
 * Pure-JVM Android string resource loader for unit tests (no Robolectric or Android stubs).
 * Parses app/src/main/res/values/strings.xml (English) and values-nb/strings.xml (Norwegian Bokmål).
 */
object TestStringResources {

    private data class ParsedResources(
        val strings: Map<String, String>,
        val plurals: Map<String, Map<String, String>>
    )

    private val enResources: ParsedResources by lazy { parseXmlFile(resolveStringsXml("en")) }
    private val nbResources: ParsedResources by lazy { parseXmlFile(resolveStringsXml("nb")) }

    /**
     * Resolves values/strings.xml ("en") or values-nb/strings.xml ("nb") cleanly
     * whether the working directory is the repository root or the app/ module directory.
     */
    fun resolveStringsXml(locale: String): File {
        val folder = if (isNorwegian(locale)) "values-nb" else "values"
        val relativeFromApp = "src/main/res/$folder/strings.xml"
        val relativeFromRoot = "app/$relativeFromApp"

        val candidates = mutableListOf<File>()
        val cwd = File(System.getProperty("user.dir") ?: ".").absoluteFile
        var dir: File? = cwd
        repeat(4) {
            if (dir != null) {
                candidates.add(File(dir, relativeFromApp))
                candidates.add(File(dir, relativeFromRoot))
                dir = dir!!.parentFile
            }
        }
        return candidates.firstOrNull { it.isFile }
            ?: error("Could not locate $relativeFromRoot from working directory: ${cwd.path}")
    }

    fun getString(locale: String, key: String, vararg args: Any): String {
        val raw = resourcesFor(locale).strings[key]
            ?: error("Missing <string name=\"$key\"> for locale '$locale'")
        val unescaped = unescapeAndroidXml(raw)
        return if (args.isEmpty()) unescaped else String.format(Locale.US, unescaped, *args)
    }

    fun getQuantityString(locale: String, key: String, quantity: Int, vararg args: Any): String {
        val forms = resourcesFor(locale).plurals[key]
            ?: error("Missing <plurals name=\"$key\"> for locale '$locale'")
        val quantityKey = if (quantity == 1) "one" else "other"
        val raw = forms[quantityKey] ?: forms["other"]
            ?: error("Missing quantity '$quantityKey' in <plurals name=\"$key\"> for locale '$locale'")
        val unescaped = unescapeAndroidXml(raw)
        return if (args.isEmpty()) unescaped else String.format(Locale.US, unescaped, *args)
    }

    fun enAutoMenuStrings(): AutoMenuStrings = buildAutoMenuStrings("en")

    fun nbAutoMenuStrings(): AutoMenuStrings = buildAutoMenuStrings("nb")

    fun enQuickTileStrings(): QuickTileStrings = buildQuickTileStrings("en")

    fun nbQuickTileStrings(): QuickTileStrings = buildQuickTileStrings("nb")

    /**
     * Unescapes Android XML string escapes (\', \", \n, \t, \\, \@, \?) in a single pass.
     */
    fun unescapeAndroidXml(raw: String): String {
        if (!raw.contains('\\')) return raw
        val sb = StringBuilder(raw.length)
        var i = 0
        while (i < raw.length) {
            val ch = raw[i]
            if (ch == '\\' && i + 1 < raw.length) {
                when (val next = raw[i + 1]) {
                    '\'' -> { sb.append('\''); i += 2 }
                    '"' -> { sb.append('"'); i += 2 }
                    'n' -> { sb.append('\n'); i += 2 }
                    't' -> { sb.append('\t'); i += 2 }
                    '\\' -> { sb.append('\\'); i += 2 }
                    '@' -> { sb.append('@'); i += 2 }
                    '?' -> { sb.append('?'); i += 2 }
                    else -> { sb.append(ch).append(next); i += 2 }
                }
            } else {
                sb.append(ch)
                i++
            }
        }
        return sb.toString()
    }

    private fun isNorwegian(locale: String): Boolean {
        val low = locale.trim().lowercase(Locale.ROOT)
        return low == "nb" || low.startsWith("nb-") || low.startsWith("nb_") ||
            low == "no" || low.startsWith("no-") || low.startsWith("no_")
    }

    private fun resourcesFor(locale: String): ParsedResources =
        if (isNorwegian(locale)) nbResources else enResources

    private fun parseXmlFile(file: File): ParsedResources {
        val factory = DocumentBuilderFactory.newInstance()
        factory.isNamespaceAware = false
        val doc = factory.newDocumentBuilder().parse(file)
        doc.documentElement.normalize()

        val strings = LinkedHashMap<String, String>()
        val stringNodes = doc.getElementsByTagName("string")
        for (i in 0 until stringNodes.length) {
            val el = stringNodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            if (name.isNotBlank()) {
                strings[name] = el.textContent ?: ""
            }
        }

        val plurals = LinkedHashMap<String, Map<String, String>>()
        val pluralNodes = doc.getElementsByTagName("plurals")
        for (i in 0 until pluralNodes.length) {
            val el = pluralNodes.item(i) as? Element ?: continue
            val name = el.getAttribute("name")
            if (name.isBlank()) continue
            val items = LinkedHashMap<String, String>()
            val itemNodes = el.getElementsByTagName("item")
            for (j in 0 until itemNodes.length) {
                val itemEl = itemNodes.item(j) as? Element ?: continue
                val qty = itemEl.getAttribute("quantity")
                if (qty.isNotBlank()) {
                    items[qty] = itemEl.textContent ?: ""
                }
            }
            plurals[name] = items
        }

        return ParsedResources(strings = strings, plurals = plurals)
    }

    private fun buildAutoMenuStrings(locale: String): AutoMenuStrings = AutoMenuStrings(
        tabTiles = getString(locale, "auto_tab_tiles"),
        tabStorytelSub = getString(locale, "auto_tab_storytel_sub"),
        tabNrkSub = getString(locale, "auto_tab_nrk_sub"),
        tabRpSub = getString(locale, "auto_tab_rp_sub"),
        library = getString(locale, "auto_library"),
        localLibrary = getString(locale, "auto_local_library"),
        localLibrarySub = getString(locale, "auto_local_library_sub"),
        localMusic = getString(locale, "auto_local_music"),
        tileLocalMusicSub = getString(locale, "auto_tile_local_music_sub"),
        tileLibrarySub = getString(locale, "auto_tile_library_sub"),
        tileStorytelSub = getString(locale, "auto_tile_storytel_sub"),
        tileStorytelNext = getString(locale, "auto_tile_storytel_next"),
        notStarted = getString(locale, "auto_not_started"),
        tilePocketNext = getString(locale, "auto_tile_pocket_next"),
        upNextPocket = getString(locale, "auto_up_next_pocket"),
        subscriptions = getString(locale, "auto_subscriptions"),
        subscription = getString(locale, "auto_subscription"),
        allYourPodcasts = getString(locale, "auto_all_your_podcasts"),
        nrkPodcasts = getString(locale, "auto_nrk_podcasts"),
        tileNrkPodsSub = getString(locale, "auto_tile_nrk_pods_sub"),
        nrkLive = getString(locale, "auto_nrk_live"),
        nrkEpisode = getString(locale, "auto_nrk_episode"),
        liveChannels = getString(locale, "auto_live_channels"),
        live = getString(locale, "auto_live"),
        favourites = getString(locale, "auto_favourites"),
        favourite = getString(locale, "auto_favourite"),
        tileFavouritesSub = getString(locale, "auto_tile_favourites_sub"),
        tidalLibrary = getString(locale, "auto_tidal_library"),
        latestAlbums = getString(locale, "auto_latest_albums"),
        recentlyAddedLibrary = getString(locale, "auto_recently_added_library"),
        recentlyPlayed = getString(locale, "auto_recently_played"),
        tileHistorySub = getString(locale, "auto_tile_history_sub"),
        formatTileHistoryLast = { title -> getString(locale, "auto_tile_history_last", title) },
        groupFavouritesAndSeries = getString(locale, "auto_group_favourites_and_series"),
        exploreNrk = getString(locale, "auto_explore_nrk"),
        groupExploreCategories = getString(locale, "auto_group_explore_categories"),
        groupLast10Books = getString(locale, "auto_group_last_10_books"),
        forYou = getString(locale, "auto_for_you"),
        stForYouAdult = getString(locale, "auto_st_for_you_adult"),
        stForYouAdultSub = getString(locale, "auto_st_for_you_adult_sub"),
        stForYouYouth = getString(locale, "auto_st_for_you_youth"),
        stForYouYouthSub = getString(locale, "auto_st_for_you_youth_sub"),
        stForYouKids = getString(locale, "auto_st_for_you_kids"),
        stForYouKidsSub = getString(locale, "auto_st_for_you_kids_sub"),
        stYouthLists = getString(locale, "auto_st_youth_lists"),
        stPopularYouthBooks = getString(locale, "auto_st_popular_youth_books"),
        stForKids = getString(locale, "auto_st_for_kids"),
        stMoreKidsLists = getString(locale, "auto_st_more_kids_lists"),
        inProgress = getString(locale, "auto_in_progress"),
        newEpisodes = getString(locale, "auto_new_episodes"),
        explore = getString(locale, "auto_explore"),
        localHifiAlbums = getString(locale, "auto_local_hifi_albums"),
        lyrionFavouriteSpace = getString(locale, "auto_lyrion_favourite_space"),
        lyrionFavourite = getString(locale, "auto_lyrion_favourite"),
        resumePlayback = getString(locale, "auto_resume_playback"),
        groupPickUp = getString(locale, "auto_group_pick_up"),
        groupRecentlyPlayedPhone = getString(locale, "auto_group_recently_played_phone"),
        streamingService = getString(locale, "auto_streaming_service"),
        localAlbums = getString(locale, "auto_local_albums"),
        folder = getString(locale, "auto_folder"),
        rpGroup = getString(locale, "auto_rp_group"),
        rpMainSub = getString(locale, "auto_rp_main_sub"),
        rpMellowSub = getString(locale, "auto_rp_mellow_sub"),
        rpRockSub = getString(locale, "auto_rp_rock_sub"),
        rpGlobalSub = getString(locale, "auto_rp_global_sub"),
        rpBeyondSub = getString(locale, "auto_rp_beyond_sub"),
        rpSerenitySub = getString(locale, "auto_rp_serenity_sub"),
        rpVelvetSub = getString(locale, "auto_rp_velvet_sub"),
        rpParaSoulSub = getString(locale, "auto_rp_parasoul_sub"),
        rpKfatSub = getString(locale, "auto_rp_kfat_sub"),
        rp2050Sub = getString(locale, "auto_rp_2050_sub"),
        rpFlacInteractive = getString(locale, "auto_rp_flac_interactive"),
        moreLocalAlbums = getString(locale, "auto_more_local_albums"),
        showAllRecentlyAdded = getString(locale, "auto_show_all_recently_added"),
        recentlyAddedLocal = getString(locale, "auto_recently_added_local"),
        latestLocalHifiAlbums = getString(locale, "auto_latest_local_hifi_albums"),
        artistsAz = getString(locale, "auto_artists_az"),
        albumArtistsByLetter = getString(locale, "auto_album_artists_by_letter"),
        albumsAz = getString(locale, "auto_albums_az"),
        localAlbumsByLetter = getString(locale, "auto_local_albums_by_letter"),
        moreInTidal = getString(locale, "auto_more_in_tidal"),
        moreInTidalSub = getString(locale, "auto_more_in_tidal_sub"),
        localAlbumArtist = getString(locale, "auto_local_album_artist"),
        recentRootTitle = getString(locale, "auto_recent_root_title"),
        resumePodcast = getString(locale, "auto_resume_podcast"),
        pcSelectAccountTitle = getString(locale, "auto_pc_select_account_title"),
        pcSelectAccountSub = getString(locale, "auto_pc_select_account_sub"),
        playLatestEpisode = getString(locale, "auto_play_latest_episode"),
        episodes = getString(locale, "auto_episodes"),
        series = getString(locale, "auto_series"),
        formatRemainingHm = { h, m -> getString(locale, "auto_remaining_hm", h, m) },
        formatRemainingM = { m -> getString(locale, "auto_remaining_m", m) },
        remainingLt1m = getString(locale, "auto_remaining_lt_1m"),
        formatLatestAlbumsCount = { n -> getQuantityString(locale, "auto_latest_albums_count", n, n) },
        formatArtistCount = { n -> getQuantityString(locale, "auto_artist_count", n, n) },
        formatAlbumCount = { n -> getQuantityString(locale, "auto_album_count", n, n) }
    )

    private fun buildQuickTileStrings(locale: String): QuickTileStrings = QuickTileStrings(
        setupRequired = getString(locale, "playersvc_tile_setup_required"),
        remoteOnly = getString(locale, "playersvc_tile_remote_only"),
        playingOnPhone = getString(locale, "playersvc_tile_playing_on_phone"),
        connecting = getString(locale, "playersvc_tile_connecting"),
        paused = getString(locale, "playersvc_tile_paused"),
        pausedWithTitleFormat = getString(locale, "playersvc_tile_paused_with_title"),
        tapToRetry = getString(locale, "playersvc_tile_tap_to_retry"),
        tapToPlay = getString(locale, "playersvc_tile_tap_to_play")
    )
}

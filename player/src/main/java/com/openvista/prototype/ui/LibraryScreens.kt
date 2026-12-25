package com.openvista.prototype.ui

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup
import android.widget.LinearLayout
import androidx.media3.common.util.UnstableApi
import com.openvista.prototype.LibraryRoute
import com.openvista.prototype.OpenVistaActivity
import com.openvista.prototype.R
import com.openvista.prototype.ambient.CountryResolver
import com.openvista.prototype.ambient.SourceMapView
import com.openvista.prototype.library.Availability
import com.openvista.prototype.library.LibraryItem
import com.openvista.prototype.library.MediaFamily
import com.openvista.prototype.library.SavedPlaylist
import com.openvista.sources.StreamKind
import com.openvista.sources.UserSourceParser
import java.util.TimeZone
import java.util.UUID

@UnstableApi
class LibraryScreens(private val host: OpenVistaActivity) {
    private val ui get() = host.ui
    /** Tag of the view that should take focus when a page opens without a remembered target. */
    var preferredFocus: String? = null
        private set
    private val store get() = host.store
    private fun s(id: Int) = host.getString(id)
    private var search = ""
    private var country = ""
    private var city = ""
    private var category = ""
    private var favoriteOnly = false
    private var availableOnly = false

    fun saveState(state: Bundle) {
        state.putString("filterSearch", search); state.putString("filterCountry", country)
        state.putString("filterCity", city); state.putString("filterCategory", category)
        state.putBoolean("filterFavorite", favoriteOnly); state.putBoolean("filterAvailable", availableOnly)
    }

    fun restoreState(state: Bundle?) {
        if (state == null) return
        search = state.getString("filterSearch").orEmpty().take(100)
        country = state.getString("filterCountry").orEmpty().take(100)
        city = state.getString("filterCity").orEmpty().take(100)
        category = state.getString("filterCategory").orEmpty().take(100)
        favoriteOnly = state.getBoolean("filterFavorite"); availableOnly = state.getBoolean("filterAvailable")
    }

    fun onboarding(body: LinearLayout, revisit: Boolean) {
        body.addView(ui.heading(s(R.string.onboarding_title)))
        body.addView(ui.description(s(R.string.onboarding_body)))
        if (!revisit) {
            ui.button(body, s(R.string.get_started), "get_started") {
                host.mutate { store.saveSettings(store.settings().copy(onboardingComplete = true)) }
                host.open(LibraryRoute("setup"))
            }
            ui.button(body, s(R.string.skip), "skip") {
                host.mutate { store.saveSettings(store.settings().copy(onboardingComplete = true)) }
                host.open(LibraryRoute("home"))
            }
        } else {
            body.addView(ui.heading(s(R.string.setup_sources)))
            sourceActions(body, emptyList())
            body.addView(ui.heading(s(R.string.setup_weather)))
            ui.button(body, s(R.string.weather_context)) { host.open(LibraryRoute("weather_settings")) }
            ui.button(body, s(R.string.setup_done)) { host.open(LibraryRoute("home")) }
        }
    }

    fun library(body: LinearLayout, route: LibraryRoute) {
        val favorites = route.page == "favorites"
        val family = if (route.page == "videos") MediaFamily.VIDEOS else MediaFamily.CAMERAS
        body.addView(ui.heading(s(if (favorites) R.string.favorites else if (family == MediaFamily.CAMERAS) R.string.cameras else R.string.my_videos)))
        if (favorites) {
            var hasNext = false
            val offset = route.offset
            listOf(MediaFamily.CAMERAS, MediaFamily.VIDEOS).forEach { section ->
                body.addView(ui.caps(s(if (section == MediaFamily.CAMERAS) R.string.cameras else R.string.my_videos)).apply {
                    setPadding(ui.dp(2), ui.dp(12), ui.dp(2), ui.dp(5))
                })
                val items = store.items().filter { it.family == section && it.favorite }
                if (items.isEmpty()) body.addView(ui.description(s(R.string.favorite_empty)))
                else items.drop(offset).take(PAGE_SIZE).forEach { item -> sourceRow(body, item) }
                hasNext = hasNext || items.size > offset + PAGE_SIZE
            }
            if (offset > 0) ui.button(body, s(R.string.previous_page)) { host.open(route.copy(offset = (offset - PAGE_SIZE).coerceAtLeast(0))) }
            if (hasNext) ui.button(body, s(R.string.next_page)) { host.open(route.copy(offset = offset + PAGE_SIZE)) }
            return
        }
        val all = store.items().filter { it.family == family }
        preferredFocus = null
        // Saved cameras get a two-pane browser: the list scrolls on the left while the focused camera
        // previews on the right (issue #33). Everything else keeps the single scrolling column.
        val browser = family == MediaFamily.CAMERAS && all.isNotEmpty()
        val list = if (browser) ui.column() else body
        if (family == MediaFamily.CAMERAS) { if (all.isEmpty()) sourceActions(body, emptyList()) } else {
            val actions = ui.row()
            ui.button(actions, s(R.string.choose_folder)) { host.pickFolder() }
            ui.button(actions, s(R.string.choose_video)) { host.pickVideo() }
            ui.button(actions, s(R.string.manage_folders)) { host.open(LibraryRoute("folders")) }
            body.addView(actions)
        }
        if (all.isEmpty()) {
            body.addView(ui.description(s(if (family == MediaFamily.CAMERAS) R.string.camera_empty else R.string.video_empty)))
            return
        }
        val toolbar = if (family == MediaFamily.CAMERAS) sourceActions(body, all) else null
        if (family != MediaFamily.CAMERAS) {
            val controls = ui.row()
            ui.button(controls, s(R.string.play_all)) { host.play(all, shuffle = false) }
            ui.button(controls, s(R.string.playlists)) { host.open(LibraryRoute("playlists", family = family)) }
            list.addView(controls)
        }
        val filtered = if (family == MediaFamily.CAMERAS) all.filter { item ->
            val values = listOf(item.title, item.country, item.city, item.category).joinToString(" ")
            values.contains(search, true) && item.country.contains(country, true) && item.city.contains(city, true) &&
                item.category.contains(category, true) && (!favoriteOnly || item.favorite) &&
                (!availableOnly || availability(item) == Availability.AVAILABLE)
        } else all
        if (filtered.isEmpty()) list.addView(ui.description(s(R.string.no_matches)))
        // The camera browser scrolls one continuous list; paging only guards very large libraries.
        val pageSize = if (browser) BROWSER_PAGE_SIZE else PAGE_SIZE
        val offset = route.offset.coerceAtMost(((filtered.size - 1).coerceAtLeast(0) / pageSize) * pageSize)
        val preview = if (browser) CameraPreviewPane(host, ui, ::availability).apply {
            onDetails = { item -> host.open(LibraryRoute("details", item.id, item.family)) }
        } else null
        filtered.drop(offset).take(pageSize).forEach { item ->
            val row = sourceRow(list, item, if (preview == null) null else { ->
                host.play(filtered, item.id, shuffle = true)
            })
            if (preferredFocus == null) {
                preferredFocus = "source_${item.id}"
                // Up from the first camera reaches the start of the toolbar, not whichever pill is nearest.
                toolbar?.let { row.nextFocusUpId = it.id }
            }
            preview?.let { pane -> row.setOnFocusChangeListener { view, focused -> if (focused) pane.show(item, view) } }
        }
        val pages = ui.row()
        if (offset > 0) ui.button(pages, s(R.string.previous_page)) { host.open(route.copy(offset = offset - pageSize)) }
        if (offset + pageSize < filtered.size) ui.button(pages, s(R.string.next_page)) { host.open(route.copy(offset = offset + pageSize)) }
        list.addView(pages)
        if (preview == null) return
        val panels = ui.row().apply { gravity = Gravity.TOP }
        panels.addView(ui.scroll(list), LinearLayout.LayoutParams(0, ui.dp(BROWSER_HEIGHT), 1.15f))
        panels.addView(preview, LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = ui.dp(18) })
        body.addView(panels)
    }

    /** One library entry in the shared row style; favorites carry the star icon instead of a text mark. */
    private fun sourceRow(body: LinearLayout, item: LibraryItem, select: (() -> Unit)? = null): LinearLayout {
        val place = listOf(item.city, item.country, item.category).filter(String::isNotBlank).joinToString(" · ")
        val icon = when {
            item.favorite -> TvIcon.Symbol.HEART
            item.family == MediaFamily.CAMERAS -> TvIcon.Symbol.CAMERA
            else -> TvIcon.Symbol.FILM
        }
        // A row that plays on OK has no chevron; the chevron promises the details page.
        return ui.settingRow(body, item.title, key = "source_${item.id}", summary = place.ifBlank { null }, icon = icon,
            control = if (select == null) TvUi.RowControl.CHEVRON else TvUi.RowControl.NONE) {
            select?.invoke() ?: host.open(LibraryRoute("details", item.id, item.family))
        }
    }

    /** One toolbar: playback and browsing first, adding sources at the far end. */
    private fun sourceActions(body: LinearLayout, cameras: List<LibraryItem>): View? {
        val actions = ui.row().apply { setPadding(0, ui.dp(2), 0, ui.dp(8)) }
        var first: View? = null
        if (cameras.isNotEmpty()) {
            first = ui.pill(actions, s(R.string.play_all), TvIcon.Symbol.PLAY, "play_all") { host.play(cameras, shuffle = true) }
            ui.pill(actions, s(R.string.filter), TvIcon.Symbol.SEARCH, "filter") { filters() }
            ui.pill(actions, s(R.string.playlists), TvIcon.Symbol.PLAYLIST, "playlists") { host.open(LibraryRoute("playlists", family = MediaFamily.CAMERAS)) }
            ui.pill(actions, s(R.string.map), TvIcon.Symbol.PIN, "map") { host.open(LibraryRoute("map")) }
            actions.addView(View(host), LinearLayout.LayoutParams(0, 1, 1f))
        }
        ui.pill(actions, s(R.string.add_stream), TvIcon.Symbol.PLUS, "add_stream") { editSource() }
        ui.pill(actions, s(R.string.import_list), TvIcon.Symbol.DOWNLOAD, "import_list") { importList() }
        body.addView(actions, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return first
    }

    /**
     * Fire OS and most Android TV builds have no document picker, so a list can always come from a web
     * address typed with the remote; TV storage is offered only where a picker exists.
     */
    fun importList() {
        if (!host.hasListPicker()) { importFromAddress(); return }
        host.showDialog(AlertDialog.Builder(host).setTitle(R.string.import_list)
            .setItems(arrayOf(s(R.string.import_from_address), s(R.string.import_from_storage))) { _, which ->
                if (which == 0) importFromAddress() else host.pickList()
            }.setNegativeButton(R.string.cancel, null).create())
    }

    private fun importFromAddress() {
        val content = ui.column().apply { setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(10)) }
        val address = ui.field(content, s(R.string.list_address), "", 4096, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI)
        content.addView(ui.description(s(R.string.list_address_notice)))
        val error = ui.description(""); content.addView(error)
        val dialog = AlertDialog.Builder(host).setTitle(R.string.import_from_address).setView(content)
            .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.import_action, null).create()
        host.showDialog(dialog)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val value = address.text.toString().trim()
            val valid = runCatching { java.net.URI(value) }.getOrNull()?.let { uri ->
                uri.scheme?.lowercase() in setOf("http", "https") && !uri.host.isNullOrBlank() && uri.userInfo == null
            } == true
            if (!valid) { error.text = s(R.string.invalid_list_address); return@setOnClickListener }
            dialog.dismiss()
            host.importListFromUrl(value)
        }
    }

    fun details(body: LinearLayout, id: String) {
        val item = store.item(id) ?: run { body.addView(ui.description(s(R.string.no_playable_items))); return }
        body.addView(ui.heading(item.title))
        body.addView(ui.description(listOf(item.city, item.country, item.category).filter(String::isNotBlank).joinToString(" · ")))
        // Only a recent observation is worth a line; "unknown" tells the viewer nothing.
        when (availability(item)) {
            Availability.AVAILABLE -> s(if (item.family == MediaFamily.VIDEOS) R.string.access_observed else R.string.available)
            Availability.UNAVAILABLE -> s(R.string.unavailable)
            else -> null
        }?.let { body.addView(ui.description(host.getString(R.string.source_status, it))) }
        if (item.attribution.isNotBlank()) body.addView(ui.description(item.attribution))
        if (item.timeZone.isNotBlank()) {
            val locale = host.resources.configuration.locales[0]
            val zone = TimeZone.getTimeZone(item.timeZone)
            // Same 12/24-hour choice as the clocks over the video.
            val twentyFour = when (store.settings().clockFormat) {
                "12" -> false; "24" -> true; else -> android.text.format.DateFormat.is24HourFormat(host)
            }
            val skeleton = if (twentyFour) "EEEEHHmm" else "EEEEhmma"
            val clock = java.text.SimpleDateFormat(android.text.format.DateFormat.getBestDateTimePattern(locale, skeleton), locale)
                .apply { timeZone = zone }.format(java.util.Date())
            val time = clock + " · " + zone.getDisplayName(zone.inDaylightTime(java.util.Date()), TimeZone.LONG, locale)
            body.addView(ui.description(host.getString(R.string.camera_local_time, time)))
        }
        val actions = group(body, R.string.section_actions)
        ui.settingRow(actions, s(R.string.play), key = "play_${item.id}", icon = TvIcon.Symbol.PLAY, control = TvUi.RowControl.NONE) {
            host.play(store.items().filter { it.family == item.family }, item.id, item.family == MediaFamily.CAMERAS)
        }
        ui.toggleRow(actions, s(R.string.favorites), item.favorite, "favorite_${item.id}", icon = TvIcon.Symbol.HEART) {
            host.mutate { store.upsert(item.copy(favorite = !item.favorite)) }
        }
        if (item.family == MediaFamily.CAMERAS) ui.settingRow(actions, s(R.string.forecast), key = "forecast", icon = TvIcon.Symbol.WEATHER) {
            host.openForecast(item)
        }
        ui.settingRow(actions, s(R.string.playlists), key = "choose_playlist", icon = TvIcon.Symbol.PLAYLIST) { choosePlaylist(item) }
        ui.settingRow(actions, s(R.string.edit), key = "edit", icon = TvIcon.Symbol.PENCIL) { editSource(item) }
        val organize = group(body, R.string.section_organize)
        ui.settingRow(organize, s(R.string.move_up), key = "move_up", icon = TvIcon.Symbol.ARROW_UP,
            control = TvUi.RowControl.NONE) { host.mutate { store.moveItem(item.id, -1) } }
        ui.settingRow(organize, s(R.string.move_down), key = "move_down", icon = TvIcon.Symbol.ARROW_DOWN,
            control = TvUi.RowControl.NONE) { host.mutate { store.moveItem(item.id, 1) } }
        ui.settingRow(organize, s(R.string.remove), key = "remove", icon = TvIcon.Symbol.TRASH, control = TvUi.RowControl.NONE) {
            host.confirm(s(R.string.confirm_remove)) { host.removeItem(item.id) }
        }
    }

    /** A titled group of rows, matching the section labels of Settings. */
    private fun group(body: LinearLayout, title: Int): LinearLayout {
        val group = ui.column()
        group.addView(ui.caps(s(title), 0xFF8FA3B1.toInt()).apply {
            textSize = 6.8f
            setPadding(ui.dp(2), ui.dp(11), ui.dp(2), ui.dp(5))
        })
        body.addView(group, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT))
        return group
    }

    fun editSource(item: LibraryItem? = null) {
        val fields = ui.column().apply { setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(10)) }
        val title = ui.field(fields, s(R.string.name), item?.title.orEmpty())
        val camera = item?.family != MediaFamily.VIDEOS
        val url = if (camera) ui.field(fields, s(R.string.stream_url), item?.uri.orEmpty(), 4096, InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_URI) else null
        if (camera) fields.addView(ui.description(s(R.string.sensitive_url_notice)))
        var kind = if (item?.streamKind == "DASH") StreamKind.DASH else StreamKind.HLS
        if (camera) {
            val selectedKind = ui.description(kind.name)
            fields.addView(selectedKind)
            val row = ui.row()
            ui.button(row, "HLS") { kind = StreamKind.HLS; selectedKind.text = kind.name }
            ui.button(row, "DASH") { kind = StreamKind.DASH; selectedKind.text = kind.name }
            fields.addView(row)
        }
        val category = ui.field(fields, s(R.string.category), item?.category.orEmpty())
        val country = ui.field(fields, s(R.string.country), item?.country.orEmpty())
        val city = ui.field(fields, s(R.string.city), item?.city.orEmpty())
        val latitude = ui.field(fields, s(R.string.latitude), item?.latitude?.toString().orEmpty(), 16)
        val longitude = ui.field(fields, s(R.string.longitude), item?.longitude?.toString().orEmpty(), 16)
        val zone = ui.field(fields, s(R.string.time_zone), item?.timeZone.orEmpty())
        val credit = ui.field(fields, s(R.string.attribution), item?.attribution.orEmpty(), 500)
        val error = ui.description(""); fields.addView(error)
        var picker: AlertDialog? = null
        if (host.locations.available) {
            // One search fills city, country, coordinates and time zone together, so they always agree.
            fields.addView(ui.description(s(R.string.location_lookup_privacy)))
            val row = ui.row()
            ui.button(row, s(R.string.find_location), "find_location") {
                val query = city.text.toString().split(',').first().trim().ifBlank { title.text.toString().trim() }
                val code = CountryResolver.resolve(country.text.toString(), zone.text.toString().trim().ifBlank { null })
                error.text = s(R.string.location_searching)
                host.locations.search(query, code) { places ->
                    error.text = when {
                        places == null -> s(R.string.city_search_unavailable)
                        places.isEmpty() -> s(R.string.no_location_matches)
                        else -> ""
                    }
                    if (places.isNullOrEmpty()) return@search
                    picker?.dismiss()
                    picker = AlertDialog.Builder(host).setTitle(R.string.find_location)
                        .setItems(places.map { place -> listOf(place.name, place.region, host.locations.displayCountry(place))
                            .filter(String::isNotBlank).distinct().joinToString(", ") }.toTypedArray()) { _, index ->
                            val place = places[index]
                            city.setText(place.name); country.setText(host.locations.displayCountry(place))
                            latitude.setText(place.latitude.toString()); longitude.setText(place.longitude.toString())
                            zone.setText(place.timeZone)
                        }.setNegativeButton(R.string.cancel, null).show()
                }
            }
            fields.addView(row)
        }
        val dialog = AlertDialog.Builder(host).setTitle(if (item == null) R.string.add_stream else R.string.edit)
            .setView(ui.scroll(fields)).setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save, null).create()
        host.showDialog(dialog) { picker?.dismiss() }
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val name = title.text.toString().trim()
            val source = if (camera) UserSourceParser().manualUrl(url!!.text.toString(), kind, name) else null
            if (name.isBlank()) { error.text = s(R.string.invalid_name); return@setOnClickListener }
            if (camera && source == null) { error.text = s(R.string.invalid_source); return@setOnClickListener }
            val latText = latitude.text.toString().trim(); val lonText = longitude.text.toString().trim()
            val lat = latText.toDoubleOrNull(); val lon = lonText.toDoubleOrNull()
            val tz = zone.text.toString().trim()
            if (((latText.isNotEmpty() || lonText.isNotEmpty()) &&
                    (lat == null || lon == null || !lat.isFinite() || !lon.isFinite() || lat !in -90.0..90.0 || lon !in -180.0..180.0)) ||
                (tz.isNotBlank() && tz !in TimeZone.getAvailableIDs())) {
                error.text = s(R.string.invalid_location); return@setOnClickListener
            }
            val existing = store.items().firstOrNull { camera && it.family == MediaFamily.CAMERAS && it.uri == source!!.url }
            if (existing != null && existing.id != item?.id) {
                error.text = s(R.string.source_already_saved); return@setOnClickListener
            }
            val base = item ?: existing ?: LibraryItem(UUID.randomUUID().toString(), name, source!!.url, MediaFamily.CAMERAS, source.kind.name)
            try {
                store.upsert(base.copy(title = name, uri = source?.url ?: base.uri, streamKind = source?.kind?.name ?: base.streamKind,
                    category = category.text.toString(), country = country.text.toString(), city = city.text.toString(),
                    latitude = lat, longitude = lon, timeZone = tz, attribution = credit.text.toString(),
                    availability = if (source != null && source.url != base.uri) Availability.UNKNOWN else base.availability,
                    observedAt = if (source != null && source.url != base.uri) 0 else base.observedAt))
                dialog.dismiss(); host.refresh(); host.persisted(s(R.string.source_saved)); host.completeLocations()
            } catch (_: Exception) { error.text = s(R.string.operation_failed) }
        }
    }

    private fun filters() {
        val fields = ui.column().apply { setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(10)) }
        val name = ui.field(fields, s(R.string.search), search)
        val countryField = ui.field(fields, s(R.string.country), country)
        val cityField = ui.field(fields, s(R.string.city), city)
        val categoryField = ui.field(fields, s(R.string.category), category)
        var favorites = favoriteOnly; var recent = availableOnly
        lateinit var favorite: android.widget.Button
        favorite = ui.button(fields, "${s(R.string.favorites_only)}: ${s(if (favorites) R.string.on else R.string.off)}") {
            favorites = !favorites; favorite.text = "${s(R.string.favorites_only)}: ${s(if (favorites) R.string.on else R.string.off)}"
        }
        lateinit var available: android.widget.Button
        available = ui.button(fields, "${s(R.string.available_only)}: ${s(if (recent) R.string.on else R.string.off)}") {
            recent = !recent; available.text = "${s(R.string.available_only)}: ${s(if (recent) R.string.on else R.string.off)}"
        }
        host.showDialog(AlertDialog.Builder(host).setTitle(R.string.filter).setView(ui.scroll(fields))
            .setNeutralButton(R.string.clear_filter) { _, _ -> search = ""; country = ""; city = ""; category = ""; favoriteOnly = false; availableOnly = false; host.refresh() }
            .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save) { _, _ ->
                search = name.text.toString(); country = countryField.text.toString(); city = cityField.text.toString()
                category = categoryField.text.toString(); favoriteOnly = favorites; availableOnly = recent; host.refresh()
            }.create())
    }

    fun playlists(body: LinearLayout, family: MediaFamily) {
        body.addView(ui.heading(s(R.string.playlists)))
        val saved = store.playlists().filter { it.family == family }
        val list = group(body, R.string.playlists)
        ui.settingRow(list, s(R.string.new_playlist), key = "new_playlist", icon = TvIcon.Symbol.PLAYLIST) {
            nameDialog(s(R.string.new_playlist)) { name ->
                host.mutate { store.savePlaylist(SavedPlaylist(UUID.randomUUID().toString(), name, family)) }
            }
        }
        saved.forEach { playlist ->
            ui.settingRow(list, playlist.name, key = "playlist_${playlist.id}",
                summary = host.resources.getQuantityString(R.plurals.playlist_count, playlist.itemIds.size, playlist.itemIds.size),
                icon = if (family == MediaFamily.CAMERAS) TvIcon.Symbol.CAMERA else TvIcon.Symbol.FILM) {
                host.open(LibraryRoute("playlist", playlist.id, family))
            }
        }
    }

    fun playlist(body: LinearLayout, id: String) {
        val playlist = store.playlists().firstOrNull { it.id == id } ?: run { body.addView(ui.description(s(R.string.empty_playlist))); return }
        body.addView(ui.heading(playlist.name))
        val items = playlist.itemIds.mapNotNull(store::item)
        val actions = group(body, R.string.section_actions)
        ui.settingRow(actions, s(R.string.play), key = "play", icon = TvIcon.Symbol.PLAY, control = TvUi.RowControl.NONE) { host.play(items, shuffle = playlist.shuffle) }
        ui.toggleRow(actions, s(R.string.shuffle), playlist.shuffle, "shuffle", icon = TvIcon.Symbol.REFRESH) {
            host.mutate { store.savePlaylist(playlist.copy(shuffle = !playlist.shuffle)) }
        }
        ui.settingRow(actions, s(R.string.batch_add), key = "batch_add", icon = TvIcon.Symbol.LAYERS) { batchAdd(playlist) }
        if (playlist.family == MediaFamily.VIDEOS) ui.toggleRow(actions, s(R.string.fallback_set),
            store.settings().fallbackPlaylistId == id, "fallback", icon = TvIcon.Symbol.SHIELD) {
            host.mutate { store.saveSettings(store.settings().copy(fallbackPlaylistId = if (store.settings().fallbackPlaylistId == id) null else id)) }
        }
        val organize = group(body, R.string.section_organize)
        ui.settingRow(organize, s(R.string.rename), key = "rename", icon = TvIcon.Symbol.TEXT_SIZE) {
            nameDialog(s(R.string.rename), playlist.name) { name -> host.mutate { store.savePlaylist(playlist.copy(name = name)) } }
        }
        ui.settingRow(organize, s(R.string.duplicate), key = "duplicate", icon = TvIcon.Symbol.LAYERS, control = TvUi.RowControl.NONE) {
            host.mutate { store.savePlaylist(playlist.copy(id = UUID.randomUUID().toString(), name = host.getString(R.string.playlist_copy, playlist.name).take(100))) }
        }
        ui.settingRow(organize, s(R.string.move_up), key = "move_up", icon = TvIcon.Symbol.MOVE, control = TvUi.RowControl.NONE) {
            host.mutate { store.movePlaylist(id, -1) }
        }
        ui.settingRow(organize, s(R.string.move_down), key = "move_down", icon = TvIcon.Symbol.MOVE, control = TvUi.RowControl.NONE) {
            host.mutate { store.movePlaylist(id, 1) }
        }
        ui.settingRow(organize, s(R.string.delete), key = "delete", icon = TvIcon.Symbol.REPORT, control = TvUi.RowControl.NONE) {
            host.confirm(s(R.string.confirm_delete_playlist)) {
                host.mutate { store.deletePlaylist(id) }; host.open(LibraryRoute("playlists", family = playlist.family))
            }
        }
        val entries = group(body, R.string.playlist_items)
        if (items.isEmpty()) entries.addView(ui.description(s(R.string.empty_playlist)))
        val offset = host.route.offset.coerceAtMost(((items.size - 1).coerceAtLeast(0) / PAGE_SIZE) * PAGE_SIZE)
        items.drop(offset).take(PAGE_SIZE).forEach { item ->
            ui.settingRow(entries, item.title, key = "playlist_item_${item.id}",
                summary = listOf(item.city, item.country).filter(String::isNotBlank).joinToString(" · ").ifBlank { null },
                icon = if (item.family == MediaFamily.CAMERAS) TvIcon.Symbol.CAMERA else TvIcon.Symbol.FILM,
                control = TvUi.RowControl.NONE) { manageItem(playlist, item.id) }
        }
        val pages = ui.row()
        if (offset > 0) ui.button(pages, s(R.string.previous_page)) { host.open(host.route.copy(offset = offset - PAGE_SIZE)) }
        if (offset + PAGE_SIZE < items.size) ui.button(pages, s(R.string.next_page)) { host.open(host.route.copy(offset = offset + PAGE_SIZE)) }
        body.addView(pages)
    }
    private fun batchAdd(playlist: SavedPlaylist) {
        val candidates = store.items().filter { it.family == playlist.family && it.id !in playlist.itemIds }
        if (candidates.isEmpty()) { host.message(R.string.no_matches); return }
        val checked = BooleanArray(candidates.size)
        host.showDialog(AlertDialog.Builder(host).setTitle(R.string.batch_add)
            .setMultiChoiceItems(candidates.map { it.title }.toTypedArray(), checked) { _, which, selected -> checked[which] = selected }
            .setNegativeButton(R.string.cancel, null).setPositiveButton(R.string.save) { _, _ -> host.mutate {
                store.savePlaylist(playlist.copy(itemIds = (playlist.itemIds + candidates.filterIndexed { index, _ -> checked[index] }.map { it.id }).distinct()))
            } }.create())
    }

    private fun manageItem(playlist: SavedPlaylist, id: String) {
        host.showDialog(AlertDialog.Builder(host).setTitle(store.item(id)?.title)
            .setItems(arrayOf(s(R.string.play), s(R.string.move_up), s(R.string.move_down), s(R.string.remove))) { _, which ->
                if (which == 0) host.play(playlist.itemIds.mapNotNull(store::item), id, playlist.shuffle)
                else host.mutate {
                    val ids = playlist.itemIds.toMutableList(); val index = ids.indexOf(id)
                    if (which == 3) ids.remove(id) else {
                        val target = index + if (which == 1) -1 else 1
                        if (index >= 0 && target in ids.indices) { ids.removeAt(index); ids.add(target, id) }
                    }
                    store.savePlaylist(playlist.copy(itemIds = ids))
                }
            }.setNegativeButton(R.string.cancel, null).create())
    }

    private fun choosePlaylist(item: LibraryItem) {
        val playlists = store.playlists().filter { it.family == item.family }
        host.showDialog(AlertDialog.Builder(host).setTitle(R.string.playlists)
            .setItems((playlists.map { it.name } + s(R.string.new_playlist)).toTypedArray()) { _, index ->
                if (index == playlists.size) nameDialog(s(R.string.new_playlist)) { name -> host.mutate {
                    store.savePlaylist(SavedPlaylist(UUID.randomUUID().toString(), name, item.family, listOf(item.id)))
                } } else host.mutate { store.savePlaylist(playlists[index].copy(itemIds = (playlists[index].itemIds + item.id).distinct())) }
            }.setNegativeButton(R.string.cancel, null).create())
    }

    private fun nameDialog(title: String, initial: String = "", save: (String) -> Unit) {
        val content = ui.column().apply { setPadding(ui.dp(20), ui.dp(10), ui.dp(20), ui.dp(10)) }
        val input = ui.field(content, s(R.string.name), initial)
        val error = ui.description(""); content.addView(error)
        val dialog = AlertDialog.Builder(host).setTitle(title).setView(content).setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.save, null).create()
        host.showDialog(dialog)
        dialog.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener {
            val value = input.text.toString().trim()
            if (value.isEmpty()) error.text = s(R.string.invalid_name) else { dialog.dismiss(); save(value) }
        }
    }

    fun folders(body: LinearLayout) {
        body.addView(ui.heading(s(R.string.manage_folders)))
        val actions = group(body, R.string.section_actions)
        ui.settingRow(actions, s(R.string.choose_folder), key = "choose_folder", icon = TvIcon.Symbol.FOLDER) { host.pickFolder() }
        ui.settingRow(actions, s(R.string.choose_video), key = "choose_video", icon = TvIcon.Symbol.FILM) { host.pickVideo() }
        ui.settingRow(actions, s(R.string.rescan), key = "rescan", icon = TvIcon.Symbol.REFRESH, control = TvUi.RowControl.NONE) { host.rescan() }
        val saved = group(body, R.string.section_folders)
        val folders = store.folders()
        if (folders.isEmpty()) saved.addView(ui.description(s(R.string.no_folders)))
        folders.forEach { folder ->
            ui.settingRow(saved, folder.title, key = "folder_${folder.uri.hashCode()}", summary = s(R.string.folder_forget),
                icon = TvIcon.Symbol.FOLDER, control = TvUi.RowControl.NONE) {
                host.confirm(s(R.string.folder_forget_notice)) { host.forgetFolder(folder.uri) }
            }
        }
    }
    fun map(body: LinearLayout) {
        body.addView(ui.heading(s(R.string.map)))
        val notice = ui.description(s(R.string.map_notice)); body.addView(notice)
        val items = store.items().filter { it.family == MediaFamily.CAMERAS }
        val located = items.filter { it.latitude != null && it.longitude != null }
        if (located.isEmpty()) body.addView(ui.description(s(R.string.map_empty)))
        val map = SourceMapView(host, located, onStatus = { state ->
            notice.text = s(when (state) {
                com.openvista.prototype.ambient.MapBackdropState.Loading -> R.string.map_loading
                is com.openvista.prototype.ambient.MapBackdropState.Ready -> if (state.stale) R.string.map_saved else R.string.map_ready
                else -> R.string.map_notice
            })
        }) { item -> host.open(LibraryRoute("details", item.id)) }
        // One compact row of map controls; markers and the list carry the selection.
        val controls = ui.row()
        listOf<Pair<Int, () -> Unit>>(
            R.string.zoom_in to { map.zoom(1) }, R.string.zoom_out to { map.zoom(-1) }, R.string.reset_view to { map.reset() },
            R.string.map_west to { map.pan(-1, 0) }, R.string.map_north to { map.pan(0, 1) },
            R.string.map_south to { map.pan(0, -1) }, R.string.map_east to { map.pan(1, 0) },
        ).forEach { (label, action) ->
            ui.button(controls, s(label), "map_${label}") { action() }.apply { textSize = 10f; gravity = Gravity.CENTER }
        }
        body.addView(controls)
        val panels = ui.row().apply { gravity = Gravity.TOP; setPadding(0, ui.dp(6), 0, 0) }
        panels.addView(map, LinearLayout.LayoutParams(0, ui.dp(MAP_HEIGHT), 2f))
        val list = ui.column()
        val offset = host.route.offset.coerceAtMost(((items.size - 1).coerceAtLeast(0) / PAGE_SIZE) * PAGE_SIZE)
        items.drop(offset).take(PAGE_SIZE).forEach { sourceRow(list, it) }
        panels.addView(ui.scroll(list), LinearLayout.LayoutParams(0, ui.dp(MAP_HEIGHT), 1f).apply { marginStart = ui.dp(12) })
        body.addView(panels)
        if (offset > 0) ui.button(body, s(R.string.previous_page)) { host.open(host.route.copy(offset = offset - PAGE_SIZE)) }
        if (offset + PAGE_SIZE < items.size) ui.button(body, s(R.string.next_page)) { host.open(host.route.copy(offset = offset + PAGE_SIZE)) }
    }

    private fun availability(item: LibraryItem): Availability = if (System.currentTimeMillis() - item.observedAt in 0..900_000)
        item.availability else Availability.UNKNOWN

    companion object {
        private const val PAGE_SIZE = 30
        private const val BROWSER_PAGE_SIZE = 300
        /** Fits under the screen heading on the 540 dp canvas, so the preview never scrolls away. */
        private const val BROWSER_HEIGHT = 356
        /** The map and its list share the space under one row of controls. */
        private const val MAP_HEIGHT = 300
    }
}

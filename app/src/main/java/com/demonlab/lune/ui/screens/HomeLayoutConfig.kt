package com.demonlab.lune.ui.screens

import org.json.JSONArray
import org.json.JSONObject

enum class HomeSectionLayoutMode(val displayName: String) {
    CAROUSEL("Carrusel"),
    GRID("Grilla")
}

enum class HomeSectionType(
    val displayName: String,
    val supportsLayoutToggle: Boolean = true,
    val defaultLayoutMode: HomeSectionLayoutMode = HomeSectionLayoutMode.CAROUSEL,
    val defaultVisible: Boolean = true
) {
    HERO(
        displayName = "Resumen principal",
        supportsLayoutToggle = false,
        defaultLayoutMode = HomeSectionLayoutMode.CAROUSEL,
        defaultVisible = true
    ),
    WRAPPED_BANNER(
        displayName = "Acceso a Wrapped",
        supportsLayoutToggle = false,
        defaultLayoutMode = HomeSectionLayoutMode.CAROUSEL,
        defaultVisible = true
    ),
    RECOMMENDATIONS(
        displayName = "Recomendaciones",
        supportsLayoutToggle = true,
        defaultLayoutMode = HomeSectionLayoutMode.CAROUSEL,
        defaultVisible = true
    ),
    ARTIST_ALBUMS(
        displayName = "Álbumes de artistas",
        supportsLayoutToggle = true,
        defaultLayoutMode = HomeSectionLayoutMode.CAROUSEL,
        defaultVisible = true
    ),
    PLAYLISTS(
        displayName = "Playlists",
        supportsLayoutToggle = false,
        defaultLayoutMode = HomeSectionLayoutMode.GRID,
        defaultVisible = true
    ),
    TOP_ARTISTS(
        displayName = "Artistas destacados",
        supportsLayoutToggle = true,
        defaultLayoutMode = HomeSectionLayoutMode.CAROUSEL,
        defaultVisible = true
    ),
    TOP_GENRES(
        displayName = "Géneros destacados",
        supportsLayoutToggle = true,
        defaultLayoutMode = HomeSectionLayoutMode.CAROUSEL,
        defaultVisible = true
    ),
    RECENTLY_ADDED(
        displayName = "Añadido recientemente",
        supportsLayoutToggle = true,
        defaultLayoutMode = HomeSectionLayoutMode.CAROUSEL,
        defaultVisible = true
    )
}

data class HomeSectionItem(
    val type: HomeSectionType,
    val isVisible: Boolean = type.defaultVisible,
    val layoutMode: HomeSectionLayoutMode = type.defaultLayoutMode
)

enum class PinnedShortcutType(val displayName: String) {
    FOLDER("Carpeta"),
    ALBUM("Álbum"),
    AI_MIX("AI Mix")
}

data class PinnedShortcut(
    val id: String,
    val type: PinnedShortcutType,
    val title: String,
    val subtitle: String = "",
    val targetKey: String
)

data class HomeLayoutConfig(
    val sections: List<HomeSectionItem> = defaultSections(),
    val pinnedShortcuts: List<PinnedShortcut> = emptyList(),
    val showPinnedRow: Boolean = true
) {
    val visibleSections: List<HomeSectionItem>
        get() = sections.filter { it.isVisible }

    fun moveSection(fromIndex: Int, toIndex: Int): HomeLayoutConfig {
        if (fromIndex !in sections.indices || toIndex !in sections.indices || fromIndex == toIndex) {
            return this
        }
        val updated = sections.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        return copy(sections = updated)
    }

    fun toggleSectionVisibility(type: HomeSectionType): HomeLayoutConfig {
        val visibleCount = sections.count { it.isVisible }
        val target = sections.firstOrNull { it.type == type } ?: return this
        // Evita dejar la pantalla de inicio completamente vacía
        if (target.isVisible && visibleCount <= 1) return this
        return copy(
            sections = sections.map { item ->
                if (item.type == type) item.copy(isVisible = !item.isVisible) else item
            }
        )
    }

    fun setSectionLayoutMode(
        type: HomeSectionType,
        mode: HomeSectionLayoutMode
    ): HomeLayoutConfig {
        if (!type.supportsLayoutToggle) return this
        return copy(
            sections = sections.map { item ->
                if (item.type == type) item.copy(layoutMode = mode) else item
            }
        )
    }

    fun togglePinnedShortcut(shortcut: PinnedShortcut): HomeLayoutConfig {
        val exists = pinnedShortcuts.any { it.id == shortcut.id }
        val updated = if (exists) {
            pinnedShortcuts.filterNot { it.id == shortcut.id }
        } else {
            if (pinnedShortcuts.size >= MAX_PINNED_SHORTCUTS) {
                pinnedShortcuts.drop(1) + shortcut
            } else {
                pinnedShortcuts + shortcut
            }
        }
        return copy(pinnedShortcuts = updated)
    }

    fun removePinnedShortcut(shortcutId: String): HomeLayoutConfig {
        return copy(pinnedShortcuts = pinnedShortcuts.filterNot { it.id == shortcutId })
    }

    fun movePinnedShortcut(fromIndex: Int, toIndex: Int): HomeLayoutConfig {
        if (fromIndex !in pinnedShortcuts.indices || toIndex !in pinnedShortcuts.indices || fromIndex == toIndex) {
            return this
        }
        val updated = pinnedShortcuts.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        return copy(pinnedShortcuts = updated)
    }

    fun toJson(): String {
        val root = JSONObject()
        val sectionsArray = JSONArray()
        sections.forEach { section ->
            sectionsArray.put(
                JSONObject()
                    .put("type", section.type.name)
                    .put("visible", section.isVisible)
                    .put("layoutMode", section.layoutMode.name)
            )
        }

        val pinnedArray = JSONArray()
        pinnedShortcuts.forEach { pin ->
            pinnedArray.put(
                JSONObject()
                    .put("id", pin.id)
                    .put("type", pin.type.name)
                    .put("title", pin.title)
                    .put("subtitle", pin.subtitle)
                    .put("targetKey", pin.targetKey)
            )
        }

        return root
            .put("sections", sectionsArray)
            .put("pinnedShortcuts", pinnedArray)
            .put("showPinnedRow", showPinnedRow)
            .toString()
    }

    companion object {
        const val MAX_PINNED_SHORTCUTS = 8

        fun defaultSections(): List<HomeSectionItem> = listOf(
            HomeSectionItem(HomeSectionType.HERO, true, HomeSectionLayoutMode.CAROUSEL),
            HomeSectionItem(HomeSectionType.WRAPPED_BANNER, true, HomeSectionLayoutMode.CAROUSEL),
            HomeSectionItem(HomeSectionType.RECOMMENDATIONS, true, HomeSectionLayoutMode.CAROUSEL),
            HomeSectionItem(HomeSectionType.ARTIST_ALBUMS, true, HomeSectionLayoutMode.CAROUSEL),
            HomeSectionItem(HomeSectionType.PLAYLISTS, true, HomeSectionLayoutMode.GRID),
            HomeSectionItem(HomeSectionType.TOP_ARTISTS, true, HomeSectionLayoutMode.CAROUSEL),
            HomeSectionItem(HomeSectionType.TOP_GENRES, true, HomeSectionLayoutMode.CAROUSEL),
            HomeSectionItem(HomeSectionType.RECENTLY_ADDED, true, HomeSectionLayoutMode.CAROUSEL)
        )

        fun fromJson(raw: String?): HomeLayoutConfig {
            if (raw.isNullOrBlank()) return HomeLayoutConfig()
            return runCatching {
                val root = JSONObject(raw)
                val parsedSections = mutableListOf<HomeSectionItem>()
                val sectionsArray = root.optJSONArray("sections")
                if (sectionsArray != null) {
                    for (i in 0 until sectionsArray.length()) {
                        val obj = sectionsArray.getJSONObject(i)
                        val type = HomeSectionType.entries.firstOrNull {
                            it.name == obj.optString("type")
                        } ?: continue
                        val visible = obj.optBoolean("visible", type.defaultVisible)
                        val mode = if (type.supportsLayoutToggle) {
                            HomeSectionLayoutMode.entries.firstOrNull {
                                it.name == obj.optString("layoutMode")
                            } ?: type.defaultLayoutMode
                        } else {
                            type.defaultLayoutMode
                        }
                        if (parsedSections.none { it.type == type }) {
                            parsedSections.add(HomeSectionItem(type, visible, mode))
                        }
                    }
                }
                // Migración segura para futuras secciones
                HomeSectionType.entries.forEach { type ->
                    if (parsedSections.none { it.type == type }) {
                        parsedSections.add(
                            HomeSectionItem(
                                type = type,
                                isVisible = type.defaultVisible,
                                layoutMode = type.defaultLayoutMode
                            )
                        )
                    }
                }
                if (parsedSections.none { it.isVisible }) {
                    val idx = parsedSections.indexOfFirst { it.type == HomeSectionType.HERO }
                        .takeIf { it >= 0 } ?: 0
                    parsedSections[idx] = parsedSections[idx].copy(isVisible = true)
                }

                val parsedPins = mutableListOf<PinnedShortcut>()
                val pinnedArray = root.optJSONArray("pinnedShortcuts")
                if (pinnedArray != null) {
                    for (i in 0 until pinnedArray.length()) {
                        val obj = pinnedArray.getJSONObject(i)
                        val id = obj.optString("id")
                        val type = PinnedShortcutType.entries.firstOrNull {
                            it.name == obj.optString("type")
                        } ?: continue
                        val title = obj.optString("title")
                        val subtitle = obj.optString("subtitle", "")
                        val targetKey = obj.optString("targetKey")
                        if (id.isNotBlank() && title.isNotBlank() && targetKey.isNotBlank() && parsedPins.none { it.id == id }) {
                            parsedPins.add(
                                PinnedShortcut(
                                    id = id,
                                    type = type,
                                    title = title,
                                    subtitle = subtitle,
                                    targetKey = targetKey
                                )
                            )
                        }
                    }
                }

                HomeLayoutConfig(
                    sections = parsedSections,
                    pinnedShortcuts = parsedPins.take(MAX_PINNED_SHORTCUTS),
                    showPinnedRow = root.optBoolean("showPinnedRow", true)
                )
            }.getOrDefault(HomeLayoutConfig())
        }
    }
}

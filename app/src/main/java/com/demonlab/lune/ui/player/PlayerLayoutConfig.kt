package com.demonlab.lune.ui.player

import org.json.JSONArray
import org.json.JSONObject

enum class PlayerBlockType(
    val displayName: String,
    val isRequired: Boolean = false,
    val defaultVisible: Boolean = true
) {
    ARTWORK("Carátula", isRequired = false, defaultVisible = true),
    TRACK_INFO("Título y artista", isRequired = true, defaultVisible = true),
    AUDIO_BADGES("Badges de códec / bitrate", isRequired = false, defaultVisible = true),
    INLINE_LYRICS("Letras en línea", isRequired = false, defaultVisible = false),
    PROGRESS_BAR("Barra de progreso", isRequired = true, defaultVisible = true),
    PRIMARY_CONTROLS("Controles principales", isRequired = true, defaultVisible = true),
    QUICK_ACTIONS("Accesos rápidos (4 slots)", isRequired = false, defaultVisible = true)
}

enum class QuickActionSlot(val displayName: String) {
    FAVORITE("Favorito"),
    QUEUE("Cola"),
    EQUALIZER("Ecualizador"),
    LYRICS("Letras"),
    SLEEP_TIMER("Sleep Timer"),
    PLAYBACK_SPEED("Velocidad"),
    OPEN_FOLDER("Carpeta"),
    ADD_TO_PLAYLIST("Agregar a Playlist"),
    SHUFFLE("Aleatorio"),
    REPEAT("Repetir"),
    SHARE("Compartir"),
    AUDIO_OUTPUT("Salida de audio")
}

data class PlayerBlockItem(
    val type: PlayerBlockType,
    val isVisible: Boolean = type.defaultVisible
)

data class PlayerLayoutConfig(
    val blocks: List<PlayerBlockItem> = defaultBlocks(),
    val quickActionSlots: List<QuickActionSlot> = defaultQuickActions()
) {
    val visibleBlocks: List<PlayerBlockItem>
        get() = blocks.filter { it.isVisible }

    fun moveBlock(fromIndex: Int, toIndex: Int): PlayerLayoutConfig {
        if (fromIndex !in blocks.indices || toIndex !in blocks.indices || fromIndex == toIndex) return this
        val updated = blocks.toMutableList()
        val moved = updated.removeAt(fromIndex)
        updated.add(toIndex, moved)
        return copy(blocks = updated)
    }

    fun toggleBlockVisibility(type: PlayerBlockType): PlayerLayoutConfig {
        if (type.isRequired) return this
        return copy(
            blocks = blocks.map { item ->
                if (item.type == type) item.copy(isVisible = !item.isVisible) else item
            }
        )
    }

    /**
     * Asigna una acción a un slot (0..3). Si esa acción ya existe en otro slot,
     * intercambia ambas posiciones automáticamente para evitar duplicados.
     */
    fun updateQuickActionSlot(slotIndex: Int, newAction: QuickActionSlot): PlayerLayoutConfig {
        if (slotIndex !in quickActionSlots.indices) return this
        val updated = quickActionSlots.toMutableList()
        val existingIndex = updated.indexOf(newAction)
        if (existingIndex != -1 && existingIndex != slotIndex) {
            updated[existingIndex] = updated[slotIndex]
        }
        updated[slotIndex] = newAction
        return copy(quickActionSlots = updated)
    }

    fun toJson(): String {
        val root = JSONObject()
        val blocksArray = JSONArray()
        blocks.forEach { block ->
            blocksArray.put(
                JSONObject()
                    .put("type", block.type.name)
                    .put("visible", block.isVisible)
            )
        }
        val slotsArray = JSONArray()
        quickActionSlots.forEach { slot -> slotsArray.put(slot.name) }

        return root
            .put("blocks", blocksArray)
            .put("slots", slotsArray)
            .toString()
    }

    companion object {
        const val QUICK_ACTION_COUNT = 4

        fun defaultBlocks(): List<PlayerBlockItem> = listOf(
            PlayerBlockItem(PlayerBlockType.ARTWORK, true),
            PlayerBlockItem(PlayerBlockType.TRACK_INFO, true),
            PlayerBlockItem(PlayerBlockType.AUDIO_BADGES, true),
            PlayerBlockItem(PlayerBlockType.INLINE_LYRICS, false),
            PlayerBlockItem(PlayerBlockType.PROGRESS_BAR, true),
            PlayerBlockItem(PlayerBlockType.PRIMARY_CONTROLS, true),
            PlayerBlockItem(PlayerBlockType.QUICK_ACTIONS, true)
        )

        fun defaultQuickActions(): List<QuickActionSlot> = listOf(
            QuickActionSlot.FAVORITE,
            QuickActionSlot.QUEUE,
            QuickActionSlot.EQUALIZER,
            QuickActionSlot.LYRICS
        )

        // Presets listos para usar en el editor
        val PresetClassic = PlayerLayoutConfig()

        val PresetAudiophile = PlayerLayoutConfig(
            blocks = listOf(
                PlayerBlockItem(PlayerBlockType.AUDIO_BADGES, true),
                PlayerBlockItem(PlayerBlockType.ARTWORK, true),
                PlayerBlockItem(PlayerBlockType.TRACK_INFO, true),
                PlayerBlockItem(PlayerBlockType.PROGRESS_BAR, true),
                PlayerBlockItem(PlayerBlockType.PRIMARY_CONTROLS, true),
                PlayerBlockItem(PlayerBlockType.QUICK_ACTIONS, true),
                PlayerBlockItem(PlayerBlockType.INLINE_LYRICS, false)
            ),
            quickActionSlots = listOf(
                QuickActionSlot.EQUALIZER,
                QuickActionSlot.AUDIO_OUTPUT,
                QuickActionSlot.OPEN_FOLDER,
                QuickActionSlot.QUEUE
            )
        )

        val PresetPodcastAndSleep = PlayerLayoutConfig(
            quickActionSlots = listOf(
                QuickActionSlot.SLEEP_TIMER,
                QuickActionSlot.PLAYBACK_SPEED,
                QuickActionSlot.OPEN_FOLDER,
                QuickActionSlot.ADD_TO_PLAYLIST
            )
        )

        val PresetLyricsFirst = PlayerLayoutConfig(
            blocks = listOf(
                PlayerBlockItem(PlayerBlockType.TRACK_INFO, true),
                PlayerBlockItem(PlayerBlockType.ARTWORK, true),
                PlayerBlockItem(PlayerBlockType.INLINE_LYRICS, true),
                PlayerBlockItem(PlayerBlockType.PROGRESS_BAR, true),
                PlayerBlockItem(PlayerBlockType.PRIMARY_CONTROLS, true),
                PlayerBlockItem(PlayerBlockType.QUICK_ACTIONS, true),
                PlayerBlockItem(PlayerBlockType.AUDIO_BADGES, false)
            )
        )

        fun fromJson(raw: String?): PlayerLayoutConfig {
            if (raw.isNullOrBlank()) return PlayerLayoutConfig()
            return runCatching {
                val root = JSONObject(raw)
                val parsedBlocks = mutableListOf<PlayerBlockItem>()
                val blocksArray = root.optJSONArray("blocks")
                if (blocksArray != null) {
                    for (i in 0 until blocksArray.length()) {
                        val obj = blocksArray.getJSONObject(i)
                        val type = PlayerBlockType.entries.firstOrNull { it.name == obj.optString("type") }
                            ?: continue
                        val visible = if (type.isRequired) true else obj.optBoolean("visible", type.defaultVisible)
                        if (parsedBlocks.none { it.type == type }) {
                            parsedBlocks.add(PlayerBlockItem(type, visible))
                        }
                    }
                }
                // Migración segura: añade bloques nuevos agregados en futuras versiones
                PlayerBlockType.entries.forEach { type ->
                    if (parsedBlocks.none { it.type == type }) {
                        parsedBlocks.add(PlayerBlockItem(type, type.defaultVisible))
                    }
                }

                val parsedSlots = mutableListOf<QuickActionSlot>()
                val slotsArray = root.optJSONArray("slots")
                if (slotsArray != null) {
                    for (i in 0 until slotsArray.length()) {
                        val slot = QuickActionSlot.entries.firstOrNull { it.name == slotsArray.optString(i) }
                            ?: continue
                        if (slot !in parsedSlots && parsedSlots.size < QUICK_ACTION_COUNT) {
                            parsedSlots.add(slot)
                        }
                    }
                }
                defaultQuickActions().forEach { fallback ->
                    if (parsedSlots.size < QUICK_ACTION_COUNT && fallback !in parsedSlots) {
                        parsedSlots.add(fallback)
                    }
                }

                PlayerLayoutConfig(
                    blocks = parsedBlocks,
                    quickActionSlots = parsedSlots.take(QUICK_ACTION_COUNT)
                )
            }.getOrDefault(PlayerLayoutConfig())
        }
    }
}

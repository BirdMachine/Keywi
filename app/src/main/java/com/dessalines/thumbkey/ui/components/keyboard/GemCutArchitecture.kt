package com.dessalines.thumbkey.ui.components.keyboard

/**
 * Keywi's three independent customization axes.
 *
 * Theme = appearance. It owns no key positions or actions.
 * Facet = physical topology / geometry. A facet owns regions and key placement,
 *         but not the user's language/content mapping.
 * Layout = content/action mapping projected onto a compatible facet.
 *
 * Keeping these types separate is intentional: Neon Aviary should look like
 * Neon Aviary whether it is painted onto ME-Like or HK-Like, and a layout
 * should be reusable without smuggling geometry into its identity.
 */
@JvmInline
value class ThemeId(
    val value: String,
)

@JvmInline
value class LayoutId(
    val value: String,
)

enum class FacetId {
    /** Existing MessageEase-inspired Keywi geometry. */
    ME_LIKE,

    /** Dense desktop/power-user geometry inspired by Hacker's Keyboard. */
    HK_LIKE,
}

data class GemCutSelection(
    val facet: FacetId = FacetId.ME_LIKE,
    val layout: LayoutId,
    val theme: ThemeId,
)

/**
 * Frame-level capabilities are necessary, not sufficient: a particular character
 * layout, mode or user configuration may omit an otherwise supported action.
 * Tutorials must check the actual mapping before requiring a specific gesture.
 */
enum class FacetCapability {
    TAP_KEYS,
    LAYERS,
    DIRECTIONAL_KEY_SWIPES,
    CHARACTER_LAYOUTS,
    CUSTOM_BOARDS,
    TOOL_DECK,
    SIZE_AND_POSITION,
    DESKTOP_CONTROL_LAYER,
}

/** Geometry capability description; deliberately contains no theme values. */
data class FacetSpec(
    val id: FacetId,
    val displayName: String,
    val description: String,
    val capabilities: Set<FacetCapability>,
) {
    val supportsLayers: Boolean get() = supports(FacetCapability.LAYERS)
    val supportsCustomBoards: Boolean get() = supports(FacetCapability.CUSTOM_BOARDS)

    fun supports(capability: FacetCapability): Boolean = capability in capabilities
}

object KeywiFacets {
    val meLike =
        FacetSpec(
            id = FacetId.ME_LIKE,
            displayName = "ME-Like",
            description = "Keywi's MessageEase-like facet: a central 3×3 surface with persistent surrounding controls.",
            capabilities = setOf(
                FacetCapability.TAP_KEYS,
                FacetCapability.LAYERS,
                FacetCapability.DIRECTIONAL_KEY_SWIPES,
                FacetCapability.CHARACTER_LAYOUTS,
                FacetCapability.CUSTOM_BOARDS,
                FacetCapability.TOOL_DECK,
                FacetCapability.SIZE_AND_POSITION,
            ),
        )

    val hkLike =
        FacetSpec(
            id = FacetId.HK_LIKE,
            displayName = "HK-Like",
            description = "Dense Hacker's Keyboard-inspired power-user facet with desktop-like rows and controls.",
            capabilities = setOf(
                FacetCapability.TAP_KEYS,
                FacetCapability.LAYERS,
                FacetCapability.DESKTOP_CONTROL_LAYER,
            ),
        )

    val all = listOf(meLike, hkLike)

    fun spec(facet: FacetId): FacetSpec = all.first { it.id == facet }
}

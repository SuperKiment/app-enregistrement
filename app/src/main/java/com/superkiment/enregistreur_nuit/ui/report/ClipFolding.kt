package com.kiment.nightrecorder.ui.report

import com.kiment.nightrecorder.data.db.ClipCategory
import com.kiment.nightrecorder.data.db.ClipEntity

/**
 * Règle de repli du rapport (FR-4 2.1) : les bruits de sommeil sans intérêt
 * (respiration, mouvements du lit) sont regroupés sous une ligne dépliable.
 * Jamais repliés : favoris, incidents, clips non classifiés.
 *
 * Nota : pas de critère de durée — chaque clip embarque ~5 s de pre-roll et
 * ~3 s de hangover, la durée ne discrimine donc rien.
 */
fun isFoldable(clip: ClipEntity): Boolean =
    !clip.incident && !clip.favorite &&
        ClipCategory.fromKey(clip.category)?.insignificant == true

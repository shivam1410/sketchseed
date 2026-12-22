package com.shivam.sketchseed.ui.round

import androidx.annotation.ArrayRes
import androidx.annotation.StringRes
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.Skill

@get:StringRes
val Skill.label: Int
    get() = when (this) {
        Skill.MIX -> R.string.skill_mix
        Skill.LINES -> R.string.skill_lines
        Skill.SHAPES -> R.string.skill_shapes
        Skill.PROPORTION -> R.string.skill_proportion
        Skill.SHADING -> R.string.skill_shading
    }

/** The exercises for a skill. A mix never asks: it settles on a real skill each day. */
@get:ArrayRes
val Skill.twists: Int
    get() = when (this) {
        Skill.MIX, Skill.LINES -> R.array.twists_lines
        Skill.SHAPES -> R.array.twists_shapes
        Skill.PROPORTION -> R.array.twists_proportion
        Skill.SHADING -> R.array.twists_shading
    }

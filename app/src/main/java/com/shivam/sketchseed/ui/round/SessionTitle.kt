package com.shivam.sketchseed.ui.round

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.shivam.sketchseed.R
import com.shivam.sketchseed.domain.model.Round

/**
 * What to call [round] on screen.
 *
 * A null round that is not [random] is everything drawn before rounds existed, back when the app was a hundred days.
 * That is worked out here rather than written into old records, so an old backup
 * restored later reads the same way.
 */
@Composable
fun sessionTitle(round: Round?, random: Boolean = false): String = when {
    random -> stringResource(R.string.session_random)
    round == null -> stringResource(R.string.session_before)
    round.title.isBlank() -> stringResource(R.string.session_untitled, round.id)
    else -> round.title
}

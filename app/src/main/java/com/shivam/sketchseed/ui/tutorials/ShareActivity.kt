package com.shivam.sketchseed.ui.tutorials

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.lifecycleScope
import com.shivam.sketchseed.R
import com.shivam.sketchseed.SketchSeedApplication
import com.shivam.sketchseed.tutorials.Tutorial
import com.shivam.sketchseed.tutorials.TutorialKind
import com.shivam.sketchseed.tutorials.YouTubeLink
import com.shivam.sketchseed.ui.theme.SketchSeedTheme
import java.io.IOException
import kotlinx.coroutines.launch

/**
 * Receives a link shared from YouTube, saves it, and gets out of the way.
 *
 * See-through and separate from MainActivity on purpose: sharing should leave you
 * in YouTube where you were, with a toast, not drop you into another app. The only
 * thing it ever draws is the question a link to both a video and a playlist raises.
 */
class ShareActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val link = intent.getStringExtra(Intent.EXTRA_TEXT)?.let(YouTubeLink::find)
        val video = link?.videoId?.let { Tutorial(TutorialKind.VIDEO, it) }
        val playlist = link?.playlistId?.let { Tutorial(TutorialKind.PLAYLIST, it) }

        when {
            video != null && playlist != null -> setContent {
                SketchSeedTheme {
                    VideoOrPlaylistDialog(
                        onVideo = { save(video) },
                        onPlaylist = { save(playlist) },
                        onDismiss = ::finish,
                    )
                }
            }

            else -> (video ?: playlist)?.let(::save) ?: finishWith(R.string.tutorial_not_youtube)
        }
    }

    private fun save(tutorial: Tutorial) {
        val app = application as SketchSeedApplication
        lifecycleScope.launch {
            val message = try {
                val added = app.container.tutorialRepository.add(tutorial)
                app.refreshTutorialDetails()
                when {
                    !added -> R.string.tutorial_already_saved
                    tutorial.kind == TutorialKind.VIDEO -> R.string.tutorial_video_saved
                    else -> R.string.tutorial_playlist_saved
                }
            } catch (e: IOException) {
                Log.e(TAG, "Could not save a shared tutorial", e)
                R.string.tutorial_save_failed
            }
            finishWith(message)
        }
    }

    private fun finishWith(messageId: Int) {
        Toast.makeText(applicationContext, messageId, Toast.LENGTH_SHORT).show()
        finish()
    }

    companion object {
        private const val TAG = "ShareActivity"

        /** Sends pasted text down the same path as a share from YouTube. */
        fun intentFor(context: Context, text: String): Intent =
            Intent(context, ShareActivity::class.java)
                .setAction(Intent.ACTION_SEND)
                .putExtra(Intent.EXTRA_TEXT, text)
    }
}

@Composable
private fun VideoOrPlaylistDialog(
    onVideo: () -> Unit,
    onPlaylist: () -> Unit,
    onDismiss: () -> Unit,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.tutorial_choose_title)) },
        text = { Text(stringResource(R.string.tutorial_choose_body)) },
        confirmButton = {
            TextButton(onClick = onPlaylist) { Text(stringResource(R.string.tutorial_choose_playlist)) }
        },
        dismissButton = {
            TextButton(onClick = onVideo) { Text(stringResource(R.string.tutorial_choose_video)) }
        },
    )
}

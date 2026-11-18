package org.schabi.newpipe.tournesol.ui.detail

import android.content.Context
import android.text.InputType
import android.view.LayoutInflater
import android.widget.TextView
import androidx.appcompat.app.AlertDialog
import androidx.core.view.isVisible
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.Disposable
import java.time.OffsetDateTime
import org.schabi.newpipe.R
import org.schabi.newpipe.database.stream.model.StreamEntity
import org.schabi.newpipe.databinding.DialogEditTextBinding
import org.schabi.newpipe.extractor.stream.StreamInfo
import org.schabi.newpipe.tournesol.CompareRepository
import org.schabi.newpipe.tournesol.CompareScoreStore
import org.schabi.newpipe.tournesol.ui.compare.RateLaterStore

internal object RateLaterButtons {
    fun observeChanges(context: Context, onChange: () -> Unit): Disposable = RateLaterStore.shared(context).changes()
        .observeOn(AndroidSchedulers.mainThread())
        .subscribe { onChange() }

    fun update(rateLaterButton: TextView, noteButton: TextView, info: StreamInfo) {
        val context = rateLaterButton.context
        val uid = uidOf(info)
        val store = RateLaterStore.shared(context)
        val compared = uid != null && CompareScoreStore.shared(context).hasComparisonWith(uid)
        rateLaterButton.isVisible = uid != null && showsRateLater(store, uid, compared)
        noteButton.isVisible = uid != null
        if (uid != null) {
            rateLaterButton.setCompoundDrawablesWithIntrinsicBounds(0, rateLaterIcon(store, uid, compared), 0, 0)
            noteButton.setCompoundDrawablesWithIntrinsicBounds(0, noteIcon(store, uid), 0, 0)
        }
    }

    fun toggle(context: Context, info: StreamInfo) {
        val uid = uidOf(info) ?: return
        val compared = CompareScoreStore.shared(context).hasComparisonWith(uid)
        toggle(RateLaterStore.shared(context), uid, compared, StreamEntity(info), OffsetDateTime.now())
    }

    fun showNoteDialog(context: Context, info: StreamInfo, bookmark: Boolean) {
        val uid = uidOf(info) ?: return
        val store = RateLaterStore.shared(context)
        val dialogBinding = DialogEditTextBinding.inflate(LayoutInflater.from(context))
        dialogBinding.dialogEditText.maxLines = 4
        dialogBinding.dialogEditText.inputType = InputType.TYPE_CLASS_TEXT or
            InputType.TYPE_TEXT_FLAG_CAP_SENTENCES or
            InputType.TYPE_TEXT_FLAG_MULTI_LINE
        dialogBinding.dialogEditText.setHint(R.string.rate_later_note_hint)
        dialogBinding.dialogEditText.setText(store.noteOf(uid))
        dialogBinding.dialogEditText.setSelection(dialogBinding.dialogEditText.text?.length ?: 0)
        AlertDialog.Builder(context)
            .setTitle(R.string.rate_later_note)
            .setView(dialogBinding.root)
            .setNegativeButton(R.string.cancel, null)
            .setPositiveButton(R.string.ok) { _, _ ->
                val note = dialogBinding.dialogEditText.text?.toString().orEmpty().trim()
                if (bookmark) {
                    store.flag(uid, StreamEntity(info), OffsetDateTime.now(), note)
                } else {
                    store.setNote(uid, StreamEntity(info), OffsetDateTime.now(), note, bookmark = false)
                }
            }
            .show()
    }

    fun showsRateLater(store: RateLaterStore, uid: String, compared: Boolean): Boolean = !compared || store.isBookmarked(uid)

    fun rateLaterIcon(store: RateLaterStore, uid: String, compared: Boolean): Int {
        val filled = if (compared) store.isBookmarked(uid) else store.isFlagged(uid)
        return if (filled) R.drawable.ic_bookmark else R.drawable.ic_bookmark_border
    }

    fun noteIcon(store: RateLaterStore, uid: String): Int = if (store.noteOf(uid).isBlank()) R.drawable.ic_note_add else R.drawable.ic_edit_note

    fun toggle(store: RateLaterStore, uid: String, compared: Boolean, stream: StreamEntity, now: OffsetDateTime) {
        when {
            compared -> store.delete(uid)
            store.isFlagged(uid) -> store.unflag(uid)
            else -> store.flag(uid, stream, now)
        }
    }

    private fun uidOf(info: StreamInfo): String? = CompareRepository.buildTournesolUid(info.url, info.serviceId)
}

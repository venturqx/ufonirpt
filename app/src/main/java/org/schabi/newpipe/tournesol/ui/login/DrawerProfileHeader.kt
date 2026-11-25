package org.schabi.newpipe.tournesol.ui.login

import android.text.SpannableStringBuilder
import android.text.Spanned
import android.text.style.DynamicDrawableSpan
import android.text.style.ForegroundColorSpan
import android.text.style.ImageSpan
import android.text.style.RelativeSizeSpan
import android.text.style.TypefaceSpan
import android.util.Log
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import io.reactivex.rxjava3.android.schedulers.AndroidSchedulers
import io.reactivex.rxjava3.disposables.Disposable
import org.schabi.newpipe.R
import org.schabi.newpipe.databinding.DrawerHeaderBinding
import org.schabi.newpipe.fragments.MainFragment
import org.schabi.newpipe.tournesol.REGISTER_URL
import org.schabi.newpipe.tournesol.TournesolAuthManager
import org.schabi.newpipe.tournesol.TournesolProfile
import org.schabi.newpipe.tournesol.ui.compare.CompareHistoryActivity
import org.schabi.newpipe.util.external_communication.ShareUtils

internal class DrawerProfileHeader(
    private val activity: AppCompatActivity,
    private val binding: DrawerHeaderBinding
) {
    private var profileLoad: Disposable? = null

    init {
        activity.supportFragmentManager.setFragmentResultListener(TournesolLoginDialog.REQUEST_KEY, activity) { _, _ ->
            refresh()
            notifyAuthChanged()
        }
        binding.drawerHeaderLoginButton.setOnClickListener {
            TournesolLoginDialog().show(activity.supportFragmentManager, null)
        }
        binding.drawerHeaderRegisterButton.setOnClickListener {
            ShareUtils.openUrlInBrowser(activity, REGISTER_URL)
        }
        binding.drawerHeaderSeeHistoryButton.setOnClickListener {
            CompareHistoryActivity.start(activity)
        }
        binding.drawerHeaderLogoutButton.setOnClickListener {
            TournesolAuthManager.clearAuthState(activity)
            refresh()
            notifyAuthChanged()
        }
        refresh()
    }

    fun refresh() {
        profileLoad?.dispose()
        profileLoad = TournesolAuthManager.loadProfile(activity)
            .observeOn(AndroidSchedulers.mainThread())
            .subscribe(::render) { Log.e(TAG, "Could not load Tournesol profile", it) }
    }

    fun dispose() {
        profileLoad?.dispose()
    }

    private fun render(profile: TournesolProfile) {
        val username = profile.username
        if (username != null) {
            binding.drawerHeaderProfileUsername.text = profileText(username, profile.comparisonCount)
        }
        val loggedIn = username != null
        binding.drawerHeaderProfileUsername.isVisible = loggedIn
        binding.drawerHeaderSeeHistoryButton.isVisible = loggedIn
        binding.drawerHeaderLogoutButton.isVisible = loggedIn
        binding.drawerHeaderLoginButton.isVisible = !loggedIn
        binding.drawerHeaderRegisterButton.isVisible = !loggedIn
    }

    private fun profileText(username: String, comparisonCount: Int?): CharSequence {
        val text = SpannableStringBuilder()
        text.append(activity.getString(R.string.tournesol_hi_greeting)).append(" ")
        val nameStart = text.length
        text.append(username).append("  ")
        text.setSpan(TypefaceSpan("sans-serif-medium"), nameStart, nameStart + username.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        val iconSize = binding.drawerHeaderProfileUsername.textSize.toInt()
        ContextCompat.getDrawable(activity, R.drawable.logo_small)?.let { logo ->
            logo.setBounds(0, 0, iconSize, iconSize)
            text.setSpan(
                ImageSpan(logo, DynamicDrawableSpan.ALIGN_CENTER),
                text.length - 1,
                text.length,
                Spanned.SPAN_EXCLUSIVE_EXCLUSIVE
            )
        }
        if (comparisonCount != null) {
            text.append(" ")
            val countStart = text.length
            text.append(comparisonCount.toString())
            text.setSpan(ForegroundColorSpan(COUNT_COLOR), countStart, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
            text.setSpan(RelativeSizeSpan(COUNT_TEXT_SCALE), countStart, text.length, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE)
        }
        return text
    }

    private fun notifyAuthChanged() {
        (activity.supportFragmentManager.findFragmentById(R.id.fragment_holder) as? MainFragment)
            ?.notifyAuthChanged()
    }

    private companion object {
        const val TAG = "DrawerProfileHeader"
        const val COUNT_COLOR = 0x99FFFFFF.toInt()
        const val COUNT_TEXT_SCALE = 0.85f
    }
}

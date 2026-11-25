package org.schabi.newpipe.settings.tabs

import android.content.Context
import androidx.annotation.DrawableRes
import androidx.fragment.app.Fragment
import org.schabi.newpipe.extractor.ServiceList
import org.schabi.newpipe.fragments.list.kiosk.KioskFragment
import org.schabi.newpipe.tournesol.ui.TournesolKioskFragment
import org.schabi.newpipe.util.KioskTranslator

internal class SpecificKioskTab(private val id: Int, private val kioskId: String) : Tab() {
    override fun getTabId(): Int = id

    override fun getTabName(context: Context): String = KioskTranslator.getTranslatedKioskName(kioskId, context)

    @DrawableRes
    override fun getTabIconRes(context: Context): Int = KioskTranslator.getKioskIcon(kioskId)

    override fun getFragment(context: Context): Fragment {
        val serviceId = ServiceList.YouTube.serviceId
        return if (kioskId.equals("Tournesol", ignoreCase = true)) {
            TournesolKioskFragment.getInstance(serviceId, kioskId)
        } else {
            KioskFragment.getInstance(serviceId, kioskId)
        }
    }
}

package uk.akane.omni.ui.fragments.settings

import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.graphics.drawable.Drawable
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.commit
import androidx.preference.PreferenceFragmentCompat
import com.google.android.material.appbar.AppBarLayout
import com.google.android.material.appbar.MaterialToolbar
import uk.akane.omni.R
import uk.akane.omni.logic.padForSystemBars
import uk.akane.omni.ui.fragments.BaseFragment

class MainSettingsFragment : BaseFragment() {
    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val rootView = inflater.inflate(R.layout.fragment_top_settings, container, false)
        rootView.findViewById<AppBarLayout>(R.id.appbarlayout)!!.padForSystemBars()
        rootView.findViewById<MaterialToolbar>(R.id.topAppBar)!!.title = getString(R.string.settings)
        childFragmentManager.commit { replace(R.id.settings, MainSettingsTopFragment()) }
        return rootView
    }
}

class MainSettingsTopFragment : PreferenceFragmentCompat() {
    override fun onCreatePreferences(savedInstanceState: Bundle?, rootKey: String?) {
        setPreferencesFromResource(R.xml.settings_top, rootKey)
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        view.setBackgroundResource(R.drawable.manga_paper)
        listView.padForSystemBars()
    }

    override fun setDivider(divider: Drawable?) {
        super.setDivider(ColorDrawable(Color.TRANSPARENT))
    }

    override fun setDividerHeight(height: Int) {
        super.setDividerHeight(0)
    }

    override fun onDestroy() {
        // Work around b/331383944: PreferenceFragmentCompat permanently mutates activity theme (enables vertical scrollbars)
        requireContext().theme.applyStyle(R.style.Theme_Omni, true)
        super.onDestroy()
    }
}

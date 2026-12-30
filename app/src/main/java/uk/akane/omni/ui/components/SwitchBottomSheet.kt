package uk.akane.omni.ui.components

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.commit
import com.google.android.material.bottomsheet.BottomSheetDialogFragment
import com.google.android.material.button.MaterialButton
import uk.akane.omni.R
import uk.akane.omni.ui.fragments.CompassFragment
import uk.akane.omni.ui.fragments.FlashlightFragment
import uk.akane.omni.ui.fragments.LevelFragment
import uk.akane.omni.ui.fragments.RulerFragment

/** Swaps the tool on screen for another one. */
class SwitchBottomSheet : BottomSheetDialogFragment() {

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View? {
        val rootView = inflater.inflate(R.layout.switch_bottom_sheet, container, false)
        val current = parentFragmentManager.findFragmentById(R.id.container)
        listOf(
            R.id.compass_btn to CompassFragment::class.java,
            R.id.spirit_leveler_btn to LevelFragment::class.java,
            R.id.ruler_btn to RulerFragment::class.java,
            R.id.flashlight_btn to FlashlightFragment::class.java,
        ).forEach { (id, tool) ->
            val button = rootView.findViewById<MaterialButton>(id)
            if (tool.isInstance(current)) {
                button.isChecked = true
            } else {
                button.setOnClickListener {
                    parentFragmentManager.commit { replace(R.id.container, tool, null) }
                    dismiss()
                }
            }
        }
        return rootView
    }

}

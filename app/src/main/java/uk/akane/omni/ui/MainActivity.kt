package uk.akane.omni.ui

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import uk.akane.omni.R
import uk.akane.omni.logic.enableEdgeToEdgeProperly
import uk.akane.omni.ui.fragments.FlashlightFragment
import uk.akane.omni.ui.fragments.LevelFragment
import uk.akane.omni.ui.fragments.RulerFragment

class MainActivity : AppCompatActivity() {

    private var ready: Boolean = false

    override fun onCreate(savedInstanceState: Bundle?) {
        installSplashScreen().setKeepOnScreenCondition { !ready }
        super.onCreate(savedInstanceState)
        enableEdgeToEdgeProperly()
        setContentView(R.layout.activity_main)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)

        if (savedInstanceState != null) {
            // Restored fragments do not report back; do not hold the splash screen for them.
            postComplete()
        } else {
            val tool = when (intent.getIntExtra("targetFragment", 0)) {
                1 -> LevelFragment()
                2 -> RulerFragment()
                3 -> FlashlightFragment()
                else -> null
            }
            if (tool != null) {
                // No back stack entry, so Back returns to the Arsenal home screen.
                supportFragmentManager.commit { replace(R.id.container, tool) }
                postComplete()
            }
        }
    }

    fun postComplete() = run { ready = true }

    fun isInflationStarted() = ready

    fun startFragment(frag: Fragment, args: (Bundle.() -> Unit)? = null) {
        supportFragmentManager.commit {
            addToBackStack(System.currentTimeMillis().toString())
            hide(supportFragmentManager.fragments.last())
            replace(R.id.container, frag.apply { args?.let { arguments = Bundle().apply(it) } })
        }
    }

}
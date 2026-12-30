package uk.akane.omni.ui

import android.os.Bundle
import android.view.WindowManager
import androidx.appcompat.app.AppCompatActivity
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.fragment.app.Fragment
import androidx.fragment.app.commit
import uk.akane.omni.R
import uk.akane.omni.logic.enableEdgeToEdgeProperly
import uk.akane.omni.ui.fragments.CompassFragment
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
            // No back stack entry, so Back returns to the Arsenal home screen.
            val target = intent.getIntExtra("targetFragment", 0)
            supportFragmentManager.commit {
                replace(
                    R.id.container,
                    when (target) {
                        1 -> LevelFragment()
                        2 -> RulerFragment()
                        3 -> FlashlightFragment()
                        else -> CompassFragment()
                    },
                )
            }
            // The compass lets go of the splash screen at its first reading.
            if (target in 1..3) postComplete()
        }
    }

    fun postComplete() {
        ready = true
    }

    fun startFragment(frag: Fragment) {
        supportFragmentManager.commit {
            addToBackStack(System.currentTimeMillis().toString())
            replace(R.id.container, frag)
        }
    }

}
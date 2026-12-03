package com.interlude.app

import android.app.KeyguardManager
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import androidx.activity.ComponentActivity
import androidx.activity.OnBackPressedCallback
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf

/**
 * The floating window. It is launched by [GuardService] on top of the guarded app.
 * It finishes itself as soon as you leave it, so it never lingers.
 */
class FloatingActivity : ComponentActivity() {

    private val params = mutableStateOf(FloatParams())

    private fun read(i: Intent, launchId: Int) = FloatParams(
        mode = i.getStringExtra(GuardService.EXTRA_MODE) ?: MODE_OPEN,
        pkg = i.getStringExtra(GuardService.EXTRA_PKG) ?: "",
        groupId = i.getLongExtra(GuardService.EXTRA_GROUP, -1L),
        mult = i.getIntExtra(GuardService.EXTRA_MULT, 1),
        launchId = launchId,
        sinceCheck = i.getIntExtra(GuardService.EXTRA_SINCE, 0)
    )

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        Store.init(this)
        params.value = read(intent, 1)
        GuardService.instance?.onFloatingShown()

        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            override fun handleOnBackPressed() {
                closePressed()
            }
        })

        setContent {
            val st by Store.state.collectAsState()
            InterludeTheme(effectivePalette(st), st.settings.mode, st.settings.font, st.settings.tickAnim) {
                FloatingRoot(
                    p = params.value,
                    st = st,
                    onContinue = { over -> continuePressed(over) },
                    onClose = { closePressed() },
                    onFrozen = { mins -> frozenPressed(mins) }
                )
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        params.value = read(intent, params.value.launchId + 1)
        GuardService.instance?.onFloatingShown()
    }

    private fun continuePressed(over: Boolean) {
        val p = params.value
        val svc = GuardService.instance
        when (p.mode) {
            MODE_CHECKIN -> svc?.onCheckinContinue()
            MODE_SLEEP -> svc?.onSleepContinue(p.pkg, p.groupId)
            else -> svc?.onContinue(p.pkg, p.groupId, over, p.mult)
        }
        finish()
    }

    private fun closePressed() {
        val p = params.value
        val svc = GuardService.instance
        if (svc == null) {
            // The service is off, so fall back to a plain trip to the home screen.
            startActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
        } else if (p.mode == MODE_TIMESUP) {
            svc.onTimesUpOk()
        } else {
            svc.onFloatClose(p.mode)
        }
        finish()
    }

    private fun frozenPressed(mins: Int) {
        val p = params.value
        Store.freeze(mins)
        GuardService.instance?.onFrozen(p.pkg, p.groupId)
        finish()
    }

    /** A real leave (Home, Recents) closes the window. */
    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        if (!isFinishing && !isChangingConfigurations) finish()
    }

    /** Leaving the window closes it, except when the screen is off or locked: keep it for when the screen returns. */
    override fun onStop() {
        super.onStop()
        val pm = getSystemService(PowerManager::class.java)
        val km = getSystemService(KeyguardManager::class.java)
        val interactive = pm.isInteractive && !km.isKeyguardLocked
        if (!isFinishing && !isChangingConfigurations && interactive) finish()
    }

    override fun onDestroy() {
        GuardService.instance?.onFloatingGone()
        super.onDestroy()
    }
}

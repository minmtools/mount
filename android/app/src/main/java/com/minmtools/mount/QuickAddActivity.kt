package com.minmtools.mount

import android.os.Bundle
import androidx.activity.compose.setContent
import com.minmtools.mount.ui.MountTheme
import com.minmtools.mount.ui.QuickAdd

class QuickAddActivity : LedgerActivity() {
    companion object {
        const val START_WITH_INCOME = "start_with_income"
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val account = store.account() ?: return finish()
        setContent {
            MountTheme {
                QuickAdd(account, intent.getBooleanExtra(START_WITH_INCOME, false)) { movement ->
                    if (!isFinishing && persist { store.record(movement) }) {
                        setResult(RESULT_OK)
                        finish()
                    }
                }
            }
        }
    }
}

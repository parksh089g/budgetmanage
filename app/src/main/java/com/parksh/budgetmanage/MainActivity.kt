package com.parksh.budgetmanage

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import com.parksh.budgetmanage.ui.BudgetRoot
import com.parksh.budgetmanage.ui.BudgetTheme
import com.parksh.budgetmanage.ui.BudgetViewModel

class MainActivity : ComponentActivity() {

    private val viewModel: BudgetViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            BudgetTheme {
                BudgetRoot(viewModel)
            }
        }
    }
}

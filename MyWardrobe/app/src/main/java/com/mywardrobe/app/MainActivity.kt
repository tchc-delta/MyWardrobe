package com.mywardrobe.app

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.lifecycle.viewmodel.compose.viewModel
import com.mywardrobe.app.ui.WardrobeScreen
import com.mywardrobe.app.viewmodel.WardrobeViewModel

class MainActivity : ComponentActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContent {
      MaterialTheme {
        Surface {
          val vm: WardrobeViewModel = viewModel()
          WardrobeScreen(viewModel = vm)
        }
      }
    }
  }
}

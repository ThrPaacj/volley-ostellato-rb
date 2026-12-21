package it.volley.ostellato

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import it.volley.ostellato.data.RefreshRepository
import it.volley.ostellato.data.VolleyDatabase
import it.volley.ostellato.ui.VolleyApp
import it.volley.ostellato.ui.VolleyViewModel
import it.volley.ostellato.ui.VolleyViewModelFactory
import it.volley.ostellato.ui.theme.VolleyOstellatoTheme

class MainActivity : ComponentActivity() {
    private val db by lazy { VolleyDatabase.create(applicationContext) }
    private val refreshRepo by lazy { RefreshRepository(db) }

    override fun onCreate(savedInstanceState: Bundle?) {
        // Android 15+ (targetSdk 36) edge-to-edge compliance: deep navy header
        // flows behind a transparent status bar with light icons; light canvas
        // flows cleanly behind the navigation bar.
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.light(Color.TRANSPARENT, Color.TRANSPARENT),
        )
        super.onCreate(savedInstanceState)
        val dao = db.volleyDao()
        setContent {
            VolleyOstellatoTheme {
                val vm: VolleyViewModel = viewModel(
                    factory = VolleyViewModelFactory(dao, refreshRepo = refreshRepo),
                )
                VolleyApp(vm)
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
fun VolleyAppPreview() {
    VolleyOstellatoTheme {
        Text("Volley Ostellato")
    }
}

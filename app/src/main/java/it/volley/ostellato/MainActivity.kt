package it.volley.ostellato

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.viewmodel.compose.viewModel
import it.volley.ostellato.data.RefreshRepository
import it.volley.ostellato.data.VolleyDatabase
import it.volley.ostellato.ui.VolleyApp
import it.volley.ostellato.ui.VolleyViewModel
import it.volley.ostellato.ui.VolleyViewModelFactory

class MainActivity : ComponentActivity() {
    private val db by lazy { VolleyDatabase.create(applicationContext) }
    private val refreshRepo by lazy { RefreshRepository(db) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val dao = db.volleyDao()
        setContent {
            MaterialTheme {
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
    MaterialTheme {
        Text("Volley Ostellato")
    }
}

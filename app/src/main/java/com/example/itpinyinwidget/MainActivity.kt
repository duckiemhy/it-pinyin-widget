package com.example.itpinyinwidget

import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.example.itpinyinwidget.data.VocabRepository
import com.example.itpinyinwidget.widget.PinyinWidgetReceiver
import com.example.itpinyinwidget.worker.RotateWidgetWorker

class MainActivity : ComponentActivity() {

    private var version by mutableStateOf(0)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
                requestPermissions(arrayOf("android.permission.POST_NOTIFICATIONS"), 1)
        val repo = VocabRepository(this)
        RotateWidgetWorker.schedule(this, repo.getIntervalMinutes())
        setContent { MaterialTheme { Surface(Modifier.fillMaxSize()) { Screen(repo) } } }
    }

    override fun onResume() {
        super.onResume()
        version++
                PinyinWidgetReceiver.refreshAll(this)
    }

    private fun changed() {
        version++
        PinyinWidgetReceiver.refreshAll(this)
    }

    @Composable
    private fun Screen(repo: VocabRepository) {
        var tab by remember { mutableStateOf(0) }
        Column {
            TabRow(selectedTabIndex = tab) {
                Tab(tab == 0, { tab = 0 }, text = { Text("Từ vựng") })
                Tab(tab == 1, { tab = 1 }, text = { Text("Cài đặt") })
            }
            if (tab == 0) WordTab(repo) else SettingTab(repo)
        }
    }

    @Composable
    private fun WordTab(repo: VocabRepository) {
        var query by remember { mutableStateOf("") }
        var hiddenOnly by remember { mutableStateOf(false) }
        val all = remember(version) { repo.loadAll() }
        val shown = all.filter {
            (!hiddenOnly || it.hidden) &&
                "${it.category} ${it.pinyin} ${it.vi}".contains(query, ignoreCase = true)
        }
        val picker = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                val message = repo.importCsvFromUri(uri).fold(
                    { "Đã nhập $it từ" },
                    { "Lỗi: ${it.message}" }
                )
                Toast.makeText(this, message, Toast.LENGTH_LONG).show()
                changed()
            }
        }

        Column(Modifier.padding(16.dp)) {
            Button(onClick = { picker.launch(arrayOf("*/*")) }) { Text("Chọn file CSV") }
            OutlinedButton(onClick = { repo.restoreAllHidden(); changed() }) {
                Text("Khôi phục từ đã ẩn")
            }
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                label = { Text("Tìm kiếm") },
                modifier = Modifier.fillMaxWidth()
            )
            Row(verticalAlignment = Alignment.CenterVertically) {
                Checkbox(hiddenOnly, { hiddenOnly = it })
                Text("Chỉ xem từ đã ẩn (${shown.size} từ đang hiện)")
            }
            LazyColumn {
                items(shown) { item ->
                    Column(Modifier.padding(vertical = 8.dp)) {
                        Text(item.pinyin, style = MaterialTheme.typography.titleMedium)
                        Text(item.vi)
                        Text(
                            "${item.category} · đã thuộc ${item.knownCount} lần" +
                                if (item.hidden) " · đang ẩn" else "",
                            style = MaterialTheme.typography.bodySmall
                        )
                    }
                    HorizontalDivider()
                }
            }
        }
    }

    @Composable
    private fun SettingTab(repo: VocabRepository) {
        var minutes by remember { mutableStateOf(repo.getIntervalMinutes()) }
        Column(Modifier.padding(16.dp)) {
            Text("Tự đổi câu sau mỗi:")
            listOf(15, 30, 60, 120).forEach { value ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    RadioButton(minutes == value, onClick = {
                        minutes = value
                        repo.setIntervalMinutes(value)
                        RotateWidgetWorker.schedule(this@MainActivity, value)
                    })
                    Text("$value phút")
                }
            }
            Button(onClick = {
                repo.pickNextItem(repo.getCurrentItem()?.id)
                changed()
            }) { Text("Đổi câu trên widget ngay") }
        }
    }
}

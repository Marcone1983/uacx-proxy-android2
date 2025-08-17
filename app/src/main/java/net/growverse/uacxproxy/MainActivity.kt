package net.growverse.uacxproxy

import android.content.*
import android.os.*
import androidx.appcompat.app.AppCompatActivity
import android.widget.*
import androidx.core.content.edit

class MainActivity : AppCompatActivity() {
  override fun onCreate(savedInstanceState: Bundle?) {
    super.onCreate(savedInstanceState)
    setContentView(R.layout.activity_main)

    val tv = findViewById<TextView>(R.id.tvStatus)
    val btnStart = findViewById<Button>(R.id.btnStart)
    val btnStop = findViewById<Button>(R.id.btnStop)
    val etToken = findViewById<EditText>(R.id.etWriteToken)

    val prefs = getSharedPreferences("cfg", Context.MODE_PRIVATE)
    etToken.setText(prefs.getString("write_token", ""))

    btnStart.setOnClickListener {
      prefs.edit { putString("write_token", etToken.text.toString().trim()) }
      ProxyService.start(this)
      Toast.makeText(this, "Proxy avviato su 127.0.0.1:8888", Toast.LENGTH_LONG).show()
    }
    btnStop.setOnClickListener {
      ProxyService.stop(this)
      Toast.makeText(this, "Proxy fermato", Toast.LENGTH_SHORT).show()
    }

    tv.text = "UACX Proxy – endpoint: grjhpkndqrkewluxazvl.supabase.co"
  }
}

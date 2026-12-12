package com.example.horadoremedio

import android.os.Bundle
import android.view.Gravity
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import java.util.Calendar

/** Tela Sobre: logo, nome, versão, créditos e direitos autorais. */
class AboutActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.CENTER_HORIZONTAL
            setPadding(dp(16), dp(16), dp(16), dp(16))
        }
        root.addView(headerWithBack(this, "Sobre") { finish() },
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ))

        root.addView(ImageView(this).apply {
            setImageResource(R.mipmap.ic_launcher)
            contentDescription = "Hora do Remédio"
        }, LinearLayout.LayoutParams(dp(96), dp(96)).apply { topMargin = dp(32) })

        root.addView(TextView(this).apply {
            text = "Hora do Remédio"
            textSize = 22f
            gravity = Gravity.CENTER
            setPadding(0, dp(16), 0, 0)
        })

        val version = try {
            @Suppress("DEPRECATION")
            packageManager.getPackageInfo(packageName, 0).versionName
        } catch (e: Exception) {
            "?"
        }
        root.addView(TextView(this).apply {
            text = "Versão $version"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        })

        root.addView(TextView(this).apply {
            text = "Criação: Ricardo Barabas"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        })
        root.addView(TextView(this).apply {
            text = "Código: Muse IA"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(4), 0, 0)
        })

        val year = Calendar.getInstance().get(Calendar.YEAR)
        root.addView(TextView(this).apply {
            text = if (year == 2026) "© 2026" else "© 2026–$year"
            textSize = 16f
            gravity = Gravity.CENTER
            setPadding(0, dp(24), 0, 0)
        })

        setContentView(root)
    }
}

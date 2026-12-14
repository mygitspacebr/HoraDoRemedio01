package com.example.horadoremedio

import android.content.Context
import android.content.res.ColorStateList
import android.graphics.Color
import android.view.Gravity
import android.widget.Button
import android.widget.ImageButton
import android.view.View
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.Switch
import android.widget.TextView

/** Verde-azulado do app, como na simulação da tela principal. */
val TEAL: Int = Color.rgb(14, 124, 123)

fun Context.dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

/** Botão verde-azulado com texto branco. */
fun styledButton(context: Context, label: String): Button = Button(context).apply {
    text = label
    backgroundTintList = ColorStateList.valueOf(TEAL)
    setTextColor(Color.WHITE)
}

/** Interruptor (on/off) verde-azulado quando ligado. */
fun styleSwitch(switch: Switch) {
    switch.thumbTintList = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(TEAL, Color.rgb(250, 250, 250))
    )
    switch.trackTintList = ColorStateList(
        arrayOf(intArrayOf(android.R.attr.state_checked), intArrayOf()),
        intArrayOf(Color.argb(140, 14, 124, 123), Color.argb(90, 120, 120, 120))
    )
}

/**
 * Cabeçalho das telas internas: seta de Voltar no canto superior
 * esquerdo, ao lado do nome da tela.
 */
fun headerWithBack(context: Context, title: String, onBack: () -> Unit): LinearLayout {
    val header = LinearLayout(context).apply {
        orientation = LinearLayout.HORIZONTAL
        gravity = Gravity.CENTER_VERTICAL
    }
    header.addView(ImageButton(context).apply {
        setImageResource(R.drawable.ic_arrow_back)
        contentDescription = "Voltar"
        background = null
        setPadding(context.dp(8), context.dp(8), context.dp(8), context.dp(8))
        setOnClickListener { onBack() }
    }, LinearLayout.LayoutParams(context.dp(48), context.dp(48)))
    header.addView(TextView(context).apply {
        text = title
        textSize = 22f
        setPadding(context.dp(4), 0, 0, 0)
    })
    return header
}

fun matchWidth(topMargin: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(
        LinearLayout.LayoutParams.MATCH_PARENT,
        LinearLayout.LayoutParams.WRAP_CONTENT
    ).apply { this.topMargin = topMargin }

fun weightParams(leftMargin: Int = 0): LinearLayout.LayoutParams =
    LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        .apply { this.leftMargin = leftMargin }

/**
 * Tela interna com cabeçalho fixo: a seta de Voltar e o nome da tela
 * ficam parados no topo e só o conteúdo rola embaixo deles.
 */
fun screenWithFixedHeader(
    context: Context, title: String, content: LinearLayout, onBack: () -> Unit
): LinearLayout {
    val outer = LinearLayout(context).apply { orientation = LinearLayout.VERTICAL }
    val header = headerWithBack(context, title, onBack).apply {
        setPadding(context.dp(12), context.dp(12), context.dp(20), context.dp(8))
    }
    outer.addView(header, matchWidth())
    outer.addView(View(context).apply {
        setBackgroundColor(Color.rgb(220, 220, 220))
    }, LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, context.dp(1)))
    outer.addView(
        ScrollView(context).apply { addView(content) },
        LinearLayout.LayoutParams(LinearLayout.LayoutParams.MATCH_PARENT, 0, 1f)
    )
    return outer
}

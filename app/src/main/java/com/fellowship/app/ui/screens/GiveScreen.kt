package com.fellowship.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.fellowship.app.R
import com.fellowship.app.ui.components.Field
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.theme.Ink
import com.fellowship.app.ui.theme.Type
import com.fellowship.app.ui.theme.grain

/**
 * Placeholder config for Pesapal checkout. Kept empty until live credentials
 * and backend checkout endpoint are supplied (no secrets in the Android client).
 */
object PesapalConfig {
    const val CHECKOUT_ENDPOINT: String = ""
    val isConfigured: Boolean get() = CHECKOUT_ENDPOINT.isNotBlank()
}

private val GIVE_CATEGORIES = listOf("Tithe", "Offering", "Missions", "Building")
private val QUICK_UGX = listOf("10000" to "10k", "20000" to "20k", "50000" to "50k", "100000" to "100k")
private val QUICK_USD = listOf("10" to "$10", "25" to "$25", "50" to "$50", "100" to "$100")

@Composable
fun GiveScreen() {
    val context = LocalContext.current
    var category by remember { mutableStateOf(GIVE_CATEGORIES.first()) }
    var currency by remember { mutableStateOf("UGX") }
    var amount by remember { mutableStateOf("") }
    var donorName by remember { mutableStateOf("") }
    var note by remember { mutableStateOf("") }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    val quickAmounts = if (currency == "UGX") QUICK_UGX else QUICK_USD

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(Ink.bg)
            .grain()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 16.dp)
            .padding(top = 18.dp, bottom = 112.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Lc(R.drawable.ic_give_heart, tint = Ink.accent, size = 26.dp)
            Text("Give", style = Type.display.copy(fontSize = 30.sp, fontWeight = FontWeight.ExtraBold))
        }
        Spacer(Modifier.height(6.dp))
        Text(
            "Support Jehovah Ezer Ministries securely via Pesapal.",
            style = Type.meta.copy(color = Ink.faint)
        )

        Spacer(Modifier.height(22.dp))
        Text("Category", style = Type.label.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            GIVE_CATEGORIES.forEach { item ->
                val selected = item == category
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(if (selected) Ink.accent else Ink.surface)
                        .clickable { category = item }
                        .padding(horizontal = 16.dp, vertical = 10.dp)
                ) {
                    Text(
                        item,
                        style = Type.meta.copy(
                            color = if (selected) Ink.onAccent else Ink.text,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(20.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text("Amount", style = Type.label.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
            Row(
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(Ink.surface)
                    .padding(3.dp),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                listOf("UGX", "USD").forEach { code ->
                    val active = currency == code
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .background(if (active) Ink.monoSelectedBg else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable {
                                if (currency != code) {
                                    currency = code
                                    amount = ""
                                }
                            }
                            .padding(horizontal = 12.dp, vertical = 5.dp)
                    ) {
                        Text(
                            code,
                            style = Type.meta.copy(
                                color = if (active) Ink.monoSelectedFg else Ink.faint,
                                fontWeight = FontWeight.Bold,
                                fontSize = 11.sp
                            )
                        )
                    }
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            quickAmounts.forEach { (raw, label) ->
                val active = amount == raw
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .clip(RoundedCornerShape(10.dp))
                        .background(if (active) Ink.accent.copy(alpha = 0.22f) else Ink.surface)
                        .clickable { amount = raw }
                        .padding(vertical = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        label,
                        style = Type.meta.copy(
                            color = if (active) Ink.accent else Ink.text,
                            fontWeight = FontWeight.SemiBold
                        )
                    )
                }
            }
        }

        Spacer(Modifier.height(10.dp))
        Field(
            value = amount,
            onValue = { amount = it.filter { ch -> ch.isDigit() || ch == '.' } },
            placeholder = "Enter amount ($currency)",
            keyboardType = KeyboardType.Number
        )

        Spacer(Modifier.height(18.dp))
        Text("Details (optional)", style = Type.label.copy(color = Ink.text, fontWeight = FontWeight.SemiBold))
        Spacer(Modifier.height(8.dp))
        Field(
            value = donorName,
            onValue = { donorName = it },
            placeholder = "Your name (optional)"
        )
        Spacer(Modifier.height(10.dp))
        Field(
            value = note,
            onValue = { note = it },
            placeholder = "Note or prayer request (optional)"
        )

        Spacer(Modifier.height(22.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .clip(RoundedCornerShape(50))
                .background(Ink.accent)
                .clickable {
                    val value = amount.toDoubleOrNull()
                    if (value == null || value <= 0.0) {
                        Toast.makeText(context, "Enter an amount to give", Toast.LENGTH_SHORT).show()
                        return@clickable
                    }
                    if (!PesapalConfig.isConfigured) {
                        val msg = "Pesapal setup ready for $currency $amount ($category). Connect your Pesapal credentials to activate live checkout."
                        statusMessage = msg
                        Toast.makeText(context, "Pesapal credentials not connected yet", Toast.LENGTH_SHORT).show()
                    }
                },
            contentAlignment = Alignment.Center
        ) {
            Text(
                "Give via Pesapal",
                style = Type.label.copy(color = Ink.onAccent, fontWeight = FontWeight.Bold)
            )
        }

        Spacer(Modifier.height(12.dp))
        Text(
            statusMessage ?: "Mobile money & card payments powered by Pesapal (setup pending credentials).",
            style = Type.meta.copy(color = Ink.faint, fontSize = 12.sp)
        )
    }
}

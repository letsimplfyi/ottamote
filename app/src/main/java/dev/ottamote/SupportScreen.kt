package dev.ottamote

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp

private const val UPI_ID = "vysakh.6294-4@waaxis"
private const val PAYEE_NAME = "Ottamote"
private const val PAYEE_NOTE = "Support Ottamote"
private val PRESETS = listOf(20, 50, 100, 500)

@Composable
internal fun SupportScreen(onBack: () -> Unit) {
    Column(
        modifier = Modifier.widthIn(max = 560.dp).fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextAction("BACK", glyph = BrandGlyph.BACK, onClick = onBack)
            Text("SUPPORT", style = mono(MaterialTheme.typography.titleMedium), fontWeight = FontWeight.Bold)
        }
        SupportCard()
    }
}

@Composable
internal fun SupportCard() {
    val context = LocalContext.current
    var amount by remember { mutableStateOf(50) }

    SectionCard {
        CardHeading("SUPPORT OTTAMOTE", BrandGlyph.HEART)
        Text(
            "Love this software ??",
            style = mono(MaterialTheme.typography.titleMedium),
            fontWeight = FontWeight.Bold,
        )
        Text(
            "I love it too... I'd ideally keep on making such simple stupid apps for making life easier.. help support my efforts by donating so I can keep on maintaining this.",
            style = mono(MaterialTheme.typography.bodySmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Rule(1.dp)
        FieldLabel("CHOOSE AN AMOUNT (₹)")
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            for (preset in PRESETS) {
                BrandButton(
                    "₹$preset",
                    primary = amount == preset,
                    modifier = Modifier.weight(1f),
                    onClick = { amount = preset },
                )
            }
        }
        BrandTextField(
            value = amount.toString(),
            onValueChange = { value -> amount = value.filter(Char::isDigit).take(7).toIntOrNull() ?: 0 },
            keyboardType = androidx.compose.ui.text.input.KeyboardType.Number,
            modifier = Modifier.fillMaxWidth(),
        )
        BrandButton(
            "DONATE ₹$amount",
            primary = true,
            enabled = amount in 1..10_000_000,
            modifier = Modifier.fillMaxWidth(),
            leading = BrandGlyph.HEART,
            onClick = { openUpi(context, amount) },
        )
        TextAction(
            "COPY UPI ID  ·  $UPI_ID",
            onClick = { copyUpiId(context) },
        )
        Text(
            "This opens your own UPI app. Ottamote never touches your money.",
            style = mono(MaterialTheme.typography.labelSmall),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

internal fun upiLink(amount: Int): String {
    fun enc(value: String) = java.net.URLEncoder.encode(value, "UTF-8").replace("+", "%20")
    return "upi://pay?pa=$UPI_ID&pn=${enc(PAYEE_NAME)}&am=$amount.00&cu=INR&tn=${enc(PAYEE_NOTE)}"
}

private fun openUpi(context: Context, amount: Int) {
    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(upiLink(amount)))
    runCatching { context.startActivity(intent) }.onFailure {
        Toast.makeText(context, "No UPI app installed", Toast.LENGTH_SHORT).show()
    }
}

private fun copyUpiId(context: Context) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
    clipboard.setPrimaryClip(ClipData.newPlainText("UPI ID", UPI_ID))
    Toast.makeText(context, "UPI ID copied", Toast.LENGTH_SHORT).show()
}

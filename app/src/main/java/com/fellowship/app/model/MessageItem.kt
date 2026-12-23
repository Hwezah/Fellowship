package com.fellowship.app.model

import androidx.annotation.DrawableRes
import com.fellowship.app.R

data class MessageItem(
    val id: String,
    val title: String,
    val speaker: String,
    val date: String,
    val duration: String,
    @DrawableRes val thumbnailRes: Int,
    val description: String,
    val videoUrl: String? = null,
    val isLocalDemo: Boolean = true
)

object DemoContent {
    val messages = listOf(
        MessageItem(
            id = "msg_001",
            title = "Walking in Grace Together",
            speaker = "Elder David",
            date = "December 20, 2026",
            duration = "27:38",
            thumbnailRes = R.drawable.demo_thumb_1,
            description = "Recorded at our Sunday home gathering. A practical look at grace, patience, and encouraging one another through everyday trials."
        ),
        MessageItem(
            id = "msg_002",
            title = "Renewing Your Mind",
            speaker = "Elder David",
            date = "December 13, 2026",
            duration = "24:15",
            thumbnailRes = R.drawable.demo_thumb_2,
            description = "Replacing worry and negative habits with Scripture-rooted peace in your home and daily work."
        ),
        MessageItem(
            id = "msg_003",
            title = "The Power of a Generous Heart",
            speaker = "Grace M.",
            date = "December 6, 2026",
            duration = "18:52",
            thumbnailRes = R.drawable.demo_thumb_3,
            description = "How small acts of hospitality and giving strengthen our home church family and neighbors."
        ),
        MessageItem(
            id = "msg_004",
            title = "Built on the Rock",
            speaker = "Pastor Samuel",
            date = "November 29, 2026",
            duration = "31:04",
            thumbnailRes = R.drawable.demo_thumb_4,
            description = "Anchoring our families in truth, prayer, and steady fellowship through every season."
        )
    )
}

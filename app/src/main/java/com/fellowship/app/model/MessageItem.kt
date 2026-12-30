package com.fellowship.app.model

import androidx.annotation.DrawableRes
import com.fellowship.app.R

object AudienceGroups {
    val all = listOf("All", "Men", "Women", "Marrieds", "Youth", "Children")
}

data class MessageItem(
    val id: String,
    val title: String,
    val speaker: String,
    val date: String,
    val duration: String,
    @DrawableRes val thumbnailRes: Int,
    val description: String,
    val videoUrl: String? = null,
    val isLocalDemo: Boolean = true,
    val audience: String = "All",
    val isSeries: Boolean = false,
    val seriesName: String = ""
)

object DemoContent {
    val messages: List<MessageItem> = emptyList()
}

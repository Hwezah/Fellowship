package com.fellowship.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.composables.icons.lucide.R as L
import com.fellowship.app.ui.components.Lc
import com.fellowship.app.ui.theme.Ink
import com.fellowship.app.ui.theme.Type
import com.fellowship.app.ui.theme.grain

/**
 * Modern AMOLED role selector tailored to Jehovah Ezer's WatchHub-inspired aesthetic.
 * Two full-width horizontal row cards: Admin (PIN/password protected) and Guest.
 */
@Composable
fun RolePickerScreen(
    onSelectAdmin: () -> Unit,
    onSelectGuest: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        Color(0xFF1A090B),
                        Ink.bg,
                        Ink.bg
                    )
                )
            )
            .grain(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp)
        ) {
            Text(
                text = "JEHOVAH EZER",
                style = Type.overline.copy(
                    color = Ink.accent.copy(alpha = 0.95f),
                    fontSize = 11.sp,
                    letterSpacing = 2.6.sp,
                    fontWeight = FontWeight.Bold
                )
            )
            Spacer(Modifier.height(10.dp))
            Text(
                text = "What's your role?",
                style = Type.hero.copy(
                    color = Ink.text,
                    fontSize = 31.sp,
                    fontWeight = FontWeight.Bold,
                    letterSpacing = (-0.6).sp
                ),
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Text(
                text = "Choose how you'd like to continue",
                style = Type.meta.copy(
                    color = Ink.muted,
                    fontSize = 14.sp
                ),
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(34.dp))

            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                // Admin horizontal row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(
                            Brush.horizontalGradient(
                                listOf(Color(0xFF281214), Color(0xFF150E0F))
                            )
                        )
                        .border(
                            width = 1.dp,
                            color = Ink.accent.copy(alpha = 0.38f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectAdmin() }
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier.size(62.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF42191C)),
                            contentAlignment = Alignment.Center
                        ) {
                            Lc(
                                icon = L.drawable.lucide_ic_user,
                                tint = Color(0xFFFFD8DB),
                                size = 28.dp
                            )
                        }
                        Box(
                            modifier = Modifier
                                .align(Alignment.BottomEnd)
                                .size(24.dp)
                                .clip(CircleShape)
                                .background(Color(0xFF161011))
                                .border(1.5.dp, Color(0xFF42191C), CircleShape),
                            contentAlignment = Alignment.Center
                        ) {
                            Lc(
                                icon = L.drawable.lucide_ic_lock,
                                tint = Color.White,
                                size = 12.dp
                            )
                        }
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Admin",
                            style = Type.title.copy(
                                color = Ink.text,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Upload, edit & manage",
                            style = Type.meta.copy(
                                color = Ink.muted,
                                fontSize = 13.sp
                            )
                        )
                    }
                    Lc(
                        icon = L.drawable.lucide_ic_chevron_right,
                        tint = Ink.muted,
                        size = 22.dp
                    )
                }

                // Guest horizontal row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(10.dp))
                        .background(Ink.surface)
                        .border(
                            width = 1.dp,
                            color = Ink.text.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(10.dp)
                        )
                        .clickable { onSelectGuest() }
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(62.dp)
                            .clip(CircleShape)
                            .background(Color(0xFF282C33)),
                        contentAlignment = Alignment.Center
                    ) {
                        Lc(
                            icon = L.drawable.lucide_ic_user,
                            tint = Color(0xFFB4BCC8),
                            size = 30.dp
                        )
                    }
                    Spacer(Modifier.width(16.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Guest",
                            style = Type.title.copy(
                                color = Ink.text,
                                fontSize = 18.sp,
                                fontWeight = FontWeight.Bold
                            )
                        )
                        Spacer(Modifier.height(3.dp))
                        Text(
                            text = "Watch, read & save locally",
                            style = Type.meta.copy(
                                color = Ink.muted,
                                fontSize = 13.sp
                            )
                        )
                    }
                    Lc(
                        icon = L.drawable.lucide_ic_chevron_right,
                        tint = Ink.muted,
                        size = 22.dp
                    )
                }
            }
        }
    }
}

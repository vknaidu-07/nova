package io.nova.controller

import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.sp

object NovaPalette {
    val Background=Color(0xFF181818)
    val Surface=Color(0xFF1F1F1F)
    val Raised=Color(0xFF272727)
    val Border=Color(0xFF777777)
    val Accent=Color(0xFFD6BA8B)
    val Text=Color(0xFFF3F1EB)
    val Muted=Color(0xFFB7B3A9)
    val Danger=Color(0xFFF2AFB5)
}
val NovaFont=FontFamily(Font(R.font.poppins_regular,FontWeight.Normal),Font(R.font.poppins_semibold,FontWeight.SemiBold))
private fun style(size: Int,line: Int,weight: FontWeight=FontWeight.Normal)=TextStyle(fontFamily=NovaFont,fontSize=size.sp,lineHeight=line.sp,fontWeight=weight)
@Composable fun NovaTheme(content: @Composable ()->Unit) {
    MaterialTheme(colorScheme=darkColorScheme(
        primary=NovaPalette.Accent,onPrimary=NovaPalette.Background,primaryContainer=NovaPalette.Raised,onPrimaryContainer=NovaPalette.Text,
        secondary=NovaPalette.Accent,onSecondary=NovaPalette.Background,secondaryContainer=NovaPalette.Raised,onSecondaryContainer=NovaPalette.Text,
        background=NovaPalette.Background,onBackground=NovaPalette.Text,surface=NovaPalette.Surface,onSurface=NovaPalette.Text,
        surfaceVariant=NovaPalette.Raised,onSurfaceVariant=NovaPalette.Muted,outline=NovaPalette.Border,error=NovaPalette.Danger
    ),typography=Typography(
        headlineLarge=style(36,40,FontWeight.SemiBold),headlineMedium=style(30,36,FontWeight.SemiBold),headlineSmall=style(24,32,FontWeight.SemiBold),
        titleLarge=style(20,28,FontWeight.SemiBold),titleMedium=style(16,24,FontWeight.SemiBold),titleSmall=style(14,20,FontWeight.SemiBold),
        bodyLarge=style(16,24),bodyMedium=style(14,20),bodySmall=style(12,16),
        labelLarge=style(14,20,FontWeight.SemiBold),labelMedium=style(12,16,FontWeight.SemiBold),labelSmall=style(12,16)
    ),content=content)
}

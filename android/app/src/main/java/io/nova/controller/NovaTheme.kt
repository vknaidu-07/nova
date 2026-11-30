package io.nova.controller

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Shared with the Windows presentation tokens in design/nova-theme.json. */
object NovaPalette {
    val Background=Color(0xFF0B0B0C)
    val Surface=Color(0xFF141416)
    val Raised=Color(0xFF1C1C1F)
    val Border=Color(0xFF2A2A2E)
    val Outline=Color(0xFF70727B)
    val Accent=Color(0xFFD7263D)
    val AccentHover=Color(0xFFE63950)
    val AccentActive=Color(0xFFB01E31)
    val ActionFill=Color(0xFFC22238)
    val Selection=Color(0xFF301920)
    val StickCap=Color(0xFF393941)
    val Text=Color(0xFFECECEE)
    val Muted=Color(0xFFA0A0A8)
    val Connected=Color(0xFF3DDC97)
    val Waiting=Color(0xFFF5B94A)
    val StopSurface=Color(0xFF391A20)
    val Danger=Color(0xFFE05A67)
}
val NovaFont=FontFamily(Font(R.font.inter_regular,FontWeight.Normal),Font(R.font.inter_semibold,FontWeight.SemiBold))
val NovaHeadingFont=FontFamily(Font(R.font.manrope_medium,FontWeight.Normal),Font(R.font.manrope_semibold,FontWeight.SemiBold))
private fun style(size: Int,line: Int,weight: FontWeight=FontWeight.Normal,heading: Boolean=false)=TextStyle(fontFamily=if(heading)NovaHeadingFont else NovaFont,fontSize=size.sp,lineHeight=line.sp,fontWeight=weight)
@Composable fun novaButtonColors()=ButtonDefaults.buttonColors(containerColor=NovaPalette.ActionFill,contentColor=NovaPalette.Text)
@Composable fun NovaTheme(content: @Composable ()->Unit) {
    MaterialTheme(colorScheme=darkColorScheme(
        primary=NovaPalette.AccentHover,onPrimary=NovaPalette.Text,primaryContainer=NovaPalette.Selection,onPrimaryContainer=NovaPalette.Text,
        secondary=NovaPalette.AccentHover,onSecondary=NovaPalette.Text,secondaryContainer=NovaPalette.Selection,onSecondaryContainer=NovaPalette.Text,
        tertiary=NovaPalette.AccentHover,onTertiary=NovaPalette.Text,tertiaryContainer=NovaPalette.Selection,onTertiaryContainer=NovaPalette.Text,
        background=NovaPalette.Background,onBackground=NovaPalette.Text,surface=NovaPalette.Surface,onSurface=NovaPalette.Text,
        surfaceVariant=NovaPalette.Raised,onSurfaceVariant=NovaPalette.Muted,outline=NovaPalette.Outline,outlineVariant=NovaPalette.Border,
        surfaceTint=Color.Transparent,surfaceBright=NovaPalette.Raised,surfaceDim=NovaPalette.Background,
        surfaceContainerLowest=NovaPalette.Background,surfaceContainerLow=NovaPalette.Surface,surfaceContainer=NovaPalette.Surface,
        surfaceContainerHigh=NovaPalette.Raised,surfaceContainerHighest=NovaPalette.Raised,
        error=NovaPalette.Danger,onError=NovaPalette.Background,errorContainer=NovaPalette.Selection,onErrorContainer=NovaPalette.Text
    ),shapes=Shapes(extraSmall=RoundedCornerShape(4.dp),small=RoundedCornerShape(8.dp),medium=RoundedCornerShape(12.dp),large=RoundedCornerShape(16.dp),extraLarge=RoundedCornerShape(20.dp)),typography=Typography(
        headlineLarge=style(36,40,FontWeight.SemiBold,true),headlineMedium=style(30,36,FontWeight.SemiBold,true),headlineSmall=style(24,32,FontWeight.SemiBold,true),
        titleLarge=style(20,28,FontWeight.SemiBold,true),titleMedium=style(16,24,FontWeight.SemiBold,true),titleSmall=style(14,20,FontWeight.SemiBold,true),
        bodyLarge=style(16,24),bodyMedium=style(14,20),bodySmall=style(12,16),
        labelLarge=style(14,20,FontWeight.SemiBold),labelMedium=style(12,16,FontWeight.SemiBold),labelSmall=style(12,16)
    ),content=content)
}

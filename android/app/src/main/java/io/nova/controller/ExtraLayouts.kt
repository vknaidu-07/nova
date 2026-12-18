package io.nova.controller

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp

enum class ExtraLayout { DRIVING, DESKTOP }

@Composable fun ExtraLayoutCard(layout: ExtraLayout,onOpen: ()->Unit) {
    val driving=layout==ExtraLayout.DRIVING
    OutlinedCard(shape=MaterialTheme.shapes.extraLarge,border=BorderStroke(1.dp,NovaPalette.Border),colors=CardDefaults.outlinedCardColors(containerColor=NovaPalette.Surface)) {
        Canvas(Modifier.fillMaxWidth().height(128.dp).padding(18.dp)) {
            if(driving){
                val c=Offset(size.width*.28f,size.height*.5f);val r=size.height*.42f
                drawCircle(NovaPalette.Raised,r,c);drawCircle(NovaPalette.Accent,r,c,style=Stroke(2.dp.toPx()))
                drawLine(NovaPalette.Outline,c-Offset(r*.8f,0f),c+Offset(r*.8f,0f),4.dp.toPx())
                drawLine(NovaPalette.Outline,c,c+Offset(0f,r*.8f),4.dp.toPx());drawCircle(NovaPalette.Surface,r*.24f,c)
                drawRoundRect(NovaPalette.Raised,Offset(size.width*.65f,size.height*.30f),Size(size.width*.11f,size.height*.62f),CornerRadius(5.dp.toPx()))
                drawRoundRect(NovaPalette.Selection,Offset(size.width*.82f,size.height*.10f),Size(size.width*.11f,size.height*.82f),CornerRadius(5.dp.toPx()))
            }else{
                drawRoundRect(NovaPalette.Raised,Offset(size.width*.08f,0f),Size(size.width*.84f,size.height*.48f),CornerRadius(8.dp.toPx()))
                drawRoundRect(NovaPalette.Accent,Offset(size.width*.42f,size.height*.20f),Size(size.width*.16f,2.dp.toPx()),CornerRadius(2.dp.toPx()))
                for(row in 0..2)for(col in 0..9)drawRoundRect(NovaPalette.Outline,Offset(size.width*(.08f+col*.085f),size.height*(.61f+row*.13f)),Size(size.width*.068f,size.height*.09f),CornerRadius(2.dp.toPx()))
            }
        }
        Column(Modifier.padding(16.dp),verticalArrangement=Arrangement.spacedBy(8.dp)) {
            Text(if(driving)"Driving Wheel" else "Touchpad + Keyboard",style=MaterialTheme.typography.titleLarge)
            Text(if(driving)"A wheel, pedals and responsive tilt steering." else "A spacious touchpad and a full keyboard with function keys.",style=MaterialTheme.typography.bodySmall,color=NovaPalette.Muted)
            Button(onClick=onOpen,modifier=Modifier.fillMaxWidth().heightIn(min=48.dp),colors=novaButtonColors()){Text(if(driving)"Open driving wheel" else "Open touchpad + keyboard")}
        }
    }
}

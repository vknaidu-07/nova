package io.nova.controller

import android.content.Context
import android.graphics.*
import android.os.Bundle
import android.view.*
import android.view.accessibility.*
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.withClip
import io.nova.controller.domain.*

/** A fixed, multi-touch action row. Sliding a finger never activates another button. */
class DrivingActionsSurface(context: Context): View(context) {
    var onAction: (String,DrivingAction,Boolean)->Unit={_,_,_->}
    private var bank=DrivingBank.RACE
    private var controls=DrivingControls()
    private var live=false
    private var native=false
    private val owners=mutableMapOf<Int,DrivingAction>()
    private val paint=Paint(Paint.ANTI_ALIAS_FLAG).apply{typeface=androidx.core.content.res.ResourcesCompat.getFont(context,R.font.inter_regular)}
    private val scale=resources.displayMetrics.density
    private var focusedNode=-1
    private var hoveredNode=-1
    private var actions=drivingBankActions(bank)
    private val rectangles=Array(8){RectF()}
    init{importantForAccessibility=IMPORTANT_FOR_ACCESSIBILITY_YES}
    fun configure(next: DrivingBank,mapping: DrivingControls,enabled: Boolean,gamepad: Boolean){
        if(bank!=next || controls!=mapping || live!=enabled || native!=gamepad){releaseTouches();focusedNode=-1;hoveredNode=-1;bank=next;actions=drivingBankActions(next);controls=mapping;live=enabled;native=gamepad;sendAccessibilityEvent(AccessibilityEvent.TYPE_WINDOW_CONTENT_CHANGED);invalidate()}
    }
    private fun rect(index: Int): RectF {val unit=width/actions.size.coerceAtLeast(1).toFloat();val box=rectangles[index];box.set(index*unit+3*scale,3*scale,(index+1)*unit-3*scale,height-3*scale);return box}
    fun releaseTouches(){owners.forEach{(pointer,action)->onAction("bar-$pointer",action,false)};owners.clear();invalidate()}
    override fun onWindowFocusChanged(hasWindowFocus: Boolean){if(!hasWindowFocus)releaseTouches();super.onWindowFocusChanged(hasWindowFocus)}
    override fun onSizeChanged(w: Int,h: Int,oldw: Int,oldh: Int){releaseTouches();super.onSizeChanged(w,h,oldw,oldh)}
    override fun onDetachedFromWindow(){releaseTouches();super.onDetachedFromWindow()}
    override fun onTouchEvent(event: MotionEvent): Boolean {
        val index=event.actionIndex;val id=event.getPointerId(index)
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN,MotionEvent.ACTION_POINTER_DOWN->{
                if(event.actionMasked==MotionEvent.ACTION_DOWN && owners.isNotEmpty())releaseTouches()
                val target=actions.indices.firstOrNull{rect(it).contains(event.getX(index),event.getY(index))}?.let{actions[it]}
                if(live && target!=null && controls.enabled(target,native)){owners[id]=target;onAction("bar-$id",target,true);performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)}
            }
            MotionEvent.ACTION_UP,MotionEvent.ACTION_POINTER_UP->{owners.remove(id)?.let{onAction("bar-$id",it,false)};if(event.actionMasked==MotionEvent.ACTION_UP)performClick()}
            MotionEvent.ACTION_CANCEL->releaseTouches()
        }
        invalidate();return true
    }
    override fun performClick(): Boolean {super.performClick();return true}
    override fun onDraw(canvas: Canvas){
        super.onDraw(canvas);val w=width.toFloat();val h=height.toFloat()
        canvas.withClip(0f,0f,w,h){
            drawColor(NovaPalette.Background.toArgb())
            actions.forEachIndexed {index,action->
                val box=rect(index);val held=action in owners.values;val assigned=controls.enabled(action,native)
                paint.style=Paint.Style.FILL;paint.color=(if(held)NovaPalette.ActionFill else NovaPalette.Raised).toArgb();drawRoundRect(box,12*scale,12*scale,paint)
                paint.style=Paint.Style.STROKE;paint.strokeWidth=scale;paint.color=(if(held || focusedNode==index)NovaPalette.Accent else NovaPalette.Outline).toArgb();drawRoundRect(box,12*scale,12*scale,paint)
                paint.style=Paint.Style.FILL;paint.color=(if(assigned)NovaPalette.Text else NovaPalette.Muted).toArgb();paint.textAlign=Paint.Align.CENTER
                val label=controls.label(action);paint.textSize=13*scale
                val size=paint.measureText(label);if(size>box.width()*.86f)paint.textSize*=box.width()*.86f/size
                drawText(label,box.centerX(),box.centerY()-3*scale,paint)
                paint.color=NovaPalette.Muted.toArgb();paint.textSize=10*scale
                val binding=controls.binding(action);val hint=if(native)drivingPadButtons[binding.button]?:"Unassigned"else drivingKeyLabel(binding.key)
                val hintSize=paint.measureText(hint);if(hintSize>box.width()*.86f)paint.textSize*=box.width()*.86f/hintSize
                drawText(hint,box.centerX(),box.centerY()+14*scale,paint)
            }
        }
    }
    private fun accessibilityEvent(id: Int,type: Int){val event=AccessibilityEvent.obtain(type);event.setSource(this,id);event.packageName=context.packageName;event.className="android.widget.Button";parent?.requestSendAccessibilityEvent(this,event)}
    override fun dispatchHoverEvent(event: MotionEvent): Boolean {
        val manager=context.getSystemService(Context.ACCESSIBILITY_SERVICE) as AccessibilityManager
        if(!manager.isEnabled || !manager.isTouchExplorationEnabled)return super.dispatchHoverEvent(event)
        val next=if(event.actionMasked==MotionEvent.ACTION_HOVER_EXIT)-1 else actions.indices.firstOrNull{rect(it).contains(event.x,event.y)}?:-1
        if(next!=hoveredNode){if(hoveredNode>=0)accessibilityEvent(hoveredNode,AccessibilityEvent.TYPE_VIEW_HOVER_EXIT);if(next>=0)accessibilityEvent(next,AccessibilityEvent.TYPE_VIEW_HOVER_ENTER);hoveredNode=next}
        return next>=0 || event.actionMasked==MotionEvent.ACTION_HOVER_EXIT
    }
    private val nodes=object: AccessibilityNodeProvider(){
        override fun createAccessibilityNodeInfo(id: Int): AccessibilityNodeInfo? {
            if(id==HOST_VIEW_ID)return AccessibilityNodeInfo.obtain(this@DrivingActionsSurface).also{info->
                onInitializeAccessibilityNodeInfo(info);info.className="android.widget.LinearLayout";info.isVisibleToUser=isShown;info.isEnabled=isEnabled
                val location=IntArray(2);getLocationOnScreen(location);info.setBoundsInScreen(Rect(location[0],location[1],location[0]+width,location[1]+height))
                actions.indices.forEach{index->info.addChild(this@DrivingActionsSurface,index)}
            }
            val action=actions.getOrNull(id)?:return null
            return AccessibilityNodeInfo.obtain().apply {
                setSource(this@DrivingActionsSurface,id);setParent(this@DrivingActionsSurface);packageName=context.packageName;className="android.widget.Button"
                val binding=controls.binding(action);text=controls.label(action);contentDescription="${controls.label(action)}, ${if(native)drivingPadButtons[binding.button]else drivingKeyLabel(binding.key)}"
                isEnabled=live && controls.enabled(action,native);isClickable=true;isFocusable=true;isVisibleToUser=isShown;isAccessibilityFocused=focusedNode==id
                val bounds=Rect();rect(id).roundOut(bounds);setBoundsInParent(bounds);val location=IntArray(2);getLocationOnScreen(location);bounds.offset(location[0],location[1]);setBoundsInScreen(bounds)
                addAction(AccessibilityNodeInfo.AccessibilityAction.ACTION_CLICK);addAction(if(focusedNode==id)AccessibilityNodeInfo.AccessibilityAction.ACTION_CLEAR_ACCESSIBILITY_FOCUS else AccessibilityNodeInfo.AccessibilityAction.ACTION_ACCESSIBILITY_FOCUS)
            }
        }
        override fun performAction(id: Int,action: Int,arguments: Bundle?): Boolean {
            val target=actions.getOrNull(id)?:return false
            when(action){
                AccessibilityNodeInfo.ACTION_CLICK->{if(!live || !controls.enabled(target,native))return false;onAction("accessible-$id",target,true);onAction("accessible-$id",target,false);performClick();return true}
                AccessibilityNodeInfo.ACTION_ACCESSIBILITY_FOCUS->{if(focusedNode>=0 && focusedNode!=id)accessibilityEvent(focusedNode,AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);focusedNode=id;accessibilityEvent(id,AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUSED);invalidate();return true}
                AccessibilityNodeInfo.ACTION_CLEAR_ACCESSIBILITY_FOCUS->{focusedNode=-1;accessibilityEvent(id,AccessibilityEvent.TYPE_VIEW_ACCESSIBILITY_FOCUS_CLEARED);invalidate();return true}
            };return false
        }
        override fun findFocus(focus: Int): AccessibilityNodeInfo?=if(focus==AccessibilityNodeInfo.FOCUS_ACCESSIBILITY && focusedNode>=0)createAccessibilityNodeInfo(focusedNode)else null
    }
    override fun getAccessibilityNodeProvider(): AccessibilityNodeProvider=nodes
}

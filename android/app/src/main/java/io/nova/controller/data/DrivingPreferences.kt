package io.nova.controller.data

import android.content.SharedPreferences
import androidx.core.content.edit
import io.nova.controller.domain.*

/** Additive preference keys preserve beta 7 wheel settings and existing saved layouts. */
fun readDrivingControls(prefs: SharedPreferences): DrivingControls {
    val defaults=DrivingControls()
    val bindings=DrivingAction.entries.associateWith {action->
        val default=defaults.binding(action)
        try {
            DrivingBinding(prefs.getString("binding-${action.id}",default.key)?:default.key,prefs.getInt("pad-${action.id}",default.button))
                .takeIf{validDrivingKey(it.key) && it.button in drivingPadButtons}?:default
        }catch(_: ClassCastException){default}
    }
    val names=DrivingAction.entries.filter{it.bank==DrivingBank.CUSTOM}.associateWith {action->
        try{(prefs.getString("name-${action.id}","")?:"").filterNot{it.isISOControl()}.take(18)}catch(_: ClassCastException){""}
    }
    val hold=try{(prefs.getString("camera-hold","")?:"").takeIf(::validDrivingKey)?:""}catch(_: ClassCastException){""}
    val sensitivity=try{prefs.getFloat("camera-sensitivity",1.5f).takeIf{it.isFinite() && it in .2f..4f}?:1.5f}catch(_: ClassCastException){1.5f}
    return DrivingControls(bindings,names,hold,sensitivity).validate()
}
fun saveDrivingControls(prefs: SharedPreferences,controls: DrivingControls) {
    controls.validate()
    prefs.edit {
        DrivingAction.entries.forEach{action->val binding=controls.binding(action);putString("binding-${action.id}",binding.key);putInt("pad-${action.id}",binding.button)}
        DrivingAction.entries.filter{it.bank==DrivingBank.CUSTOM}.forEach{action->putString("name-${action.id}",controls.names[action]?:"")}
        putString("camera-hold",controls.cameraHold);putFloat("camera-sensitivity",controls.cameraSensitivity)
    }
}

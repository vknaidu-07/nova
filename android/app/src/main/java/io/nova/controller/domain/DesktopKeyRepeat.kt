package io.nova.controller.domain

/** Local keyboard-only repeat. The receiver deduplicates downs, so repeat needs an up/down pair. */
class DesktopKeyRepeat(private val emit: (String,String,String)->Unit) {
    private val held=linkedMapOf<String,String>()
    private var repeating: String?=null
    private var due=0L
    fun input(type: String,id: String,action: String,now: Long) {
        when(type) {
            "press" -> {
                if(held[id]==action)return
                if(id in held)input("release",id,"",now)
                held[id]=action;emit(type,id,action)
                if(repeatable(action)){repeating=id;due=now+400}
            }
            "release" -> {
                if(held.remove(id)!=null)emit(type,id,"")
                if(repeating==id){repeating=held.entries.lastOrNull{repeatable(it.value)}?.key;due=now+400}
            }
        }
    }
    fun tick(now: Long) {
        val id=repeating?:return
        val action=held[id]?:return
        if(now<due)return
        emit("release",id,"");emit("press",id,action)
        due=now+50 // Never replay a burst after a delayed UI frame.
    }
    fun delay(now: Long): Long?=repeating?.let{(due-now).coerceAtLeast(1)}
    fun clear() {held.keys.toList().forEach{emit("release",it,"")};held.clear();repeating=null}
    private fun repeatable(action: String): Boolean {
        val code=action.removePrefix("key:").toIntOrNull()?:return false
        return action.startsWith("key:") && (code in 48..90 || code in 96..111 || code in 186..192 || code in 219..222 || code in setOf(8,9,13,32,33,34,35,36,37,38,39,40,46))
    }
}

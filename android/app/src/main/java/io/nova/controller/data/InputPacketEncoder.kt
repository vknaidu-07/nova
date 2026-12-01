package io.nova.controller.data

/** Same v1 JSON wire contract without building a JSONObject/map for every input. */
internal object InputPacketEncoder {
    fun gamepad(seq: Long,session: String,state: io.nova.controller.domain.GamepadState): String {
        state.validate()
        return buildString(190) {
            append("{\"v\":1,\"seq\":");append(seq);append(",\"session\":");quoted(session);append(",\"type\":\"gamepad\",\"buttons\":");append(state.buttons)
            append(",\"lx\":");append(state.lx);append(",\"ly\":");append(state.ly);append(",\"rx\":");append(state.rx);append(",\"ry\":");append(state.ry)
            append(",\"lt\":");append(state.lt);append(",\"rt\":");append(state.rt);append('}')
        }
    }
    fun encode(seq: Long,session: String,type: String,control: String="",action: String="",dx: Int=0,dy: Int=0,amount: Int=0): String = buildString(160) {
        append("{\"v\":1,\"seq\":");append(seq);append(",\"session\":");quoted(session);append(",\"type\":");quoted(type)
        if(control.isNotEmpty()){append(",\"control\":");quoted(control)}
        if(action.isNotEmpty()){append(",\"action\":");quoted(action)}
        if(type=="move"){append(",\"dx\":");append(dx.coerceIn(-2000,2000));append(",\"dy\":");append(dy.coerceIn(-2000,2000))}
        if(type=="scroll"){append(",\"amount\":");append(amount)}
        append('}')
    }
    private fun StringBuilder.quoted(value: String) {
        append('"')
        for(c in value)when(c) {
            '"'->append("\\\"");'\\'->append("\\\\");'\b'->append("\\b");'\u000C'->append("\\f");'\n'->append("\\n");'\r'->append("\\r");'\t'->append("\\t")
            else->if(c<' '){append("\\u00");append("0123456789abcdef"[c.code ushr 4]);append("0123456789abcdef"[c.code and 15])}else append(c)
        }
        append('"')
    }
}

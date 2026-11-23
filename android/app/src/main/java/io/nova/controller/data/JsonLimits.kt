package io.nova.controller.data

/** Bound nesting before Android's recursive JSONObject parser sees imported data. */
fun checkJsonDepth(text: String,max: Int=12) {
    var depth=0;var quoted=false;var escaped=false
    for(c in text) {
        if(quoted) {
            if(escaped) escaped=false else if(c=='\\') escaped=true else if(c=='"') quoted=false
        } else when(c) {
            '"' -> quoted=true
            '{','[' -> {depth++;require(depth<=max){"JSON nesting limit exceeded"}}
            '}',']' -> {depth--;require(depth>=0){"Invalid JSON nesting"}}
        }
    }
    require(!quoted && depth==0){"Incomplete JSON"}
}

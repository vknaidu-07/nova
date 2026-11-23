package io.nova.controller.data

import org.json.JSONObject
import java.net.URI

data class PairingInvitation(val host: String,val fingerprint: String,val code: String) {
    companion object {
        fun decode(text: String,nowSeconds: Long=System.currentTimeMillis()/1000): PairingInvitation {
            require(text.length<=2048) {"This is not a NOVA pairing QR"}
            checkJsonDepth(text)
            val p=JSONObject(text)
            require(p.getString("type")=="nova-pair" && p.getInt("v")==1) {"Scan the QR shown in the NOVA PC companion"}
            val host=p.getString("host");val pin=p.getString("pin");val code=p.getString("code")
            val uri=URI("wss://$host/controller")
            require(host.length<=255 && uri.host!=null && uri.userInfo==null && uri.path=="/controller" && uri.query==null && uri.fragment==null && uri.port in 1..65535) {"Invalid PC address"}
            require(pin.matches(Regex("[0-9A-F]{64}")) && code.matches(Regex("[0-9]{8}"))) {"Invalid NOVA pairing details"}
            val expires=p.getLong("expires")
            require(expires>nowSeconds && expires-nowSeconds<=125) {"QR expired. Refresh it on your PC and scan again."}
            return PairingInvitation(host,pin,code)
        }
    }
}

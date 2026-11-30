package io.nova.controller.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import java.util.UUID
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

class TrustedPc(val host: String,val pin: String,val name: String,val credentialId: String,val token: String,val clientId: String) {
    override fun toString() = "TrustedPc($name, credentials redacted)"
    fun at(address: String) = TrustedPc(address,pin,name,credentialId,token,clientId)
}

interface PcCredentials {
    val clientId: String
    fun load(): TrustedPc?
    fun save(pc: TrustedPc)
    fun forget()
}

class TrustedPcStore(context: Context, private val storageName: String="nova-trusted-pc"): PcCredentials {
    private val prefs=context.getSharedPreferences(storageName,Context.MODE_PRIVATE)
    override val clientId: String = prefs.getString("client-id",null) ?: UUID.randomUUID().toString().replace("-","").also {prefs.edit().putString("client-id",it).commit()}
    private fun key(): SecretKey {
        val ks=KeyStore.getInstance("AndroidKeyStore").apply {load(null)}
        return ks.getKey("$storageName-credential-v1",null) as? SecretKey ?: KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES,"AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder("$storageName-credential-v1",KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
            generateKey()
        }
    }
    override fun load(): TrustedPc? {
        val encoded=prefs.getString("pc",null) ?: return null
        return try {
            require(encoded.length<=8192)
            val data=Base64.decode(encoded,Base64.NO_WRAP);require(data.size>28)
            val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.DECRYPT_MODE,key(),GCMParameterSpec(128,data.copyOfRange(0,12)))
            val p=JSONObject(String(cipher.doFinal(data.copyOfRange(12,data.size)),Charsets.UTF_8))
            TrustedPc(p.getString("host"),p.getString("pin"),p.getString("name"),p.getString("id"),p.getString("token"),clientId)
        } catch(_: Exception) {null} // An unreadable credential never becomes an unpinned connection.
    }
    override fun save(pc: TrustedPc) {
        val text=JSONObject().put("host",pc.host).put("pin",pc.pin).put("name",pc.name).put("id",pc.credentialId).put("token",pc.token).toString()
        val cipher=Cipher.getInstance("AES/GCM/NoPadding");cipher.init(Cipher.ENCRYPT_MODE,key())
        val data=cipher.iv+cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        check(prefs.edit().putString("pc",Base64.encodeToString(data,Base64.NO_WRAP)).commit()) {"Couldn't save this PC"}
    }
    override fun forget() {check(prefs.edit().remove("pc").commit())}
}

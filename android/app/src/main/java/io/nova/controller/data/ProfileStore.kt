package io.nova.controller.data

import android.content.ContentValues
import android.content.Context
import android.database.sqlite.SQLiteDatabase
import android.database.sqlite.SQLiteOpenHelper
import io.nova.controller.domain.*
import org.json.JSONArray
import org.json.JSONObject

object ProfileJson {
    fun encode(p: Profile): String {
        p.validate()
        return JSONObject().put("version",p.version).put("id",p.id).put("name",p.name).put("executable",p.executable)
            .put("layers",JSONArray(p.layers.map { l -> JSONObject().put("id",l.id).put("name",l.name).put("controls",JSONArray(l.controls.map { c ->
                JSONObject().put("id",c.id).put("label",c.label).put("action",c.action).put("x",c.x).put("y",c.y).put("w",c.w).put("h",c.h).put("opacity",c.opacity).put("shape",c.shape).put("kind",c.kind)
            })) })).toString(2)
    }
    fun decode(text: String): Profile {
        require(text.toByteArray().size <= 262144) { "Profile too large" }
        checkJsonDepth(text)
        val p=JSONObject(text); val layers=p.getJSONArray("layers")
        require(layers.length() in 1..16)
        return Profile(p.getInt("version"),p.getString("id"),p.getString("name"),p.optString("executable"), (0 until layers.length()).map { i ->
            val l=layers.getJSONObject(i); val controls=l.getJSONArray("controls"); require(controls.length() in 1..64)
            Layer(l.getString("id"),l.getString("name"),(0 until controls.length()).map { j -> val c=controls.getJSONObject(j)
                Control(c.getString("id"),c.getString("label"),c.getString("action"),c.getDouble("x").toFloat(),c.getDouble("y").toFloat(),c.getDouble("w").toFloat(),c.getDouble("h").toFloat(),c.optDouble("opacity",.85).toFloat(),c.optString("shape","rounded"),c.optString("kind","button"))
            })
        }).validate()
    }
}
class ProfileStore(context: Context,databaseName: String="nova.db"): SQLiteOpenHelper(context,databaseName,null,1) {
    override fun onCreate(db: SQLiteDatabase) { db.execSQL("CREATE TABLE profiles (id TEXT PRIMARY KEY, json TEXT NOT NULL)") }
    override fun onUpgrade(db: SQLiteDatabase,oldVersion: Int,newVersion: Int) { error("Unsupported database migration; data preserved") }
    fun save(p: Profile) { writableDatabase.insertWithOnConflict("profiles",null,ContentValues().apply {put("id",p.id);put("json",ProfileJson.encode(p))},SQLiteDatabase.CONFLICT_REPLACE) }
    fun initializeIfEmpty(defaults: List<Profile>): List<Profile> {
        val db=writableDatabase;db.beginTransaction()
        return try {
            val existing=list()
            val result=if(existing.isNotEmpty())existing else defaults.also {items->items.forEach {save(it)}}
            db.setTransactionSuccessful();result
        } finally {db.endTransaction()}
    }
    fun list(): List<Profile> = readableDatabase.rawQuery("SELECT json FROM profiles ORDER BY id",null).use { cursor -> buildList {while(cursor.moveToNext()) add(ProfileJson.decode(cursor.getString(0)))} }
    fun delete(id: String): List<Profile> {
        require(canDeleteLayout(id)) {"Starter layouts cannot be deleted"}
        val db=writableDatabase;db.beginTransaction()
        return try {
            check(db.delete("profiles","id = ?",arrayOf(id))==1) {"This layout is no longer saved"}
            val remaining=list().ifEmpty {listOf(defaultProfile().also {save(it)})}
            db.setTransactionSuccessful();remaining
        } finally {db.endTransaction()}
    }
}

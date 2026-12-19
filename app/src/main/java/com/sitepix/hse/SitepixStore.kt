package com.sitepix.hse

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID

object SitepixStore {
    private const val PREFS = "sitepix_local_store"
    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun projects(context: Context): JSONArray = JSONArray(prefs(context).getString("projects", "[]"))
    fun inspections(context: Context): JSONArray = JSONArray(prefs(context).getString("inspections", "[]"))

    fun addProject(context: Context, name: String, client: String, location: String): JSONObject {
        val item = JSONObject().apply {
            put("id", UUID.randomUUID().toString())
            put("name", name)
            put("client", client)
            put("location", location)
            put("created", now())
        }
        val all = projects(context)
        all.put(item)
        prefs(context).edit().putString("projects", all.toString()).apply()
        return item
    }

    fun addInspection(context: Context, project: String, category: String, severity: String, observation: String, action: String): JSONObject {
        val item = JSONObject().apply {
            put("id", UUID.randomUUID().toString())
            put("project", project)
            put("category", category)
            put("severity", severity)
            put("observation", observation)
            put("correctiveAction", action)
            put("status", "Open")
            put("created", now())
        }
        val all = inspections(context)
        all.put(item)
        prefs(context).edit().putString("inspections", all.toString()).apply()
        return item
    }

    fun now(): String = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.getDefault()).format(Date())
}

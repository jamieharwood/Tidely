package com.tidely.app.data

import android.content.res.AssetManager
import com.tidely.app.predictor.ConstituentCatalog

data class LoadedTideData(
    val database: StationDatabase,
    val catalog: ConstituentCatalog,
)

fun loadTideData(assets: AssetManager): LoadedTideData {
    val names = assets.list("")?.toSet().orEmpty()
    val database = when {
        names.contains("stations.json") -> {
            assets.open("stations.json").bufferedReader().use { StationDatabase.loadJson(it.readText()) }
        }
        names.contains("stations.json.gz") -> {
            assets.open("stations.json.gz").use { StationDatabase.loadGzip(it) }
        }
        else -> throw IllegalStateException("Tide station database is missing from app assets")
    }
    val catalog = assets.open("constituents.json").bufferedReader().use {
        ConstituentCatalog.load(it.readText())
    }
    return LoadedTideData(database, catalog)
}

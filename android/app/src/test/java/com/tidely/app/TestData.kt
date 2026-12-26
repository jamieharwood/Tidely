package com.tidely.app

import com.tidely.app.data.StationDatabase
import com.tidely.app.data.TideEngine
import com.tidely.app.predictor.ConstituentCatalog
import java.io.File

object TestData {
    val database: StationDatabase by lazy {
        StationDatabase.loadGzip(open("stations.json.gz"))
    }

    val catalog: ConstituentCatalog by lazy {
        ConstituentCatalog.load(open("constituents.json").bufferedReader().readText())
    }

    val engine: TideEngine by lazy { TideEngine(database, catalog) }

    private fun open(name: String) = find(name).inputStream()

    fun find(name: String): File {
        val candidates = listOf(
            File("src/main/assets/$name"),
            File("app/src/main/assets/$name"),
            File("../data/$name"),
            File("../../data/$name"),
            File("data/$name"),
        )
        return candidates.firstOrNull { it.exists() }
            ?: error("Missing $name; looked in ${candidates.joinToString()}")
    }
}

package com.tidely.app

import android.app.Application
import com.tidely.app.data.Geocoder
import com.tidely.app.data.OkHttpFetcher
import com.tidely.app.data.SharedPreferencesStore
import com.tidely.app.data.StationDatabase
import com.tidely.app.data.TideEngine
import com.tidely.app.data.TideRepository
import com.tidely.app.data.loadBackendUrl
import com.tidely.app.predictor.ConstituentCatalog

class TidelyApplication : Application() {
    lateinit var store: SharedPreferencesStore
        private set
    lateinit var repository: TideRepository
        private set
    lateinit var database: StationDatabase
        private set

    override fun onCreate() {
        super.onCreate()
        store = SharedPreferencesStore(this)
        val stations = assets.open("stations.json.gz").use { StationDatabase.loadGzip(it) }
        val catalog = assets.open("constituents.json").bufferedReader().use {
            ConstituentCatalog.load(it.readText())
        }
        database = stations
        val fetcher = OkHttpFetcher()
        val engine = TideEngine(stations, catalog)
        val geocoder = Geocoder(stations, fetcher)
        repository = TideRepository(
            engine = engine,
            geocoder = geocoder,
            fetcher = fetcher,
            backendUrl = { loadBackendUrl(store) },
        )
    }
}

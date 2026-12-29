package com.tidely.app

import android.app.Application
import android.os.Handler
import android.os.Looper
import com.tidely.app.data.Geocoder
import com.tidely.app.data.LoadedTideData
import com.tidely.app.data.OkHttpFetcher
import com.tidely.app.data.SharedPreferencesStore
import com.tidely.app.data.StationDatabase
import com.tidely.app.data.TideEngine
import com.tidely.app.data.TideRepository
import com.tidely.app.data.loadBackendUrl
import com.tidely.app.data.loadTideData
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.concurrent.Executors

data class AppRuntime(
    val store: SharedPreferencesStore,
    val database: StationDatabase,
    val repository: TideRepository,
)

class TidelyApplication : Application() {
    lateinit var store: SharedPreferencesStore
        private set

    private val executor = Executors.newSingleThreadExecutor()
    private val loadLock = Any()
    private val _runtime = MutableStateFlow<AppRuntime?>(null)
    val runtime: StateFlow<AppRuntime?> = _runtime.asStateFlow()
    private val _loadError = MutableStateFlow<String?>(null)
    val loadError: StateFlow<String?> = _loadError.asStateFlow()

    override fun onCreate() {
        super.onCreate()
        store = SharedPreferencesStore(this)
        val mainHandler = Handler(Looper.getMainLooper())
        executor.execute {
            try {
                ensureRuntime()
            } catch (error: Throwable) {
                val message = error.message ?: "Unable to load the tide database"
                mainHandler.post { _loadError.value = message }
            }
        }
    }

    fun ensureRuntime(): AppRuntime {
        _runtime.value?.let { return it }
        synchronized(loadLock) {
            _runtime.value?.let { return it }
            return try {
                val loaded = loadTideData(assets)
                val created = createRuntime(loaded)
                _runtime.value = created
                created
            } catch (error: Throwable) {
                val message = error.message ?: "Unable to load the tide database"
                _loadError.value = message
                throw error
            }
        }
    }

    private fun createRuntime(loaded: LoadedTideData): AppRuntime {
        val fetcher = OkHttpFetcher()
        val engine = TideEngine(loaded.database, loaded.catalog)
        val geocoder = Geocoder(loaded.database, fetcher)
        val repository = TideRepository(
            engine = engine,
            geocoder = geocoder,
            fetcher = fetcher,
            backendUrl = { loadBackendUrl(store) },
        )
        return AppRuntime(store, loaded.database, repository)
    }
}

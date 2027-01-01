package de.myxes.listplusplus

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import de.myxes.listplusplus.data.lists.ListJson
import de.myxes.listplusplus.data.lists.ListStorage
import de.myxes.listplusplus.data.settings.SettingsRepository
import de.myxes.listplusplus.di.appModule
import de.myxes.listplusplus.domain.model.ListData
import org.json.JSONArray
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

/** Starts the app with in-memory lists of invented data. */
class FakeRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, TestApplication::class.java.name, context)
}

/** The real app with its own settings and with storage that never touches a file. */
class TestApplication : Application() {
    val fake = FakeLists()

    override fun onCreate() {
        super.onCreate()
        val replacements = module {
            single<ListStorage> { fake }
            single { SettingsRepository.create(androidContext(), get(), name = "ui_test_settings") }
        }
        startKoin {
            androidContext(this@TestApplication)
            modules(appModule, replacements)
        }
    }
}

class FakeLists : ListStorage {
    @Volatile var snapshot: String? = null
    @Volatile var rejectWrites = false

    fun reset() {
        snapshot = null
        rejectWrites = false
    }

    override fun load(): ListData {
        snapshot?.let { return ListJson.read(JSONArray(it)) }
        val lists = ListData()
        val (office, holiday, fitness) = listOf("Firmenreise", "Urlaub", "Fitness", "Leer").map(lists::createTag)
        lists.createItem("Hemd", listOf(office))
        lists.createItem("Ladekabel", listOf(office, holiday))
        lists.createItem("Badehose", listOf(holiday))
        lists.createItem("Handtuch", listOf(fitness, holiday))
        lists.createItem("Sportschuhe", listOf(fitness))
        lists.createItem("Zahnarzt")
        return lists
    }

    override fun save(snapshot: String) {
        check(!rejectWrites)
        ListJson.read(JSONArray(snapshot))
        this.snapshot = snapshot
    }

    /** What was committed last, read back the way the app would. */
    fun saved(): ListData = ListJson.read(JSONArray(checkNotNull(snapshot)))
}

package de.myxes.listplusplus

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import de.myxes.listplusplus.data.inventory.InventoryJson
import de.myxes.listplusplus.data.inventory.InventoryStorage
import de.myxes.listplusplus.data.settings.SettingsRepository
import de.myxes.listplusplus.di.appModule
import de.myxes.listplusplus.domain.model.Inventory
import org.json.JSONArray
import org.koin.android.ext.koin.androidContext
import org.koin.core.context.startKoin
import org.koin.dsl.module

/** Starts the app with an in-memory inventory of invented data. */
class FakeRunner : AndroidJUnitRunner() {
    override fun newApplication(cl: ClassLoader, className: String, context: Context): Application =
        super.newApplication(cl, TestApplication::class.java.name, context)
}

/** The real app with its own settings and with storage that never touches a file. */
class TestApplication : Application() {
    val fake = FakeInventory()

    override fun onCreate() {
        super.onCreate()
        val replacements = module {
            single<InventoryStorage> { fake }
            single { SettingsRepository.create(androidContext(), get(), name = "ui_test_settings") }
        }
        startKoin {
            androidContext(this@TestApplication)
            modules(appModule, replacements)
        }
    }
}

class FakeInventory : InventoryStorage {
    @Volatile var snapshot: String? = null
    @Volatile var rejectWrites = false

    fun reset() {
        snapshot = null
        rejectWrites = false
    }

    override fun load(): Inventory {
        snapshot?.let { return InventoryJson.read(JSONArray(it)) }
        val inventory = Inventory()
        val (office, holiday, fitness) = listOf("Firmenreise", "Urlaub", "Fitness", "Leer").map(inventory::createTag)
        inventory.createItem("Hemd", listOf(office))
        inventory.createItem("Ladekabel", listOf(office, holiday))
        inventory.createItem("Badehose", listOf(holiday))
        inventory.createItem("Handtuch", listOf(fitness, holiday))
        inventory.createItem("Sportschuhe", listOf(fitness))
        inventory.createItem("Zahnarzt")
        return inventory
    }

    override fun save(snapshot: String) {
        check(!rejectWrites)
        InventoryJson.read(JSONArray(snapshot))
        this.snapshot = snapshot
    }

    /** What was committed last, read back the way the app would. */
    fun saved(): Inventory = InventoryJson.read(JSONArray(checkNotNull(snapshot)))
}

package de.myxes.listplusplus

import android.app.Application
import android.content.Context
import androidx.test.runner.AndroidJUnitRunner
import de.myxes.listplusplus.data.InventoryCodec
import de.myxes.listplusplus.data.InventoryRepository
import de.myxes.listplusplus.data.SettingsRepository
import de.myxes.listplusplus.di.appModule
import de.myxes.listplusplus.domain.Category
import de.myxes.listplusplus.domain.Item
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
            single<InventoryRepository> { fake }
            single { SettingsRepository.create(androidContext(), get(), name = "ui_test_settings", legacy = emptyList()) }
        }
        startKoin {
            androidContext(this@TestApplication)
            modules(appModule, replacements)
        }
    }
}

class FakeInventory : InventoryRepository {
    @Volatile var snapshot: String? = null
    @Volatile var rejectWrites = false

    fun reset() {
        snapshot = null
        rejectWrites = false
    }

    override fun load(): Category {
        snapshot?.let { return InventoryCodec.loadTags(JSONArray(it)) }
        val root = Category.inventory()
        val office = Category("Firmenreise", root)
        val holiday = Category("Urlaub", root)
        val fitness = Category("Fitness", root)
        Category("Leer", root)
        root.assign(Item("Hemd", root), listOf(office))
        root.assign(Item("Ladekabel", root), listOf(office, holiday))
        root.assign(Item("Badehose", root), listOf(holiday))
        root.assign(Item("Handtuch", root), listOf(fitness, holiday))
        root.assign(Item("Sportschuhe", root), listOf(fitness))
        Item("Zahnarzt", root)
        return root
    }

    override fun save(snapshot: String) {
        check(!rejectWrites)
        InventoryCodec.decode(JSONArray(snapshot))
        this.snapshot = snapshot
    }

    /** What was committed last, read back the way the app would. */
    fun saved(): Category = InventoryCodec.loadTags(JSONArray(checkNotNull(snapshot)))
}

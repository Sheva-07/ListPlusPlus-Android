package de.myxes.listplusplus

import de.myxes.listplusplus.data.InventoryCodec
import org.json.JSONArray
import org.json.JSONObject
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Test

/** Real data is stored in this format. Loading and saving must keep every field. */
class DocumentFormatTest {
    private val document = """[
        {"version":3,
         "inventory":{"id":"000","name":"Main","itemids":["000","001","007"],"nextItemId":12,
            "itemOrder":["007","000","001"]},
         "tags":[
            {"id":"000001","name":"Urlaub","itemids":["000","007"],
             "packingEnabled":true,"packed":["007"],"itemOrder":["007","000"]},
            {"id":"5f0c7a52-3c1b-4b58-9a53-0d6f3f6f1c11","name":"Fitness","itemids":["000"],
             "packingEnabled":false,"packed":["000"]},
            {"id":"000003","name":"Leer","itemids":[]}]},
        {"items":[
            {"id":"000","name":"Handtuch","comment":"Groß\n17.12.2026 14:30 Training","creationDate":"01-02-2024",
             "photoPathList":["/data/a.jpg","/data/b.jpg"],
             "history":[
                {"type":"comment","text":"Groß","created":"2026-12-15T21:40:15"},
                {"type":"appointment","text":"Training","date":"2026-12-17","lineIndex":1,"time":"14:30",
                 "done":true,"reminder":"HOUR"}]},
            {"id":"001","name":"Geburtstag","comment":"14.03.2020 Oma","creationDate":"03-02-2024","photoPathList":[],
             "history":[{"type":"appointment","text":"Oma","date":"2020-03-14","done":false,"repeat":"YEARLY"}]},
            {"id":"007","name":"Badehose \"blau\"","comment":"","creationDate":"02-02-2024",
             "photoPathList":[],"history":[]}]}
    ]"""

    private fun plain(value: Any): Any = when (value) {
        is JSONArray -> List(value.length()) { plain(value.get(it)) }
        is JSONObject -> value.keys().asSequence().associateWith { plain(value.get(it)) }
        else -> value
    }

    @Test fun loadingAndSavingKeepsEveryField() {
        val saved = InventoryCodec.encode(InventoryCodec.loadTags(JSONArray(document)))
        assertEquals(plain(JSONArray(document)), plain(JSONArray(saved)))
        assertEquals(saved, InventoryCodec.encode(InventoryCodec.loadTags(JSONArray(saved))))
    }
}

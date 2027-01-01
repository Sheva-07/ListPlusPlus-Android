package de.myxes.listplusplus.data.backup

import de.myxes.listplusplus.data.lists.ListJson
import net.lingala.zip4j.ZipFile
import net.lingala.zip4j.io.outputstream.ZipOutputStream
import net.lingala.zip4j.model.ZipParameters
import org.json.JSONArray
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.InputStream
import java.io.OutputStream
import java.util.zip.CRC32

/** A portable copy of the native two-array JSON document, with generated photo names. */
internal object BackupArchive {
    const val MAX_BYTES = 8L * 1024 * 1024 * 1024
    private const val JSON_LIMIT = 32L * 1024 * 1024
    private const val PHOTO_LIMIT = 256L * 1024 * 1024
    private const val MAX_PHOTOS = 10_000
    /** This name must not change, or earlier backups can no longer be read. */
    private const val LISTS = "inventory.json"
    private val photoName = Regex("images/[0-9]{1,5}[.]jpg")

    class MissingPhoto : Exception()

    /** Only photos inside [folders] are included. */
    fun write(snapshot: String, target: File, folders: List<File>) {
        val data = JSONArray(snapshot)
        val files = linkedMapOf<File, String>()
        val allowed = folders.map { it.canonicalFile }
        mapPhotos(data) { path ->
            val file = File(path).canonicalFile
            if (allowed.none { file.startsWith(it) } || !file.isFile || !file.canRead() || file.length() == 0L)
                throw MissingPhoto()
            files.getOrPut(file) { "images/" + files.size + ".jpg" }
        }
        val json = data.toString().toByteArray()
        require(json.size <= JSON_LIMIT && files.size <= MAX_PHOTOS)
        require(files.keys.all { it.length() <= PHOTO_LIMIT })
        require(files.keys.sumOf { it.length() } + json.size <= MAX_BYTES)
        ZipOutputStream(target.outputStream().buffered()).use { zip ->
            fun entry(name: String, input: InputStream, size: Long) = input.use {
                zip.putNextEntry(ZipParameters().apply { fileNameInZip = name })
                check(it.copyTo(zip) == size)
                zip.closeEntry()
            }
            entry(LISTS, json.inputStream(), json.size.toLong())
            for ((file, name) in files) entry(name, file.inputStream(), file.length())
        }
        // Read back every entry before offering the archive for saving or sharing.
        read(target, destination = null)
    }

    /**
     * Returns the document inside [source] after checking the whole archive. With a [destination],
     * the photos are unpacked there. Only generated basenames are written into that newly created
     * directory, never paths taken from the archive.
     */
    fun read(source: File, destination: File?): String {
        require(source.length() in 1..MAX_BYTES)
        return ZipFile(source).use { zip ->
            require(!zip.isEncrypted)
            val headers = zip.fileHeaders
            require(headers.size in 1..MAX_PHOTOS + 1)
            val byName = headers.associateBy { it.fileName }
            require(byName.size == headers.size)
            var remaining = MAX_BYTES
            fun unpack(name: String, out: OutputStream, limit: Long) {
                val header = byName.getValue(name)
                val size = header.uncompressedSize
                require(size in 1..minOf(limit, remaining))
                remaining -= size
                val crc = CRC32()
                zip.getInputStream(header).use { input ->
                    val buffer = ByteArray(65536)
                    var count = 0L
                    while (true) {
                        val n = input.read(buffer)
                        if (n < 0) break
                        count += n
                        require(count <= size)
                        crc.update(buffer, 0, n)
                        out.write(buffer, 0, n)
                    }
                    require(count == size && header.crc == crc.value)
                }
            }
            val json = ByteArrayOutputStream()
            unpack(LISTS, json, JSON_LIMIT)
            val data = JSONArray(json.toString("UTF-8"))
            val names = linkedSetOf<String>()
            mapPhotos(data) { name ->
                require(name.matches(photoName))
                names.add(name)
                destination?.resolve(name.substringAfter('/'))?.absolutePath ?: name
            }
            require(names.size + 1 == headers.size && names.all { it in byName })
            if (destination != null && names.isNotEmpty()) require(destination.mkdir())
            try {
                for (name in names) {
                    val output = destination?.resolve(name.substringAfter('/'))?.outputStream() ?: Discard
                    output.use { unpack(name, it, PHOTO_LIMIT) }
                }
                data.toString()
            } catch (e: Exception) {
                destination?.deleteRecursively()
                throw e
            }
        }
    }

    /** Checks the document and replaces every photo path in it. */
    private fun mapPhotos(data: JSONArray, replace: (String) -> String) {
        ListJson.read(data)
        val items = data.getJSONObject(1).getJSONArray("items")
        for (i in 0 until items.length()) {
            val item = items.getJSONObject(i)
            for (field in listOf("name", "comment", "creationDate")) require(item.get(field) is String)
            val photos = item.getJSONArray("photoPathList")
            for (j in 0 until photos.length()) photos.put(j, replace(photos.getString(j)))
        }
    }

    private object Discard : OutputStream() {
        override fun write(b: Int) = Unit
        override fun write(b: ByteArray, off: Int, len: Int) = Unit
    }
}

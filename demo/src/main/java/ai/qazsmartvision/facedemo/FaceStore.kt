package ai.qazsmartvision.facedemo

import android.graphics.Bitmap
import android.util.Log
import ai.qazsmartvision.facesdk.FaceTemplate
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.UUID
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import kotlin.math.max

/**
 * Enrolled people on disk: face templates, names and face thumbnails. 1:N search compares a
 * probe with every enrolled template using the SDK's FaceTemplate.verify.
 *
 * ```
 * faces/templates.bin  per person: ID and FaceTemplate.toByteArray() for each photo
 * faces/people.json    [{id, name, enrolledAt, photos}]
 * faces/<id>.jpg       thumbnail from the first enrollment
 * ```
 */
internal class FaceStore(private val dir: File) {
    private val people = LinkedHashMap<String, Person>()
    /** Templates per person ID, in enrollment order. */
    private val templates = LinkedHashMap<String, MutableList<FaceTemplate>>()

    init {
        load()
    }

    @Synchronized
    fun people(): List<Person> = people.values.toList()

    @Synchronized
    fun size(): Int = people.size

    @Synchronized
    fun get(id: String): Person? = people[id]

    /** Case-insensitive lookup by name, or null. */
    @Synchronized
    fun findByName(name: String): Person? =
        people.values.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }

    /**
     * Enrolls a face. A name that is already enrolled gets this photo as an extra template;
     * otherwise a new person is created with the face crop as their thumbnail.
     */
    @Synchronized
    @Throws(IOException::class)
    fun enroll(name: String, template: FaceTemplate, faceCrop: Bitmap): Person {
        val clean = name.trim()
        val existing = findByName(clean)
        val person = if (existing != null) {
            existing.copy(photoCount = existing.photoCount + 1)
        } else {
            val id = UUID.randomUUID().toString()
            val thumbnail = File(dir, "$id.jpg")
            ensureDir()
            FileOutputStream(thumbnail).use { faceCrop.compress(Bitmap.CompressFormat.JPEG, 90, it) }
            Person(id, clean, System.currentTimeMillis(), 1, thumbnail)
        }
        templates.getOrPut(person.id) { ArrayList(1) }.add(template)
        people[person.id] = person
        save()
        return person
    }

    /**
     * 1:N search: scores the probe against every enrolled template with FaceTemplate.verify
     * and returns up to maxResults people, highest score first. A person's score is their
     * best-matching template.
     */
    @Synchronized
    fun search(probe: FaceTemplate, maxResults: Int): List<Match> =
        templates.map { (id, list) ->
            Match(id, list.fold(0f) { best, template -> max(best, FaceTemplate.verify(probe, template)) })
        }.sortedByDescending { it.score }.take(maxResults)

    @Synchronized
    @Throws(IOException::class)
    fun delete(id: String) {
        val removed = people.remove(id) ?: return
        templates.remove(id)
        removed.thumbnail.delete()
        save()
    }

    @Synchronized
    @Throws(IOException::class)
    fun clear() {
        for (person in people.values) person.thumbnail.delete()
        people.clear()
        templates.clear()
        save()
    }

    private fun load() {
        val templatesFile = File(dir, "templates.bin")
        val peopleFile = File(dir, "people.json")
        if (!templatesFile.isFile || !peopleFile.isFile) return
        try {
            val loaded = readTemplates(templatesFile.readBytes())
            val array = JSONArray(peopleFile.readText(Charsets.UTF_8))
            for (i in 0 until array.length()) {
                val item = array.getJSONObject(i)
                val id = item.getString("id")
                val list = loaded[id]
                if (list.isNullOrEmpty()) continue
                templates[id] = list
                people[id] = Person(id, item.getString("name"), item.getLong("enrolledAt"),
                    list.size, File(dir, "$id.jpg"))
            }
        } catch (error: Exception) {
            if (error !is IOException && error !is JSONException && error !is IllegalArgumentException) {
                throw error
            }
            // Corrupt, or saved by a different recognition model: start over.
            Log.w(TAG, "Could not load enrolled faces; starting empty.", error)
            people.clear()
            templates.clear()
        }
    }

    @Throws(IOException::class)
    private fun save() {
        ensureDir()
        val array = JSONArray()
        try {
            for (person in people.values) {
                array.put(JSONObject()
                    .put("id", person.id)
                    .put("name", person.name)
                    .put("enrolledAt", person.enrolledAt)
                    .put("photos", person.photoCount))
            }
        } catch (error: JSONException) {
            throw IOException(error)
        }
        write(File(dir, "templates.bin"), writeTemplates())
        write(File(dir, "people.json"), array.toString().toByteArray(Charsets.UTF_8))
    }

    private fun writeTemplates(): ByteArray {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeInt(TEMPLATES_MAGIC)
            out.writeInt(TEMPLATES_VERSION)
            out.writeInt(templates.size)
            for ((id, list) in templates) {
                out.writeUTF(id)
                out.writeInt(list.size)
                for (template in list) {
                    val data = template.toByteArray()
                    out.writeInt(data.size)
                    out.write(data)
                }
            }
        }
        return bytes.toByteArray()
    }

    @Throws(IOException::class)
    private fun ensureDir() {
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Could not create $dir")
    }

    private companion object {
        const val TAG = "FaceStore"
        const val TEMPLATES_MAGIC = 0x51535644 // "QSVD"
        const val TEMPLATES_VERSION = 1

        /** Throws IllegalArgumentException for templates from a different recognition model. */
        @Throws(IOException::class)
        fun readTemplates(data: ByteArray): Map<String, MutableList<FaceTemplate>> {
            val input = DataInputStream(ByteArrayInputStream(data))
            if (input.readInt() != TEMPLATES_MAGIC || input.readInt() != TEMPLATES_VERSION) {
                throw IOException("Unknown templates file.")
            }
            val people = input.readInt()
            val result = LinkedHashMap<String, MutableList<FaceTemplate>>()
            repeat(people) {
                val id = input.readUTF()
                val count = input.readInt()
                if (count < 0 || count > 10_000) throw IOException("Corrupt templates file.")
                val list = ArrayList<FaceTemplate>(count)
                repeat(count) {
                    val length = input.readInt()
                    if (length <= 0 || length > input.available()) throw IOException("Corrupt templates file.")
                    val template = ByteArray(length)
                    input.readFully(template)
                    list.add(FaceTemplate.fromByteArray(template))
                }
                result[id] = list
            }
            return result
        }

        /** Writes through a temporary file so a crash never leaves a half-written file. */
        @Throws(IOException::class)
        fun write(file: File, bytes: ByteArray) {
            val temp = File(file.path + ".tmp")
            FileOutputStream(temp).use { out ->
                out.write(bytes)
                out.fd.sync()
            }
            if (!temp.renameTo(file)) throw IOException("Could not replace $file")
        }
    }
}

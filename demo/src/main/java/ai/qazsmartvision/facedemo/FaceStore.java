package ai.qazsmartvision.facedemo;

import android.graphics.Bitmap;
import android.util.Log;
import ai.qazsmartvision.facesdk.FaceTemplate;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import org.json.JSONArray;
import org.json.JSONException;
import org.json.JSONObject;

/**
 * Enrolled people on disk: face templates, names and face thumbnails. 1:N search compares a
 * probe with every enrolled template using the SDK's FaceTemplate.verify.
 *
 * <pre>
 * faces/templates.bin  per person: ID and FaceTemplate.toByteArray() for each photo
 * faces/people.json    [{id, name, enrolledAt, photos}]
 * faces/&lt;id&gt;.jpg      thumbnail from the first enrollment
 * </pre>
 */
final class FaceStore {
    private static final String TAG = "FaceStore";
    private static final int TEMPLATES_MAGIC = 0x51535644; // "QSVD"
    private static final int TEMPLATES_VERSION = 1;

    private final File dir;
    private final Map<String, Person> people = new LinkedHashMap<>();
    /** Templates per person ID, in enrollment order. */
    private final Map<String, List<FaceTemplate>> templates = new LinkedHashMap<>();

    FaceStore(File dir) {
        this.dir = dir;
        load();
    }

    synchronized List<Person> people() {
        return new ArrayList<>(people.values());
    }

    synchronized int size() {
        return people.size();
    }

    synchronized Person get(String id) {
        return people.get(id);
    }

    /** Case-insensitive lookup by name, or null. */
    synchronized Person findByName(String name) {
        for (Person person : people.values()) {
            if (person.name.equalsIgnoreCase(name.trim())) return person;
        }
        return null;
    }

    /**
     * Enrolls a face. A name that is already enrolled gets this photo as an extra template;
     * otherwise a new person is created with the face crop as their thumbnail.
     */
    synchronized Person enroll(String name, FaceTemplate template, Bitmap faceCrop) throws IOException {
        String clean = name.trim();
        Person existing = findByName(clean);
        Person person;
        if (existing != null) {
            person = new Person(existing.id, existing.name, existing.enrolledAt,
                    existing.photoCount + 1, existing.thumbnail);
        } else {
            String id = UUID.randomUUID().toString();
            File thumbnail = new File(dir, id + ".jpg");
            ensureDir();
            try (FileOutputStream out = new FileOutputStream(thumbnail)) {
                faceCrop.compress(Bitmap.CompressFormat.JPEG, 90, out);
            }
            person = new Person(id, clean, System.currentTimeMillis(), 1, thumbnail);
        }
        List<FaceTemplate> list = templates.get(person.id);
        if (list == null) {
            list = new ArrayList<>(1);
            templates.put(person.id, list);
        }
        list.add(template);
        people.put(person.id, person);
        save();
        return person;
    }

    /**
     * 1:N search: scores the probe against every enrolled template with FaceTemplate.verify
     * and returns up to maxResults people, highest score first. A person's score is their
     * best-matching template.
     */
    synchronized List<Match> search(FaceTemplate probe, int maxResults) {
        List<Match> matches = new ArrayList<>(templates.size());
        for (Map.Entry<String, List<FaceTemplate>> person : templates.entrySet()) {
            float best = 0;
            for (FaceTemplate template : person.getValue()) {
                best = Math.max(best, FaceTemplate.verify(probe, template));
            }
            matches.add(new Match(person.getKey(), best));
        }
        Collections.sort(matches, (a, b) -> Float.compare(b.score, a.score));
        return new ArrayList<>(matches.subList(0, Math.min(maxResults, matches.size())));
    }

    synchronized void delete(String id) throws IOException {
        Person removed = people.remove(id);
        if (removed == null) return;
        templates.remove(id);
        //noinspection ResultOfMethodCallIgnored
        removed.thumbnail.delete();
        save();
    }

    synchronized void clear() throws IOException {
        for (Person person : people.values()) {
            //noinspection ResultOfMethodCallIgnored
            person.thumbnail.delete();
        }
        people.clear();
        templates.clear();
        save();
    }

    private void load() {
        File templatesFile = new File(dir, "templates.bin");
        File peopleFile = new File(dir, "people.json");
        if (!templatesFile.isFile() || !peopleFile.isFile()) return;
        try {
            Map<String, List<FaceTemplate>> loaded = readTemplates(read(templatesFile));
            JSONArray array = new JSONArray(new String(read(peopleFile), StandardCharsets.UTF_8));
            for (int i = 0; i < array.length(); i++) {
                JSONObject item = array.getJSONObject(i);
                String id = item.getString("id");
                List<FaceTemplate> list = loaded.get(id);
                if (list == null || list.isEmpty()) continue;
                templates.put(id, list);
                people.put(id, new Person(id, item.getString("name"), item.getLong("enrolledAt"),
                        list.size(), new File(dir, id + ".jpg")));
            }
        } catch (IOException | JSONException | IllegalArgumentException error) {
            // Corrupt, or saved by a different recognition model: start over.
            Log.w(TAG, "Could not load enrolled faces; starting empty.", error);
            people.clear();
            templates.clear();
        }
    }

    private void save() throws IOException {
        ensureDir();
        JSONArray array = new JSONArray();
        try {
            for (Person person : people.values()) {
                array.put(new JSONObject()
                        .put("id", person.id)
                        .put("name", person.name)
                        .put("enrolledAt", person.enrolledAt)
                        .put("photos", person.photoCount));
            }
        } catch (JSONException error) {
            throw new IOException(error);
        }
        write(new File(dir, "templates.bin"), writeTemplates());
        write(new File(dir, "people.json"), array.toString().getBytes(StandardCharsets.UTF_8));
    }

    private byte[] writeTemplates() throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        DataOutputStream out = new DataOutputStream(bytes);
        out.writeInt(TEMPLATES_MAGIC);
        out.writeInt(TEMPLATES_VERSION);
        out.writeInt(templates.size());
        for (Map.Entry<String, List<FaceTemplate>> person : templates.entrySet()) {
            out.writeUTF(person.getKey());
            out.writeInt(person.getValue().size());
            for (FaceTemplate template : person.getValue()) {
                byte[] data = template.toByteArray();
                out.writeInt(data.length);
                out.write(data);
            }
        }
        out.flush();
        return bytes.toByteArray();
    }

    /** Throws IllegalArgumentException for templates from a different recognition model. */
    private static Map<String, List<FaceTemplate>> readTemplates(byte[] data) throws IOException {
        DataInputStream in = new DataInputStream(new ByteArrayInputStream(data));
        if (in.readInt() != TEMPLATES_MAGIC || in.readInt() != TEMPLATES_VERSION) {
            throw new IOException("Unknown templates file.");
        }
        int people = in.readInt();
        Map<String, List<FaceTemplate>> result = new LinkedHashMap<>();
        for (int p = 0; p < people; p++) {
            String id = in.readUTF();
            int count = in.readInt();
            if (count < 0 || count > 10_000) throw new IOException("Corrupt templates file.");
            List<FaceTemplate> list = new ArrayList<>(count);
            for (int t = 0; t < count; t++) {
                int length = in.readInt();
                if (length <= 0 || length > in.available()) throw new IOException("Corrupt templates file.");
                byte[] template = new byte[length];
                in.readFully(template);
                list.add(FaceTemplate.fromByteArray(template));
            }
            result.put(id, list);
        }
        return result;
    }

    private void ensureDir() throws IOException {
        if (!dir.isDirectory() && !dir.mkdirs()) {
            throw new IOException("Could not create " + dir);
        }
    }

    /** Writes through a temporary file so a crash never leaves a half-written file. */
    private static void write(File file, byte[] bytes) throws IOException {
        File temp = new File(file.getPath() + ".tmp");
        try (FileOutputStream out = new FileOutputStream(temp)) {
            out.write(bytes);
            out.getFD().sync();
        }
        if (!temp.renameTo(file)) {
            throw new IOException(String.format(Locale.US, "Could not replace %s", file));
        }
    }

    private static byte[] read(File file) throws IOException {
        try (InputStream in = new FileInputStream(file)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream((int) file.length());
            byte[] buffer = new byte[64 * 1024];
            for (int n; (n = in.read(buffer)) > 0; ) out.write(buffer, 0, n);
            return out.toByteArray();
        }
    }
}
